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
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;

// 연관·순차 규칙 프록시가 부르는 경로에 정해진 값을 돌려주는 가짜 서버(SPEC-20261225-rest-mnode-rules AC-3, AC-4).
// 실제 서버가 성공을 주지 않는 경우를 만드는 데만 씁니다. 모르는 경로는 404입니다.
final class FakeRuleServer implements AutoCloseable {

    // RUN_FAILS는 실행 결과 -1, NOT_RUN은 1, FAILED는 실행 상태 FAILED, BUSY는 모든 핸들 호출 409,
    // SLOW는 released까지 실행 중, LATE는 실행 요청의 응답이 600ms 늦고, PB_FAILS는 SLOW에 pb-value 500입니다.
    enum Outcome {
        DONE, RUN_FAILS, NOT_RUN, FAILED, BUSY, SLOW, LATE, PB_FAILS
    }

    // 응답에 실린 서버 메시지가 안내에 나오지 않는지 보는 센티널(실제 값이 아님).
    static final String SENTINEL = "XM_SENTINEL_RULE_SERVER_MESSAGE_61";

    // 테스트 전용 센티널 토큰(실제 토큰이 아님).
    private static final String TOKEN = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("XM_SENTINEL_RULE_TOKEN_01234567890123".getBytes(StandardCharsets.US_ASCII));

    final List<String> paths = new CopyOnWriteArrayList<>();
    volatile boolean released;
    private final HttpServer server;

    FakeRuleServer(Outcome outcome) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        }));
        server.createContext("/", ex -> {
            ex.getRequestBody().readAllBytes();
            String p = ex.getRequestURI().getPath();
            if (p.equals(ApiPaths.SESSIONS)) {
                reply(ex, 201, "{\"id\":\"SSSSSSSSSSSSSSSSSSSSSS\"}");
                return;
            }
            paths.add(p);
            String method = p.substring(p.lastIndexOf('/') + 1);
            boolean slow = outcome == Outcome.SLOW || outcome == Outcome.PB_FAILS;
            if (method.equals(ApiPaths.ASSOCIATIONRULES) || method.equals(ApiPaths.SEQUENCERULES)) {
                reply(ex, 201, "{\"handle\":\"HHHHHHHHHHHHHHHHHHHHHH\",\"result\":0}");
            } else if (outcome == Outcome.BUSY) {
                reply(ex, 409, "{\"code\":\"" + ErrorCodes.BUSY + "\",\"message\":\"" + SENTINEL + "\"}");
            } else if (method.equals(ApiPaths.PB_VALUE) && outcome == Outcome.PB_FAILS) {
                reply(ex, 500, "{\"code\":\"INTERNAL\",\"message\":\"" + SENTINEL + "\"}");
            } else if (method.equals(ApiPaths.STOP_RUNNING) || method.equals(ApiPaths.META_WRITE)) {
                reply(ex, 204, null);
            } else if (method.equals(ApiPaths.PB_MIN) || method.equals(ApiPaths.PB_MAX)
                    || method.equals(ApiPaths.PB_VALUE) || method.equals(ApiPaths.TRANS_NUMBER)) {
                reply(ex, 200, "{\"value\":1}");
            } else if (method.equals(ApiPaths.RULE_STATUS)) {
                reply(ex, 200, "{\"value\":false}");
            } else if (method.equals(ApiPaths.RUN)) {
                if (outcome == Outcome.LATE) {
                    pause(600);
                }
                String state = outcome == Outcome.FAILED ? RunStates.FAILED
                        : slow ? RunStates.RUNNING : RunStates.DONE;
                reply(ex, 202, status(state, result(outcome), slow));
            } else if (method.equals(ApiPaths.RUN_STATUS)) {
                boolean running = slow && !released;
                reply(ex, 200, status(running ? RunStates.RUNNING : RunStates.DONE, result(outcome), running));
            } else {
                reply(ex, 404, "{\"code\":\"NOT_FOUND\",\"message\":\"Not found\"}");
            }
        });
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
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
