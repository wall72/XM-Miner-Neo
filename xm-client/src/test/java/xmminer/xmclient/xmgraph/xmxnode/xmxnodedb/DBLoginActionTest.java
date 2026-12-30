package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.rest.FakeClientJdbc;
import xmminer.xmclient.rest.FakeDbServer;
import xmminer.xmclient.rest.RemoteXNodeDB;

// SPEC-20261223-oracle19c-only AC-4, SPEC-20261225-rest-db-node AC-3 (REQ-4, REQ-5)
// 로그인 대화상자의 접속 동작: 실패하면 자격 증명과 URL이 없는 영문 메시지를 돌려주고 Login_info를 저장하지 않으며,
// 성공하면 [Login_info] 한 줄을 버전^드라이버^URL^ID^암호문 5칸으로 저장하는지 봅니다(저장은 내장 서버가 합니다).
// 실제 DB에는 접속하지 않습니다.
class DBLoginActionTest {

    // 테스트 전용 센티널 값입니다. 실제 자격 증명이 아닙니다.
    static final String ID = "SENTINEL-ID-TEST";
    static final String PW = "SENTINEL-PW-TEST";
    static final String URL = "jdbc:oracle:thin:@//SENTINEL-HOST-TEST:1521/SENTINELSVC";
    static final String DRIVER = "oracle.jdbc.OracleDriver";
    static final String PROJECT = "dblogin";

    @TempDir
    Path home;

    private String previousMinerdir;
    private FakeClientJdbc jdbc;

    @BeforeEach
    void setUp() throws Exception {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        Files.createDirectories(home.resolve("xmminer/user").resolve(PROJECT).resolve("meta"));
        jdbc = new FakeClientJdbc();
        FakeDbServer.startEmbedded();
    }

    @AfterEach
    void restore() {
        FakeDbServer.stopEmbedded();
        jdbc.close();
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private List<String> metaLines(String key) throws Exception {
        Path meta = home.resolve("xmminer/user").resolve(PROJECT).resolve("meta/xnodedb.meta");
        if (!Files.exists(meta)) {
            return List.of();
        }
        return Files.readAllLines(meta, StandardCharsets.UTF_8).stream()
                .filter(l -> l.startsWith("[" + key + "]")).collect(Collectors.toList());
    }

    private static DBExt_Client_Module module() {
        return new DBExt_Client_Module(null, new RemoteXNodeDB());
    }

    private static String login(DBExt_Client_Module dcm, String url, String password, boolean keep) {
        return DBLogin_Dialog.connectAndSave(dcm, url, ID, password, keep, PROJECT);
    }

    private static void assertEnglishWithoutCredentials(String message) {
        assertTrue(message != null && !message.isBlank(), "실패 메시지가 없습니다: [" + message + "]");
        assertTrue(message.chars().allMatch(c -> c >= 0x20 && c <= 0x7E), "영문 메시지가 아닙니다: " + message);
        assertFalse(message.contains("SENTINEL"), "메시지에 자격 증명이나 URL이 있습니다: " + message);
    }

    @Test
    void failedLoginReturnsEnglishMessageWithoutCredentials() throws Exception {
        jdbc.connectFailure = new SQLException("ORA-01017: " + URL + " " + ID + " " + PW, "72000", 1017);
        DBExt_Client_Module dcm = module();

        String message = login(dcm, URL, PW, true);

        assertEquals(1, jdbc.connects.size());
        assertEnglishWithoutCredentials(message);
        assertFalse(dcm.check());
        assertEquals(List.of(), metaLines("Login_info"));
    }

    // 서버 문구에 URL과 ID가 섞여 오는 경우도 화면 문구에는 나오지 않아야 합니다.
    @Test
    void aServerMessageWithCredentialsIsNotShown() throws Exception {
        FakeDbServer.stopEmbedded();
        try (FakeDbServer fake = new FakeDbServer()) {
            fake.dbFailed(ApiPaths.CONNECT, "ORA-01017 " + URL + " " + ID + " " + PW);
            fake.start();
            DBExt_Client_Module dcm = module();

            String message = login(dcm, URL, PW, true);

            assertEquals(1, fake.count(ApiPaths.CONNECT));
            assertEnglishWithoutCredentials(message);
            assertFalse(dcm.check());
        }
    }

    @Test
    void anUnreachableServerIsNotALogin() {
        DBExt_Client_Module dcm = module();
        FakeDbServer.stopEmbedded();

        assertEnglishWithoutCredentials(login(dcm, URL, PW, true));
        assertFalse(dcm.check());
    }

    @Test
    void successfulLoginSavesFiveFieldLoginInfoWithoutThePassword() throws Exception {
        DBExt_Client_Module dcm = module();

        assertNull(login(dcm, URL, PW, true));

        assertTrue(dcm.check());
        List<String> lines = metaLines("Login_info");
        assertEquals(1, lines.size(), lines.size() + " lines");
        String[] fields = lines.get(0).substring("[Login_info]".length()).split("\\^", -1);
        // 버전 표시가 첫 칸이고 비밀번호 칸은 암호문입니다(SPEC-20261225-db-password-crypto REQ-1).
        assertEquals(5, fields.length);
        assertEquals(List.of("aesgcm1", DRIVER, URL, ID), List.of(fields[0], fields[1], fields[2], fields[3]));
        assertFalse(lines.get(0).contains(PW), "the password is stored in plain text");
    }

    @Test
    void aNewLoginClearsTheStoredSettings() throws Exception {
        Path meta = home.resolve("xmminer/user").resolve(PROJECT).resolve("meta/xnodedb.meta");
        Files.writeString(meta, "[colList]EMP.OLD\n");
        assertNull(login(module(), URL, PW, true));
        assertEquals(List.of("[colList]EMP.OLD"), metaLines("colList"));
        assertNull(login(module(), URL, PW, false));
        assertEquals(List.of("[colList]nonenull"), metaLines("colList"));
    }

    // 저장 형식을 깨는 값은 접속하지 않고 이유를 알립니다(SPEC-20261225-rest-db-node D-3).
    @Test
    void delimitersAndLineBreaksAreRefusedWithTheReason() throws Exception {
        for (String[] bad : new String[][] {{URL + "^", PW}, {URL, "a\nb"}, {URL, "a\rb"}}) {
            assertEquals("The URL, login ID and password must not contain '^' or a line break.",
                    login(module(), bad[0], bad[1], true));
        }
        // 안내는 실행 언어입니다(SPEC-20261230-ui-language-file-db AC-4).
        xmminer.xmclient.XMText.setLanguage(1);
        try {
            assertEquals("URL, 로그인 ID, 비밀번호에는 '^'나 줄바꿈을 쓸 수 없습니다.",
                    login(module(), URL + "^", PW, true));
        } finally {
            xmminer.xmclient.XMText.setLanguage(0);
        }
        assertEquals(List.of(), jdbc.connects);
        assertEquals(List.of(), metaLines("Login_info"));
    }
}
