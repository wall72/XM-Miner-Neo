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

// 회귀 프록시가 부르는 경로에 정해진 값을 돌려주는 가짜 서버(SPEC-20261224-rest-mnode-regression AC-3, AC-4).
// XmRemote를 이 서버에 붙이고, 받은 경로를 적어 둡니다. 실패 경로를 만드는 데 씁니다.
final class FakeRegressionServer implements AutoCloseable {

    // RUN_FAILS는 실행 결과 -1, NOT_RUN은 1, FAILED는 실행 상태 FAILED, BUSY는 모든 핸들 호출 409,
    // SLOW는 released까지 실행 중, PB_FAILS는 pb-value 500, RESULT_FAILS는 result 400입니다.
    enum Outcome {
        DONE, RUN_FAILS, NOT_RUN, FAILED, BUSY, SLOW, PB_FAILS, RESULT_FAILS
    }

    // 테스트 전용 센티널 토큰(실제 토큰이 아님).
    private static final String TOKEN = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("XM_SENTINEL_REGRESSION_TOKEN_012345678".getBytes(StandardCharsets.US_ASCII));

    final List<String> paths = new CopyOnWriteArrayList<>();
    volatile boolean released;
    private final HttpServer server;

    FakeRegressionServer(Outcome outcome) throws IOException {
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
            if (method.equals(ApiPaths.REGRESSIONS)) {
                reply(ex, 201, "{\"handle\":\"HHHHHHHHHHHHHHHHHHHHHH\",\"result\":0}");
            } else if (outcome == Outcome.BUSY) {
                reply(ex, 409, "{\"code\":\"" + ErrorCodes.BUSY + "\",\"message\":\"Server is busy.\"}");
            } else if (method.equals(ApiPaths.PB_VALUE) && outcome == Outcome.PB_FAILS) {
                reply(ex, 500, "{\"code\":\"INTERNAL\",\"message\":\"Internal server error\"}");
            } else if (method.equals(ApiPaths.STOP_RUNNING)) {
                reply(ex, 204, null);
            } else if (method.equals(ApiPaths.SET_SCHEMA) || method.equals(ApiPaths.PB_MIN)
                    || method.equals(ApiPaths.PB_MAX) || method.equals(ApiPaths.PB_VALUE)) {
                reply(ex, 200, "{\"value\":" + (method.equals(ApiPaths.SET_SCHEMA) ? 0 : 1) + "}");
            } else if (method.equals(ApiPaths.PB_DESCRIPTION)) {
                reply(ex, 200, "{\"value\":\"Working\"}");
            } else if (method.equals(ApiPaths.RUN)) {
                String state = outcome == Outcome.FAILED ? RunStates.FAILED
                        : outcome == Outcome.SLOW ? RunStates.RUNNING : RunStates.DONE;
                reply(ex, 202, status(state, result(outcome), outcome == Outcome.SLOW));
            } else if (method.equals(ApiPaths.RUN_STATUS)) {
                boolean running = outcome == Outcome.SLOW && !released;
                reply(ex, 200, status(running ? RunStates.RUNNING : RunStates.DONE, result(outcome), running));
            } else if (method.equals(ApiPaths.RESULT) && outcome == Outcome.RESULT_FAILS) {
                reply(ex, 400, "{\"code\":\"BAD_REQUEST\",\"message\":\"Bad request\"}");
            } else if (method.equals(ApiPaths.RESULT)) {
                reply(ex, 200, "{\"b\":[1.0,2.0],\"ss\":[3.0,4.0,5.0]}");
            } else {
                reply(ex, 404, "{\"code\":\"NOT_FOUND\",\"message\":\"Not found\"}");
            }
        });
    }

    private static int result(Outcome outcome) {
        return switch (outcome) {
            case FAILED, RUN_FAILS -> -1;
            case NOT_RUN -> 1;
            default -> 0;
        };
    }

    private static String status(String state, int result, boolean running) {
        return "{\"state\":\"" + state + "\",\"result\":" + result + ",\"running\":" + running + "}";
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
