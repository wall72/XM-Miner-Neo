package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.LEGACY_ORACLE_DRIVER;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_ID;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_PW;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_URL;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// SPEC-20261223-oracle19c-only AC-8
// Thin 드라이버가 돌려준 유니코드 값을 DB 문자 집합과 상관없이 그대로 미리보기에 쓰는지 봅니다.
class DBCharsetPassThroughTest {

    static final String NAME = "홍길동";

    private CXMDBConn.Connector previous;

    @BeforeEach
    void remember() {
        previous = CXMDBConn.connector;
    }

    @AfterEach
    void restore() {
        CXMDBConn.connector = previous;
    }

    // FAIL은 문자 집합 질의가 실패하는 경우입니다.
    @ParameterizedTest
    @ValueSource(strings = {"AL32UTF8", "KO16MSWIN949", "FAIL"})
    void previewValueIsNotReconverted(String charset) throws Exception {
        FakeJdbc fake = new FakeJdbc();
        fake.responder = (sql, binds) -> {
            String upper = sql.toUpperCase(Locale.ROOT);
            if (upper.contains("PROPS$")) {
                if (charset.equals("FAIL")) {
                    throw new SQLException("ORA-00942: table or view does not exist", "42000", 942);
                }
                return new FakeJdbc.Result("VALUE$").row(charset);
            }
            if (upper.contains("USER_TABLES") || upper.trim().endsWith("FROM TAB")) {
                return new FakeJdbc.Result("TNAME").row("EMP");
            }
            if (upper.contains("COUNT(*)")) {
                return new FakeJdbc.Result("C").row(1);
            }
            if (upper.contains("FROM EMP")) {
                return new FakeJdbc.Result("ENAME").row(NAME);
            }
            return new FakeJdbc.Result("X");
        };
        CXMDBConn.connector = fake.connector();
        XMBXNodeDB node = new XMBXNodeDB();
        node.dbConnect(LEGACY_ORACLE_DRIVER, SENTINEL_URL, SENTINEL_ID, SENTINEL_PW);
        node.getTableNames();

        String[][] preview = node.sqlQuery("EMP");
        assertNotNull(preview, "미리보기가 실패했습니다");
        assertEquals(NAME, preview[0][0]);
        assertEquals(List.of(), fake.touching("PROPS$"), "문자 집합을 다시 물었습니다");
    }
}
