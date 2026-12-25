package xmminer.xmclient.rest;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 내장 서버의 DB X노드가 쓰는 가짜 JDBC입니다(SPEC-20261225-rest-db-node AC-3, AC-5, AC-8).
 * 서버의 package-private 접속기 자리에 리플렉션으로 넣고 close가 되돌립니다. 네트워크와 실제 DB는 쓰지 않습니다.
 * 테이블은 EMP(EMPNO, ENAME, SAL) 하나이고 데이터 질의는 늘 같은 세 열 두 행입니다.
 */
public final class FakeClientJdbc implements AutoCloseable {

    private static final String[] COLUMNS = {"EMPNO", "ENAME", "SAL"};
    private static final String[][] ROWS = {{"KIM", "CLERK", "100"}, {"LEE", "SALES", "200"}};

    /** 받은 접속 URL입니다. */
    public final List<String> connects = new CopyOnWriteArrayList<>();
    /** 설정하면 접속이 이 예외를 던집니다. */
    public volatile SQLException connectFailure;

    private final Field field;
    private final Object previous;

    public FakeClientJdbc() {
        try {
            field = Class.forName("xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.CXMDBConn")
                    .getDeclaredField("connector");
            field.setAccessible(true);
            previous = field.get(null);
            field.set(null, proxy(field.getType(), (p, m, a) -> {
                if (m.getName().equals("connect")) {
                    connects.add((String) a[0]);
                    if (connectFailure != null) {
                        throw connectFailure;
                    }
                    return connection();
                }
                return objectMethod(p, m.getName(), a);
            }));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        try {
            field.set(null, previous);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Connection connection() {
        return proxy(Connection.class, (p, m, a) -> switch (m.getName()) {
            case "createStatement" -> statement(null);
            case "prepareStatement" -> statement((String) a[0]);
            case "close" -> null;
            default -> objectMethod(p, m.getName(), a);
        });
    }

    private static Object statement(String prepared) {
        Class<?> type = prepared == null ? Statement.class : PreparedStatement.class;
        return proxy(type, (p, m, a) -> switch (m.getName()) {
            case "executeQuery" -> execute(prepared == null ? (String) a[0] : prepared);
            case "setObject", "setString", "setInt", "close", "cancel" -> null;
            default -> objectMethod(p, m.getName(), a);
        });
    }

    private static ResultSet execute(String sql) {
        String upper = sql.toUpperCase(java.util.Locale.ROOT);
        if (upper.contains("USER_TABLES")) {
            return result(new String[] {"TNAME"}, new String[][] {{"EMP"}});
        }
        if (upper.contains("USER_CONSTRAINTS")) {
            return result(new String[] {"C1"}, new String[0][]);
        }
        Matcher columns = Pattern.compile("^\\s*select \\* from (\\S+) where rownum = 1$").matcher(sql);
        if (columns.find()) {
            return result(COLUMNS, new String[0][]);
        }
        if (upper.contains("COUNT(*)")) {
            return result(new String[] {"C"}, new String[][] {{String.valueOf(ROWS.length)}});
        }
        return result(new String[] {"C1", "C2", "C3"}, ROWS);
    }

    private static ResultSet result(String[] labels, String[][] rows) {
        int[] cursor = {-1};
        return proxy(ResultSet.class, (p, m, a) -> switch (m.getName()) {
            case "next" -> ++cursor[0] < rows.length;
            // 이름으로 읽는 것은 한 열짜리 테이블 목록뿐입니다.
            case "getString" -> rows[cursor[0]][a[0] instanceof Integer i ? i - 1 : 0];
            case "getInt" -> Integer.parseInt(rows[cursor[0]][a[0] instanceof Integer i ? i - 1 : 0]);
            case "getMetaData" -> metaData(labels);
            case "close" -> null;
            default -> objectMethod(p, m.getName(), a);
        });
    }

    private static ResultSetMetaData metaData(String[] labels) {
        return proxy(ResultSetMetaData.class, (p, m, a) -> switch (m.getName()) {
            case "getColumnCount" -> labels.length;
            case "getColumnLabel", "getColumnName" -> labels[(Integer) a[0] - 1];
            case "getColumnTypeName" -> "VARCHAR2";
            case "getColumnDisplaySize" -> 20;
            case "isNullable" -> ResultSetMetaData.columnNullable;
            default -> objectMethod(p, m.getName(), a);
        });
    }

    private static Object objectMethod(Object proxy, String name, Object[] args) {
        return switch (name) {
            case "toString" -> "FakeClientJdbc proxy";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> throw new UnsupportedOperationException("FakeClientJdbc: " + name);
        };
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
    }
}
