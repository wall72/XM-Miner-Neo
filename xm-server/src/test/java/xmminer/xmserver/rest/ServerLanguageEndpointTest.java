package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.FilterChain;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiHeaders;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.DbQueryRequest;
import xmminer.xmapi.DbRunRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;
import xmminer.xmserver.ServerText;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeDb;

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

    // DB 오류 사유, 실행 오류, NULL 칸(REQ-2, REQ-3).
    @Nested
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
