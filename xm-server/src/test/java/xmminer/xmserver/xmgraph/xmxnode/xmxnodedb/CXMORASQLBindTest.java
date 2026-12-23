package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

// SPEC-20261223-oracle19c-only AC-6
// 데이터 사전 질의가 테이블·제약 이름과 행 번호를 ? 바인딩으로 넘기고, 테이블 목록은 USER_TABLES·USER_VIEWS에서 읽는지 봅니다.
class CXMORASQLBindTest {

    private CXMDBConn.Connector previous;
    private FakeJdbc fake;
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
            if (upper.contains("WHERE ROWNUM = 1") && upper.contains("FROM EMP")) {
                return new FakeJdbc.Result("ENAME", "JOB");
            }
            return new FakeJdbc.Result("X");
        };
        CXMDBConn.connector = fake.connector();
        CXMDBConn cdc = new CXMDBConn();
        cdc.dbConnect(LEGACY_ORACLE_DRIVER, SENTINEL_URL, SENTINEL_ID, SENTINEL_PW);
        module = new CXMDataDBModule(cdc, cdc.getDBName());
        fake.executions.clear();
    }

    @AfterEach
    void restore() {
        CXMDBConn.connector = previous;
    }

    @Test
    void tableListReadsUserTablesAndUserViews() throws Exception {
        assertArrayEquals(new String[] {"DEPT", "EMP"}, module.getTableNames());
        String sql = fake.executions.get(fake.executions.size() - 1).sql.toUpperCase(Locale.ROOT);
        assertTrue(sql.contains("USER_TABLES"), sql);
        assertTrue(sql.contains("USER_VIEWS"), sql);
    }

    @Test
    void foreignKeyQueryBindsTableName() throws Exception {
        module.ora_getFKTable("EMP");
        assertBoundName(fake.last("USER_CONSTRAINTS"), "EMP");
    }

    @Test
    void primaryKeyQueryBindsTableName() throws Exception {
        module.ora_getPKColumn("EMP");
        assertBoundName(fake.last("USER_CONSTRAINTS"), "EMP");
    }

    @Test
    void pagingQueryBindsRowNumbers() throws Exception {
        // 21번째 행부터 20개: num > 20 and num < 41
        module.ora_sqlGenSection(new String[] {"EMP.ENAME"}, new String[] {"EMP"}, "SELECT EMP.ENAME FROM EMP", 21, 100);
        FakeJdbc.Execution e = fake.last("ROWNUM NUM");
        assertTrue(e.sql.contains("?"), e.sql);
        assertFalse(e.sql.contains("20") || e.sql.contains("41"), "행 번호가 SQL에 들어 있습니다: " + e.sql);
        assertEquals(List.of(20, 41), e.binds);
    }

    @Test
    void fullTableViewBindsRowNumbers() throws Exception {
        // 개정 2판: 테이블 전체 보기(ora_sqlGenSection(테이블, ...))도 21번째 행부터 20개를 바인딩으로 넘깁니다.
        module.ora_sqlGenSection("EMP", 21, 100);
        FakeJdbc.Execution e = fake.last("ROWNUM NUM");
        assertTrue(e.sql.contains("?"), e.sql);
        assertFalse(e.sql.contains("20") || e.sql.contains("41"), "행 번호가 SQL에 들어 있습니다: " + e.sql);
        assertEquals(List.of(20, 41), e.binds);
    }

    private static void assertBoundName(FakeJdbc.Execution e, String name) {
        assertTrue(e.sql.contains("?"), e.sql);
        assertFalse(e.sql.contains(name), "이름이 SQL에 들어 있습니다: " + e.sql);
        assertEquals(List.of(name), e.binds);
    }
}
