package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.DbConnectRequest;
import xmminer.xmapi.DbQueryRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.FileLinesRequest;
import xmminer.xmapi.FilePathDto;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.MetaFileRequest;
import xmminer.xmapi.MetaKeyRequest;
import xmminer.xmapi.MetaValueRequest;
import xmminer.xmapi.MetaValuesRequest;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NodeOpenRequest;
import xmminer.xmapi.TableOpenRequest;

// SPEC-20261225-rest-db-node AC-4 (REQ-6, REQ-7)
// 표식 비밀번호·URL·드라이버 문구가 오류 응답·stdout·stderr·JUL에 없고, 성공 응답에도 비밀번호가 없으며,
// 다른 종류 핸들의 메타 호출은 xnodedb를 대소문자 무시로 거절합니다.
class DBNodeSecretTest extends DbNodeTestBase {

    private static final String DRIVER_TEXT = "SENTINEL-DRIVER-TEXT";
    private static final String CANARY = "capture-canary";

    private final ByteArrayOutputStream std = new ByteArrayOutputStream();
    private final List<String> jul = new ArrayList<>();

    private interface Body {
        void run() throws Exception;
    }

    // stdout·stderr·JUL을 잡은 채 body를 돌리고 잡은 글을 돌려줍니다.
    private String captured(Body body) throws Exception {
        PrintStream out = System.out;
        PrintStream err = System.err;
        PrintStream capture = new PrintStream(std, true, StandardCharsets.UTF_8);
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord r) {
                jul.add(r.getMessage() + " " + java.util.Arrays.toString(r.getParameters()) + " " + r.getThrown());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger root = Logger.getLogger("");
        root.addHandler(handler);
        System.setOut(capture);
        System.setErr(capture);
        try {
            org.slf4j.LoggerFactory.getLogger(DBNodeSecretTest.class).debug(CANARY);
            body.run();
        } finally {
            System.setOut(out);
            System.setErr(err);
            root.removeHandler(handler);
        }
        // 로그를 잡지 못하면 비밀이 없다는 확인이 저절로 통과합니다.
        assertTrue(std.toString(StandardCharsets.UTF_8).contains(CANARY), "DEBUG log lines are captured");
        return std.toString(StandardCharsets.UTF_8) + jul;
    }

    private static void assertNoSecret(String text) {
        for (String secret : new String[] {PW, URL, ID, DRIVER_TEXT}) {
            assertFalse(text.contains(secret), secret + " in " + text);
        }
    }

    private static SQLException driverError() {
        return new SQLException(DRIVER_TEXT + " " + URL + " " + ID + " " + PW, "72000", 1017);
    }

