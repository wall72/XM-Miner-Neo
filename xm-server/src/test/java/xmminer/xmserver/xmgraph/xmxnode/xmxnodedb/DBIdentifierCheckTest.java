package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.LEGACY_ORACLE_DRIVER;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_ID;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_PW;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_URL;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// SPEC-20261223-oracle19c-only AC-7
// 이름을 직접 받는 서버 메서드가 같은 접속의 테이블·열 목록에 정확히 있는 이름만 SQL에 넣는지 봅니다.
// "SQL 실행 0회"는 그 이름이 든 SQL이나 바인딩이 한 번도 실행되지 않는다는 뜻입니다(목록 질의는 이름을 담지 않습니다).
class DBIdentifierCheckTest {

    // 작은따옴표, 세미콜론, 대소문자만 다른 이름
    static final List<String> BAD_TABLES = List.of("EMP' OR '1'='1", "EMP; DROP TABLE DEPT", "emp");
    static final List<String> BAD_COLUMNS = List.of("ENAME' --", "ENAME; DROP TABLE DEPT", "ename");

    private CXMDBConn.Connector previous;
    private FakeJdbc fake;
    private XMBXNodeDB node;
    private CXMDataDBModule module;

    @BeforeEach
    void connect() throws Exception {
        previous = CXMDBConn.connector;
        fake = new FakeJdbc();
        fake.responder = (sql, binds) -> {
            String upper = sql.toUpperCase(Locale.ROOT);
            if (upper.contains("USER_TABLES") || upper.trim().endsWith("FROM TAB")) {
                return new FakeJdbc.Result("TNAME").row("DEPT").row("EMP");
            }
            if (upper.contains("COUNT(*)")) {
                return new FakeJdbc.Result("C").row(0);
            }
            if (upper.contains("PROPS$")) {
                return new FakeJdbc.Result("VALUE$").row("AL32UTF8");
            }
            if (sql.contains("from EMP where rownum = 1")) {
                return new FakeJdbc.Result("ENAME", "JOB");
            }
            return new FakeJdbc.Result("X");
        };
        CXMDBConn.connector = fake.connector();
        node = new XMBXNodeDB();
        node.dbConnect(LEGACY_ORACLE_DRIVER, SENTINEL_URL, SENTINEL_ID, SENTINEL_PW);
        node.getTableNames();
        module = node._CDDM;
        fake.executions.clear();
    }

    @AfterEach
    void restore() {
        CXMDBConn.connector = previous;
    }

    @Test
    void tableNotInListIsRefusedBeforeAnySql() {
        for (String bad : BAD_TABLES) {
            assertEnglish(assertThrows(JavaException.class, () -> module.checkTable(bad), bad).getMessage());
            assertEnglish(assertThrows(JavaException.class, () -> module.getColumnAll(bad), bad).getMessage());
            assertEnglish(assertThrows(JavaException.class, () -> module.getColumnList(bad), bad).getMessage());
            assertEnglish(assertThrows(JavaException.class, () -> module.ora_getFKTable(bad), bad).getMessage());
            assertNull(node.getFKTable(bad), bad);
            assertArrayEquals(new String[][] {{"none"}}, node.sqlGenView("21", bad, 1), bad);
            assertNull(node.sqlQuery(bad), bad);
            XNodeDBException xe = assertThrows(XNodeDBException.class, () -> node.sqlGenPreview(
                    new String[] {bad + ".ENAME"}, new String[] {bad}, "SELECT " + bad + ".ENAME FROM " + bad, 1), bad);
            assertEnglish(xe.message);
            assertEquals(List.of(), fake.touching(bad), "목록에 없는 이름으로 SQL을 실행했습니다: " + bad);
        }
    }

    @Test
    void columnNotInListIsRefusedBeforeAnySql() {
        for (String bad : BAD_COLUMNS) {
            assertEnglish(assertThrows(JavaException.class, () -> module.checkColumn("EMP", bad), bad).getMessage());
            XNodeDBException xe = assertThrows(XNodeDBException.class, () -> node.sqlGenPreview(
                    new String[] {"EMP." + bad}, new String[] {"EMP"}, "SELECT EMP." + bad + " FROM EMP", 1), bad);
            assertEnglish(xe.message);
            assertEquals(List.of(), fake.touching(bad), "목록에 없는 열 이름으로 SQL을 실행했습니다: " + bad);
        }
    }

    @Test
    void columnOfTableOutsideTableListIsRefused() {
        // DEPT는 접속의 테이블 목록에는 있지만 이 미리보기의 테이블 목록에는 없습니다.
        XNodeDBException xe = assertThrows(XNodeDBException.class, () -> node.sqlGenPreview(
                new String[] {"DEPT.ENAME"}, new String[] {"EMP"}, "SELECT DEPT.ENAME FROM EMP", 1));
        assertEnglish(xe.message);
        assertEquals(List.of(), fake.touching("DEPT"), "미리보기 테이블 목록 밖의 이름으로 SQL을 실행했습니다");
    }

    @Test
    void namesInListPass() throws Exception {
        assertDoesNotThrow(() -> module.checkTable("EMP"));
        assertDoesNotThrow(() -> module.checkColumn("EMP", "ENAME"));
        assertArrayEquals(new String[] {"ENAME", "JOB"}, module.getColumnList("EMP"));
        assertEquals(2, module.getColumnAll("EMP").length);
        assertArrayEquals(new String[][] {{"NONE"}},
                node.sqlGenPreview(new String[] {"EMP.ENAME"}, new String[] {"EMP"}, "SELECT EMP.ENAME FROM EMP", 1));
        assertTrue(fake.touching("from EMP where rownum = 1").size() > 0, fake.executions.toString());
    }

    private static void assertEnglish(String message) {
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(message), String.valueOf(message));
    }
}
