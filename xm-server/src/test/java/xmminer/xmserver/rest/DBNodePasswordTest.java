package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.DbConnectRequest;
import xmminer.xmapi.DbLoginInfo;

// SPEC-20261225-db-password-crypto AC-1 (REQ-1, REQ-2), AC-3 (REQ-5, REQ-6), AC-4 (REQ-7, REQ-8)
class DBNodePasswordTest extends DbNodeTestBase {

    private static final String DRIVER = "oracle.jdbc.OracleDriver";
    private static final String PLAIN = "[Login_info]" + DRIVER + "^" + URL + "^" + ID + "^" + PW;

    private String loginLine() {
        List<String> lines = dbMetaLines().stream().filter(l -> l.startsWith("[Login_info]")).toList();
        assertEquals(1, lines.size(), lines.size() + " Login_info lines");
        return lines.get(0);
    }

    private String[] fields() {
        return loginLine().substring("[Login_info]".length()).split("\\^", -1);
    }

    private void writeLogin(String... fields) throws IOException {
        Files.writeString(dbMeta(), "[Login_info]" + String.join("^", fields) + "\n[colList]EMP.OLD\n");
    }

    private void assertSealed() {
        String[] f = fields();
        assertEquals(5, f.length, "fields");
        assertArrayEquals(new String[] {DRIVER, URL, ID}, Arrays.copyOf(f, 3));
        assertEquals("aesgcm1", f[4]);
        // IV 12바이트, 암호문, 태그 16바이트입니다.
        assertEquals(12 + PW.length() + 16, Base64.getDecoder().decode(f[3]).length);
        assertNoPlaintext();
    }

    private void assertNoPlaintext() {
        assertFalse(String.join("\n", dbMetaLines()).contains(PW), "the password is in the meta file");
    }

    private void assertNotConnected(String h) throws IOException {
        assertEquals(DbNodeController.NOT_CONNECTED,
                assertDbFailed(call(h, ApiPaths.TABLE_NAMES, null), "disconnected"));
    }

    // ---- 저장(AC-1) ----

    @Test
    void theLoginIsSavedAsFiveFieldsWithoutThePassword() throws IOException {
        connected();
        assertSealed();
        assertEquals(32, Files.size(keyFile()));
        assertFalse(keyFile().startsWith(home), "the key is inside the app home");
    }

    @Test
    void savingTwiceGivesAnotherCipherText() throws IOException {
        connected();
        String first = fields()[3];
        connected();
        assertNotEquals(first, fields()[3]);
    }

