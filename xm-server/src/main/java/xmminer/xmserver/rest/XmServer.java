package xmminer.xmserver.rest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;

import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.StandardEnvironment;

// 같은 JVM 안에서 띄우는 내장 REST 서버 런처(SPEC-20261223-rest-foundation REQ-2, REQ-3, REQ-6, D-8).
// 토큰은 빈으로만 넘깁니다. 명령줄 인자·파일·시스템 속성에 쓰지 않습니다.
public final class XmServer {

    static final String LOOPBACK = "127.0.0.1";

    static final String HEADLESS = "java.awt.headless";

    // Boot가 System.getProperty로 직접 읽는 로깅 시스템 선택입니다. none이면 application.properties의 로그 수준이
    // 하나도 적용되지 않으므로 시작하는 동안 지워 Boot 기본(logback)을 쓰게 하고, 끝나면 되돌립니다(개정 4판, REQ-2).
    static final String LOGGING_SYSTEM = "org.springframework.boot.logging.LoggingSystem";

    // 시작 중에 Boot와 Tomcat이 JVM 전역에 넣는 시스템 속성입니다. 시작이 끝나면 시작 전 값(없었으면 없음)으로
    // 되돌립니다(개정 3판, REQ-2).
    // @cc:careful 실행 중에 catalina.base·catalina.home을 다시 읽는 Tomcat 기능(JSP, 파일 기반 설정 등)을 켜면
    // 이 복원이 그 기능을 깨뜨릴 수 있습니다. 지금 서버 테스트는 이 속성을 되돌린 상태로 모두 통과합니다.
    private static final List<String> RESTORED_PROPERTIES = List.of(HEADLESS, "catalina.base", "catalina.home",
            "catalina.useNaming", "PID", "CONSOLE_LOG_CHARSET", "FILE_LOG_CHARSET", LOGGING_SYSTEM);

    // 요청 줄·헤더·파라미터 값이나 예외 메시지·스택 트레이스를 적는 Tomcat JUL 로거입니다(개정 4판, REQ-6, REQ-10).
    // Tomcat은 내장 모드에서 JULI를 거쳐 JUL에 바로 적으므로 Boot LoggingSystem과 상관없이 JUL 로거를 직접 끕니다.
    // - org.apache.coyote: 요청 바이트(FINE "Received [...]")와 잘못된 요청 줄·헤더 줄(INFO)
    // - org.apache.tomcat.util.http: 쿼리·폼 파라미터와 쿠키 헤더 값
    // - org.apache.catalina.core.ContainerBase 아래(컨테이너별 로거 ContainerBase.[엔진].[호스트].[/].[서블릿]):
    //   필터 밖으로 빠진 예외의 StandardWrapperValve ERROR(메시지·스택), StandardHostValve 오류. Boot는 같은 JVM에서
    //   서버를 다시 띄우면 엔진 이름을 Tomcat-1, Tomcat-2로 바꾸므로 엔진 이름 아래가 아니라 ContainerBase 전체를 끕니다.
    static final List<String> SILENCED_JUL_LOGGERS = List.of("org.apache.coyote", "org.apache.tomcat.util.http",
            "org.apache.catalina.core.ContainerBase");

    private static ConfigurableApplicationContext context;

    // Boot가 SLF4J 브리지로 바꾸기 전 JUL 루트 핸들러입니다. stop 뒤에 되돌립니다.
    private static Handler[] julRootHandlers;

    // 끈 JUL 로거와 그 전 상태입니다. JUL은 로거를 약하게 잡으므로 서버가 떠 있는 동안 여기서 강하게 잡아 둡니다.
    private static List<SilencedLogger> silencedLoggers = List.of();

    private XmServer() {
    }

    // SecureRandom 32바이트를 패딩 없는 Base64url로 돌려줍니다.
    public static String newToken() {
        return LaunchToken.generate();
    }

    // 서버를 127.0.0.1의 빈 포트에 띄우고 http://127.0.0.1:<port>를 돌려줍니다.
    public static synchronized String start(String token) {
        return start(token, new Class<?>[0]);
    }

