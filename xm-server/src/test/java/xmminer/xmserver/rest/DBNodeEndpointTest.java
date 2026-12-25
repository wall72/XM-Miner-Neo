package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.DbConnectRequest;
import xmminer.xmapi.DbLoginInfo;
import xmminer.xmapi.DbQueryRequest;
import xmminer.xmapi.DbRunRequest;
import xmminer.xmapi.DbSaveRequest;
import xmminer.xmapi.DbSettings;
import xmminer.xmapi.DbTableViewRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeDb;

// SPEC-20261225-rest-db-node AC-2 (REQ-2, REQ-3), AC-3 (REQ-4, REQ-5), AC-5 (REQ-8, REQ-9)
class DBNodeEndpointTest extends DbNodeTestBase {

    // 접속해야 하는 호출과 그 본문입니다.
    private static Map<String, Object> connectedCalls() {
        Map<String, Object> calls = new LinkedHashMap<>();
        calls.put(ApiPaths.TABLE_NAMES, null);
        calls.put(ApiPaths.COLUMN_DETAILS, named("EMP"));
        calls.put(ApiPaths.COLUMN_LIST, named("EMP"));
        calls.put(ApiPaths.RELATED_TABLES, named("EMP"));
        calls.put(ApiPaths.TABLE_VIEW, new DbTableViewRequest("EMP", 1));
        calls.put(ApiPaths.TABLE_ROWS, named("EMP"));
        calls.put(ApiPaths.SQL, new DbQueryRequest(COLUMNS, TABLES, 1));
        calls.put(ApiPaths.PREVIEW, new DbQueryRequest(COLUMNS, TABLES, 1));
        calls.put(ApiPaths.SAVE_SETTINGS, goodSave());
        calls.put(ApiPaths.RUN, new DbRunRequest(PROJECT, ARC));
        return calls;
    }

    @Test
    void anUnknownHandleOrAHandleOfAnotherKindIs404() throws IOException {
        assertEquals(404, call("AAAAAAAAAAAAAAAAAAAAAA", ApiPaths.TABLE_NAMES, null).status());
        RawHttp.Response table = post(ApiPaths.handles(sessionId, ApiPaths.NEURALNETWORKS), null);
        String other = JSON.readValue(table.body(), xmminer.xmapi.HandleResponse.class).handle();
        RawHttp.Response r = call(other, ApiPaths.CONNECT, login());
        assertEquals(404, r.status(), r.body());
        assertEquals(0, db.connects());
    }

    @Test
    void aCallWithoutAConnectionFailsWithoutSql() throws IOException {
        String h = open();
        for (Map.Entry<String, Object> c : connectedCalls().entrySet()) {
            assertDbFailed(call(h, c.getKey(), c.getValue()), c.getKey());
        }
        assertEquals(List.of(), db.sqls());
    }

    @Test
    void aBadProjectNameIsRejectedBeforeAnythingRuns() throws IOException {
        String h = connected();
        for (String bad : new String[] {"../x", "a/b", "", "..", "a\\b"}) {
            Map<String, Object> calls = new LinkedHashMap<>();
            calls.put(ApiPaths.CONNECT, new DbConnectRequest(bad, URL, ID, PW, false));
            calls.put(ApiPaths.CONNECT_SAVED, named(bad));
            calls.put(ApiPaths.LOGIN_INFO, named(bad));
            calls.put(ApiPaths.SETTINGS, named(bad));
            calls.put(ApiPaths.SAVE_SETTINGS, new DbSaveRequest(bad, COLUMNS, TYPES, TABLES, ARC, 2));
            calls.put(ApiPaths.RUN, new DbRunRequest(bad, ARC));
            for (Map.Entry<String, Object> c : calls.entrySet()) {
                RawHttp.Response r = call(h, c.getKey(), c.getValue());
                assertEquals(400, r.status(), c.getKey() + " [" + bad + "] " + r.body());
                assertEquals(ErrorCodes.INVALID_PATH, r.error().code());
            }
        }
        assertEquals(List.of(), db.sqls());
        assertEquals(1, db.connects());
    }

