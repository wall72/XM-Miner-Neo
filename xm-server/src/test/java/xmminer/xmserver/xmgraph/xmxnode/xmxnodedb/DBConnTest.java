package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.LEGACY_ORACLE_DRIVER;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_ID;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_PW;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_URL;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// SPEC-20261223-oracle19c-only AC-3
// 접속은 jdbc:oracle:thin:@ URL만 받고, 성공·실패 어느 쪽에서도 ID·비밀번호·URL을 표준 출력·오류에 쓰지 않는지 봅니다.
class DBConnTest {

    private CXMDBConn.Connector previous;
    private FakeJdbc fake;

    @BeforeEach
    void installFake() {
        previous = CXMDBConn.connector;
        fake = new FakeJdbc();
        CXMDBConn.connector = fake.connector();
    }

    @AfterEach
    void restore() {
        CXMDBConn.connector = previous;
    }

    @Test
    void connectPrintsNoCredentialsAndUsesOracleSql() throws Exception {
        CXMDBConn cdc = new CXMDBConn();
        String out;
        try (FakeJdbc.StdCapture cap = new FakeJdbc.StdCapture()) {
            assertTrue(cdc.dbConnect(LEGACY_ORACLE_DRIVER, SENTINEL_URL, SENTINEL_ID, SENTINEL_PW));
            out = cap.text();
        }
        assertFalse(out.contains("SENTINEL"), "출력에 자격 증명이나 URL이 있습니다: " + out);
        assertEquals(List.of(SENTINEL_URL), fake.connectUrls);
        assertEquals(SENTINEL_ID, fake.connectProps.get(0).getProperty("user"));
        assertEquals(SENTINEL_PW, fake.connectProps.get(0).getProperty("password"));
        assertInstanceOf(CXMORASQL.class, cdc.getSQLManager());
    }

    @Test
    void failedConnectPrintsNoCredentials() {
        // 드라이버 오류 문구에 URL이나 ID가 섞여 오는 경우를 흉내 냅니다(Risks).
        fake.connectFailure = new SQLException("ORA-01017: invalid username/password; logon denied "
                + SENTINEL_URL + " " + SENTINEL_ID, "28000", 1017);
        CXMDBConn cdc = new CXMDBConn();
        XMBXNodeDB node = new XMBXNodeDB();
        String out;
        JavaException je;
        XNodeDBException xe;
        try (FakeJdbc.StdCapture cap = new FakeJdbc.StdCapture()) {
            je = assertThrows(JavaException.class,
                    () -> cdc.dbConnect(LEGACY_ORACLE_DRIVER, SENTINEL_URL, SENTINEL_ID, SENTINEL_PW));
            xe = assertThrows(XNodeDBException.class,
                    () -> node.dbConnect(LEGACY_ORACLE_DRIVER, SENTINEL_URL, SENTINEL_ID, SENTINEL_PW));
            out = cap.text();
        }
        assertFalse(out.contains("SENTINEL"), "출력에 자격 증명이나 URL이 있습니다: " + out);
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(je.getMessage()), je.getMessage());
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(xe.message), xe.message);
    }

    @Test
    void nonOracleUrlIsRefusedWithoutConnecting() {
        // 접두사 바로 앞(jdbc:oracle:thin:)과 대소문자, 다른 드라이버, 빈 값, null은 모두 거절합니다.
        for (String url : Arrays.asList("jdbc:jtds:sqlserver://127.0.0.1:1433", "jdbc:oracle:thin:",
                "jdbc:oracle:oci:@//127.0.0.1:1521/X", "JDBC:ORACLE:THIN:@//127.0.0.1:1521/X", "", null)) {
            CXMDBConn cdc = new CXMDBConn();
            String out;
            JavaException je;
            try (FakeJdbc.StdCapture cap = new FakeJdbc.StdCapture()) {
                je = assertThrows(JavaException.class,
                        () -> cdc.dbConnect(LEGACY_ORACLE_DRIVER, url, SENTINEL_ID, SENTINEL_PW), String.valueOf(url));
                out = cap.text();
            }
            assertEquals(List.of(), fake.connectUrls, "접속을 시도했습니다: " + url);
            assertTrue(FakeJdbc.isEnglishWithoutSentinel(je.getMessage()), je.getMessage());
            assertFalse(out.contains("SENTINEL"), out);
        }
    }

    @Test
    void everyOracleThinFormatIsAccepted() throws Exception {
        // D-1: SID, 서비스 이름, 기술자 형식, 그리고 접두사만 있는 경계값을 받습니다.
        List<String> urls = List.of("jdbc:oracle:thin:@", "jdbc:oracle:thin:@127.0.0.1:1521:ORCL",
                "jdbc:oracle:thin:@//127.0.0.1:1521/ORCL",
                "jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(PROTOCOL=TCP)(HOST=127.0.0.1)(PORT=1521))"
                        + "(CONNECT_DATA=(SERVICE_NAME=ORCL)))");
        for (String url : urls) {
            assertTrue(new CXMDBConn().dbConnect(LEGACY_ORACLE_DRIVER, url, SENTINEL_ID, SENTINEL_PW), url);
        }
        assertEquals(urls, fake.connectUrls);
    }

    @Test
    void storedDriverNameIsIgnored() throws Exception {
        // D-3: 예전 jTDS 이름이 저장된 프로젝트도 Oracle로 접속합니다.
        CXMDBConn cdc = new CXMDBConn();
        assertTrue(cdc.dbConnect("net.sourceforge.jtds.jdbc.Driver", SENTINEL_URL, SENTINEL_ID, SENTINEL_PW));
        assertInstanceOf(CXMORASQL.class, cdc.getSQLManager());
    }
}
