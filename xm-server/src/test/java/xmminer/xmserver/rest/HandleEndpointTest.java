package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.NodeOpenRequest;
import xmminer.xmapi.SessionResponse;
import xmminer.xmapi.TableOpenRequest;
import xmminer.xmserver.xmgraph.XMBDialogVNode;
import xmminer.xmserver.xmlib.XMBCORBAFTable;
import xmminer.xmserver.xmlib.XMBCORBATable;

// SPEC-20261223-rest-table-vnode AC-3 (REQ-5, REQ-6)
// 닫은 핸들과 다른 종류의 핸들은 404이고, 거절할 때 레거시 메서드를 부르지 않으며, 닫을 때 Finalize를 한 번 부릅니다.
class HandleEndpointTest {

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    // 파일을 읽지 않고 호출만 세는 표입니다.
    static final class CountingTable extends XMBCORBATable {
        final AtomicInteger calls = new AtomicInteger();
        final AtomicInteger finalized = new AtomicInteger();

        @Override
        public int Initialize(String projectPath, String projectName, String metaFilename, int id) {
            return 0;
        }

        @Override
        public void Finalize() {
            finalized.incrementAndGet();
        }

        @Override
        public String[] GetColumnNames() {
            calls.incrementAndGet();
            return new String[] {"c"};
        }
    }

    // 파일을 읽지 않고 호출만 세는 V노드입니다.
    static final class CountingVNode extends XMBDialogVNode {
        final AtomicInteger calls = new AtomicInteger();
        final AtomicInteger finalized = new AtomicInteger();

        @Override
        public int Initialize(String projectName, String metaFilename) {
            return 0;
        }

        @Override
        public void Finalize() {
            finalized.incrementAndGet();
        }

        @Override
        public int GetPBValue() {
            calls.incrementAndGet();
            return 5;
        }
    }

    // 닫을 때의 Finalize만 세는 F표입니다. 레거시 XMBCORBAFTable.Finalize는 아무것도 하지 않아 결과로는 보이지 않습니다.
    static final class CountingFTable extends XMBCORBAFTable {
        final AtomicInteger finalized = new AtomicInteger();

        @Override
        public void Finalize() {
            finalized.incrementAndGet();
        }
    }

