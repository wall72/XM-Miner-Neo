package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// SPEC-20261225-db-server-sql AC-4 (REQ-5, REQ-6)
// 선택 순서와 무관하게 선택 테이블 사이 FK의 모든 열 쌍으로 잇고, 자기 참조는 빼며,
// 이어지지 않거나 두 테이블 사이 FK가 여럿이면 거절하는지 봅니다.
class ExtractJoinTest {

    private CXMDBConn.Connector previous;
    private ExtractSchema schema;
    private XMBXNodeDB node;

    @BeforeEach
    void setUp() throws Exception {
        previous = CXMDBConn.connector;
        schema = new ExtractSchema();
        schema.table("PROJ", "PNO", "DEPTNO", "LOC").table("WORK", "ENO", "PNO", "LOC");
        node = schema.connect();
    }

    @AfterEach
    void restore() {
        CXMDBConn.connector = previous;
    }

    private String where(String... tables) throws Exception {
        String[] columns = new String[tables.length];
        for (int i = 0; i < tables.length; i++) {
            columns[i] = tables[i] + "." + schema.tables.get(tables[i])[0];
        }
        String sql = node.getSql(columns, tables);
        int at = sql.indexOf(" WHERE ");
        return at < 0 ? "" : sql.substring(at + 7);
    }

    @Test
    void theJoinDoesNotDependOnTheSelectionOrder() throws Exception {
        schema.fk("FK_EMP_DEPT", "EMP", "DEPTNO", "DEPT", "DEPTNO");
        String expected = "\"EMP\".\"DEPTNO\" = \"DEPT\".\"DEPTNO\"";
        assertEquals(expected, where("EMP", "DEPT"));
        assertEquals(expected, where("DEPT", "EMP"));
    }

    @Test
    void everyColumnPairOfACompositeKeyIsJoined() throws Exception {
        schema.fk("FK_WORK_PROJ", "WORK", "PNO", "PROJ", "PNO").fk("FK_WORK_PROJ", "WORK", "LOC", "PROJ", "LOC");
        assertEquals("\"WORK\".\"PNO\" = \"PROJ\".\"PNO\" AND \"WORK\".\"LOC\" = \"PROJ\".\"LOC\"",
                where("PROJ", "WORK"));
    }

    @Test
    void aSelfReferenceIsNotAJoinCondition() throws Exception {
        schema.fk("FK_MGR", "EMP", "MGR", "EMP", "EMPNO");
        assertEquals("", where("EMP"));
        schema.fk("FK_EMP_DEPT", "EMP", "DEPTNO", "DEPT", "DEPTNO");
        assertEquals("\"EMP\".\"DEPTNO\" = \"DEPT\".\"DEPTNO\"", where("EMP", "DEPT"));
    }

    @Test
    void aChainIsJoinedInAnyOrderAndKeysToUnselectedTablesAreIgnored() throws Exception {
        schema.fk("FK_EMP_DEPT", "EMP", "DEPTNO", "DEPT", "DEPTNO")
                .fk("FK_PROJ_DEPT", "PROJ", "DEPTNO", "DEPT", "DEPTNO")
                .fk("FK_EMP_BONUS", "EMP", "ENAME", "BONUS", "ENAME");
        String expected = "\"EMP\".\"DEPTNO\" = \"DEPT\".\"DEPTNO\" AND \"PROJ\".\"DEPTNO\" = \"DEPT\".\"DEPTNO\"";
        assertEquals(expected, where("EMP", "PROJ", "DEPT"));
        assertEquals(expected, where("PROJ", "DEPT", "EMP"));
    }

    private void assertRefused(String why, String... tables) {
        XNodeDBException e = assertThrows(XNodeDBException.class, () -> where(tables), why);
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(e.message), why + ": " + e.message);
        assertEquals(List.of(), schema.dataStatements(), why + ": 거절한 조합으로 SQL을 실행했습니다");
    }

    @Test
    void unconnectedTablesAreRefused() {
        assertRefused("FK 없음", "EMP", "BONUS");
        schema.fk("FK_EMP_DEPT", "EMP", "DEPTNO", "DEPT", "DEPTNO");
        // 뒤에 선택한 테이블에 FK가 없어도 앞의 조인 조건을 지우고 곱집합을 내지 않습니다.
        assertRefused("일부만 이어짐", "EMP", "DEPT", "BONUS");
        schema.fk("FK_WORK_PROJ", "WORK", "PNO", "PROJ", "PNO");
        assertRefused("두 덩어리", "EMP", "DEPT", "WORK", "PROJ");
    }

    // 다른 스키마를 가리키는 FK는 이 스키마에 같은 이름의 제약이 있어도 조인 조건이 아닙니다.
    @Test
    void aKeyToAnotherSchemaIsNotAJoinCondition() throws Exception {
        schema.otherSchemaKeys.add(new String[] {"FK_EMP_OTHER", "EMP", "DEPTNO", "DEPT", "DEPTNO"});
        assertRefused("다른 스키마의 FK만 있음", "EMP", "DEPT");
        schema.fk("FK_EMP_DEPT", "EMP", "DEPTNO", "DEPT", "DEPTNO");
        assertEquals("\"EMP\".\"DEPTNO\" = \"DEPT\".\"DEPTNO\"", where("EMP", "DEPT"));
    }

    @Test
    void twoKeysBetweenTheSameTablesAreRefused() {
        schema.fk("FK_BILL", "EMP", "DEPTNO", "DEPT", "DEPTNO").fk("FK_SHIP", "EMP", "MGR", "DEPT", "DEPTNO");
        assertRefused("같은 방향 둘", "EMP", "DEPT");
        schema.foreignKeys.clear();
        schema.fk("FK_EMP_DEPT", "EMP", "DEPTNO", "DEPT", "DEPTNO").fk("FK_DEPT_EMP", "DEPT", "DNAME", "EMP", "ENAME");
        assertRefused("서로 가리키는 둘", "DEPT", "EMP");
    }
}
