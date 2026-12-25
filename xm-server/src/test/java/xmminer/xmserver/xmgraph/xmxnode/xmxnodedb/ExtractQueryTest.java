package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261225-db-server-sql AC-3 (REQ-3, REQ-4)
// 서버가 이름을 큰따옴표로 감싸고 열마다 다른 별칭을 붙인 SELECT 하나를 만들어 표시·미리보기·행 수에 쓰고,
// 거절할 목록은 SQL을 실행하지 않고 영문 예외를 던지는지 봅니다.
class ExtractQueryTest {

    static final String PROJECT = "extractquery";
    static final int ARC = 4;

    @TempDir
    Path home;

    private CXMDBConn.Connector previousConnector;
    private String previousMinerdir;
    private ExtractSchema schema;
    private XMBXNodeDB node;

    @BeforeEach
    void setUp() throws Exception {
        previousConnector = CXMDBConn.connector;
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        Files.createDirectories(home.resolve("xmminer/user").resolve(PROJECT).resolve("meta"));
        Path lib = Files.createDirectories(home.resolve("xmminer/xmlib/xmlibmeta"));
        Files.copy(Path.of(System.getProperty("xm.libmeta.dir"), "datatype.meta"), lib.resolve("datatype.meta"));
        schema = new ExtractSchema().fk("FK_EMP_DEPT", "EMP", "DEPTNO", "DEPT", "DEPTNO");
        node = schema.connect();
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

    private static List<String> aliases(String sql) {
        List<String> found = new ArrayList<>();
        Matcher m = Pattern.compile("AS \"([^\"]+)\"").matcher(sql);
        while (m.find()) {
            found.add(m.group(1));
        }
        return found;
    }

    @Test
    void namesAreQuotedAndSameNamedColumnsGetDifferentAliases() throws Exception {
        String sql = node.getSql(new String[] {"EMP.DEPTNO", "DEPT.DEPTNO", "EMP.ENAME"},
                new String[] {"EMP", "DEPT"});
        assertEquals("SELECT \"EMP\".\"DEPTNO\" AS \"C1\", \"DEPT\".\"DEPTNO\" AS \"C2\", \"EMP\".\"ENAME\" AS \"C3\""
                + " FROM \"EMP\", \"DEPT\" WHERE \"EMP\".\"DEPTNO\" = \"DEPT\".\"DEPTNO\"", sql);
        assertEquals(List.of("C1", "C2", "C3"), aliases(sql));
    }

    @Test
    void previewAndRowCountUseTheDisplayedQuery() throws Exception {
        String[] columns = {"EMP.FROM_DATE", "EMP.ENAME"};
        String[] tables = {"EMP"};
        String sql = node.getSql(columns, tables);
        assertEquals("SELECT \"EMP\".\"FROM_DATE\" AS \"C1\", \"EMP\".\"ENAME\" AS \"C2\" FROM \"EMP\"", sql);

        schema.rows = new FakeJdbc.Result("C1", "C2").row("d1", "a").row("d2", null);
        schema.fake.executions.clear();
        String[][] preview = node.sqlGenPreview(columns, tables, 1);

        assertEquals(2, preview.length);
        assertEquals("d1", preview[0][0]);
        assertEquals("SELECT COUNT(*) FROM \"EMP\"", schema.fake.last("COUNT(*)").sql.trim());
        assertTrue(schema.fake.last("ROWNUM NUM").sql.contains(sql), schema.fake.last("ROWNUM NUM").sql);
    }

    private void assertRefused(String[] columns, String[] tables, String why) {
        schema.fake.executions.clear();
        XNodeDBException shown = assertThrows(XNodeDBException.class, () -> node.getSql(columns, tables), why);
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(shown.message), why + ": " + shown.message);
        assertThrows(XNodeDBException.class, () -> node.sqlGenPreview(columns, tables, 1), why);
        assertThrows(XNodeDBException.class,
                () -> node.MetaDataCreate(columns, tables, new String[] {"VARCHAR2"}, ARC, PROJECT), why);
        assertEquals(List.of(), schema.dataStatements(), why + ": 거절한 목록으로 SQL을 실행했습니다");
    }

