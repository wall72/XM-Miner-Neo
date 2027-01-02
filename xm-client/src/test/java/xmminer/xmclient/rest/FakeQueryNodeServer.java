package xmminer.xmclient.rest;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;

// 열 선택·계산·질의 프록시가 부르는 경로에 정해진 값을 돌려주는 가짜 서버(SPEC-20261224-rest-dnode-query AC-4, AC-5).
// XmRemote를 이 서버에 붙이고, 받은 경로를 적어 둡니다. 열은 c 하나입니다.
final class FakeQueryNodeServer implements AutoCloseable {

    // LIST_FAILS는 column-list만 500이고 나머지는 DONE과 같습니다.
    enum Outcome {
        DONE, FAILED, ACTIVE, BUSY, CLOSE_FAILS, LIST_FAILS
    }

    // 테스트 전용 센티널 토큰(실제 토큰이 아님).
    private static final String TOKEN = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("XM_SENTINEL_QNODE_TOKEN_0123456789abcde".getBytes(StandardCharsets.US_ASCII));

    private static final Set<String> KINDS = Set.of(ApiPaths.COLUMNSELECTS, ApiPaths.CALCULATES,
            ApiPaths.DATAQUERIES);
    private static final Set<String> STRINGS = Set.of(ApiPaths.COLUMN_LIST, ApiPaths.COLUMN_TYPE,
            ApiPaths.AVERAGE_VALUE, ApiPaths.MAX_VALUE, ApiPaths.MIN_VALUE, ApiPaths.MAX_FREQ_VALUE,
            ApiPaths.MISS_PERCENT, ApiPaths.FILTER_VALUE, ApiPaths.FREQUENCY_VALUE, ApiPaths.PERCENT_VALUE);
    private static final Set<String> VOIDS = Set.of(ApiPaths.CLOSE, ApiPaths.NEW_COLUMN_LIST,
            ApiPaths.CAL_COLUMN_LIST, ApiPaths.CAL_COLUMN_TYPE, ApiPaths.CAL_OPTION_LIST, ApiPaths.SAVE_META_DATA,
            ApiPaths.SAVE_RUN_META_DATA, ApiPaths.READ_STATUS, ApiPaths.FILTER_VALUE_READ_STATUS, ApiPaths.SET_FILTER_VALUE,
            ApiPaths.FILTER_VALUE_QUERY_CLOSE, ApiPaths.QUERY_ARRAY, ApiPaths.NEW_ROW_SET, ApiPaths.TRANS_STATUS,
            ApiPaths.STOP_RUNNING);

    final List<String> paths = new CopyOnWriteArrayList<>();
    // 계산 옵션 요청의 본문입니다. 받은 순서대로 적습니다.
    final List<String> optionBodies = new CopyOnWriteArrayList<>();
    private final HttpServer server;

    FakeQueryNodeServer(Outcome outcome) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String p = ex.getRequestURI().getPath();
            if (p.endsWith("/" + ApiPaths.CAL_OPTION_LIST)) {
                optionBodies.add(body);
            }
            if (p.equals(ApiPaths.SESSIONS)) {
                reply(ex, 201, "{\"id\":\"SSSSSSSSSSSSSSSSSSSSSS\"}");
                return;
            }
            paths.add(p);
            String method = p.substring(p.lastIndexOf('/') + 1);
            boolean calculateStatus = method.equals(ApiPaths.FILE_STATUS)
                    && p.contains("/" + ApiPaths.CALCULATES + "/");
            if (KINDS.contains(method)) {
                reply(ex, 201, "{\"handle\":\"HHHHHHHHHHHHHHHHHHHHHH\",\"result\":0}");
            } else if (outcome == Outcome.BUSY) {
                reply(ex, 409, "{\"code\":\"" + ErrorCodes.BUSY + "\",\"message\":\"Server is busy.\"}");
            } else if (method.equals(ApiPaths.COLUMN_LIST) && outcome == Outcome.LIST_FAILS) {
                reply(ex, 500, "{\"code\":\"INTERNAL\",\"message\":\"Internal server error\"}");
            } else if ((method.equals(ApiPaths.CLOSE) || method.equals(ApiPaths.SAVE_RUN_META_DATA))
                    && outcome == Outcome.CLOSE_FAILS) {
                reply(ex, 500, "{\"code\":\"INTERNAL\",\"message\":\"Internal server error\"}");
            } else if (calculateStatus || VOIDS.contains(method)) {
                reply(ex, 204, null);
            } else if (method.equals(ApiPaths.FILE_STATUS) || method.equals(ApiPaths.FILTER_VALUE_QUERY_INIT)) {
                reply(ex, 200, "{\"value\":0}");
            } else if (STRINGS.contains(method)) {
                reply(ex, 200, "{\"value\":[\"c\"]}");
            } else if (method.equals(ApiPaths.RESULT_VALUE)) {
                reply(ex, 200, "{\"value\":[\"1\",\"1\",\"1\",\" \",\"0\"]}");
            } else if (method.equals(ApiPaths.DATA)) {
                reply(ex, 200, "{\"value\":[[\"1\"]]}");
            } else if (method.equals(ApiPaths.CAL_DIALOG_OPEN)) {
                reply(ex, 200, "{\"value\":false}");
            } else if (method.equals(ApiPaths.PB_MIN) || method.equals(ApiPaths.PB_MAX)
                    || method.equals(ApiPaths.PB_VALUE)) {
                reply(ex, 200, "{\"value\":1}");
            } else if (method.equals(ApiPaths.RUN) && outcome == Outcome.ACTIVE) {
                reply(ex, 409, "{\"code\":\"" + ErrorCodes.RUN_ACTIVE + "\",\"message\":\"Active\"}");
            } else if (method.equals(ApiPaths.RUN)) {
                String state = outcome == Outcome.FAILED ? RunStates.FAILED : RunStates.DONE;
                int result = outcome == Outcome.FAILED ? RunStates.FAILED_RESULT : 0;
                reply(ex, 202, "{\"state\":\"" + state + "\",\"result\":" + result + ",\"running\":false}");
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
