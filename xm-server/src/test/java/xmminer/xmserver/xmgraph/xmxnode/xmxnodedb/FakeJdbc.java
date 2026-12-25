package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TreeMap;

/**
 * JDK {@link Proxy}로 만든 가짜 JDBC입니다(SPEC-20261223-oracle19c-only D-7).
 *
 * <p>실행한 SQL과 바인딩 값을 순서대로 기록하고, {@link Responder}가 돌려준 결과 집합을 내줍니다.
 * 네트워크와 실제 DB는 쓰지 않습니다. 자격 증명 자리에는 테스트 전용 센티널 문자열만 씁니다.
 */
final class FakeJdbc {

    /** 테스트 전용 센티널 값입니다. 실제 자격 증명이 아닙니다. */
    static final String SENTINEL_ID = "SENTINEL-ID-TEST";
    static final String SENTINEL_PW = "SENTINEL-PW-TEST";
    static final String SENTINEL_URL = "jdbc:oracle:thin:@//SENTINEL-HOST-TEST:1521/SENTINELSVC";

    /** 예전 메타에 저장된 드라이버 이름입니다(D-3: 서버는 이 값을 무시합니다). */
    static final String LEGACY_ORACLE_DRIVER = "oracle.jdbc.driver.OracleDriver";

    /** 결과 집합 하나. 칸 값이 {@link SQLException}이나 {@link RuntimeException}이면 그 칸을 읽을 때 던집니다. */
    static final class Result {
        final String[] labels;
        final List<Object[]> rows = new ArrayList<>();

        Result(String... labels) {
            this.labels = labels;
        }

        Result row(Object... values) {
            rows.add(values);
            return this;
        }

        /** 읽기 실패: 설정하면 next()와 메타데이터의 열 수·열 이름을 읽을 때 이 예외를 던집니다(개정 2판 REQ-5). */
        SQLException readFailure;

        Result failOnRead(SQLException failure) {
            readFailure = failure;
            return this;
        }
    }

    interface Responder {
        Result respond(String sql, List<Object> binds) throws SQLException;
    }

    /** 실행 한 번: SQL 문장과 바인딩 값(1번 자리부터 순서대로, 바인딩이 없으면 빈 목록). */
    static final class Execution {
        final String sql;
        final List<Object> binds;

        Execution(String sql, List<Object> binds) {
            this.sql = sql;
            this.binds = binds;
        }

        @Override
        public String toString() {
            return sql + " " + binds;
        }
    }

    final List<Execution> executions = new ArrayList<>();
    Responder responder = (sql, binds) -> new Result("X");

    /** 받은 접속 요청(URL)입니다. */
    final List<String> connectUrls = new ArrayList<>();
    final List<Properties> connectProps = new ArrayList<>();
    SQLException connectFailure;

    /** {@code Connection.close}를 부른 횟수입니다(SPEC-20261225-rest-db-node REQ-4). */
    final java.util.concurrent.atomic.AtomicInteger closes = new java.util.concurrent.atomic.AtomicInteger();

    /** {@link CXMDBConn#connector}에 넣는 가짜 접속기입니다. 드라이버 클래스를 적재하지 않습니다. */
    CXMDBConn.Connector connector() {
        return new CXMDBConn.Connector() {
            public void loadDriver(String driver) {
            }

            public Connection connect(String url, Properties props) throws SQLException {
                connectUrls.add(url);
                connectProps.add(props);
                if (connectFailure != null) {
                    throw connectFailure;
                }
                return connection();
            }
        };
    }

    /** {@code Statement.cancel}을 부른 횟수와, 부를 때 돌릴 동작입니다(SPEC-20261225-db-server-sql AC-6). */
    final java.util.concurrent.atomic.AtomicInteger cancels = new java.util.concurrent.atomic.AtomicInteger();
    volatile Runnable onCancel = () -> { };

