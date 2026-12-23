package xmminer.xmserver.rest;

import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

// 같은 JVM 안에서 띄우는 내장 REST 서버 런처(SPEC-20261223-rest-foundation REQ-2, REQ-3, REQ-6, D-8).
// 골격: 토큰 검사와 실패 처리는 아직 없습니다.
public final class XmServer {

    private static ConfigurableApplicationContext context;

    private XmServer() {
    }

    public static String newToken() {
        return "";
    }

    public static synchronized String start(String token) {
        return start(token, new Class<?>[0]);
    }

    static synchronized String start(String token, Class<?>... extraSources) {
        context = new SpringApplicationBuilder(XmServerApplication.class)
                .sources(extraSources)
                .properties("server.address=127.0.0.1", "server.port=0")
                .run();
        int port = ((WebServerApplicationContext) context).getWebServer().getPort();
        return "http://127.0.0.1:" + port;
    }

    public static synchronized void stop() {
        if (context != null) {
            context.close();
            context = null;
        }
    }
}
