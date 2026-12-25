package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.DbConnectRequest;
import xmminer.xmapi.DbRunRequest;
import xmminer.xmapi.DbSaveRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SessionResponse;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeDb;

// DB X노드 REST 테스트의 공통 기반(SPEC-20261225-rest-db-node AC-2~AC-6).
// 임시 앱 홈과 가짜 JDBC만 씁니다. 실제 앱 홈(~/.xmminer)과 실제 DB는 쓰지 않습니다.
abstract class DbNodeTestBase {

    static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    static final String PROJECT = "p";
    // 테스트 전용 센티널 값입니다. 실제 자격 증명이 아닙니다.
    static final String URL = "jdbc:oracle:thin:@//SENTINEL-HOST-TEST:1521/SENTINELSVC";
    static final String ID = "SENTINEL-ID-TEST";
    static final String PW = "SENTINEL-PW-TEST";
    static final String[] COLUMNS = {"EMP.ENAME", "EMP.JOB", "EMP.SAL"};
    static final String[] TYPES = {"STRING", "STRING", "INTEGER"};
    static final String[] TABLES = {"EMP"};
    static final int ARC = 7;

    static int port;
    String sessionId;
    FakeDb db;
    final List<String> bodies = new ArrayList<>();
    private String previousMinerdir;

    @TempDir
    Path home;

    // 테스트마다 새 DB 비밀번호 키를 앱 홈 밖 임시 폴더에 둡니다(SPEC-20261225-db-password-crypto).
    @TempDir
    Path keys;

    private String previousKeyFile;

    Path keyFile() {
        return keys.resolve("secret.key");
    }

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void openSession() throws IOException {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        previousKeyFile = System.getProperty("xmminer.keyfile");
        System.setProperty("xmminer.keyfile", keyFile().toString());
        for (String d : new String[] {"meta", "data", "index"}) {
            Files.createDirectories(projectDir().resolve(d));
        }
        Path lib = Files.createDirectories(home.resolve("xmminer/xmlib/xmlibmeta"));
        Files.copy(Paths.get(System.getProperty("xm.libmeta.dir"), "datatype.meta"), lib.resolve("datatype.meta"));
        db = new FakeDb();
        RawHttp.Response r = post(ApiPaths.SESSIONS, null);
        assertEquals(201, r.status(), r.body());
        sessionId = JSON.readValue(r.body(), SessionResponse.class).id();
    }

    @AfterEach
    void closeSession() throws IOException {
        db.unblock();
        RawHttp.delete(port, ApiPaths.session(sessionId));
        db.close();
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
        if (previousKeyFile == null) {
            System.clearProperty("xmminer.keyfile");
        } else {
            System.setProperty("xmminer.keyfile", previousKeyFile);
        }
    }

    Path projectDir() {
        return home.resolve("xmminer/user").resolve(PROJECT);
    }

    Path dbMeta() {
        return projectDir().resolve("meta/xnodedb.meta");
    }

    // 없으면 빈 목록입니다.
    List<String> dbMetaLines() {
        try {
            return Files.exists(dbMeta()) ? Files.readAllLines(dbMeta(), StandardCharsets.UTF_8) : List.of();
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

    String open() throws IOException {
        RawHttp.Response r = post(ApiPaths.handles(sessionId, ApiPaths.DBNODES), null);
        assertEquals(201, r.status(), r.body());
        return JSON.readValue(r.body(), HandleResponse.class).handle();
    }

    String path(String handle, String method) {
        return ApiPaths.call(sessionId, ApiPaths.DBNODES, handle, method);
    }

    RawHttp.Response call(String handle, String method, Object body) throws IOException {
        return post(path(handle, method), body);
    }

    static DbConnectRequest login() {
        return new DbConnectRequest(PROJECT, URL, ID, PW, false);
    }

    static NameRequest named(String name) {
        return new NameRequest(name);
    }

    static DbSaveRequest save(String[] columns, String[] types, String[] tables) {
        return new DbSaveRequest(PROJECT, columns, types, tables, ARC, 2);
    }

    static DbSaveRequest goodSave() {
        return save(COLUMNS, TYPES, TABLES);
    }

    // 접속하고 질의 기록을 지운 핸들입니다.
    String connected() throws IOException {
        String h = open();
        RawHttp.Response r = call(h, ApiPaths.CONNECT, login());
        assertEquals(204, r.status(), r.body());
        db.clearSqls();
        return h;
    }

    <T> T ok(RawHttp.Response r, Class<T> type) {
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), type);
    }

    void assertNoContent(RawHttp.Response r) {
        assertEquals(204, r.status(), r.body());
    }

    // 409 DB_FAILED이고 문구는 영문이며 센티널이 없습니다. 문구를 돌려줍니다.
    String assertDbFailed(RawHttp.Response r, String what) {
        assertEquals(409, r.status(), what + " " + r.body());
        assertEquals(ErrorCodes.DB_FAILED, r.error().code(), what + " " + r.body());
        String message = r.error().message();
        org.junit.jupiter.api.Assertions.assertTrue(message != null && !message.isBlank()
                && message.chars().allMatch(c -> c >= 0x20 && c <= 0x7E) && !message.contains("SENTINEL"),
                what + " " + message);
        return message;
    }

    RunStatus runStatus(String handle) throws IOException {
        return ok(call(handle, ApiPaths.RUN_STATUS, null), RunStatus.class);
    }

    boolean stop(String handle) throws IOException {
        return ok(call(handle, ApiPaths.STOP_RUNNING, null), BooleanValue.class).value();
    }

    RawHttp.Response startRun(String handle) throws IOException {
        return call(handle, ApiPaths.RUN, new DbRunRequest(PROJECT, ARC));
    }

    RunStatus awaitEnd(String handle) throws Exception {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
        RunStatus s = runStatus(handle);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = runStatus(handle);
        }
        return s;
    }
}