    @Test
    void refusedListsRunNoQuery() {
        String[] emp = {"EMP"};
        String[] ename = {"EMP.ENAME"};
        assertRefused(new String[0], emp, "빈 열 목록");
        assertRefused(ename, new String[0], "빈 테이블 목록");
        assertRefused(null, emp, "열 목록 null");
        assertRefused(ename, null, "테이블 목록 null");
        assertRefused(new String[] {"emp.ENAME"}, new String[] {"emp"}, "소문자 테이블");
        assertRefused(new String[] {"EMP.ename"}, emp, "소문자 열");
        assertRefused(new String[] {"EMP.ENAME\" FROM DUAL --"}, emp, "따옴표가 든 열");
        assertRefused(new String[] {"NOPE.ENAME"}, new String[] {"NOPE"}, "목록에 없는 테이블");
        assertRefused(new String[] {"EMP.NOPE"}, emp, "목록에 없는 열");
        assertRefused(new String[] {"DEPT.DNAME"}, emp, "테이블 목록 밖의 열");
        assertRefused(new String[] {"ENAME"}, emp, "테이블 이름이 없는 열");
    }

    private Path arcMeta() {
        return home.resolve("xmminer/user").resolve(PROJECT).resolve("meta/arc" + ARC + ".meta");
    }

    @Test
    void metaDataCreateWritesTheRowCountOfTheGeneratedQuery() throws Exception {
        schema.count = 7;
        node.MetaDataCreate(new String[] {"EMP.ENAME", "EMP.SAL"}, new String[] {"EMP"},
                new String[] {"VARCHAR2", "NUMBER"}, ARC, PROJECT);
        assertTrue(Files.exists(arcMeta()), "arc 메타가 없습니다");
        String meta = Files.readString(arcMeta(), StandardCharsets.UTF_8);
        assertTrue(meta.contains("[NUMBER_OF_ROWS]7"), meta);
        assertTrue(meta.contains("[COLUMN_LIST]EMP.ENAME^EMP.SAL"), meta);
        assertTrue(meta.contains("[EMP.SAL]REAL^"), meta);
        assertEquals("SELECT COUNT(*) FROM \"EMP\"", schema.fake.last("COUNT(*)").sql.trim());
    }

    @Test
    void unsupportedColumnTypeFailsWithoutWritingTheArcMeta() {
        XNodeDBException e = assertThrows(XNodeDBException.class, () -> node.MetaDataCreate(
                new String[] {"EMP.ENAME"}, new String[] {"EMP"}, new String[] {"XMLTYPE"}, ARC, PROJECT));
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(e.message), e.message);
        assertFalse(Files.exists(arcMeta()), "arc 메타를 썼습니다");
    }

    @Test
    void rowCountFailureFailsMetaDataCreateWithoutWritingTheArcMeta() throws Exception {
        schema.fake.responder = (sql, binds) -> {
            if (ExtractSchema.isCount(sql)) {
                throw new SQLException("SENTINEL", "42000", 942);
            }
            return schema.respond(sql, binds);
        };
        XNodeDBException e = assertThrows(XNodeDBException.class, () -> node.MetaDataCreate(
                new String[] {"EMP.ENAME"}, new String[] {"EMP"}, new String[] {"VARCHAR2"}, ARC, PROJECT));
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(e.message), e.message);
        assertFalse(Files.exists(arcMeta()), "arc 메타를 썼습니다");
    }

    @Test
    void metaDataWriteFailureFailsMetaDataCreate() throws Exception {
        Files.createDirectories(arcMeta());
        XNodeDBException e = assertThrows(XNodeDBException.class, () -> node.MetaDataCreate(
                new String[] {"EMP.ENAME"}, new String[] {"EMP"}, new String[] {"VARCHAR2"}, ARC, PROJECT));
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(e.message), e.message);
    }
}
