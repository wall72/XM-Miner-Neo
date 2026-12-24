package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.CalOptionRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.QueryArrayRequest;
import xmminer.xmapi.ReadStatusRequest;
import xmminer.xmapi.StringArrayValue;

// SPEC-20261224-rest-dnode-query AC-2 (REQ-5, REQ-6)
// 값의 형태와 범위. 거절하면 레거시를 부르지 않고 메타가 그대로입니다.
class QueryNodeValidationTest extends QueryNodeTestBase {

    private final RecordingColumnSelect columnSelect = new RecordingColumnSelect();
    private final RecordingCalculate calculate = new RecordingCalculate();
    private final RecordingDataQuery dataQuery = new RecordingDataQuery();
    private String c;
    private String a;
    private String q;

    @BeforeEach
    void openHandles() throws IOException {
        TestLegacyFactory.columnSelects = () -> columnSelect;
        TestLegacyFactory.calculates = () -> calculate;
        TestLegacyFactory.dataQueries = () -> dataQuery;
        Files.writeString(metaDir().resolve("arc1.meta"), "[NUMBER_OF_ROWS]3\n");
        c = open(ApiPaths.COLUMNSELECTS);
        a = open(ApiPaths.CALCULATES);
        q = open(ApiPaths.DATAQUERIES);
    }

    private void assertRejected(String kind, String handle, String method, Object body) throws IOException {
        int before = columnSelect.calls.get() + calculate.calls.get() + dataQuery.calls.get();
        String meta = Files.readString(metaDir().resolve("arc1.meta"));
        RawHttp.Response r = post(path(kind, handle, method), body);
        assertEquals(400, r.status(), method + " " + body + " " + r.body());
        assertEquals(ErrorCodes.BAD_REQUEST, r.error().code());
        assertEquals(before, columnSelect.calls.get() + calculate.calls.get() + dataQuery.calls.get(), method);
        assertEquals(meta, Files.readString(metaDir().resolve("arc1.meta")));
    }

    private void assertAccepted(String kind, String handle, String method, Object body) throws IOException {
        RawHttp.Response r = post(path(kind, handle, method), body);
        assertEquals(true, r.status() == 200 || r.status() == 204, method + " " + r.status() + " " + r.body());
    }

    private static String[] names(int count) {
        return IntStream.range(0, count).mapToObj(i -> "c" + i).toArray(String[]::new);
    }

    private static List<StringArrayValue> badColumnLists() {
        List<StringArrayValue> bad = new ArrayList<>();
        bad.add(new StringArrayValue(new String[] {"a\nb"}));
        bad.add(new StringArrayValue(new String[] {"a\u0000b"}));
        bad.add(new StringArrayValue(new String[] {"a]b"}));
        bad.add(new StringArrayValue(new String[] {"a", "a"}));
        bad.add(new StringArrayValue(new String[] {"a", null}));
        bad.add(new StringArrayValue(null));
        bad.add(new StringArrayValue(names(10_001)));
        return bad;
    }

    @Test
    void columnNameListsAreChecked() throws IOException {
        for (StringArrayValue bad : badColumnLists()) {
            assertRejected(ApiPaths.COLUMNSELECTS, c, ApiPaths.NEW_COLUMN_LIST, bad);
            assertRejected(ApiPaths.CALCULATES, a, ApiPaths.CAL_COLUMN_LIST, bad);
        }
        for (String[] good : new String[][] {{}, {"\"a\"", "b["}, names(10_000)}) {
            assertAccepted(ApiPaths.COLUMNSELECTS, c, ApiPaths.NEW_COLUMN_LIST, new StringArrayValue(good));
            assertAccepted(ApiPaths.CALCULATES, a, ApiPaths.CAL_COLUMN_LIST, new StringArrayValue(good));
        }
    }

    @Test
    void columnTypesMustMatchTheColumnCount() throws IOException {
        assertRejected(ApiPaths.CALCULATES, a, ApiPaths.CAL_COLUMN_TYPE, new StringArrayValue(new String[] {}));
        assertAccepted(ApiPaths.CALCULATES, a, ApiPaths.CAL_COLUMN_LIST, new StringArrayValue(new String[] {"a", "b"}));
        assertRejected(ApiPaths.CALCULATES, a, ApiPaths.CAL_COLUMN_TYPE, new StringArrayValue(new String[] {"REAL"}));
        assertRejected(ApiPaths.CALCULATES, a, ApiPaths.CAL_COLUMN_TYPE,
                new StringArrayValue(new String[] {"REAL", "REAL", "REAL"}));
        assertRejected(ApiPaths.CALCULATES, a, ApiPaths.CAL_COLUMN_TYPE,
                new StringArrayValue(new String[] {"REAL", null}));
        assertRejected(ApiPaths.CALCULATES, a, ApiPaths.CAL_COLUMN_TYPE, new StringArrayValue(null));
        assertAccepted(ApiPaths.CALCULATES, a, ApiPaths.CAL_COLUMN_TYPE,
                new StringArrayValue(new String[] {"REAL", "STRING"}));
    }

    @Test
    void calculateOptionsAreFiveFlags() throws IOException {
        for (int[] bad : new int[][] {{1, 0, 0, 0}, {1, 0, 0, 0, 0, 0}, {2, 0, 0, 0, 0}, {0, 0, 0, 0, -1}, null}) {
            assertRejected(ApiPaths.CALCULATES, a, ApiPaths.CAL_OPTION_LIST, new CalOptionRequest("a", bad));
        }
        for (String bad : new String[] {"a\nb", "a]b", null}) {
            assertRejected(ApiPaths.CALCULATES, a, ApiPaths.CAL_OPTION_LIST,
                    new CalOptionRequest(bad, new int[] {1, 0, 1, 0, 1}));
        }
        assertAccepted(ApiPaths.CALCULATES, a, ApiPaths.CAL_OPTION_LIST,
                new CalOptionRequest("a", new int[] {1, 0, 1, 0, 1}));
    }

