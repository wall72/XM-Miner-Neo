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

    // 따옴표 식별자로 만들 수 있어 목록에는 있지만, 따옴표 없이 SQL에 넣으면 다른 문장이 되는 이름
    // (공백, 큰따옴표, 세미콜론, 주석 기호, 소문자). 보안 리뷰 지적: 목록 대조와 SQL 사용의 차이.
    static final List<String> LISTED_UNSAFE_TABLES = List.of("EMP X", "EMP\"Q", "EMP;D", "EMP--C", "dept_q");
    static final List<String> LISTED_UNSAFE_COLUMNS = List.of("BAD COL", "Q\"C", "C;D", "C--E");
    static final String KOREAN_TABLE = "사원";
    static final String KOREAN_COLUMN = "이름";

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
                FakeJdbc.Result tables = new FakeJdbc.Result("TNAME").row("DEPT").row("EMP").row(KOREAN_TABLE);
                for (String t : LISTED_UNSAFE_TABLES) {
                    tables.row(t);
                }
                return tables;
            }
            if (sql.contains("from " + KOREAN_TABLE + " where rownum = 1")) {
                FakeJdbc.Result columns = new FakeJdbc.Result(
                        java.util.stream.Stream.concat(java.util.stream.Stream.of(KOREAN_COLUMN),
                                LISTED_UNSAFE_COLUMNS.stream()).toArray(String[]::new));
                return columns;
            }
            if (upper.contains("COUNT(*)")) {
                // 한글 테이블은 행이 있어 테이블 전체 보기가 열 이름으로 SQL을 만드는 데까지 갑니다.
                return new FakeJdbc.Result("C").row(sql.contains(KOREAN_TABLE) ? 1 : 0);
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

    @Test
    void listedButUnsafeTableIsRefusedBeforeAnySql() {
        for (String bad : LISTED_UNSAFE_TABLES) {
            assertEnglish(assertThrows(JavaException.class, () -> module.checkTable(bad), bad).getMessage());
            assertEnglish(assertThrows(JavaException.class, () -> module.getColumnList(bad), bad).getMessage());
            assertNull(node.sqlQuery(bad), bad);
            assertArrayEquals(new String[][] {{"none"}}, node.sqlGenView("21", bad, 1), bad);
            XNodeDBException xe = assertThrows(XNodeDBException.class, () -> node.sqlGenPreview(
                    new String[] {bad + ".ENAME"}, new String[] {bad}, "SELECT X FROM DUAL", 1), bad);
            assertEnglish(xe.message);
            assertEquals(List.of(), fake.touching(bad), "목록에 있지만 안전하지 않은 이름으로 SQL을 실행했습니다: " + bad);
        }
    }

    @Test
    void listedButUnsafeColumnIsRefusedBeforeAnySql() {
        for (String bad : LISTED_UNSAFE_COLUMNS) {
            assertEnglish(assertThrows(JavaException.class, () -> module.checkColumn(KOREAN_TABLE, bad), bad).getMessage());
            XNodeDBException xe = assertThrows(XNodeDBException.class, () -> node.sqlGenPreview(
                    new String[] {KOREAN_TABLE + "." + bad}, new String[] {KOREAN_TABLE}, "SELECT X FROM DUAL", 1), bad);
            assertEnglish(xe.message);
        }
        // 테이블 전체 보기도 메타데이터의 열 이름을 SQL에 넣으므로 같은 규칙을 씁니다.
        assertArrayEquals(new String[][] {{"none"}}, node.sqlGenView("21", KOREAN_TABLE, 1));
        for (String bad : LISTED_UNSAFE_COLUMNS) {
            assertEquals(List.of(), fake.touching(bad), "목록에 있지만 안전하지 않은 열 이름으로 SQL을 실행했습니다: " + bad);
        }
    }

    @Test
    void koreanPlainIdentifierIsAccepted() throws Exception {
        assertDoesNotThrow(() -> module.checkTable(KOREAN_TABLE));
        assertDoesNotThrow(() -> module.checkColumn(KOREAN_TABLE, KOREAN_COLUMN));
        assertEquals(KOREAN_COLUMN, module.getColumnList(KOREAN_TABLE)[0]);
    }

    @Test
    void countQueryKeepsTextExactly() throws Exception {
        // 대문자로 바꾸면 대조한 이름이나 문자열 값이 다른 것이 됩니다.
        module.getRowCount("SELECT EMP.ENAME FROM EMP WHERE EMP.JOB = 'clerk'");
        String sql = fake.last("count(*)").sql;
        assertTrue(sql.contains("'clerk'"), sql);
    }

    private static void assertEnglish(String message) {
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(message), String.valueOf(message));
    }
}
