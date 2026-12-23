package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XMBXNodeDB;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XNodeDBException;

// SPEC-20261223-oracle19c-only AC-4
// 로그인 대화상자의 접속 동작: 실패하면 자격 증명과 URL이 없는 영문 메시지를 돌려주고 Login_info를 저장하지 않으며,
// 성공하면 [Login_info] 한 줄을 드라이버^URL^ID^비밀번호 4칸 형식 그대로 저장하는지 봅니다. 실제 DB에는 접속하지 않습니다.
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

    @BeforeEach
    void setUp() throws Exception {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        Files.createDirectories(home.resolve("xmminer/user").resolve(PROJECT).resolve("meta"));
    }

    @AfterEach
    void restore() {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    /** 서버 노드 대신 쓰는 가짜: 접속만 바꿔 끼우고 메타 저장은 실제 코드를 씁니다. */
    static final class FakeNode extends XMBXNodeDB {
        final String failure;
        int connects;

        FakeNode(String failure) {
            this.failure = failure;
        }

        @Override
        public boolean dbConnect(String driver, String url, String loginID, String password) throws XNodeDBException {
            connects++;
            if (failure != null) {
                throw new XNodeDBException(failure);
            }
            return true;
        }

        @Override
        public boolean dbDisConnect() {
            return true;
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

    @Test
    void failedLoginReturnsEnglishMessageWithoutCredentials() throws Exception {
        // 서버 예외 문구에 URL과 ID가 섞여 오는 경우도 화면 문구에는 나오지 않아야 합니다(REQ-4, Risks).
        FakeNode node = new FakeNode("ORA-01017: invalid username/password " + URL + " " + ID + " " + PW);
        DBExt_Client_Module dcm = new DBExt_Client_Module(null, node);

        String message = DBLogin_Dialog.connectAndSave(dcm, new String[] {DRIVER, URL, ID, PW}, true, PROJECT);

        assertEquals(1, node.connects);
        assertTrue(message != null && !message.isBlank(), "실패 메시지가 없습니다: [" + message + "]");
        assertTrue(message.chars().allMatch(c -> c >= 0x20 && c <= 0x7E), "영문 메시지가 아닙니다: " + message);
        assertFalse(message.contains("SENTINEL"), "메시지에 자격 증명이나 URL이 있습니다: " + message);
        assertEquals(List.of(), metaLines("Login_info"));
    }

    @Test
    void successfulLoginSavesFourFieldLoginInfo() throws Exception {
        FakeNode node = new FakeNode(null);
        DBExt_Client_Module dcm = new DBExt_Client_Module(null, node);

        assertNull(DBLogin_Dialog.connectAndSave(dcm, new String[] {DRIVER, URL, ID, PW}, true, PROJECT));

        List<String> lines = metaLines("Login_info");
        assertEquals(1, lines.size(), lines.toString());
        String[] fields = lines.get(0).substring("[Login_info]".length()).split("\\^", -1);
        assertEquals(List.of(DRIVER, URL, ID, PW), List.of(fields));
    }
}