    @Test
    void aKeyFailureSavesNothingAndLeavesTheHandleDisconnected() throws IOException {
        Files.writeString(dbMeta(), "[colList]EMP.OLD\n");
        byte[] before = Files.readAllBytes(dbMeta());
        Files.createDirectories(keyFile());
        String h = open();
        assertEquals(DbNodeController.LOGIN_NOT_SAVED, assertDbFailed(
                call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, URL, ID, PW, true)), "key"));
        assertArrayEquals(before, Files.readAllBytes(dbMeta()));
        assertEquals(1, db.connects());
        assertEquals(1, db.closes());
        assertNotConnected(h);
    }

    @Test
    void aMetaWriteFailureLeavesNoPlaintextAndNoConnection() throws IOException {
        Files.writeString(dbMeta(), "[colList]EMP.OLD\n");
        byte[] before = Files.readAllBytes(dbMeta());
        assumeTrue(dbMeta().toFile().setWritable(false) && !Files.isWritable(dbMeta()), "root");
        String h = open();
        assertEquals(DbNodeController.LOGIN_NOT_SAVED,
                assertDbFailed(call(h, ApiPaths.CONNECT, login()), "write"));
        assertArrayEquals(before, Files.readAllBytes(dbMeta()));
        assertEquals(1, db.closes());
        assertNotConnected(h);
    }

    // 빈 URL은 메타 형식에서 칸이 사라집니다. 네 칸이 남으면 평문 형식으로 잘못 읽히므로 아무것도 쓰지 않습니다.
    @Test
    void anEmptyUrlWritesNoLoginLine() throws IOException {
        String h = open();
        assertEquals(DbNodeController.LOGIN_NOT_SAVED, assertDbFailed(
                call(h, ApiPaths.CONNECT, new DbConnectRequest(PROJECT, "", ID, PW, false)), "url"));
        assertEquals(List.of(), dbMetaLines());
        assertNotConnected(h);
    }

    // ---- 복호화 접속(AC-3) ----

    @Test
    void theSavedPasswordConnects() throws IOException {
        connected();
        String h = open();
        assertNoContent(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)));
        assertEquals(PW, db.properties().get(1).getProperty("password"));
        assertEquals(ID, db.properties().get(1).getProperty("user"));
        assertEquals(List.of(URL, URL), db.urls());
    }

    private static String flipLastByte(String sealed) {
        byte[] bytes = Base64.getDecoder().decode(sealed);
        bytes[bytes.length - 1] ^= 1;
        return Base64.getEncoder().encodeToString(bytes);
    }

    // 접속하지 않고 안내 문구로 실패하며 메타는 그대로입니다. 로그인 대화상자가 쓸 URL과 ID는 계속 읽힙니다.
    private void assertUnreadable(String what) throws IOException {
        byte[] before = Files.readAllBytes(dbMeta());
        int connects = db.connects();
        String h = open();
        assertEquals(DbNodeController.UNREADABLE_LOGIN,
                assertDbFailed(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)), what), what);
        assertNotConnected(h);
        DbLoginInfo info = ok(call(h, ApiPaths.LOGIN_INFO, named(PROJECT)), DbLoginInfo.class);
        assertTrue(info.url() != null && info.loginId() != null, what);
        assertEquals(connects, db.connects(), what);
        assertArrayEquals(before, Files.readAllBytes(dbMeta()), what);
    }

    @Test
    void aMissingOrOtherKeyDoesNotConnect() throws IOException {
        connected();
        byte[] key = Files.readAllBytes(keyFile());

        Files.delete(keyFile());
        assertUnreadable("no key");
        assertFalse(Files.exists(keyFile()), "a key was created while reading");

        for (int size : new int[] {32, 31}) {
            byte[] other = new byte[size];
            Files.write(keyFile(), other);
            assertUnreadable("another key of " + size);
            assertArrayEquals(other, Files.readAllBytes(keyFile()));
        }

        Files.write(keyFile(), key);
        assertNoContent(call(open(), ApiPaths.CONNECT_SAVED, named(PROJECT)));
    }

    @Test
    void aDamagedOrAlteredValueDoesNotConnect() throws IOException {
        connected();
        String sealed = fields()[3];
        byte[] key = Files.readAllBytes(keyFile());
        String[][] bad = {
            {DRIVER, URL, ID, flipLastByte(sealed), "aesgcm1"},
            {DRIVER, URL + "X", ID, sealed, "aesgcm1"},
            {DRIVER, URL, ID + "X", sealed, "aesgcm1"},
            {DRIVER + "X", URL, ID, sealed, "aesgcm1"},
            {DRIVER, URL, ID, "not base64!", "aesgcm1"},
            {DRIVER, URL, ID, "AAAA", "aesgcm1"},
            {DRIVER, URL, ID, sealed, "aesgcm2"},
            {DRIVER, URL, ID, sealed, "aesgcm1", "more"},
        };
        for (String[] fields : bad) {
            writeLogin(fields);
            assertUnreadable(String.join("^", fields));
        }
        assertArrayEquals(key, Files.readAllBytes(keyFile()));
    }

    // ---- 평문 변환(AC-4) ----

    @Test
    void readingTheLoginInfoSealsAPlaintextLogin() throws IOException {
        writeLogin(DRIVER, URL, ID, PW);
        String h = open();
        DbLoginInfo info = ok(call(h, ApiPaths.LOGIN_INFO, named(PROJECT)), DbLoginInfo.class);
        assertEquals(URL, info.url());
        assertEquals(ID, info.loginId());
        assertSealed();
        assertTrue(dbMetaLines().contains("[colList]EMP.OLD"), "the other settings are kept");
        assertEquals(0, db.connects());
        assertNoContent(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)));
        assertEquals(PW, db.properties().get(0).getProperty("password"));
    }

    @Test
    void connectingWithAPlaintextLoginSealsIt() throws IOException {
        writeLogin(DRIVER, URL, ID, PW);
        assertNoContent(call(open(), ApiPaths.CONNECT_SAVED, named(PROJECT)));
        assertEquals(PW, db.properties().get(0).getProperty("password"));
        assertSealed();
        assertTrue(dbMetaLines().contains("[colList]EMP.OLD"), "the other settings are kept");
    }

    private void assertRequestsWorkWithoutSealing() throws IOException {
        byte[] before = Files.readAllBytes(dbMeta());
        String h = open();
        DbLoginInfo info = ok(call(h, ApiPaths.LOGIN_INFO, named(PROJECT)), DbLoginInfo.class);
        assertEquals(URL, info.url());
        assertEquals(ID, info.loginId());
        assertNoContent(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)));
        assertEquals(PW, db.properties().get(0).getProperty("password"));
        assertArrayEquals(before, Files.readAllBytes(dbMeta()));
        assertEquals(PLAIN, loginLine());
    }

    @Test
    void aReadOnlyMetaStillConnects() throws IOException {
        writeLogin(DRIVER, URL, ID, PW);
        assumeTrue(dbMeta().toFile().setWritable(false) && !Files.isWritable(dbMeta()), "root");
        assertRequestsWorkWithoutSealing();
    }

    @Test
    void aKeyFailureWhileSealingStillConnects() throws IOException {
        writeLogin(DRIVER, URL, ID, PW);
        Files.createDirectories(keyFile());
        assertRequestsWorkWithoutSealing();
    }
}
