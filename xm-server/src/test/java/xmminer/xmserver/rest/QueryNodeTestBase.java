package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.CalculateStatusRequest;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NextArcStatusRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SessionResponse;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;

// 열 선택·계산·질의 REST 테스트의 공통 기반(SPEC-20261224-rest-dnode-query AC-1~AC-3).
// 임시 앱 홈을 씁니다. 실제 앱 홈(~/.xmminer)을 쓰지 않습니다.
abstract class QueryNodeTestBase {

    static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    static final String PROJECT = "p";

    // 레거시 호출을 세는 노드들입니다. 파일은 읽지도 쓰지도 않고 열은 a, b 두 개입니다.
    static class RecordingColumnSelect extends XMBDNodeColumnSelect {
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public int setFileStatus(String project, String previous, String next) {
            calls.incrementAndGet();
            return 0;
        }

        @Override
        public void setNewColumnList(String[] columns) {
            calls.incrementAndGet();
        }
    }

    static class RecordingCalculate extends XMBDNodeCalculate {
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public void setFileStatus(String project, String previous) {
            calls.incrementAndGet();
        }

        @Override
        public void setCalColumnList(String[] columns) {
            calls.incrementAndGet();
        }

        @Override
        public void setCalColumnType(String[] types) {
            calls.incrementAndGet();
        }

        @Override
        public void setCalOptionList(String column, int[] option) {
            calls.incrementAndGet();
        }
    }

    static class RecordingDataQuery extends XMBDNodeDataQuery {
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public int setFileStatus(String project, String previous, String next) {
            calls.incrementAndGet();
            return 0;
        }

        @Override
        public String[] getColumnList() {
            return new String[] {"a", "b"};
        }

        @Override
        public void setQueryArray(String[] parse, int[] index, String[] opt, String[] ser) {
            calls.incrementAndGet();
        }

        @Override
        public void setReadStatus(int status, int queryOption) {
            calls.incrementAndGet();
        }

        @Override
        public void setTransStatus(int status) {
            calls.incrementAndGet();
        }

        @Override
        public int setFilterValueQueryInitStatus(String name) {
            calls.incrementAndGet();
            return 0;
        }

        @Override
        public void setFilterValueReadStatus(int status) {
            calls.incrementAndGet();
        }

        @Override
        public void newRowSet(boolean newRowSet) {
            calls.incrementAndGet();
        }
    }

    static int port;
    String sessionId;
    final List<String> bodies = new ArrayList<>();
    private String previousMinerdir;

    @TempDir
    Path home;

    @TempDir
    Path outside;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN, TestLegacyFactory.class));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void openSession() throws Exception {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        Files.createDirectories(metaDir());
        TestLegacyFactory.reset();
        RawHttp.Response r = post(ApiPaths.SESSIONS, null);
        assertEquals(201, r.status(), r.body());
        sessionId = JSON.readValue(r.body(), SessionResponse.class).id();
    }

    @AfterEach
    void closeSession() throws Exception {
        RawHttp.delete(port, ApiPaths.session(sessionId));
        TestLegacyFactory.reset();
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    Path metaDir() {
        return home.resolve("xmminer/user").resolve(PROJECT).resolve("meta");
    }

    List<Path> tree() {
        try (Stream<Path> a = Files.walk(home); Stream<Path> b = Files.walk(outside)) {
            return Stream.concat(a, b).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    RawHttp.Response post(String path, Object body) throws IOException {
        RawHttp.Response r = body == null
                ? RawHttp.exchange(port,
                        RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null)
                : RawHttp.postJson(port, path, JSON.writeValueAsString(body));
        bodies.add(r.body());
        return r;
    }

    String open(String kind) throws IOException {
        RawHttp.Response r = post(ApiPaths.handles(sessionId, kind), null);
        assertEquals(201, r.status(), r.body());
        return JSON.readValue(r.body(), HandleResponse.class).handle();
    }

    String path(String kind, String handle, String method) {
        return ApiPaths.call(sessionId, kind, handle, method);
    }

    static NextArcStatusRequest nextStatus() {
        return new NextArcStatusRequest(PROJECT, "arc1", "arc2");
    }

    static CalculateStatusRequest calculateStatus() {
        return new CalculateStatusRequest(PROJECT, "arc1");
    }

    // 200과 IntValue를 확인하고 값을 돌려줍니다.
    int value(RawHttp.Response r) {
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), IntValue.class).value();
    }

    RunStatus runStatus(String kind, String handle) throws IOException {
        RawHttp.Response r = post(path(kind, handle, ApiPaths.RUN_STATUS), null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), RunStatus.class);
    }
}
