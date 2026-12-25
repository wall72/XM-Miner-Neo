package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.LEGACY_ORACLE_DRIVER;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_ID;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_PW;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_URL;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Locale;
import java.util.function.Predicate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmlib.xmtable.CXMMetaDataSaver;

// SPEC-20261223-oracle19c-only AC-3 (REQ-5, 개정 2판)
// 드라이버 예외 메시지는 값·SQL·URL을 담을 수 있으므로 표준 출력·표준 오류와 클라이언트로 가는 예외 메시지에
// 넣지 않고, 오류 코드와 SQLState만 남기는지 봅니다. 가짜 SQLException의 메시지에 센티널을 넣습니다.
class DBDriverMessageTest {

    /** 테스트 전용 드라이버 메시지 센티널입니다. */
    static final String SENTINEL_MSG = "SENTINEL-DRIVER-MSG";
    static final int CODE = 942;
    static final String SQLSTATE = "42000";
    static final String PROJECT = "dbdrivermsg";
    static final int ARC = 3;
    static final String SQL = "SELECT EMP.ENAME FROM EMP";
    static final String COLUMN_SQL = "select * from EMP where rownum = 1";

    @TempDir
    Path home;

    private CXMDBConn.Connector previousConnector;
    private String previousMinerdir;
    private FakeJdbc fake;
    private XMBXNodeDB node;
    private CXMDataDBModule module;

    /** 이 SQL은 실행할 때 드라이버 예외를 던집니다. */
    private Predicate<String> failExecute = sql -> false;
    /** 이 SQL의 결과 집합은 읽을 때(next, 열 수·열 이름) 드라이버 예외를 던집니다. */
    private Predicate<String> failRead = sql -> false;

    static SQLException driverError() {
        return new SQLException("ORA-00942: table or view does not exist " + SENTINEL_MSG, SQLSTATE, CODE);
    }

    interface Call {
        void run() throws Exception;
    }

    @BeforeEach
    void setUp() throws Exception {
        previousConnector = CXMDBConn.connector;
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        for (String d : new String[] {"meta", "data", "index"}) {
            Files.createDirectories(home.resolve("xmminer/user").resolve(PROJECT).resolve(d));
        }
        CXMMetaDataSaver saver = new CXMMetaDataSaver();
        saver.setFileStatus(PROJECT, "xnodedb");
        saver.setProfile("sql", SQL);
        saver.setProfile("colnum", "1");
        saver.setProfile("colList", "EMP.ENAME");
        saver.setProfile("tabList", "EMP");
        saver.close();

        fake = new FakeJdbc();
        fake.responder = (sql, binds) -> {
            if (failExecute.test(sql)) {
                throw driverError();
            }
            String upper = sql.toUpperCase(Locale.ROOT);
            FakeJdbc.Result r;
            if (upper.contains("USER_TABLES")) {
                r = new FakeJdbc.Result("TNAME").row("DEPT").row("EMP");
            } else if (sql.trim().equals(COLUMN_SQL)) {
                r = new FakeJdbc.Result("ENAME", "JOB");
            } else if (upper.contains("COUNT(*)")) {
                r = new FakeJdbc.Result("C").row(5);
            } else {
                r = new FakeJdbc.Result("X");
            }
            if (failRead.test(sql)) {
                r.failOnRead(driverError());
            }
            return r;
        };
        CXMDBConn.connector = fake.connector();
        node = new XMBXNodeDB();
        node.dbConnect(LEGACY_ORACLE_DRIVER, SENTINEL_URL, SENTINEL_ID, SENTINEL_PW);
        node.getTableNames();
        module = node._CDDM;
    }

