package xmminer.xmserver.rest;

import java.util.Map;

import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;

// 같은 JVM 안에서 띄우는 내장 REST 서버 런처(SPEC-20261223-rest-foundation REQ-2, REQ-3, REQ-6, D-8).
// 토큰은 빈으로만 넘깁니다. 명령줄 인자·파일·시스템 속성에 쓰지 않습니다.
public final class XmServer {

    static final String LOOPBACK = "127.0.0.1";

    private static ConfigurableApplicationContext context;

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

    // extraSources는 테스트가 시작 실패를 일으킬 때만 씁니다.
    static synchronized String start(String token, Class<?>... extraSources) {
        LaunchToken launchToken = LaunchToken.of(token);
        if (context != null) {
            throw new IllegalStateException("REST server is already running");
        }
        ConfigurableApplicationContext ctx;
        try {
            ctx = new SpringApplicationBuilder(XmServerApplication.class)
                    .sources(extraSources)
                    .initializers(c -> {
                        // 바인딩 주소와 포트는 다른 설정 출처보다 앞에 고정합니다(REQ-2).
                        c.getEnvironment().getPropertySources().addFirst(new MapPropertySource("xmServerFixed",
                                Map.of("server.address", LOOPBACK, "server.port", "0")));
                        c.getBeanFactory().registerSingleton("xmLaunchToken", launchToken);
                    })
                    .run();
        } catch (RuntimeException e) {
            // 원인에는 설정 값이나 토큰이 실릴 수 있어서 싣지 않습니다(REQ-3).
            throw new IllegalStateException("REST server failed to start");
        }
        context = ctx;
        int port = ((WebServerApplicationContext) ctx).getWebServer().getPort();
        return "http://" + LOOPBACK + ":" + port;
    }

    public static synchronized void stop() {
        if (context != null) {
            context.close();
            context = null;
        }
    }
}
