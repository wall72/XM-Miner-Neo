package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.LEGACY_ORACLE_DRIVER;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_ID;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_PW;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_URL;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DB X노드 테스트가 쓰는 가짜 스키마입니다(SPEC-20261225-db-server-sql).
 *
 * <p>데이터 사전 질의(테이블 목록, 열 목록, 제약 이름이 든 FK 질의)에 답하고, 그 밖의 질의는 행 수({@code COUNT(*)})이거나
 * 데이터 질의로 봅니다.
 */
final class ExtractSchema implements FakeJdbc.Responder {

    final Map<String, String[]> tables = new LinkedHashMap<>();
    /** {제약 이름, 자식 테이블, 자식 열, 부모 테이블, 부모 열} */
    final List<String[]> foreignKeys = new ArrayList<>();
    /**
     * 다른 스키마의 제약을 가리키는 FK입니다. 참조 제약 이름이 이 스키마의 제약 이름과 같으면 사전 질의가 이름만 맞출 때
     * 이 스키마의 테이블(부모 자리)에 붙습니다. 질의가 {@code B.OWNER = C.R_OWNER}를 걸면 나오지 않습니다.
     */
    final List<String[]> otherSchemaKeys = new ArrayList<>();
    FakeJdbc.Result rows = new FakeJdbc.Result("C1");
    /** 행 수 질의가 돌려주는 값입니다. null이면 rows의 행 수입니다. */
    Integer count;
    final FakeJdbc fake = new FakeJdbc();

    ExtractSchema() {
        fake.responder = this;
        table("EMP", "EMPNO", "ENAME", "JOB", "SAL", "DEPTNO", "MGR", "FROM_DATE");
        table("DEPT", "DEPTNO", "DNAME");
        table("BONUS", "ENAME", "COMM");
    }

    ExtractSchema table(String name, String... columns) {
        tables.put(name, columns);
        return this;
    }

    ExtractSchema fk(String constraint, String child, String childColumn, String parent, String parentColumn) {
        foreignKeys.add(new String[] {constraint, child, childColumn, parent, parentColumn});
        return this;
    }

    XMBXNodeDB connect() throws Exception {
        CXMDBConn.connector = fake.connector();
        XMBXNodeDB node = new XMBXNodeDB();
        node.dbConnect(LEGACY_ORACLE_DRIVER, SENTINEL_URL, SENTINEL_ID, SENTINEL_PW);
        node.getTableNames();
        fake.executions.clear();
        return node;
    }

    static boolean isCount(String sql) {
        return sql.toUpperCase(Locale.ROOT).contains("COUNT(*)");
    }

    /** 생성기의 SELECT(또는 그것을 감싼 페이지 질의)입니다. 행 수 질의는 아닙니다. */
    static boolean isData(String sql) {
        return sql.contains("\"C1\"") && !isCount(sql);
    }

    List<String> dataStatements() {
        List<String> hits = new ArrayList<>();
        for (FakeJdbc.Execution e : fake.executions) {
            if (isData(e.sql) || (isCount(e.sql) && e.sql.contains("\""))) {
                hits.add(e.sql);
            }
        }
        return hits;
    }

    @Override
    public FakeJdbc.Result respond(String sql, List<Object> binds) throws SQLException {
        String upper = sql.toUpperCase(Locale.ROOT);
        if (upper.contains("USER_TABLES")) {
            FakeJdbc.Result r = new FakeJdbc.Result("TNAME");
            tables.keySet().forEach(r::row);
            return r;
        }
        if (upper.contains("USER_CONSTRAINTS") && upper.contains("'R'")) {
            FakeJdbc.Result r = new FakeJdbc.Result("CONSTRAINT_NAME", "TABLE_NAME", "COLUMN_NAME", "R_TABLE", "R_COLUMN");
            List<String[]> found = new ArrayList<>(foreignKeys);
            if (!upper.replaceAll("\\s+", " ").contains("B.OWNER = C.R_OWNER")) {
                found.addAll(otherSchemaKeys);
            }
            for (String[] key : found) {
                if (binds.contains(key[1])) {
                    r.row((Object[]) key);
                }
            }
            return r;
        }
        Matcher columns = Pattern.compile("^\\s*select \\* from (\\S+) where rownum = 1$").matcher(sql);
        if (columns.find()) {
            return new FakeJdbc.Result(tables.get(columns.group(1)));
        }
        if (isCount(sql)) {
            return new FakeJdbc.Result("C").row(count != null ? count : rows.rows.size());
        }
        return rows;
    }
}
