package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import jakarta.servlet.FilterChain;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiHeaders;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.DbQueryRequest;
import xmminer.xmapi.DbRunRequest;
import xmminer.xmapi.DirectoryEntryDto;
import xmminer.xmapi.DirectoryListValue;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NodeOpenRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.SessionResponse;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;
import xmminer.xmserver.ServerText;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeDb;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261231-ui-language-server AC-2 (REQ-2, REQ-3, REQ-4, REQ-5)
class ServerLanguageEndpointTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    // language가 null이면 언어 헤더를 보내지 않습니다.
    static RawHttp.Response send(int port, String path, Object body, String language) throws IOException {
        byte[] bytes = body == null ? new byte[0] : JSON.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        List<String> headers = new ArrayList<>(List.of("Content-Length: " + bytes.length));
        if (body != null) {
            headers.add("Content-Type: application/json");
        }
        if (language != null) {
            headers.add(ApiHeaders.LANGUAGE + ": " + language);
        }
        return RawHttp.exchange(port, RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN,
                headers.toArray(String[]::new)), body == null ? null : out -> out.write(bytes));
    }

    @Nested
    class Filter {

        private final LocalAccessFilter filter =
                new LocalAccessFilter(LaunchToken.of(RawHttp.TOKEN), JSON, 1024);

        @AfterEach
        void clear() {
            ServerText.clear();
        }

        private void filter(String language, FilterChain chain) throws Exception {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", ApiPaths.HEALTH);
            request.setLocalPort(80);
            request.addHeader("Host", "127.0.0.1:80");
            request.addHeader(ApiHeaders.TOKEN, RawHttp.TOKEN);
            if (language != null) {
                request.addHeader(ApiHeaders.LANGUAGE, language);
            }
            filter.doFilter(request, new MockHttpServletResponse(), chain);
        }

        private String inside(String language) throws Exception {
            List<String> seen = new ArrayList<>();
            filter(language, (request, response) -> seen.add(ServerText.language()));
            return String.join(",", seen);
        }

        @Test
        void onlyTheKoreanHeaderSelectsKorean() throws Exception {
            assertEquals("ko", inside("ko"));
            for (String other : new String[] {null, "en", "KO", "fr", ""}) {
                ServerText.setLanguage("ko");
                assertEquals("en", inside(other), String.valueOf(other));
            }
        }

        @Test
        void theLanguageDoesNotOutliveTheRequest() throws Exception {
            assertEquals("ko", inside("ko"));
            assertEquals("en", ServerText.language());
            assertThrows(IllegalStateException.class, () -> filter("ko", (request, response) -> {
                assertEquals("ko", ServerText.language());
                throw new IllegalStateException();
            }));
            assertEquals("en", ServerText.language());
        }
    }

    // 실행 스레드는 시작한 요청의 언어를 씁니다(REQ-4).
    @Nested
    class RunThread extends RegressionNodeTestBase {

        @Test
        void theRunThreadKeepsTheLanguageOfTheRunRequest() throws Exception {
            writeInput("4");
            List<String> seen = new ArrayList<>();
            RecordingRegression legacy = new RecordingRegression() {
                @Override
                public int Run(String next, String y, String[] x, boolean intercept) {
                    seen.add(Thread.currentThread().getName() + " " + ServerText.language());
                    return 0;
                }
            };
            TestLegacyFactory.regressions = () -> legacy;
            String h = openRegression();
            for (String language : new String[] {"ko", null}) {
                assertEquals(202, send(port, regression(h, ApiPaths.RUN), good(), language).status());
                assertEquals(RunStates.DONE, awaitEnd(h).state());
            }
            assertEquals(List.of("xm-legacy-run ko", "xm-legacy-run en"), seen);
        }
    }

    // 실제 레거시의 진행 설명(REQ-2, REQ-3, REQ-4). 설명은 실행 스레드가 만들고, 언어 헤더 없는 조회로 읽습니다.
    @Nested
    class Progress extends RegressionNodeTestBase {

        private String description(String path) throws IOException {
            RawHttp.Response r = post(path, null);
            assertEquals(200, r.status(), r.body());
            return JSON.readValue(r.body(), StringValue.class).value();
        }

        @Test
        void regressionProgressFollowsTheLanguageOfTheRunRequest() throws Exception {
            try (XmTestProject p = new XmTestProject(home, PROJECT)) {
                Files.writeString(p.sourceDir().resolve("reg.csv"), "x,y\n1,2\n2,3\n3,4\n4,5\n");
                assertTrue(p.extractCsv("reg.csv", 1, XmTestProject.types("x", "REAL", "y", "REAL"), true,
                        "yyyy-MM-dd") > 0);
                String h = openRegression();
                for (String[] expected : new String[][] {{"ko", "완료!"}, {null, "Finished!"}}) {
                    assertEquals(202, send(port, regression(h, ApiPaths.RUN), good(), expected[0]).status());
                    assertEquals(RunStates.DONE, awaitEnd(h).state());
                    assertEquals(expected[1], description(regression(h, ApiPaths.PB_DESCRIPTION)));
                }
            }
        }

        @Test
        void uniqueValueProgressFollowsTheLanguageOfTheRunRequest() throws Exception {
            try (XmTestProject p = new XmTestProject(home, PROJECT)) {
                assertTrue(p.extractCsv("cosmetic.csv", 1, XmTestProject.types("ID", "INTEGER", "age", "INTEGER"),
                        true, "yyyy-MM-dd") > 0);
                RawHttp.Response opened = post(ApiPaths.handles(sessionId, ApiPaths.FTABLES),
                        new NodeOpenRequest(PROJECT, "arc1"));
                assertEquals(201, opened.status(), opened.body());
                String h = JSON.readValue(opened.body(), HandleResponse.class).handle();
                for (String[] expected : new String[][] {{"ko", "완료!"}, {null, "Finished!"}}) {
                    assertEquals(200, post(path(ApiPaths.FTABLES, h, ApiPaths.INITIALIZE_RUNNING), null).status());
                    assertEquals(202, send(port, path(ApiPaths.FTABLES, h, ApiPaths.RUN), new NameRequest("job"),
                            expected[0]).status());
                    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
                    while (RunStates.RUNNING.equals(runStatus(ApiPaths.FTABLES, h).state())
                            && System.nanoTime() < deadline) {
                        Thread.sleep(20);
                    }
                    assertEquals(RunStates.DONE, runStatus(ApiPaths.FTABLES, h).state());
                    assertEquals(expected[1], description(path(ApiPaths.FTABLES, h, ApiPaths.PB_DESCRIPTION)));
                }
            }
        }
    }

    // 서버 파일 목록의 날짜(REQ-2, REQ-3).
    @Nested
    class Dates {

        @TempDir
        Path tmp;

        private int port;

        @BeforeEach
        void startServer() {
            port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
        }

        @AfterEach
        void stopServer() {
            XmServer.stop();
        }

        private Map<String, String> dates(String handlePath, String language) throws IOException {
            RawHttp.Response r = send(port, handlePath, null, language);
            assertEquals(200, r.status(), r.body());
            Map<String, String> dates = new HashMap<>();
            for (DirectoryEntryDto d : JSON.readValue(r.body(), DirectoryListValue.class).value()) {
                dates.put(d.nodeName(), d.nodeDate());
            }
            return dates;
        }

        private static FileTime at(int hour) {
            return FileTime.from(LocalDateTime.of(2026, 1, 2, hour, 4).atZone(ZoneId.systemDefault()).toInstant());
        }

        @Test
        void fileDatesFollowTheLanguage() throws Exception {
            try (FileNodeHome home = new FileNodeHome(tmp)) {
                Files.writeString(home.files.resolve("am.csv"), "a\n1\n");
                Files.writeString(home.files.resolve("pm.csv"), "a\n1\n");
                Files.setLastModifiedTime(home.files.resolve("am.csv"), at(9));
                Files.setLastModifiedTime(home.files.resolve("pm.csv"), at(15));
                RawHttp.Response r = send(port, ApiPaths.SESSIONS, null, null);
                assertEquals(201, r.status(), r.body());
                String sid = JSON.readValue(r.body(), SessionResponse.class).id();
                r = send(port, ApiPaths.handles(sid, ApiPaths.XNODEFILES), new NameRequest("prj"), null);
                assertEquals(201, r.status(), r.body());
                String path = ApiPaths.call(sid, ApiPaths.XNODEFILES,
                        JSON.readValue(r.body(), HandleResponse.class).handle(), ApiPaths.DIRECTORY_INFO);

                Map<String, String> korean = dates(path, "ko");
                assertEquals("2026-01-02 오전 9:4", korean.get("am.csv"));
                assertEquals("2026-01-02 오후 3:4", korean.get("pm.csv"));
                Map<String, String> english = dates(path, null);
                assertEquals("2026-01-02 AM 9:4", english.get("am.csv"));
                assertEquals("2026-01-02 PM 3:4", english.get("pm.csv"));
            }
        }
    }

    // DB 오류 사유, 실행 오류, NULL 칸(REQ-2, REQ-3).
    @Nested
    @ExtendWith(OutputCaptureExtension.class)
    class Database extends DbNodeTestBase {

        private RawHttp.Response send(String handle, String method, Object body, String language)
                throws IOException {
            return ServerLanguageEndpointTest.send(port, path(handle, method), body, language);
        }

        private String dbMessage(RawHttp.Response r) {
            assertEquals(409, r.status(), r.body());
            assertEquals(ErrorCodes.DB_FAILED, r.error().code(), r.body());
            return r.error().message();
        }

        @Test
        void aDbFailureFollowsTheLanguageOfItsRequest() throws Exception {
            String h = open();
            assertEquals("데이터베이스에 접속되어 있지 않습니다.",
                    dbMessage(send(h, ApiPaths.TABLE_NAMES, null, "ko")));
            // 다음 요청에는 남지 않습니다(REQ-5).
            assertEquals(DbNodeController.NOT_CONNECTED, dbMessage(send(h, ApiPaths.TABLE_NAMES, null, null)));
            assertEquals(DbNodeController.NOT_CONNECTED, dbMessage(send(h, ApiPaths.TABLE_NAMES, null, "fr")));
        }

        @Test
        void aMessageFromTheLegacyNodeIsKorean() throws Exception {
            String h = connected();
            db.failQueries(sql -> true, new SQLException("SENTINEL", "42000", 942));
            assertEquals("DB 오류(코드 942, SQLState 42000)", dbMessage(send(h, ApiPaths.PREVIEW,
                    new DbQueryRequest(COLUMNS, TABLES, 1), "ko")));
            assertEquals("DB error (code 942, SQLState 42000)", dbMessage(send(h, ApiPaths.PREVIEW,
                    new DbQueryRequest(COLUMNS, TABLES, 1), null)));
        }

        @Test
        void aNullCellFollowsTheLanguage() throws Exception {
            db.rows(new Object[] {"KIM", null, "100"});
            String h = connected();
            for (String[] expected : new String[][] {{"ko", "(값 없음)"}, {null, "(no value)"}}) {
                RawHttp.Response r = send(h, ApiPaths.PREVIEW, new DbQueryRequest(COLUMNS, TABLES, 1),
                        expected[0]);
                assertEquals(expected[1], ok(r, StringTableValue.class).value()[0][1], r.body());
                r = send(h, ApiPaths.TABLE_ROWS, named(TABLES[0]), expected[0]);
                assertEquals(expected[1], ok(r, StringTableValue.class).value()[0][1], r.body());
            }
        }

        // 화면 문구를 함께 찍는 콘솔 로그는 요청 언어와 관계없이 영문입니다(REQ-7).
        @Test
        void consoleLogsStayEnglishForKoreanRequests(CapturedOutput output) throws Exception {
            String h = connected();
            assertNoContent(call(h, ApiPaths.SAVE_SETTINGS, goodSave()));

            // 생성기가 던지는 JavaException 문구(MetaDataCreate).
            assertEquals("지원하지 않는 컬럼 형식입니다.", dbMessage(send(h, ApiPaths.SAVE_SETTINGS,
                    save(COLUMNS, new String[] {"STRING", "STRING", "NO_SUCH"}, TABLES), "ko")));

            // 조회 중 SQLException 문구.
            db.failQueries(sql -> true, new SQLException("SENTINEL", "42000", 942));
            assertEquals("데이터베이스의 테이블 목록을 읽지 못했습니다.",
                    dbMessage(send(h, ApiPaths.TABLE_NAMES, null, "ko")));
            assertEquals("DB 오류(코드 942, SQLState 42000)", dbMessage(send(h, ApiPaths.PREVIEW,
                    new DbQueryRequest(COLUMNS, TABLES, 1), "ko")));

            // 실행 스레드의 오류 문구(JavaException : ).
            db.failQueries(sql -> false, null);
            assertNoContent(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)));
            assertNoContent(call(h, ApiPaths.INITIALIZE_RUNNING, null));
            db.failQueries(FakeDb::isData, new SQLException("SENTINEL", "42000", 942));
            assertEquals(202, send(h, ApiPaths.RUN, new DbRunRequest(PROJECT, ARC), "ko").status());
            assertEquals(RunStates.DONE, awaitEnd(h).state());
            assertEquals("추출이 1행에서 실패했습니다(오류 코드 942).",
                    ok(call(h, ApiPaths.RUN_ERROR, null), StringValue.class).value());

            String log = output.getAll();
            for (String line : new String[] {"MetaDataCreate : Unsupported column type.",
                    "DB error (code 942, SQLState 42000)",
                    "JavaException : Extraction failed at row 1 (error code 942)."}) {
                assertTrue(log.contains(line), line + "\n" + log);
            }
            assertTrue(log.codePoints().noneMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL),
                    log);
        }

        // 실행 스레드의 오류 문구는 실행을 시작한 요청의 언어입니다(REQ-4).
        @Test
        void aRunErrorFollowsTheLanguageOfTheRunRequest() throws Exception {
            String h = connected();
            assertNoContent(call(h, ApiPaths.SAVE_SETTINGS, goodSave()));
            for (String[] expected : new String[][] {
                    {"ko", "추출이 1행에서 실패했습니다(오류 코드 942)."},
                    {null, "Extraction failed at row 1 (error code 942)."}}) {
                db.failQueries(sql -> false, null);
                assertNoContent(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)));
                assertNoContent(call(h, ApiPaths.INITIALIZE_RUNNING, null));
                db.failQueries(FakeDb::isData, new SQLException("SENTINEL", "42000", 942));
                assertEquals(202, send(h, ApiPaths.RUN, new DbRunRequest(PROJECT, ARC), expected[0]).status());
                assertEquals(RunStates.DONE, awaitEnd(h).state());
                assertEquals(expected[1], ok(call(h, ApiPaths.RUN_ERROR, null), StringValue.class).value());
            }
        }
    }
}
