package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDNodeQueryTextParsing;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;

// SPEC-20261224-rest-dnode-query AC-5 (REQ-1, REQ-11, REQ-12)
// 같은 샘플을 추출한 프로젝트 둘에서 같은 시나리오를 같은 프로세스 안 레거시 객체(prjA)와 REST 프록시(prjB)로 돌려
// 반환 값과 프로젝트의 모든 파일을 비교합니다.
class RemoteQueryNodeEquivalenceTest {

    private static final Map<String, String> TYPES = Map.of("\"Col001\"", "INTEGER", "\"Col003\"", "INTEGER",
            "\"Col005\"", "INTEGER", "\"Col011\"", "INTEGER");

    private static final String AGE = "\"Col001\"";
    private static final String JOB = "\"Col002\"";

    private FakeQueryNodeServer fake;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
    }

    private static void startEmbedded() {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    // 두 클래스는 메서드 이름과 시그니처가 같으므로 이름과 인자 수로 부릅니다(테스트 전용).
    private static Object call(Object target, String name, Object... args) {
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                try {
                    return m.invoke(target, args);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                } catch (InvocationTargetException e) {
                    throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
                }
            }
        }
        throw new IllegalArgumentException("no method " + name + "/" + args.length);
    }

    private static String show(Object value) {
        return value instanceof Object[] array ? Arrays.deepToString(array) : String.valueOf(value);
    }

    private static void add(List<String> dump, Object target, String name, Object... args) {
        dump.add(name + " " + show(call(target, name, args)));
    }

    private static void getters(List<String> dump, Object target) {
        for (String name : new String[] {"getColumnList", "getColumnType", "getAverageValue", "getMaxValue",
                "getMinValue", "getMaxFreqValue", "getMissPercent"}) {
            add(dump, target, name);
        }
    }

    private static List<String> columnSelect(Object t, String project) {
        List<String> d = new ArrayList<>();
        add(d, t, "setFileStatus", project, "arc1", "arc2");
        getters(d, t);
        add(d, t, "getCalDialogOpen");
        call(t, "setNewColumnList", (Object) new String[] {JOB, AGE, "\"Col005\""});
        call(t, "close");
        return d;
    }

    private static List<String> calculate(Object t, String project) {
        List<String> d = new ArrayList<>();
        call(t, "setFileStatus", project, "arc1");
        call(t, "setCalColumnList", (Object) new String[] {AGE, JOB});
        call(t, "setCalColumnType", (Object) new String[] {"INTEGER", "STRING"});
        // 프록시는 값을 보내므로 열마다 다른 배열을 씁니다.
        call(t, "setCalOptionList", AGE, new int[] {1, 1, 1, 0, 1});
        call(t, "setCalOptionList", JOB, new int[] {0, 0, 0, 1, 1});
        add(d, t, "GetPBMin");
        add(d, t, "GetPBMax");
        add(d, t, "Run");
        add(d, t, "IsRunning");
        add(d, t, "GetPBValue");
        add(d, t, "getResultValue", AGE);
        add(d, t, "getResultValue", JOB);
        add(d, t, "getResultValue", "\"Col003\"");
        call(t, "close");
        return d;
    }

    // 대화상자처럼 파서로 조건 배열을 만듭니다: Col001 < 40.
    private static void query(Object t, int columns) {
        XMDNodeQueryTextParsing parsing = new XMDNodeQueryTextParsing();
        parsing.setInitStatus(columns);
        parsing.setSelectedColumnStatus(AGE, 0);
        parsing.getTextArea("40", "", "", "C");
        parsing.setValidArray();
        call(t, "setQueryArray", parsing.getValidParse(), parsing.getValidIndex(), parsing.getValidOpt(),
                parsing.getValidSer());
    }

    private static void page(List<String> d, Object t, int option) {
        // 처음, 다음, 이전, 끝
        for (int status : new int[] {0, 2, 1, 3}) {
            call(t, "setReadStatus", status, option);
            add(d, t, "getData");
        }
    }

    private static List<String> dataQuery(Object t, String project, String next, int trans) {
        List<String> d = new ArrayList<>();
        add(d, t, "setFileStatus", project, "arc1", next);
        getters(d, t);
        page(d, t, 1);
        add(d, t, "setFilterValueQueryInitStatus", JOB);
        call(t, "setFilterValueReadStatus", 0);
        call(t, "setFilterValue");
        add(d, t, "getFilterValue");
        add(d, t, "getFrequencyValue");
        add(d, t, "getPercentValue");
        call(t, "filterValueQueryStatusClose");
        query(t, 15);
        call(t, "setReadStatus", 0, 2);
        add(d, t, "getData");
        call(t, "setReadStatus", 2, 2);
        add(d, t, "getData");
        call(t, "setReadStatus", 0, 3);
        add(d, t, "getData");
        call(t, "setTransStatus", trans);
        add(d, t, "GetPBMin");
        add(d, t, "GetPBMax");
        add(d, t, "Run");
        add(d, t, "IsRunning");
        add(d, t, "GetPBValue");
        call(t, "newRowSet", true);
        call(t, "saveMetaData");
        call(t, "close");
        return d;
    }

    private static void prepare(TestHome home) {
        long rows = home.extract("prjA", "adult.csv", TYPES);
        assertEquals(rows, home.extract("prjB", "adult.csv", TYPES));
        assertTrue(rows > 200, "enough rows to page");
    }

    private static List<String> files(TestHome home, String project) {
        Path root = home.projectDir(project);
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(Files::isRegularFile).map(p -> root.relativize(p).toString()).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void assertSameProjects(TestHome home, String... written) {
        List<String> files = files(home, "prjA");
        assertEquals(files, files(home, "prjB"));
        for (String file : written) {
            assertTrue(files.contains(file), file + " in " + files);
        }
        for (String file : files) {
            // 추출이 남긴 원본 쪽 파일은 시나리오가 쓰지 않습니다.
            if (file.startsWith("meta/") || file.startsWith("index/") || file.startsWith("data/")) {
                try {
                    assertArrayEquals(Files.readAllBytes(home.projectDir("prjA").resolve(file)),
                            Files.readAllBytes(home.projectDir("prjB").resolve(file)), file);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }
    }

    @Test
    void columnSelectReturnsAndWritesTheSame(@TempDir Path dir) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            List<String> local = columnSelect(new XMBDNodeColumnSelect(), "prjA");
            List<String> remote = assertDoesNotThrow(() -> columnSelect(new RemoteDNodeColumnSelect(), "prjB"));
            assertEquals(local, remote);
            assertSameProjects(home, "meta/arc1.meta", "meta/arc2.meta", "index/arc2.nidx");
        }
    }

    @Test
    void calculateReturnsAndWritesTheSame(@TempDir Path dir) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            List<String> local = calculate(new XMBDNodeCalculate(), "prjA");
            List<String> remote = assertDoesNotThrow(() -> calculate(new RemoteDNodeCalculate(), "prjB"));
            assertEquals(local, remote);
            assertSameProjects(home, "meta/arc1.meta", "meta/arc1_filtering.meta");
        }
    }

    private void assertDataQuery(Path dir, int trans) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            // 필터링값 조회는 계산이 만든 고윳값 파일을 읽습니다.
            calculate(new XMBDNodeCalculate(), "prjA");
            calculate(new XMBDNodeCalculate(), "prjB");
            List<String> local = dataQuery(new XMBDNodeDataQuery(), "prjA", "arc2", trans);
            List<String> remote = assertDoesNotThrow(
                    () -> dataQuery(new RemoteDNodeDataQuery(), "prjB", "arc2", trans));
            assertEquals(local, remote);
            assertSameProjects(home, "meta/arc1.meta", "meta/arc2.meta", "index/arc2.nidx");
        }
    }

    @Test
    void dataQueryDeleteReturnsAndWritesTheSame(@TempDir Path dir) {
        assertDataQuery(dir, 0);
    }

    @Test
    void dataQuerySaveReturnsAndWritesTheSame(@TempDir Path dir) {
        assertDataQuery(dir, 1);
    }

    @Test
    void noRequestBeforeTheFirstCallAndOneHandlePerInstance() throws IOException {
        fake = new FakeQueryNodeServer(FakeQueryNodeServer.Outcome.DONE);
        fake.start();
        RemoteDNodeColumnSelect c = new RemoteDNodeColumnSelect();
        RemoteDNodeCalculate a = new RemoteDNodeCalculate();
        RemoteDNodeDataQuery q = new RemoteDNodeDataQuery();
        assertEquals(List.of(), fake.paths);
        assertDoesNotThrow(() -> {
            c.getColumnList();
            c.getColumnType();
            a.setCalColumnList(new String[] {"c"});
            a.setCalColumnType(new String[] {"REAL"});
            q.getColumnList();
            q.getData();
        });
        assertEquals(1, fake.count(ApiPaths.COLUMNSELECTS));
        assertEquals(1, fake.count(ApiPaths.CALCULATES));
        assertEquals(1, fake.count(ApiPaths.DATAQUERIES));
    }

    @Test
    void refusedCallsThrowInsteadOfMakingUpValues() throws IOException {
        fake = new FakeQueryNodeServer(FakeQueryNodeServer.Outcome.BUSY);
        fake.start();
        RemoteDNodeColumnSelect c = new RemoteDNodeColumnSelect();
        RemoteDNodeCalculate a = new RemoteDNodeCalculate();
        RemoteDNodeDataQuery q = new RemoteDNodeDataQuery();
        XmApiException e = assertThrows(XmApiException.class, c::getColumnList);
        assertEquals(ErrorCodes.BUSY, e.code());
        assertThrows(XmApiException.class, () -> c.setFileStatus("p", "a", "b"));
        assertThrows(XmApiException.class, c::getCalDialogOpen);
        assertThrows(XmApiException.class, c::close);
        assertThrows(XmApiException.class, () -> a.setFileStatus("p", "a"));
        assertThrows(XmApiException.class, () -> a.getResultValue("c"));
        assertThrows(XmApiException.class, a::Run);
        assertThrows(XmApiException.class, a::GetPBValue);
        assertThrows(XmApiException.class, () -> q.setReadStatus(0, 1));
        assertThrows(XmApiException.class, q::getData);
        assertThrows(XmApiException.class, q::saveMetaData);
        assertThrows(XmApiException.class, q::Run);
    }
}
