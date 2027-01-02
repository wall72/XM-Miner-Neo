package xmminer.xmclient.rest;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;

// Column Compute 프록시가 부르는 경로에 정해진 값을 돌려주는 가짜 서버(SPEC-20270102-column-compute AC-6).
// 실제 서버로 만들기 어려운 실패·거절·중지의 답을 메서드마다 바꿔 끼웁니다.
final class FakeColumnComputeServer implements AutoCloseable {

    // 테스트 전용 센티널 토큰(실제 토큰이 아님).
    private static final String TOKEN = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("XM_SENTINEL_COMPUTE_TOKEN_0123456789abc".getBytes(StandardCharsets.US_ASCII));

    private record Reply(int status, String body) {
    }

    /** 받은 요청의 메서드 이름(경로의 마지막 조각)과 본문입니다. 받은 순서입니다. */
    final List<String> methods = new CopyOnWriteArrayList<>();
    final List<String> bodies = new CopyOnWriteArrayList<>();
    /** 실행 요청에 답하기 직전에 부릅니다. */
    volatile Runnable beforeRunReply = () -> { };

    private final Map<String, Reply> replies = new ConcurrentHashMap<>();
    private final HttpServer server;

    FakeColumnComputeServer() throws IOException {
        value(ApiPaths.FILE_STATUS, 0);
        value(ApiPaths.SAVE_SETTINGS, 0);
        value(ApiPaths.PB_MIN, 0);
        value(ApiPaths.PB_MAX, 20);
        value(ApiPaths.PB_VALUE, 20);
        body(ApiPaths.COLUMN_LIST, "{\"value\":[\"ID\",\"age\"]}");
        body(ApiPaths.COLUMN_TYPE, "{\"value\":[\"INTEGER\",\"STRING\"]}");
        body(ApiPaths.SETTINGS, "{\"name\":\"\",\"formula\":\"\"}");
        body(ApiPaths.CHECK_SETTINGS, "{\"code\":\"OK\",\"position\":-1}");
        run(RunStates.DONE, 0);
        replies.put(ApiPaths.STOP_RUNNING, new Reply(204, null));
        replies.put(ApiPaths.COLUMNCOMPUTES, new Reply(201, "{\"handle\":\"HHHHHHHHHHHHHHHHHHHHHH\",\"result\":0}"));
        // Episode Rule도 같은 경로 이름을 씁니다. 설정과 검사의 본문은 그 테스트가 바꿔 끼웁니다.
        replies.put(ApiPaths.EPISODERULES, replies.get(ApiPaths.COLUMNCOMPUTES));
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        }));
        server.createContext("/", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String p = ex.getRequestURI().getPath();
            if (p.equals(ApiPaths.SESSIONS)) {
                reply(ex, new Reply(201, "{\"id\":\"SSSSSSSSSSSSSSSSSSSSSS\"}"));
                return;
            }
            String method = p.substring(p.lastIndexOf('/') + 1);
            methods.add(method);
            bodies.add(body);
            if (method.equals(ApiPaths.RUN)) {
                beforeRunReply.run();
            }
            reply(ex, replies.getOrDefault(method, new Reply(404, "{\"code\":\"NOT_FOUND\",\"message\":\"Not found\"}")));
        });
    }

    void body(String method, String json) {
        replies.put(method, new Reply(200, json));
    }

    void value(String method, int value) {
        body(method, "{\"value\":" + value + "}");
    }

    /** 실행이 바로 이 상태와 결과로 끝납니다. */
    void run(String state, int result) {
        replies.put(ApiPaths.RUN, new Reply(202,
                "{\"state\":\"" + state + "\",\"result\":" + result + ",\"running\":false}"));
    }

    /** 이 메서드를 409로 거절합니다. */
    void refuse(String method) {
        replies.put(method, new Reply(409, "{\"code\":\"" + ErrorCodes.BUSY + "\",\"message\":\"Server is busy.\"}"));
    }

    // XmRemote를 이 서버에 붙입니다.
    void start() {
        server.start();
        String url = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
        XmRemote.startThen(new XmRemote.Backend(() -> TOKEN, token -> url, () -> { }), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    long count(String method) {
        return methods.stream().filter(method::equals).count();
    }

    private static void reply(HttpExchange ex, Reply reply) {
        try {
            if (reply.body() == null) {
                ex.sendResponseHeaders(reply.status(), -1);
            } else {
                byte[] b = reply.body().getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(reply.status(), b.length);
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