    @Test
    void aTableNameWithSpecialCharactersRunsNoSql() throws IOException {
        String h = connected();
        for (String bad : new String[] {"EMP;DROP TABLE EMP", "EMP --", "\"EMP\"", "", "emp"}) {
            assertDbFailed(call(h, ApiPaths.COLUMN_DETAILS, named(bad)), bad);
            assertDbFailed(call(h, ApiPaths.TABLE_ROWS, named(bad)), bad);
            assertDbFailed(call(h, ApiPaths.TABLE_VIEW, new DbTableViewRequest(bad, 1)), bad);
            assertDbFailed(call(h, ApiPaths.RELATED_TABLES, named(bad)), bad);
        }
        assertEquals(List.of(), db.sqls());
    }

    @Test
    void aNegativeOutputNumberIsRejected() throws IOException {
        String h = connected();
        RawHttp.Response r = call(h, ApiPaths.SAVE_SETTINGS,
                new DbSaveRequest(PROJECT, COLUMNS, TYPES, TABLES, -1, 2));
        assertEquals(400, r.status(), r.body());
        r = call(h, ApiPaths.RUN, new DbRunRequest(PROJECT, -1));
        assertEquals(400, r.status(), r.body());
    }

    @Test
    void theReadEndpointsReturnTheDatabaseValues() throws IOException {
        String h = connected();
        assertArrayEquals(new String[] {"EMP", "DEPT", "BONUS"},
                ok(call(h, ApiPaths.TABLE_NAMES, null), StringArrayValue.class).value());
        String[] details = ok(call(h, ApiPaths.COLUMN_DETAILS, named("DEPT")), StringArrayValue.class).value();
        assertArrayEquals(new String[] {"DEPTNO,VARCHAR2,20,NULL", "DNAME,VARCHAR2,20,NULL"}, details);
        assertArrayEquals(new String[] {"DEPTNO", "DNAME"},
                ok(call(h, ApiPaths.COLUMN_LIST, named("DEPT")), StringArrayValue.class).value());
        // 관련 테이블 질의는 가짜 DB에서 데이터 행의 첫 칸을 돌려줍니다.
        assertArrayEquals(new String[] {"KIM", "LEE"},
                ok(call(h, ApiPaths.RELATED_TABLES, named("DEPT")), StringArrayValue.class).value());
        assertEquals("KIM", ok(call(h, ApiPaths.TABLE_ROWS, named("BONUS")), StringTableValue.class).value()[0][0]);
        assertEquals("LEE",
                ok(call(h, ApiPaths.TABLE_VIEW, new DbTableViewRequest("BONUS", 1)), StringTableValue.class)
                        .value()[1][0]);
        String sql = ok(call(h, ApiPaths.SQL, new DbQueryRequest(COLUMNS, TABLES, 1)), StringValue.class).value();
        assertTrue(sql.startsWith("SELECT \"EMP\".\"ENAME\""), sql);
        assertEquals("KIM", ok(call(h, ApiPaths.PREVIEW, new DbQueryRequest(COLUMNS, TABLES, 1)),
                StringTableValue.class).value()[0][0]);
    }

    @Test
    void aFailedQueryIsAnErrorWithTheCodeAndSqlStateOnly() throws IOException {
        String h = connected();
        db.failQueries(sql -> true, new SQLException("SENTINEL-DRIVER", "42000", 942));
        for (Map.Entry<String, Object> c : connectedCalls().entrySet()) {
            if (!c.getKey().equals(ApiPaths.RUN)) {
                assertDbFailed(call(h, c.getKey(), c.getValue()), c.getKey());
            }
        }
        String message = assertDbFailed(call(h, ApiPaths.PREVIEW, new DbQueryRequest(COLUMNS, TABLES, 1)), "preview");
        assertTrue(message.contains("942") && message.contains("42000"), message);
    }

