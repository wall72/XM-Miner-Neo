package xmminer.xmclient.rest;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;

// C4.5 프록시가 부르는 경로에 정해진 값을 돌려주는 가짜 서버(SPEC-20261224-rest-mnode-c45 AC-4, AC-5).
// XmRemote를 이 서버에 붙이고, 받은 경로를 적어 둡니다.
final class FakeC45Server implements AutoCloseable {

    // RUN_FAILS는 실행 결과 -1, FAILED는 실행 상태 FAILED, BUSY는 모든 핸들 호출 409, SAVE_FAILS는 meta-write 500,
    // PB_FAILS는 pb-value 500, SLOW는 released를 켤 때까지 RUNNING입니다.
    enum Outcome {
        DONE, RUN_FAILS, FAILED, BUSY, SAVE_FAILS, PB_FAILS, SLOW
    }

    // 테스트 전용 센티널 토큰(실제 토큰이 아님).
    private static final String TOKEN = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("XM_SENTINEL_C45_TOKEN_0123456789abcdefgh".getBytes(StandardCharsets.US_ASCII));

    final List<String> paths = new CopyOnWriteArrayList<>();
    volatile boolean released;
    private final HttpServer server;

    FakeC45Server(Outcome outcome) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", ex -> {
            ex.getRequestBody().readAllBytes();
            String p = ex.getRequestURI().getPath();
            if (p.equals(ApiPaths.SESSIONS)) {
                reply(ex, 201, "{\"id\":\"SSSSSSSSSSSSSSSSSSSSSS\"}");
                return;
            }
            paths.add(p);
            String method = p.substring(p.lastIndexOf('/') + 1);
            if (method.equals(ApiPaths.C45S)) {
                reply(ex, 201, "{\"handle\":\"HHHHHHHHHHHHHHHHHHHHHH\",\"result\":0}");
            } else if (outcome == Outcome.BUSY) {
                reply(ex, 409, "{\"code\":\"" + ErrorCodes.BUSY + "\",\"message\":\"Server is busy.\"}");
            } else if (method.equals(ApiPaths.META_WRITE) && outcome == Outcome.SAVE_FAILS
                    || method.equals(ApiPaths.PB_VALUE) && outcome == Outcome.PB_FAILS) {
                reply(ex, 500, "{\"code\":\"INTERNAL\",\"message\":\"Internal server error\"}");
            } else if (method.equals(ApiPaths.META_WRITE) || method.equals(ApiPaths.STOP_RUNNING)) {
                reply(ex, 204, null);
            } else if (method.equals(ApiPaths.METHOD_STATUS)) {
                reply(ex, 200, "{\"value\":17}");
            } else if (method.equals(ApiPaths.PB_MIN) || method.equals(ApiPaths.PB_MAX)
                    || method.equals(ApiPaths.PB_VALUE)) {
                reply(ex, 200, "{\"value\":1}");
            } else if (method.equals(ApiPaths.RUN)) {
                String state = outcome == Outcome.FAILED ? RunStates.FAILED
                        : outcome == Outcome.SLOW ? RunStates.RUNNING : RunStates.DONE;
                int result = outcome == Outcome.FAILED || outcome == Outcome.RUN_FAILS ? -1 : 0;
                reply(ex, 202, "{\"state\":\"" + state + "\",\"result\":" + result + ",\"running\":"
                        + (outcome == Outcome.SLOW) + "}");
            } else if (method.equals(ApiPaths.RUN_STATUS)) {
                boolean running = outcome == Outcome.SLOW && !released;
                reply(ex, 200, "{\"state\":\"" + (running ? RunStates.RUNNING : RunStates.DONE)
                        + "\",\"result\":0,\"running\":" + running + "}");
            } else {
                reply(ex, 404, "{\"code\":\"NOT_FOUND\",\"message\":\"Not found\"}");
            }
        });
    }

    // XmRemote를 이 서버에 붙입니다.
    void start() {
        server.start();
        String url = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
        XmRemote.startThen(new XmRemote.Backend(() -> TOKEN, token -> url, () -> { }), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    // 마지막 조각이 method인 요청 수입니다.
    long count(String method) {
        return paths.stream().filter(p -> p.endsWith("/" + method)).count();
    }

    private static void reply(HttpExchange ex, int status, String body) {
        try {
            if (body == null) {
                ex.sendResponseHeaders(status, -1);
            } else {
                byte[] b = body.getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(status, b.length);
                try (OutputStream out = ex.getResponseBody()) {
                    out.write(b);
                }
            }
            ex.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
