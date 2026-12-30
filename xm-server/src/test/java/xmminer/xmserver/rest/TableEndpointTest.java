package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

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
import xmminer.xmapi.ErrorResponse;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NamesRequest;
import xmminer.xmapi.NodeOpenRequest;
import xmminer.xmapi.RowsRequest;
import xmminer.xmapi.SessionResponse;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;
import xmminer.xmapi.TableOpenRequest;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;
import xmminer.xmserver.xmlib.XMBCORBATable;

// SPEC-20261223-rest-table-vnode AC-2 (REQ-3, REQ-4, REQ-12)
// 허용하지 않는 이름은 400 INVALID_PATH이고 레거시 객체도 파일도 만들지 않습니다. SaveAllRows는 클라이언트가 보낸
// 경로와 상관없이 <minerdir>/xmminer/user/<project>/out에 씁니다. 표 메서드는 같은 프로세스 안 호출과 같은 값입니다.
class TableEndpointTest {

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private static final ErrorResponse INVALID = new ErrorResponse(ErrorCodes.INVALID_PATH,
            "Project or table name is not allowed.");

    private static int port;
    private String sessionId;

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
        TestLegacyFactory.reset();
        RawHttp.Response r = RawHttp.exchange(port,
                RawHttp.head("POST", ApiPaths.SESSIONS, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        assertEquals(201, r.status(), r.body());
        sessionId = JSON.readValue(r.body(), SessionResponse.class).id();
    }

    @AfterEach
    void closeSession() throws Exception {
        RawHttp.delete(port, ApiPaths.session(sessionId));
        TestLegacyFactory.reset();
    }

    private static RawHttp.Response post(String path, Object body) throws IOException {
        if (body == null) {
            return RawHttp.exchange(port,
                    RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        }
        return RawHttp.postJson(port, path, JSON.writeValueAsString(body));
    }

    private static List<Path> tree(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.sorted().toList();
        }
    }

    private static XmTestProject project(Path tmp) {
        XmTestProject p = new XmTestProject(tmp, "prj");
        assertTrue(p.extractCsv("cosmetic.csv", 1, XmTestProject.types("ID", "INTEGER", "age", "INTEGER"),
                true, "yyyy-MM-dd") > 0);
        return p;
    }

    private String openTable(String projectPath, String project, String meta) throws IOException {
        RawHttp.Response r = post(ApiPaths.handles(sessionId, ApiPaths.TABLES),
                new TableOpenRequest(projectPath, project, meta, 7));
        assertEquals(201, r.status(), r.body());
        HandleResponse h = JSON.readValue(r.body(), HandleResponse.class);
        assertEquals(0, h.result());
        assertNotNull(h.handle());
        assertTrue(h.handle().matches("[A-Za-z0-9_-]{22,}"), "handle id shape");
        return h.handle();
    }

    private String call(String handle, String method) {
        return ApiPaths.call(sessionId, ApiPaths.TABLES, handle, method);
    }

    @Test
    void invalidNamesAre400AndCreateNothing(@TempDir Path tmp, @TempDir Path outside) throws Exception {
        try (XmTestProject p = project(tmp)) {
            Files.createSymbolicLink(p.userDir().resolve("evil"), outside);
            List<Path> before = tree(tmp);
            String[] bad = {"..", "a/b", "a\\b", "", "\u0000", "a\u0000b", "C:x", null};
            for (String name : bad) {
                String label = String.valueOf(name).replace('\u0000', '0');
                List<RawHttp.Response> responses = List.of(
                        post(ApiPaths.handles(sessionId, ApiPaths.TABLES),
                                new TableOpenRequest(p.userDir() + "/", name, "arc1", 7)),
                        post(ApiPaths.handles(sessionId, ApiPaths.TABLES),
                                new TableOpenRequest(p.userDir() + "/", "prj", name, 7)),
                        post(ApiPaths.handles(sessionId, ApiPaths.FTABLES), new NodeOpenRequest(name, "arc1")),
                        post(ApiPaths.handles(sessionId, ApiPaths.FTABLES), new NodeOpenRequest("prj", name)),
                        post(ApiPaths.handles(sessionId, ApiPaths.VNODES), new NodeOpenRequest(name, "arc1")),
                        post(ApiPaths.handles(sessionId, ApiPaths.VNODES), new NodeOpenRequest("prj", name)));
                for (RawHttp.Response r : responses) {
                    assertEquals(400, r.status(), label + " " + r.body());
                    assertEquals(INVALID, r.error(), label);
                }
            }
            // 밖을 가리키는 심볼릭 링크는 프로젝트 이름 자리에서 거절합니다(메타 이름 자리의 evil은 평범한 이름).
            for (RawHttp.Response r : List.of(
                    post(ApiPaths.handles(sessionId, ApiPaths.TABLES),
                            new TableOpenRequest(p.userDir() + "/", "evil", "arc1", 7)),
                    post(ApiPaths.handles(sessionId, ApiPaths.FTABLES), new NodeOpenRequest("evil", "arc1")),
                    post(ApiPaths.handles(sessionId, ApiPaths.VNODES), new NodeOpenRequest("evil", "arc1")))) {
                assertEquals(400, r.status(), "evil " + r.body());
                assertEquals(INVALID, r.error(), "evil");
            }
            assertEquals(0, TestLegacyFactory.CREATED.get(), "legacy objects created for rejected names");
            assertEquals(before, tree(tmp), "files created under the temporary app home");
            assertEquals(List.of(outside), tree(outside), "files created outside");
        }
    }

    @Test
    void saveAllRowsWritesUnderTheAppHomeNotTheClientPath(@TempDir Path tmp, @TempDir Path clientPath)
            throws Exception {
        try (XmTestProject p = project(tmp)) {
            String h = openTable(clientPath + "/", "prj", "arc1");
            RawHttp.Response saved = post(call(h, ApiPaths.SAVE_ALL_ROWS), null);
            assertEquals(204, saved.status(), saved.body());
            Path written = p.projectDir().resolve("out/server_table7.csv");
            assertTrue(Files.isRegularFile(written), "server_table7.csv under <minerdir>/xmminer/user/prj/out");
            assertTrue(Files.readString(written).startsWith("ID,"), "header line");
            assertEquals(List.of(clientPath), tree(clientPath), "files written under the client path");
            assertEquals(204, RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.TABLES, h)).status());
        }
    }

    // SPEC-20261230-file-extractor-fixes AC-3 (REQ-4): 구분 문자나 "가 든 값만 감싸므로 내보낸 CSV를 다시 읽으면 같은 값입니다.
    @Test
    void savedCsvQuotesOnlyValuesThatNeedIt(@TempDir Path tmp) throws Exception {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            Files.writeString(p.sourceDir().resolve("q.csv"),
                    "\"n,m\",q\n\"x,y\",\"say \"\"hi\"\"\"\nplain,2\n");
            assertEquals(2, p.extractCsv("q.csv", 1, XmTestProject.types(), true, "yyyy-MM-dd"));
            XMBCORBATable local = new XMBCORBATable();
            assertEquals(0, local.Initialize(p.userDir() + "/", p.name(), "arc1", 7));
            local.SaveAllRows();
            local.Finalize();

            assertEquals(List.of("\"n,m\",q", "\"x,y\",\"say \"\"hi\"\"\"", "plain,2"),
                    Files.readAllLines(p.projectDir().resolve("out/server_table7.csv")));
        }
    }

    @Test
    void tableMethodsReturnTheInProcessValues(@TempDir Path tmp) throws Exception {
        try (XmTestProject p = project(tmp)) {
            XMBCORBATable local = new XMBCORBATable();
            assertEquals(0, local.Initialize(p.userDir() + "/", p.name(), "arc1", 7));
            String h = openTable(p.userDir() + "/", p.name(), "arc1");

            assertArrayEquals(local.GetColumnNames(),
                    JSON.readValue(post(call(h, ApiPaths.COLUMN_NAMES), null).body(), StringArrayValue.class).value());
            assertEquals(local.GetNumberOfRows(),
                    JSON.readValue(post(call(h, ApiPaths.NUMBER_OF_ROWS), null).body(), IntValue.class).value());
            assertEquals(local.GetProfile("NUMBER_OF_COLUMNS"), JSON.readValue(
                    post(call(h, ApiPaths.PROFILE), new NameRequest("NUMBER_OF_COLUMNS")).body(), StringValue.class)
                    .value());
            assertNull(JSON.readValue(post(call(h, ApiPaths.PROFILE), new NameRequest("NO_SUCH_KEY")).body(),
                    StringValue.class).value(), "null stays null");
            assertArrayEquals(local.GetProfiles("age"), JSON.readValue(
                    post(call(h, ApiPaths.PROFILES), new NameRequest("age")).body(), StringArrayValue.class)
                    .value());
            String[] columns = {"job", "age"};
            assertEquals(local.SetQueryColumns(columns), JSON.readValue(
                    post(call(h, ApiPaths.QUERY_COLUMNS), new NamesRequest(columns)).body(), IntValue.class).value());
            assertArrayEquals(local.GetRows(5, 3), JSON.readValue(
                    post(call(h, ApiPaths.ROWS), new RowsRequest(5, 3)).body(), StringTableValue.class).value());
            assertArrayEquals(local.GetRows(18, 10), JSON.readValue(
                    post(call(h, ApiPaths.ROWS), new RowsRequest(18, 10)).body(), StringTableValue.class).value());
            assertNull(JSON.readValue(post(call(h, ApiPaths.ROWS), new RowsRequest(20, 1)).body(),
                    StringTableValue.class).value(), "GetRows past the end is null");
            assertArrayEquals(local.GetAllRows(), JSON.readValue(post(call(h, ApiPaths.ALL_ROWS), null).body(),
                    StringTableValue.class).value());
            local.Finalize();
            assertEquals(204, RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.TABLES, h)).status());
        }
    }
}