    @Test
    void aBusyServerIsRefusedAfterTwoSeconds() throws Exception {
        String h = connected();
        String second = open();
        db.block(FakeDb::isCount);
        CompletableFuture<RawHttp.Response> slow = CompletableFuture.supplyAsync(() -> {
            try {
                return RawHttp.postJson(port, path(h, ApiPaths.PREVIEW),
                        JSON.writeValueAsString(new DbQueryRequest(COLUMNS, TABLES, 1)));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        assertTrue(db.blocked.await(5, TimeUnit.SECONDS));
        RawHttp.Response r = call(second, ApiPaths.CONNECT, login());
        assertEquals(409, r.status(), r.body());
        assertEquals(ErrorCodes.BUSY, r.error().code());
        assertEquals(1, db.connects());
        db.unblock();
        assertEquals(200, slow.get(10, TimeUnit.SECONDS).status());
    }

    // ---- 접속(REQ-4, REQ-5) ----

    @Test
    void aConnectionSavesTheLoginAndLoginInfoHasNoPassword() throws IOException {
        String h = connected();
        assertTrue(dbMetaLines().stream().anyMatch(l -> l.startsWith(
                "[Login_info]oracle.jdbc.OracleDriver^" + URL + "^" + ID + "^") && l.endsWith("^aesgcm1")
                && !l.contains(PW)), "Login_info");
        assertTrue(dbMetaLines().contains("[DB_info]oracle.jdbc.OracleDriver"), "DB_info");
        RawHttp.Response r = call(h, ApiPaths.LOGIN_INFO, named(PROJECT));
        DbLoginInfo info = ok(r, DbLoginInfo.class);
        assertEquals(URL, info.url());
        assertEquals(ID, info.loginId());
        assertFalse(r.body().contains(PW), r.body());
    }

    @Test
    void loginInfoWithoutSavedValuesIsEmpty() throws IOException {
        DbLoginInfo info = ok(call(open(), ApiPaths.LOGIN_INFO, named(PROJECT)), DbLoginInfo.class);
        assertNull(info.url());
        assertNull(info.loginId());
        assertFalse(Files.exists(dbMeta()));
    }

    @Test
    void aNewLoginClearsTheSettingsAndAKeptLoginKeepsThem() throws IOException {
        Files.writeString(dbMeta(), "[colList]EMP.OLD\n[tabList]EMP\n[colType]STRING\n");
        String h = open();
        assertNoContent(call(h, ApiPaths.CONNECT, login()));
        assertTrue(dbMetaLines().contains("[colList]EMP.OLD"), dbMetaLines().size() + " lines");
        assertNoContent(call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, URL, ID, PW, true)));
        List<String> lines = dbMetaLines();
        for (String expected : new String[] {"[colList]nonenull", "[colType]nonenull", "[tabList]nonenull",
            "[treeNode]2"}) {
            assertTrue(lines.contains(expected), expected);
        }
    }

    @Test
    void delimitersAndLineBreaksAreRejectedBeforeConnecting() throws IOException {
        String h = open();
        for (String bad : new String[] {"a^b", "a\nb", "a\rb"}) {
            assertDbFailed(call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, URL + bad, ID, PW, false)), "url");
            assertDbFailed(call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, URL, bad, PW, false)), "id");
            assertDbFailed(call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, URL, ID, bad, false)), "password");
        }
        assertDbFailed(call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, null, ID, PW, false)), "null url");
        assertDbFailed(call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, URL, null, PW, false)), "null id");
        assertDbFailed(call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, URL, ID, null, false)), "null pw");
        assertEquals(0, db.connects());
        assertFalse(Files.exists(dbMeta()));
    }

    @Test
    void aReconnectClosesThePreviousConnection() throws IOException {
        String h = connected();
        assertEquals(0, db.closes());
        assertNoContent(call(h, ApiPaths.CONNECT, login()));
        assertEquals(1, db.closes());
        assertNoContent(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)));
        assertEquals(2, db.closes());
        assertNoContent(call(h, ApiPaths.DISCONNECT, null));
        assertEquals(3, db.closes());
        assertEquals("Not connected to the database.",
                assertDbFailed(call(h, ApiPaths.TABLE_NAMES, null), "disconnected"));
    }

    @Test
    void closingTheHandleClosesTheConnection() throws IOException {
        String h = connected();
        assertEquals(204, RawHttp.delete(port, ApiPaths.handle(sessionId, ApiPaths.DBNODES, h)).status());
        assertEquals(1, db.closes());
        assertEquals(404, call(h, ApiPaths.TABLE_NAMES, null).status());
    }

    @Test
    void aFailedConnectionLeavesTheHandleDisconnectedAndTheMetaUnchanged() throws IOException {
        String h = connected();
        byte[] before = Files.readAllBytes(dbMeta());
        db.failConnect(new SQLException("SENTINEL " + URL + " " + PW, "72000", 17002));
        String message = assertDbFailed(
                call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, URL + "X", ID, PW, true)), "connect");
        assertTrue(message.contains("17002"), message);
        assertEquals(1, db.closes());
        assertArrayEquals(before, Files.readAllBytes(dbMeta()));
        assertDbFailed(call(h, ApiPaths.TABLE_NAMES, null), "disconnected");
        db.failConnect(null);
        db.connectError = new IllegalStateException("SENTINEL " + PW);
        assertDbFailed(call(h, ApiPaths.CONNECT, login()), "runtime");
        assertDbFailed(call(h, ApiPaths.TABLE_NAMES, null), "disconnected");
    }

    @Test
    void anUnsavedLoginLeavesTheHandleDisconnected() throws IOException {
        Files.writeString(dbMeta(), "");
        assumeFalse(!dbMeta().toFile().setWritable(false) || Files.isWritable(dbMeta()), "root");
        String h = open();
        assertDbFailed(call(h, ApiPaths.CONNECT, login()), "save");
        assertEquals(1, db.connects());
        assertEquals(1, db.closes());
        assertDbFailed(call(h, ApiPaths.TABLE_NAMES, null), "disconnected");
    }

    // SPEC-20261225-db-password-crypto AC-5 (REQ-9)
    @Test
    void anEmptyLoginIdOrPasswordIsRejectedBeforeConnecting() throws IOException {
        String h = open();
        for (DbConnectRequest bad : new DbConnectRequest[] {new DbConnectRequest(PROJECT, URL, "", PW, false),
            new DbConnectRequest(PROJECT, URL, ID, "", false), new DbConnectRequest(PROJECT, URL, "", "", true)}) {
            assertEquals(DbNodeController.EMPTY_LOGIN, assertDbFailed(call(h, ApiPaths.CONNECT, bad), "empty"));
        }
        assertEquals(0, db.connects());
        assertFalse(Files.exists(dbMeta()));
    }

    @Test
    void theSavedLoginConnects() throws IOException {
        connected();
        String h = open();
        assertNoContent(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)));
        assertEquals(List.of(URL, URL), db.urls());
        assertEquals(PW, db.properties().get(1).getProperty("password"));
        assertEquals(ID, db.properties().get(1).getProperty("user"));
    }

    @Test
    void connectingWithoutASavedLoginIsNotConfigured() throws IOException {
        String h = open();
        String message = assertDbFailed(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)), "no file");
        assertEquals("DB Extract is not configured. Edit the node first.", message);
        Files.writeString(dbMeta(), "[colList]EMP.ENAME\n");
        assertEquals(message, assertDbFailed(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)), "no key"));
        Files.writeString(dbMeta(), "[Login_info]driver^url^id\n");
        assertEquals(message, assertDbFailed(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)), "three fields"));
        assertEquals(0, db.connects());
    }

    // ---- 설정 저장(REQ-8, REQ-9) ----

    @Test
    void savingCreatesTheMetadataAndTheSettingsInOneRequest() throws IOException {
        String h = connected();
        assertNoContent(call(h, ApiPaths.SAVE_SETTINGS, goodSave()));
        List<String> lines = dbMetaLines();
        for (String expected : new String[] {"[colList]EMP.ENAME^EMP.JOB^EMP.SAL", "[colnum]3",
            "[colType]STRING^STRING^INTEGER", "[tabList]EMP", "[treeNode]2"}) {
            assertTrue(lines.contains(expected), expected);
        }
        List<String> arc = Files.readAllLines(projectDir().resolve("meta/arc" + ARC + ".meta"),
                StandardCharsets.UTF_8);
        assertTrue(arc.contains("[NUMBER_OF_ROWS]2"), arc.toString());
        DbSettings settings = ok(call(h, ApiPaths.SETTINGS, named(PROJECT)), DbSettings.class);
        assertArrayEquals(COLUMNS, settings.columns());
        assertArrayEquals(TYPES, settings.types());
        assertArrayEquals(TABLES, settings.tables());
    }

    @Test
    void anEmptySelectionClearsTheSettingsWithoutAConnection() throws IOException {
        Files.writeString(dbMeta(), "[colList]EMP.OLD\n[tabList]EMP\n");
        String h = open();
        assertNoContent(call(h, ApiPaths.SAVE_SETTINGS, save(new String[0], new String[0], new String[0])));
        assertTrue(dbMetaLines().containsAll(List.of("[colList]nonenull", "[colnum]nonenull", "[colType]nonenull",
                "[tabList]nonenull", "[treeNode]2")), dbMetaLines().toString());
        DbSettings settings = ok(call(h, ApiPaths.SETTINGS, named(PROJECT)), DbSettings.class);
        assertEquals(0, settings.columns().length);
        assertEquals(0, settings.types().length);
        assertEquals(0, settings.tables().length);
        assertFalse(Files.exists(projectDir().resolve("meta/arc" + ARC + ".meta")));
    }

    @Test
    void settingsThatCannotBeReadAreAnError() throws IOException {
        String h = open();
        assertDbFailed(call(h, ApiPaths.SETTINGS, named(PROJECT)), "no file");
        Files.createDirectories(dbMeta());
        assertDbFailed(call(h, ApiPaths.SETTINGS, named(PROJECT)), "unreadable");
    }

    @Test
    void aRejectedColumnTypeSavesNothingAndDoesNotEchoIt() throws IOException {
        String h = connected();
        byte[] before = Files.readAllBytes(dbMeta());
        RawHttp.Response r = call(h, ApiPaths.SAVE_SETTINGS,
                save(COLUMNS, new String[] {"STRING", "STRING", "XMLTYPE_MARK"}, TABLES));
        assertEquals("Unsupported column type.", assertDbFailed(r, "type"));
        assertFalse(r.body().contains("XMLTYPE_MARK"), r.body());
        assertArrayEquals(before, Files.readAllBytes(dbMeta()));
    }

    @Test
    void aFailedMetadataWriteSavesNothing() throws IOException {
        String h = connected();
        byte[] before = Files.readAllBytes(dbMeta());
        Files.createDirectories(projectDir().resolve("meta/arc" + ARC + ".meta"));
        assertDbFailed(call(h, ApiPaths.SAVE_SETTINGS, goodSave()), "arc meta");
        assertArrayEquals(before, Files.readAllBytes(dbMeta()));
    }

    // CXMMetaDataSaver는 쓰기 실패를 알리지 않으므로 서버가 다시 읽어 확인합니다.
    @Test
    void settingsThatCannotBeWrittenAreAnError() throws IOException {
        String h = connected();
        assumeFalse(!dbMeta().toFile().setWritable(false) || Files.isWritable(dbMeta()), "root");
        assertDbFailed(call(h, ApiPaths.SAVE_SETTINGS, goodSave()), "xnodedb meta");
        assertDbFailed(call(h, ApiPaths.SAVE_SETTINGS, save(new String[0], new String[0], new String[0])), "empty");
    }

    @Test
    void aBodyWithoutRequiredListsIsAnError() throws IOException {
        String h = connected();
        assertDbFailed(call(h, ApiPaths.PREVIEW, new DbQueryRequest(null, TABLES, 1)), "null columns");
        assertDbFailed(call(h, ApiPaths.SQL, new DbQueryRequest(COLUMNS, null, 1)), "null tables");
        RawHttp.Response r = call(h, ApiPaths.SAVE_SETTINGS, save(null, TYPES, TABLES));
        assertEquals(400, r.status(), r.body());
        r = call(h, ApiPaths.CONNECT_SAVED, new NameRequest(null));
        assertEquals(400, r.status(), r.body());
    }
}