    @Test
    void failuresCarryNoSecretInResponsesOrLogs() throws Exception {
        String h = connected();
        bodies.clear();
        String logs = captured(() -> {
            db.failQueries(sql -> true, driverError());
            assertDbFailed(call(h, ApiPaths.TABLE_NAMES, null), "tables");
            assertDbFailed(call(h, ApiPaths.TABLE_ROWS, named("EMP")), "rows");
            assertDbFailed(call(h, ApiPaths.PREVIEW, new DbQueryRequest(COLUMNS, TABLES, 1)), "preview");
            assertDbFailed(call(h, ApiPaths.SQL, new DbQueryRequest(COLUMNS, TABLES, 1)), "sql");
            assertDbFailed(call(h, ApiPaths.SAVE_SETTINGS, goodSave()), "save");
            db.failConnect(driverError());
            assertDbFailed(call(h, ApiPaths.CONNECT, login()), "connect");
            assertDbFailed(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)), "saved");
            db.failConnect(null);
            db.connectError = new IllegalStateException(DRIVER_TEXT + PW);
            assertDbFailed(call(h, ApiPaths.CONNECT, login()), "runtime");
            assertDbFailed(call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, URL, ID, PW + "^", false)),
                    "delimiter");
            // 본문을 읽지 못해도 요청 값이 응답이나 로그에 남지 않습니다.
            RawHttp.Response bad = RawHttp.postJson(port, path(h, ApiPaths.CONNECT), "{\"password\":\"" + PW);
            assertEquals(400, bad.status());
            bodies.add(bad.body());
        });
        assertNoSecret(logs);
        assertNoSecret(String.join("\n", bodies));
    }

    // SPEC-20261225-db-password-crypto AC-6 (REQ-10): 비밀번호, 키, 복호화 실패의 원인이 응답과 로그에 없습니다.
    @Test
    void cryptoFailuresCarryNoPasswordKeyOrCause() throws Exception {
        String h = connected();
        byte[] key = Files.readAllBytes(keyFile());
        String sealed = dbMetaLines().stream().filter(l -> l.startsWith("[Login_info]")).findFirst().orElseThrow()
                .split("\\^")[4];
        byte[] otherKey = new byte[32];
        java.util.Arrays.fill(otherKey, (byte) 'K');
        bodies.clear();
        String logs = captured(() -> {
            // 태그 검증 실패, 키 크기 오류, 저장할 때의 키 오류입니다.
            Files.write(keyFile(), otherKey);
            assertEquals(DbNodeController.UNREADABLE_LOGIN,
                    assertDbFailed(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)), "tag"));
            Files.write(keyFile(), new byte[] {'S', 'E', 'C', 'R', 'E', 'T'});
            assertEquals(DbNodeController.UNREADABLE_LOGIN,
                    assertDbFailed(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)), "size"));
            assertEquals(DbNodeController.LOGIN_NOT_SAVED,
                    assertDbFailed(call(h, ApiPaths.CONNECT, login()), "save"));
            assertEquals(200, call(h, ApiPaths.LOGIN_INFO, named(PROJECT)).status());
        });
        String all = logs + String.join("\n", bodies);
        java.util.Base64.Encoder base64 = java.util.Base64.getEncoder();
        for (String secret : new String[] {PW, sealed, base64.encodeToString(key), base64.encodeToString(otherKey),
            "KKKKKKKK", "SECRET", "Tag", "AEAD", "Exception", keyFile().toString()}) {
            assertFalse(all.contains(secret), secret + " in " + all);
        }
    }

    @Test
    void successfulResponsesCarryNoPassword() throws Exception {
        String h = connected();
        assertNoContent(call(h, ApiPaths.SAVE_SETTINGS, goodSave()));
        String logs = captured(() -> {
            assertNoContent(call(h, ApiPaths.CONNECT, login()));
            assertEquals(200, call(h, ApiPaths.LOGIN_INFO, named(PROJECT)).status());
            assertEquals(200, call(h, ApiPaths.SETTINGS, named(PROJECT)).status());
            assertEquals(200, call(h, ApiPaths.TABLE_NAMES, null).status());
            assertNoContent(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)));
            assertEquals(202, startRun(h).status());
            awaitEnd(h);
            assertEquals(200, call(h, ApiPaths.RUN_ERROR, null).status());
        });
        assertFalse(logs.contains(PW), logs);
        assertFalse(String.join("\n", bodies).contains(PW));
    }

    private String openKind(String kind, Object body) throws IOException {
        RawHttp.Response r = post(ApiPaths.handles(sessionId, kind), body);
        assertEquals(201, r.status(), r.body());
        return JSON.readValue(r.body(), HandleResponse.class).handle();
    }

    @Test
    void otherHandlesRefuseTheDatabaseMetaFileInAnyCase() throws Exception {
        connected();
        byte[] before = Files.readAllBytes(dbMeta());
        String neural = openKind(ApiPaths.NEURALNETWORKS, null);
        String c45 = openKind(ApiPaths.C45S, null);
        String rule = openKind(ApiPaths.ASSOCIATIONRULES, null);
        for (String name : new String[] {"xnodedb", "XNODEDB", "XNodeDb"}) {
            Map<String, Object> calls = new LinkedHashMap<>();
            calls.put(ApiPaths.call(sessionId, ApiPaths.NEURALNETWORKS, neural, ApiPaths.PROFILE),
                    new MetaKeyRequest(PROJECT, name, "Login_info"));
            calls.put(ApiPaths.call(sessionId, ApiPaths.NEURALNETWORKS, neural, ApiPaths.SET_PROFILE),
                    new MetaValueRequest(PROJECT, name, "Login_info", "x"));
            calls.put(ApiPaths.call(sessionId, ApiPaths.NEURALNETWORKS, neural, ApiPaths.SET_PROFILES),
                    new MetaValuesRequest(PROJECT, name, "Login_info", new String[] {"x"}));
            calls.put(ApiPaths.call(sessionId, ApiPaths.C45S, c45, ApiPaths.META_READ),
                    new MetaFileRequest(PROJECT, name));
            calls.put(ApiPaths.call(sessionId, ApiPaths.ASSOCIATIONRULES, rule, ApiPaths.META_READ),
                    new MetaFileRequest(PROJECT, name));
            calls.put(ApiPaths.handles(sessionId, ApiPaths.TABLES), new TableOpenRequest("x", PROJECT, name, 0));
            calls.put(ApiPaths.handles(sessionId, ApiPaths.VNODES), new NodeOpenRequest(PROJECT, name));
            calls.put(ApiPaths.handles(sessionId, ApiPaths.FTABLES), new NodeOpenRequest(PROJECT, name));
            for (Map.Entry<String, Object> c : calls.entrySet()) {
                RawHttp.Response r = post(c.getKey(), c.getValue());
                assertEquals(400, r.status(), c.getKey() + " " + name + " " + r.body().replace(PW, "<password>"));
                assertEquals(ErrorCodes.INVALID_PATH, r.error().code(), c.getKey());
            }
        }
        assertArrayEquals(before, Files.readAllBytes(dbMeta()));
    }

    // 파일 X노드의 줄 미리보기는 앱 홈 안의 파일을 읽으므로 저장된 비밀번호 줄도 나갈 수 있습니다.
    @Test
    void theFileNodeDoesNotReadTheDatabaseMetaFile() throws Exception {
        connected();
        try (FileNodeHome files = new FileNodeHome(home)) {
            String node = openKind(ApiPaths.XNODEFILES, new NameRequest(PROJECT));
            for (FilePathDto file : new FilePathDto[] {
                new FilePathDto(new String[] {"DIR1", PROJECT, "meta"}, "xnodedb.meta"),
                new FilePathDto(new String[] {"DIR1", PROJECT, "meta"}, "XNODEDB.META")}) {
                RawHttp.Response r = post(ApiPaths.call(sessionId, ApiPaths.XNODEFILES, node, ApiPaths.LINES),
                        new FileLinesRequest(file, 100));
                assertFalse(r.body().contains(PW), "the password was read with " + file.filename());
                assertEquals(400, r.status(), file.filename());
                assertEquals(ErrorCodes.INVALID_FILE_PATH, r.error().code());
            }
        }
    }
}