    // extraSources는 테스트가 시작 실패를 일으키거나 Environment를 볼 때만 씁니다.
    static synchronized String start(String token, Class<?>... extraSources) {
        LaunchToken launchToken = LaunchToken.of(token);
        if (context != null) {
            throw new IllegalStateException("REST server is already running");
        }
        Map<String, String> savedProperties = new HashMap<>();
        for (String key : RESTORED_PROPERTIES) {
            savedProperties.put(key, System.getProperty(key));
        }
        Handler[] savedJul = julRoot().getHandlers();
        ConfigurableApplicationContext ctx;
        System.clearProperty(LOGGING_SYSTEM);
        try {
            ctx = new SpringApplicationBuilder(XmServerApplication.class)
                    .sources(extraSources)
                    .environment(new IsolatedEnvironment())
                    // Boot는 값이 없을 때만 java.awt.headless를 넣습니다. 시작 중에도 true가 되지 않게 하고,
                    // 끝나면 아래 finally에서 시작 전 값으로 되돌립니다.
                    .headless(Boolean.parseBoolean(System.getProperty(HEADLESS, "false")))
                    .initializers(c -> c.getBeanFactory().registerSingleton("xmLaunchToken", launchToken))
                    .run();
        } catch (RuntimeException e) {
            restoreJul(savedJul);
            // 원인에는 설정 값이나 토큰이 실릴 수 있어서 싣지 않습니다(REQ-3).
            throw new IllegalStateException("REST server failed to start");
        } finally {
            savedProperties.forEach(XmServer::setOrClear);
        }
        context = ctx;
        julRootHandlers = savedJul;
        // Boot 로깅 초기화(레벨 전파기가 JUL 레벨을 지움)와 Tomcat 로거 생성이 끝난 뒤, 클라이언트가 기본 URL을 받기 전에 끕니다.
        silencedLoggers = silenceTomcatLoggers();
        int port = ((WebServerApplicationContext) ctx).getWebServer().getPort();
        return "http://" + LOOPBACK + ":" + port;
    }

    public static synchronized void stop() {
        if (context != null) {
            try {
                context.close();
            } finally {
                context = null;
                restoreJul(julRootHandlers);
                julRootHandlers = null;
                for (SilencedLogger s : silencedLoggers.reversed()) {
                    s.restore();
                }
                silencedLoggers = List.of();
            }
        }
    }

    // SILENCED_JUL_LOGGERS와 지금 있는 그 하위 로거의 레벨을 OFF로 두고, 직접 붙은 핸들러를 떼고, 부모 핸들러(루트의
    // ConsoleHandler·SLF4J 브리지)로 올려 보내지 않게 합니다. 하위 로거에 설정 파일로 준 레벨(ALL 등)이 있어도 기록은
    // 맨 위 로거에서 멈춥니다.
    // @cc:careful 아직 만들어지지 않은 하위 로거(첫 요청 때 클래스가 로드되는 Http11InputBuffer 등)에 JUL 설정 파일이
    // 직접 핸들러를 붙이면(<로거>.handlers) 그 핸들러는 막지 못합니다. 위 로거와 루트 핸들러로 가는 길은 막힙니다.
    private static List<SilencedLogger> silenceTomcatLoggers() {
        Set<String> names = new TreeSet<>(SILENCED_JUL_LOGGERS);
        for (String name : Collections.list(LogManager.getLogManager().getLoggerNames())) {
            for (String top : SILENCED_JUL_LOGGERS) {
                if (name.startsWith(top + ".")) {
                    names.add(name);
                }
            }
        }
        List<SilencedLogger> out = new ArrayList<>();
        for (String name : names) {
            Logger logger = Logger.getLogger(name);
            out.add(new SilencedLogger(logger, logger.getLevel(), logger.getHandlers(),
                    logger.getUseParentHandlers()));
            logger.setLevel(Level.OFF);
            for (Handler h : logger.getHandlers()) {
                logger.removeHandler(h);
            }
            logger.setUseParentHandlers(false);
        }
        return List.copyOf(out);
    }

    // 끄기 전 레벨·핸들러·부모 핸들러 사용 여부입니다.
    private record SilencedLogger(Logger logger, Level level, Handler[] handlers, boolean useParentHandlers) {

        void restore() {
            logger.setLevel(level);
            for (Handler h : logger.getHandlers()) {
                logger.removeHandler(h);
            }
            for (Handler h : handlers) {
                logger.addHandler(h);
            }
            logger.setUseParentHandlers(useParentHandlers);
        }
    }

    private static Logger julRoot() {
        return Logger.getLogger("");
    }

    // Boot는 stop 때 브리지만 떼고, 시작 때 뗀 ConsoleHandler는 돌려놓지 않습니다.
    private static void restoreJul(Handler[] saved) {
        Logger root = julRoot();
        List<Handler> current = List.of(root.getHandlers());
        for (Handler h : saved) {
            if (!current.contains(h)) {
                root.addHandler(h);
            }
        }
    }

    private static void setOrClear(String key, String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }

    // 시스템 속성·환경 변수 출처가 없는 Environment입니다(개정 3판, REQ-2). 설정 파일은 이 모듈의
    // classpath:/application.properties 하나만 읽어서 작업 폴더의 application.properties·config/도 읽지 않습니다.
    // 바인딩 주소와 포트는 가장 앞 출처에 고정합니다.
    static final class IsolatedEnvironment extends StandardEnvironment {

        @Override
        protected void customizePropertySources(MutablePropertySources sources) {
            sources.addFirst(new MapPropertySource("xmServerFixed", Map.of(
                    "server.address", LOOPBACK,
                    "server.port", "0",
                    "spring.config.location", "classpath:/application.properties")));
        }
    }
}
