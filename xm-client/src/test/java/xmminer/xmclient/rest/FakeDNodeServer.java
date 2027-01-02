package xmminer.xmclient.rest;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;

// 분할·샘플링 프록시가 부르는 경로에 정해진 값을 돌려주는 가짜 서버(SPEC-20261224-rest-dnode-split AC-4, AC-5).
// XmRemote를 이 서버에 붙이고, 받은 경로를 적어 둡니다.
final class FakeDNodeServer implements AutoCloseable {

    // OPEN_REJECTED는 file-status만 거절하고, NO_META는 file-status가 1(메타 없음)입니다. 나머지는 DONE과 같습니다.
    enum Outcome {
        DONE, FAILED, ACTIVE, CLOSE_FAILS, BUSY, OPEN_REJECTED, NO_META
    }

    // selected-index 요청의 본문입니다. 받은 순서대로 적습니다.
    final List<String> selectedIndexBodies = new CopyOnWriteArrayList<>();

    // 테스트 전용 센티널 토큰(실제 토큰이 아님).
    private static final String TOKEN = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("XM_SENTINEL_DNODE_TOKEN_0123456789abcde".getBytes(StandardCharsets.US_ASCII));

    final List<String> paths = new CopyOnWriteArrayList<>();
    // 중지 요청에 응답하기 전에 할 일입니다. 서버 스레드에서 돕니다.
    volatile Runnable onStop = () -> { };
    private final HttpServer server;

    FakeDNodeServer(int columns, int rows, Outcome outcome) throws IOException {
        String columnList = "[" + String.join(",", Collections.nCopies(columns, "\"c\"")) + "]";
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String p = ex.getRequestURI().getPath();
            if (!p.equals(ApiPaths.SESSIONS)) {
                paths.add(p);
            }
            if (p.endsWith("/" + ApiPaths.SELECTED_INDEX)) {
                selectedIndexBodies.add(body);
            }
            String method = p.substring(p.lastIndexOf('/') + 1);
            if (method.equals(ApiPaths.STOP_RUNNING)) {
                onStop.run();
            }
            if (p.equals(ApiPaths.SESSIONS)) {
                reply(ex, 201, "{\"id\":\"SSSSSSSSSSSSSSSSSSSSSS\"}");
            } else if (method.equals(ApiPaths.PARTITIONINGS) || method.equals(ApiPaths.SAMPLINGS)) {
                reply(ex, 201, "{\"handle\":\"HHHHHHHHHHHHHHHHHHHHHH\",\"result\":0}");
            } else if (outcome == Outcome.BUSY) {
                reply(ex, 409, "{\"code\":\"" + ErrorCodes.BUSY + "\",\"message\":\"Server is busy.\"}");
            } else if (method.equals(ApiPaths.FILE_STATUS) && outcome == Outcome.OPEN_REJECTED) {
                reply(ex, 409, "{\"code\":\"" + ErrorCodes.BUSY + "\",\"message\":\"Server is busy.\"}");
            } else if (method.equals(ApiPaths.FILE_STATUS)) {
                reply(ex, 200, "{\"value\":" + (outcome == Outcome.NO_META ? 1 : 0) + "}");
            } else if (method.equals(ApiPaths.K_VALUE) && body.contains("\"value\":0")) {
                // 실제 서버처럼 샘플 수 0은 500입니다(레거시 calKValue가 0으로 나눕니다).
                reply(ex, 500, "{\"code\":\"INTERNAL\",\"message\":\"Internal server error\"}");
            } else if (method.equals(ApiPaths.NUM_TO_PER) || method.equals(ApiPaths.K_VALUE)) {
                reply(ex, 200, "{\"value\":1}");
            } else if (method.equals(ApiPaths.COLUMN_LIST)) {
                reply(ex, 200, "{\"value\":" + columnList + "}");
            } else if (method.equals(ApiPaths.TOTAL_ROWS)) {
                reply(ex, 200, "{\"value\":" + rows + "}");
            } else if (method.equals(ApiPaths.PB_MIN) || method.equals(ApiPaths.PB_MAX)
                    || method.equals(ApiPaths.PB_VALUE)) {
                reply(ex, 200, "{\"value\":1}");
            } else if (method.equals(ApiPaths.RUN) && outcome == Outcome.ACTIVE) {
                reply(ex, 409, "{\"code\":\"" + ErrorCodes.RUN_ACTIVE + "\",\"message\":\"Active\"}");
            } else if (method.equals(ApiPaths.RUN)) {
                String state = outcome == Outcome.FAILED ? RunStates.FAILED : RunStates.DONE;
                int result = outcome == Outcome.FAILED ? RunStates.FAILED_RESULT : 0;
                reply(ex, 202, "{\"state\":\"" + state + "\",\"result\":" + result + ",\"running\":false}");
            } else if (method.equals(ApiPaths.CLOSE) && outcome == Outcome.CLOSE_FAILS) {
                reply(ex, 500, "{\"code\":\"INTERNAL\",\"message\":\"Internal server error\"}");
            } else if (method.equals(ApiPaths.CLOSE) || method.equals(ApiPaths.STOP_RUNNING)
                    || method.equals(ApiPaths.SELECTED_INDEX)
                    || method.equals(ApiPaths.TRAINING_NUMBER) || method.equals(ApiPaths.VALIDATION_NUMBER)
                    || method.equals(ApiPaths.SAMPLING_NUMBER) || method.equals(ApiPaths.CHECK_BOX_VALUE)
                    || method.equals(ApiPaths.CLUSTERING_NUMBER)) {
                reply(ex, 204, null);
            } else {
                reply(ex, 404, "{\"code\":\"NOT_FOUND\",\"message\":\"Not found\"}");
            }
        });
    }

    // XmRemote를 이 서버에 붙입니다.
    void start() {
        // 요청마다 스레드를 씁니다. 중지 요청에 응답하기 전에도 실행 요청을 받습니다.
        server.setExecutor(task -> Thread.ofPlatform().daemon().start(task));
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
