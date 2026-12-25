package xmminer.xmclient.rest;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;

// DB X노드 프록시가 부르는 경로에 정해진 값을 돌려주는 가짜 서버(SPEC-20261225-rest-db-node AC-3, AC-5~AC-7, D-6).
public final class FakeDbServer implements AutoCloseable {

    // 테스트 전용 센티널 토큰(실제 토큰이 아님).
    private static final String TOKEN = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("XM_SENTINEL_DB_TOKEN_012345678901234".getBytes(StandardCharsets.US_ASCII));

    private record Reply(int status, String body) {
    }

    /** 받은 호출의 마지막 경로 조각입니다(세션·핸들 열기 제외). */
    public final List<String> calls = new CopyOnWriteArrayList<>();
    private final Map<String, Reply> overrides = new ConcurrentHashMap<>();

    /** 실행이 끝났을 때의 상태와 반환 값입니다. */
    public volatile String runState = RunStates.DONE;
    public volatile int runResult = 0;
    /** true면 release까지 실행 중입니다. */
    public volatile boolean slow;
    private volatile boolean released;
    /** 실행 요청의 응답을 늦춥니다. */
    public volatile long runDelayMillis;
    /** 마지막 실행의 끝 상태를 알렸습니다. */
    public volatile boolean finished;
    /** false면 파일을 바꾸기 시작한 서버처럼 중지를 받지 않고, 300ms 뒤에 끝납니다. */
    public volatile boolean stopHonored = true;
    /** 미리보기의 전체 행 수입니다. */
    public volatile int previewTotal = 2;

    private final HttpServer server;

    public FakeDbServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        }));
        server.createContext("/", this::handle);
    }

    private void handle(HttpExchange ex) throws IOException {
        String request = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String p = ex.getRequestURI().getPath();
        if (p.equals(ApiPaths.SESSIONS)) {
            reply(ex, 201, "{\"id\":\"SSSSSSSSSSSSSSSSSSSSSS\"}");
            return;
        }
        String method = p.substring(p.lastIndexOf('/') + 1);
        if (method.equals(ApiPaths.DBNODES)) {
            reply(ex, 201, "{\"handle\":\"HHHHHHHHHHHHHHHHHHHHHH\",\"result\":0}");
            return;
        }
        calls.add(method);
        Reply override = overrides.get(method);
        if (override != null) {
            reply(ex, override.status(), override.body());
            return;
        }
        switch (method) {
            case ApiPaths.CONNECT, ApiPaths.CONNECT_SAVED, ApiPaths.DISCONNECT, ApiPaths.INITIALIZE_RUNNING,
                    ApiPaths.SAVE_SETTINGS -> reply(ex, 204, null);
            case ApiPaths.RUN -> {
                finished = false;
                released = false;
                pause(runDelayMillis);
                if (slow) {
                    reply(ex, 202, status(RunStates.RUNNING, 0, true));
                } else {
                    finished = true;
                    reply(ex, 202, status(runState, runResult, false));
                }
            }
            case ApiPaths.RUN_STATUS -> {
                if (slow && !released) {
                    reply(ex, 200, status(RunStates.RUNNING, 0, true));
                } else {
                    finished = true;
                    reply(ex, 200, status(runState, runResult, false));
                }
            }
            case ApiPaths.STOP_RUNNING -> {
                if (stopHonored) {
                    runResult = 1;
                    released = true;
                } else {
                    new Thread(() -> {
                        pause(300);
                        released = true;
                    }).start();
                }
                reply(ex, 200, "{\"value\":" + stopHonored + "}");
            }
            case ApiPaths.PB_MIN, ApiPaths.PB_VALUE -> reply(ex, 200, "{\"value\":1}");
            case ApiPaths.PB_MAX -> reply(ex, 200, "{\"value\":10}");
            case ApiPaths.RUN_ERROR -> reply(ex, 200, "{\"value\":\"Extraction failed.\"}");
            case ApiPaths.PREVIEW -> reply(ex, 200, page(request));
            default -> reply(ex, 404, "{\"code\":\"NOT_FOUND\",\"message\":\"Not found\"}");
        }
    }

    // 서버처럼 rowSet번째 행부터 20개를 돌려주고, 행이 없으면 NONE입니다.
    private String page(String request) {
        Matcher m = Pattern.compile("\"rowSet\":(\\d+)").matcher(request);
        int rowSet = m.find() ? Integer.parseInt(m.group(1)) : 0;
        if (rowSet < 1 || rowSet > previewTotal) {
            return "{\"value\":[[\"NONE\"]]}";
        }
        StringBuilder b = new StringBuilder("{\"value\":[");
        for (int i = rowSet; i <= previewTotal && i < rowSet + 20; i++) {
            b.append(i == rowSet ? "" : ",").append("[\"row").append(i).append("\"]");
        }
        return b.append("]}").toString();
    }

    /** method 호출에 늘 이 상태와 본문을 돌려줍니다. */
    public void answer(String method, int status, String body) {
        overrides.put(method, new Reply(status, body));
    }

    public void dbFailed(String method, String message) {
        answer(method, 409, "{\"code\":\"" + ErrorCodes.DB_FAILED + "\",\"message\":\"" + message + "\"}");
    }

    public void serverError(String method) {
        answer(method, 500, "{\"code\":\"INTERNAL\",\"message\":\"Internal server error\"}");
    }

    public void clearAnswers() {
        overrides.clear();
    }

    public long count(String method) {
        return calls.stream().filter(method::equals).count();
    }

    /** method 호출이 닿을 때까지 최대 10초 기다립니다. 닿지 않으면 실패합니다. */
    public void await(String method) {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (count(method) == 0) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("no " + method + " call");
            }
            pause(10);
        }
    }

    // XmRemote를 이 서버에 붙입니다.
    public void start() {
        XmRemote.shutdown();
        server.start();
        String url = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
        XmRemote.startThen(new XmRemote.Backend(() -> TOKEN, token -> url, () -> { }), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    /** XmRemote를 실제 내장 서버에 붙입니다. 끝나면 {@link #stopEmbedded}를 부릅니다. */
    public static void startEmbedded() {
        XmRemote.shutdown();
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    public static void stopEmbedded() {
        XmRemote.shutdown();
    }

    private static String status(String state, int result, boolean running) {
        return "{\"state\":\"" + state + "\",\"result\":" + result + ",\"running\":" + running + "}";
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void reply(HttpExchange ex, int status, String body) throws IOException {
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
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
