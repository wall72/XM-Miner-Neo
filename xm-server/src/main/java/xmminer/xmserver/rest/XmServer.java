package xmminer.xmserver.rest;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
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

    // 시작 중에 Boot와 Tomcat이 JVM 전역에 넣는 시스템 속성입니다. 시작이 끝나면 시작 전 값(없었으면 없음)으로
    // 되돌립니다(개정 3판, REQ-2).
    // @cc:careful 실행 중에 catalina.base·catalina.home을 다시 읽는 Tomcat 기능(JSP, 파일 기반 설정 등)을 켜면
    // 이 복원이 그 기능을 깨뜨릴 수 있습니다. 지금 서버 테스트는 이 속성을 되돌린 상태로 모두 통과합니다.
    private static final List<String> RESTORED_PROPERTIES = List.of(HEADLESS, "catalina.base", "catalina.home",
            "catalina.useNaming", "PID", "CONSOLE_LOG_CHARSET", "FILE_LOG_CHARSET");

    private static ConfigurableApplicationContext context;

    // Boot가 SLF4J 브리지로 바꾸기 전 JUL 루트 핸들러입니다. stop 뒤에 되돌립니다.
    private static Handler[] julRootHandlers;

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
            }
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