    @AfterEach
    void restore() {
        CXMDBConn.connector = previousConnector;
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    /** call이 표준 출력·오류에 쓴 글을 돌려줍니다. */
    private static String captured(Call call) throws Exception {
        try (FakeJdbc.StdCapture cap = new FakeJdbc.StdCapture()) {
            call.run();
            return cap.text();
        }
    }

    /** 드라이버 메시지(센티널)가 없고 오류 코드는 남았는지 봅니다. */
    private static void assertCodeWithoutDriverMessage(String text, String where) {
        assertNotNull(text, where + ": 메시지가 없습니다");
        assertFalse(text.contains(SENTINEL_MSG), where + "에 드라이버 메시지가 있습니다: " + text);
        assertFalse(text.contains("SENTINEL"), where + "에 센티널이 있습니다: " + text);
        assertTrue(text.contains(String.valueOf(CODE)), where + "에 오류 코드가 없습니다: " + text);
    }

    private static void assertNoDriverMessage(String text, String where) {
        assertFalse(text.contains("SENTINEL"), where + "에 센티널이 있습니다: " + text);
    }

    @Test
    void tableListFailureKeepsOnlyTheCode() throws Exception {
        failRead = sql -> sql.toUpperCase(Locale.ROOT).contains("USER_TABLES");
        JavaException[] thrown = new JavaException[1];
        String out = captured(() -> thrown[0] = assertThrows(JavaException.class, () -> module.getTableNames()));
        assertCodeWithoutDriverMessage(thrown[0].getMessage(), "예외 메시지");
        assertCodeWithoutDriverMessage(out, "출력");
    }

    @Test
    void columnAllFailureKeepsOnlyTheCode() throws Exception {
        failRead = sql -> sql.trim().equals(COLUMN_SQL);
        JavaException[] thrown = new JavaException[1];
        String out = captured(() -> thrown[0] = assertThrows(JavaException.class, () -> module.getColumnAll("EMP")));
        assertCodeWithoutDriverMessage(thrown[0].getMessage(), "예외 메시지");
        assertCodeWithoutDriverMessage(out, "출력");
    }

    @Test
    void foreignKeyReadFailureKeepsOnlyTheCode() throws Exception {
        failRead = sql -> sql.toUpperCase(Locale.ROOT).contains("USER_CONSTRAINTS");
        JavaException[] thrown = new JavaException[1];
        String out = captured(() -> thrown[0] = assertThrows(JavaException.class, () -> module.ora_getFKTable("EMP")));
        assertCodeWithoutDriverMessage(thrown[0].getMessage(), "예외 메시지");
        assertCodeWithoutDriverMessage(out, "출력");
    }

    @Test
    void foreignKeyExecuteFailureKeepsOnlyTheCode() throws Exception {
        failExecute = sql -> sql.toUpperCase(Locale.ROOT).contains("USER_CONSTRAINTS");
        JavaException[] thrown = new JavaException[1];
        String out = captured(() -> thrown[0] = assertThrows(JavaException.class, () -> module.ora_getFKTable("EMP")));
        assertCodeWithoutDriverMessage(thrown[0].getMessage(), "예외 메시지");
        assertNoDriverMessage(out, "출력");
    }

    @Test
    void rowCountFailureKeepsOnlyTheCode() throws Exception {
        failExecute = sql -> sql.toUpperCase(Locale.ROOT).contains("COUNT(*)");
        JavaException[] thrown = new JavaException[1];
        CXMExtractQuery query = module.extractQuery(new String[] {"EMP.ENAME"}, new String[] {"EMP"});
        String out = captured(() -> thrown[0] = assertThrows(JavaException.class, () -> module.getRowCount(query)));
        assertCodeWithoutDriverMessage(thrown[0].getMessage(), "예외 메시지");
        assertCodeWithoutDriverMessage(out, "출력");
    }

    @Test
    void previewSendsOnlyTheCodeToTheClient() throws Exception {
        // 미리보기의 행 수 질의와 페이지 질의가 실패합니다. XNodeDBException.message가 클라이언트로 갑니다.
        for (String failing : new String[] {"COUNT(*)", "rownum num"}) {
            failExecute = sql -> sql.contains(failing);
            XNodeDBException[] thrown = new XNodeDBException[1];
            String out = captured(() -> thrown[0] = assertThrows(XNodeDBException.class, () -> node.sqlGenPreview(
                    new String[] {"EMP.ENAME"}, new String[] {"EMP"}, 1)));
            assertCodeWithoutDriverMessage(thrown[0].message, "클라이언트 예외 메시지");
            assertNoDriverMessage(out, "출력");
        }
    }

    @Test
    void tableQueryFailurePrintsOnlyTheCode() throws Exception {
        failRead = sql -> sql.contains("where rownum < 21");
        String[][][] result = new String[1][][];
        String out = captured(() -> result[0] = node.sqlQuery("EMP"));
        assertNull(result[0]);
        assertCodeWithoutDriverMessage(out, "출력");
    }

    @Test
    void runRowCountFailurePrintsOnlyTheCode() throws Exception {
        failExecute = sql -> sql.toUpperCase(Locale.ROOT).contains("COUNT(*)");
        node.InitRunning();
        String out = captured(() -> node.Run(ARC, home.toString(), PROJECT));
        assertCodeWithoutDriverMessage(out, "출력");
        assertCodeWithoutDriverMessage(node.GetRunError(), "클라이언트 실행 오류");
    }

    @Test
    void metaDataCreateFailurePrintsOnlyTheCode() throws Exception {
        failExecute = sql -> sql.toUpperCase(Locale.ROOT).contains("COUNT(*)");
        XNodeDBException[] thrown = new XNodeDBException[1];
        String out = captured(() -> thrown[0] = assertThrows(XNodeDBException.class, () -> node.MetaDataCreate(
                new String[] {"EMP.ENAME"}, new String[] {"EMP"}, new String[] {"VARCHAR2"}, ARC, PROJECT)));
        assertCodeWithoutDriverMessage(out, "출력");
        assertCodeWithoutDriverMessage(thrown[0].message, "클라이언트 예외 메시지");
    }
}