    private void cancel() {
        cancels.incrementAndGet();
        onCancel.run();
    }

    /** 대소문자를 가리지 않고 text가 든 SQL이나 바인딩 값이 있는 실행들입니다. */
    List<Execution> touching(String text) {
        String needle = text.toUpperCase(Locale.ROOT);
        List<Execution> hits = new ArrayList<>();
        for (Execution e : executions) {
            boolean hit = e.sql.toUpperCase(Locale.ROOT).contains(needle);
            for (Object b : e.binds) {
                hit |= String.valueOf(b).toUpperCase(Locale.ROOT).contains(needle);
            }
            if (hit) {
                hits.add(e);
            }
        }
        return hits;
    }

    /** SQL에 text(대소문자 무시)가 든 마지막 실행입니다. 없으면 AssertionError입니다. */
    Execution last(String text) {
        String needle = text.toUpperCase(Locale.ROOT);
        for (int i = executions.size() - 1; i >= 0; i--) {
            if (executions.get(i).sql.toUpperCase(Locale.ROOT).contains(needle)) {
                return executions.get(i);
            }
        }
        throw new AssertionError("'" + text + "'가 든 SQL이 실행되지 않았습니다: " + executions);
    }

    Connection connection() {
        return proxy(Connection.class, (p, m, a) -> {
            switch (m.getName()) {
                case "createStatement":
                    return statement();
                case "prepareStatement":
                    return preparedStatement((String) a[0]);
                case "getCatalog":
                    return null;
                case "getMetaData":
                    return proxy(DatabaseMetaData.class, (p2, m2, a2) -> {
                        if (m2.getName().equals("getDatabaseProductName")) {
                            return "Oracle";
                        }
                        return objectMethod(p2, m2.getName(), a2);
                    });
                case "close":
                    closes.incrementAndGet();
                    return null;
                case "isClosed":
                    return false;
                default:
                    return objectMethod(p, m.getName(), a);
            }
        });
    }

    private Statement statement() {
        return proxy(Statement.class, (p, m, a) -> {
            switch (m.getName()) {
                case "executeQuery":
                    return execute((String) a[0], Collections.emptyList());
                case "execute":
                    execute((String) a[0], Collections.emptyList());
                    return false;
                case "cancel":
                    cancel();
                    return null;
                case "close":
                    return null;
                default:
                    return objectMethod(p, m.getName(), a);
            }
        });
    }

    private PreparedStatement preparedStatement(String sql) {
        TreeMap<Integer, Object> binds = new TreeMap<>();
        return proxy(PreparedStatement.class, (p, m, a) -> {
            switch (m.getName()) {
                case "setString":
                case "setInt":
                case "setLong":
                case "setObject":
                    binds.put((Integer) a[0], a[1]);
                    return null;
                case "clearParameters":
                    binds.clear();
                    return null;
                case "executeQuery":
                    if (a != null && a.length > 0) {
                        throw new SQLException("FakeJdbc: PreparedStatement.executeQuery(String)는 쓰지 않습니다");
                    }
                    return execute(sql, new ArrayList<>(binds.values()));
                case "cancel":
                    cancel();
                    return null;
                case "close":
                    return null;
                default:
                    return objectMethod(p, m.getName(), a);
            }
        });
    }

    private ResultSet execute(String sql, List<Object> binds) throws SQLException {
        executions.add(new Execution(sql, binds));
        Result r = responder.respond(sql, binds);
        return resultSet(r);
    }

