package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * REST 테스트(다른 패키지)가 쓰는 가짜 DB입니다(SPEC-20261225-rest-db-node AC-2~AC-6). {@link FakeJdbc}와
 * {@link ExtractSchema}를 접속기에 넣고, close가 원래 접속기를 되돌립니다. 네트워크와 실제 DB는 쓰지 않습니다.
 */
public final class FakeDb implements AutoCloseable {

    private final CXMDBConn.Connector previous = CXMDBConn.connector;
    private final ExtractSchema schema = new ExtractSchema();
    private final List<String> sqls = new CopyOnWriteArrayList<>();
    private volatile Predicate<String> failing = sql -> false;
    private volatile SQLException failure;
    private volatile Predicate<String> blocking = sql -> false;

    /** 접속이 던질 런타임 예외입니다. 드라이버가 SQLException이 아닌 예외를 내는 경우입니다. */
    public volatile RuntimeException connectError;
    /** 막은 질의가 시작됐습니다. */
    public volatile CountDownLatch blocked = new CountDownLatch(1);
    /** 막은 질의를 놓습니다. Statement.cancel도 놓습니다. */
    public volatile CountDownLatch release = new CountDownLatch(1);

    public FakeDb() {
        CXMDBConn.Connector fake = schema.fake.connector();
        CXMDBConn.connector = (url, props) -> {
            if (connectError != null) {
                throw connectError;
            }
            return fake.connect(url, props);
        };
        schema.fake.onCancel = () -> release.countDown();
        schema.fake.responder = (sql, binds) -> {
            sqls.add(sql);
            if (blocking.test(sql)) {
                blocked.countDown();
                try {
                    release.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                if (schema.fake.cancels.get() > 0) {
                    throw new SQLException("ORA-01013", "72000", 1013);
                }
            }
            if (failing.test(sql)) {
                throw failure;
            }
            return schema.respond(sql, binds);
        };
        rows(new Object[] {"KIM", "CLERK", "100"}, new Object[] {"LEE", "SALES", "200"});
    }

    /** 데이터 질의가 돌려줄 행(C1, C2, C3)입니다. */
    public void rows(Object[]... rows) {
        FakeJdbc.Result r = new FakeJdbc.Result("C1", "C2", "C3");
        for (Object[] row : rows) {
            r.row(row);
        }
        schema.rows = r;
    }

    public int connects() {
        return schema.fake.connectUrls.size();
    }

    public List<String> urls() {
        return schema.fake.connectUrls;
    }

    public List<Properties> properties() {
        return schema.fake.connectProps;
    }

    /** 닫은 접속 수입니다. */
    public int closes() {
        return schema.fake.closes.get();
    }

    public int cancels() {
        return schema.fake.cancels.get();
    }

    public void failConnect(SQLException e) {
        schema.fake.connectFailure = e;
    }

    public void failQueries(Predicate<String> sql, SQLException e) {
        failure = e;
        failing = sql;
    }

    /** match인 질의를 release까지 막습니다. */
    public void block(Predicate<String> match) {
        blocked = new CountDownLatch(1);
        release = new CountDownLatch(1);
        blocking = match;
    }

    public void unblock() {
        blocking = sql -> false;
        release.countDown();
    }

    public List<String> sqls() {
        return new ArrayList<>(sqls);
    }

    public void clearSqls() {
        sqls.clear();
    }

    /** 생성기의 SELECT(페이지 질의 포함)인지 봅니다. */
    public static boolean isData(String sql) {
        return ExtractSchema.isData(sql);
    }

    public static boolean isCount(String sql) {
        return ExtractSchema.isCount(sql);
    }

    @Override
    public void close() {
        release.countDown();
        CXMDBConn.connector = previous;
    }
}