    private static QueryArrayRequest query(String[] parse, int[] index, String[] opt, String[] ser) {
        return new QueryArrayRequest(parse, index, opt, ser);
    }

    private static QueryArrayRequest one(String parse, int index, String opt, String ser) {
        return query(new String[] {parse}, new int[] {index}, new String[] {opt}, new String[] {ser});
    }

    @Test
    void queryArraysAreChecked() throws IOException {
        String method = ApiPaths.QUERY_ARRAY;
        // 열 수를 아직 모르는 핸들
        assertRejected(ApiPaths.DATAQUERIES, q, method, one("3C0<1", 0, " ", "1"));
        assertEquals(0, value(post(path(ApiPaths.DATAQUERIES, q, ApiPaths.FILE_STATUS), nextStatus())));
        String[] two = {" ", " "};
        String[] single = {" "};
        assertRejected(ApiPaths.DATAQUERIES, q, method, query(two, new int[] {0}, single, single));
        assertRejected(ApiPaths.DATAQUERIES, q, method, query(single, new int[] {0, 1}, single, single));
        assertRejected(ApiPaths.DATAQUERIES, q, method, query(single, new int[] {0}, two, single));
        assertRejected(ApiPaths.DATAQUERIES, q, method, query(single, new int[] {0}, single, two));
        assertRejected(ApiPaths.DATAQUERIES, q, method, query(null, new int[] {}, new String[0], new String[0]));
        assertRejected(ApiPaths.DATAQUERIES, q, method, query(new String[0], null, new String[0], new String[0]));
        assertRejected(ApiPaths.DATAQUERIES, q, method, query(new String[0], new int[] {}, null, new String[0]));
        assertRejected(ApiPaths.DATAQUERIES, q, method, query(new String[0], new int[] {}, new String[0], null));
        String[] three = {" ", " ", " "};
        assertRejected(ApiPaths.DATAQUERIES, q, method, query(three, new int[] {0, 1, 0}, three, three));
        assertRejected(ApiPaths.DATAQUERIES, q, method, one("3C0<1", -1, " ", "1"));
        assertRejected(ApiPaths.DATAQUERIES, q, method, one("3C0<1", 2, " ", "1"));
        String long1025 = "x".repeat(1025);
        assertRejected(ApiPaths.DATAQUERIES, q, method, one(long1025, 0, " ", "1"));
        assertRejected(ApiPaths.DATAQUERIES, q, method, one("3C0<1", 0, long1025, "1"));
        assertRejected(ApiPaths.DATAQUERIES, q, method, one("3C0<1", 0, " ", long1025));
        assertAccepted(ApiPaths.DATAQUERIES, q, method, one("x".repeat(1024), 1, " ", "1"));
        // 조건 0개 질의와, 같은 열을 두 번 넣으면 생기는 빈 자리(null)는 그대로 넘깁니다.
        assertAccepted(ApiPaths.DATAQUERIES, q, method,
                query(new String[0], new int[0], new String[0], new String[0]));
        assertAccepted(ApiPaths.DATAQUERIES, q, method, query(new String[] {"3C0<1", null}, new int[] {0, 0},
                new String[] {" ", null}, new String[] {"2", null}));
    }

    @Test
    void stateNumbersAreChecked() throws IOException {
        for (int[] bad : new int[][] {{-1, 1}, {4, 1}, {0, 0}, {0, 4}}) {
            assertRejected(ApiPaths.DATAQUERIES, q, ApiPaths.READ_STATUS, new ReadStatusRequest(bad[0], bad[1]));
        }
        for (int bad : new int[] {-1, 2}) {
            assertRejected(ApiPaths.DATAQUERIES, q, ApiPaths.TRANS_STATUS, new IntValue(bad));
        }
        for (int bad : new int[] {-1, 4}) {
            assertRejected(ApiPaths.DATAQUERIES, q, ApiPaths.FILTER_VALUE_READ_STATUS, new IntValue(bad));
        }
        for (String bad : new String[] {"a\nb", "a]b", null}) {
            assertRejected(ApiPaths.DATAQUERIES, q, ApiPaths.FILTER_VALUE_QUERY_INIT, new NameRequest(bad));
        }
        for (int status = 0; status <= 3; status++) {
            assertAccepted(ApiPaths.DATAQUERIES, q, ApiPaths.READ_STATUS, new ReadStatusRequest(status, 1 + status % 3));
            assertAccepted(ApiPaths.DATAQUERIES, q, ApiPaths.FILTER_VALUE_READ_STATUS, new IntValue(status));
        }
        assertAccepted(ApiPaths.DATAQUERIES, q, ApiPaths.TRANS_STATUS, new IntValue(0));
        assertAccepted(ApiPaths.DATAQUERIES, q, ApiPaths.TRANS_STATUS, new IntValue(1));
        assertAccepted(ApiPaths.DATAQUERIES, q, ApiPaths.FILTER_VALUE_QUERY_INIT, new NameRequest("\"a\""));
        assertAccepted(ApiPaths.DATAQUERIES, q, ApiPaths.NEW_ROW_SET, new BooleanValue(true));
    }
}