    private static ResultSet resultSet(Result r) {
        int[] cursor = {-1};
        boolean[] lastNull = {false};
        return proxy(ResultSet.class, (p, m, a) -> {
            switch (m.getName()) {
                case "next":
                    if (r.readFailure != null) {
                        throw r.readFailure;
                    }
                    cursor[0]++;
                    return cursor[0] < r.rows.size();
                case "getString":
                case "getObject": {
                    Object v = cell(r, cursor[0], a[0]);
                    lastNull[0] = v == null;
                    return v == null ? null : String.valueOf(v);
                }
                case "getInt":
                case "getLong": {
                    Object v = cell(r, cursor[0], a[0]);
                    lastNull[0] = v == null;
                    long n = v == null ? 0 : v instanceof Number ? ((Number) v).longValue() : Long.parseLong(String.valueOf(v));
                    return m.getName().equals("getInt") ? (Object) (int) n : (Object) n;
                }
                case "wasNull":
                    return lastNull[0];
                case "getMetaData":
                    return metaData(r);
                case "close":
                    return null;
                default:
                    return objectMethod(p, m.getName(), a);
            }
        });
    }

    private static Object cell(Result r, int row, Object column) throws SQLException {
        if (row < 0 || row >= r.rows.size()) {
            throw new SQLException("FakeJdbc: 커서가 행 위에 있지 않습니다");
        }
        int index;
        if (column instanceof Integer) {
            index = (Integer) column - 1;
        } else {
            index = -1;
            for (int i = 0; i < r.labels.length; i++) {
                if (r.labels[i].equalsIgnoreCase((String) column)) {
                    index = i;
                }
            }
        }
        Object[] values = r.rows.get(row);
        if (index < 0 || index >= values.length) {
            throw new SQLException("FakeJdbc: 열이 없습니다: " + column);
        }
        Object v = values[index];
        if (v instanceof SQLException) {
            throw (SQLException) v;
        }
        if (v instanceof RuntimeException) {
            throw (RuntimeException) v;
        }
        return v;
    }

    private static ResultSetMetaData metaData(Result r) {
        return proxy(ResultSetMetaData.class, (p, m, a) -> {
            if (r.readFailure != null
                    && (m.getName().equals("getColumnCount") || m.getName().equals("getColumnLabel"))) {
                throw r.readFailure;
            }
            switch (m.getName()) {
                case "getColumnCount":
                    return r.labels.length;
                case "getColumnLabel":
                case "getColumnName":
                    return r.labels[(Integer) a[0] - 1];
                case "getColumnTypeName":
                    return "VARCHAR2";
                case "getColumnType":
                    return Types.VARCHAR;
                case "getColumnDisplaySize":
                    return 20;
                case "isNullable":
                    return ResultSetMetaData.columnNullable;
                default:
                    return objectMethod(p, m.getName(), a);
            }
        });
    }

    private static Object objectMethod(Object proxy, String name, Object[] args) {
        switch (name) {
            case "toString":
                return "FakeJdbc proxy";
            case "hashCode":
                return System.identityHashCode(proxy);
            case "equals":
                return proxy == args[0];
            default:
                throw new UnsupportedOperationException("FakeJdbc: " + name);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(FakeJdbc.class.getClassLoader(), new Class<?>[] {type}, handler);
    }

    /** 표준 출력과 표준 오류를 잠시 가로챕니다. close가 원래 스트림을 되돌립니다. */
    static final class StdCapture implements AutoCloseable {
        private final PrintStream oldOut = System.out;
        private final PrintStream oldErr = System.err;
        private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        StdCapture() {
            PrintStream ps = new PrintStream(buffer, true, StandardCharsets.UTF_8);
            System.setOut(ps);
            System.setErr(ps);
        }

        String text() {
            System.out.flush();
            System.err.flush();
            return buffer.toString(StandardCharsets.UTF_8);
        }

        @Override
        public void close() {
            System.setOut(oldOut);
            System.setErr(oldErr);
        }
    }

    /** 영문 메시지인지: 비어 있지 않고 출력 가능한 ASCII만 있으며 센티널이 없습니다. */
    static boolean isEnglishWithoutSentinel(String message) {
        return message != null && !message.isBlank() && message.chars().allMatch(c -> c >= 0x20 && c <= 0x7E)
                && !message.contains("SENTINEL");
    }
}