    private static int port;
    private String sessionId;
    private String previousMinerdir;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN, TestLegacyFactory.class));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void openSession(@TempDir Path home) throws Exception {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        TestLegacyFactory.reset();
        sessionId = newSession();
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

    private static String newSession() throws IOException {
        RawHttp.Response r = RawHttp.exchange(port,
                RawHttp.head("POST", ApiPaths.SESSIONS, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        assertEquals(201, r.status(), r.body());
        return JSON.readValue(r.body(), SessionResponse.class).id();
    }

    private static RawHttp.Response post(String path, Object body) throws IOException {
        if (body == null) {
            return RawHttp.exchange(port,
                    RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        }
        return RawHttp.postJson(port, path, JSON.writeValueAsString(body));
    }

    private static String open(String sessionId, String kind, Object request) throws IOException {
        RawHttp.Response r = post(ApiPaths.handles(sessionId, kind), request);
        assertEquals(201, r.status(), r.body());
        return JSON.readValue(r.body(), HandleResponse.class).handle();
    }

    private static void assertNotFound(RawHttp.Response r) {
        assertEquals(404, r.status(), r.body());
        assertEquals(ErrorCodes.NOT_FOUND, r.error().code());
    }

    @Test
    void closeCallsFinalizeOnceAndTheClosedHandleIs404() throws Exception {
        CountingTable table = new CountingTable();
        TestLegacyFactory.tables = () -> table;
        String h = open(sessionId, ApiPaths.TABLES, new TableOpenRequest("/x/", "prj", "arc1", 1));
        String names = ApiPaths.call(sessionId, ApiPaths.TABLES, h, ApiPaths.COLUMN_NAMES);
        assertEquals(200, post(names, null).status());
        assertEquals(1, table.calls.get());

        assertEquals(204, RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.TABLES, h)).status());
        assertEquals(1, table.finalized.get(), "Finalize calls on close");

        assertNotFound(post(names, null));
        assertNotFound(RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.TABLES, h)));
        assertEquals(1, table.calls.get(), "legacy calls after close");
        assertEquals(1, table.finalized.get(), "Finalize calls after a second close");
    }

    // SPEC-20261223-rest-table-vnode AC-9 (REQ-5): F표 닫기도 레거시 Finalize를 한 번 부릅니다.
    @Test
    void fTableCloseCallsFinalizeOnce() throws Exception {
        CountingFTable fTable = new CountingFTable();
        TestLegacyFactory.fTables = () -> fTable;
        String h = open(sessionId, ApiPaths.FTABLES, new NodeOpenRequest("prj", "arc1"));
        assertEquals(0, fTable.finalized.get(), "Finalize calls before close");

        assertEquals(204, RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.FTABLES, h)).status());
        assertEquals(1, fTable.finalized.get(), "Finalize calls on close");
        assertNotFound(RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.FTABLES, h)));
        assertEquals(1, fTable.finalized.get(), "Finalize calls after a second close");
    }

    @Test
    void handleOfAnotherKindIs404AndTouchesNothing() throws Exception {
        CountingVNode vnode = new CountingVNode();
        TestLegacyFactory.vNodes = () -> vnode;
        String h = open(sessionId, ApiPaths.VNODES, new NodeOpenRequest("prj", "arc1"));

        assertNotFound(post(ApiPaths.call(sessionId, ApiPaths.TABLES, h, ApiPaths.COLUMN_NAMES), null));
        assertNotFound(post(ApiPaths.call(sessionId, ApiPaths.FTABLES, h, ApiPaths.PB_VALUE), null));
        assertNotFound(RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.TABLES, h)));
        assertNotFound(RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.FTABLES, h)));
        assertEquals(0, vnode.calls.get(), "legacy calls through another kind");
        assertEquals(0, vnode.finalized.get(), "Finalize through another kind");

        assertEquals(200, post(ApiPaths.call(sessionId, ApiPaths.VNODES, h, ApiPaths.PB_VALUE), null).status());
        assertEquals(1, vnode.calls.get());
        assertEquals(204, RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.VNODES, h)).status());
        assertEquals(1, vnode.finalized.get());
    }

    @Test
    void unknownHandleOrSessionIs404AndCreatesNothing() throws Exception {
        CountingTable table = new CountingTable();
        TestLegacyFactory.tables = () -> table;
        assertNotFound(post(ApiPaths.call(sessionId, ApiPaths.TABLES, "AAAAAAAAAAAAAAAAAAAAAA",
                ApiPaths.COLUMN_NAMES), null));
        assertNotFound(post(ApiPaths.handles("AAAAAAAAAAAAAAAAAAAAAA", ApiPaths.TABLES),
                new TableOpenRequest("/x/", "prj", "arc1", 1)));
        assertEquals(0, TestLegacyFactory.CREATED.get(), "legacy objects created for an unknown session");

        String other = newSession();
        String h = open(other, ApiPaths.TABLES, new TableOpenRequest("/x/", "prj", "arc1", 1));
        // 다른 세션의 핸들 ID로는 닿지 않습니다.
        assertNotFound(post(ApiPaths.call(sessionId, ApiPaths.TABLES, h, ApiPaths.COLUMN_NAMES), null));
        // 세션을 닫으면 그 세션의 핸들도 404입니다.
        assertEquals(204, RawHttp.delete(port, ApiPaths.session(other)).status());
        assertNotFound(post(ApiPaths.call(other, ApiPaths.TABLES, h, ApiPaths.COLUMN_NAMES), null));
        assertEquals(0, table.calls.get(), "legacy calls on rejected handles");
    }
}
