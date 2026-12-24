package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmlib.XMCORBAFTable;
import xmminer.xmclient.xmlib.XMCORBATable;
import xmminer.xmlib.XMGEStatus;
import xmminer.xmserver.xmgraph.XMBDialogVNode;
import xmminer.xmserver.xmlib.XMBCORBAFTable;
import xmminer.xmserver.xmlib.XMBCORBATable;

// SPEC-20261223-rest-table-vnode AC-5 (REQ-9, REQ-11)
// C3 특성화 시나리오(CorbaTableCharacterizationTest, DialogVNodeCharacterizationTest)를 같은 프로세스 안 레거시 객체와
// REST 프록시로 각각 돌려, 반환 값 덤프, server_table7.csv 바이트, F표의 정렬한 고윳값과 표 파일 크기, V노드 GetResult를
// 비교합니다. 두 경로는 같은 샘플을 같은 방법으로 추출한 프로젝트 둘(prjA: 같은 프로세스, prjB: REST)을 씁니다.
class RemoteTableEquivalenceTest {

    private static final Map<String, String> TABLE_TYPES = Map.of("\"ID\"", "INTEGER", "\"age\"", "INTEGER");
    private static final Map<String, String> VNODE_TYPES = Map.of("\"ID\"", "INTEGER", "\"age\"", "INTEGER",
            "\"visit\"", "FLOAT", "\"sending_mail\"", "INTEGER");

    @BeforeAll
    static void start() {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    @AfterAll
    static void stop() {
        XmRemote.shutdown();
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

    private static List<String> tableScenario(Object t, String projectPath, String project) {
        List<String> d = new ArrayList<>();
        d.add("Initialize " + call(t, "Initialize", projectPath, project, "arc1", 7));
        d.add("rows " + call(t, "GetNumberOfRows"));
        d.add("columns " + show(call(t, "GetColumnNames")));
        d.add("profile " + call(t, "GetProfile", "NUMBER_OF_COLUMNS"));
        d.add("profile missing " + call(t, "GetProfile", "NO_SUCH_KEY"));
        d.add("profiles age " + show(call(t, "GetProfiles", "\"age\"")));
        d.add("SetQueryColumns " + call(t, "SetQueryColumns", (Object) new String[] {"\"job\"", "\"age\""}));
        d.add("GetRows(5, 3) " + show(call(t, "GetRows", 5, 3)));
        d.add("GetRows(18, 10) " + show(call(t, "GetRows", 18, 10)));
        d.add("GetRows(20, 1) " + show(call(t, "GetRows", 20, 1)));
        d.add("GetAllRows " + show(call(t, "GetAllRows")));
        call(t, "SaveAllRows");
        call(t, "Finalize");
        return d;
    }

    private static List<String> fTableScenario(Object f, String project, Path projectDir) throws IOException {
        List<String> d = new ArrayList<>();
        d.add("Initialize " + call(f, "Initialize", project, "arc1"));
        d.add("InitializeRunning " + call(f, "InitializeRunning"));
        for (String column : new String[] {"\"job\"", "\"age\""}) {
            d.add("Run " + column + " " + call(f, "Run", column));
            d.add("progress " + call(f, "GetPBMin") + " " + call(f, "GetPBValue") + " " + call(f, "GetPBMax") + " "
                    + call(f, "GetPBDescription"));
            List<String> values = new ArrayList<>();
            String[][] uvs = (String[][]) call(f, "GetUniqueValueCount", column);
            for (String[] uv : uvs == null ? new String[][] {{"<null>"}} : uvs) {
                values.add(String.join("|", uv));
            }
            values.sort(null);
            d.add("unique " + column + " " + values);
        }
        call(f, "FinalizeRunning");
        call(f, "Finalize");
        // 고윳값 표 파일은 Hashtable 순서로 쓰이므로 바이트 대신 크기를 봅니다(C3 D-3).
        List<String> names = List.of("arc1_2.data", "arc1_2.cidx", "arc1_2.ridx", "arc1_4.data", "arc1_4.cidx",
                "arc1_4.ridx", "arc1_2.meta", "arc1_4.meta");
        List<String> sizes = new ArrayList<>();
        try (var files = Files.walk(projectDir)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                if (names.contains(p.getFileName().toString())) {
                    sizes.add("size " + projectDir.relativize(p).toString().replace('\\', '/') + " " + Files.size(p));
                }
            }
        }
        sizes.sort(null);
        d.add("unique table files " + sizes.size());
        d.addAll(sizes);
        return d;
    }

    private static List<String> vNodeScenario(Object v, String project) {
        List<String> d = new ArrayList<>();
        d.add("Initialize " + call(v, "Initialize", project, "arc1"));
        d.add("InitializeRunning " + call(v, "InitializeRunning"));
        d.add("Run " + call(v, "Run"));
        d.add("IsRunning " + call(v, "IsRunning"));
        d.add("progress " + call(v, "GetPBMin") + " " + call(v, "GetPBValue") + " " + call(v, "GetPBMax"));
        d.add("result " + show(call(v, "GetResult")));
        call(v, "FinalizeRunning");
        call(v, "Finalize");
        return d;
    }

    @Test
    void tableScenarioAndSavedFileMatchInProcess(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            assertTrue(home.extract("prjA", "cosmetic.csv", TABLE_TYPES) > 0);
            assertTrue(home.extract("prjB", "cosmetic.csv", TABLE_TYPES) > 0);
            List<String> local = tableScenario(new XMBCORBATable(), home.userPath(), "prjA");
            List<String> remote = tableScenario(new RemoteCorbaTable(), home.userPath(), "prjB");
            assertEquals(local, remote);

            Path a = home.projectDir("prjA").resolve("out/server_table7.csv");
            Path b = home.projectDir("prjB").resolve("out/server_table7.csv");
            assertTrue(Files.size(a) > 0, "in-process server_table7.csv");
            assertTrue(Files.exists(b), "REST server_table7.csv");
            assertEquals(-1L, Files.mismatch(a, b), "server_table7.csv bytes (cmp)");
        }
    }

    @Test
    void fTableUniqueValuesAndFileSizesMatchInProcess(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            assertTrue(home.extract("prjA", "cosmetic.csv", TABLE_TYPES) > 0);
            assertTrue(home.extract("prjB", "cosmetic.csv", TABLE_TYPES) > 0);
            List<String> local = fTableScenario(new XMBCORBAFTable(), "prjA", home.projectDir("prjA"));
            List<String> remote = fTableScenario(new RemoteCorbaFTable(), "prjB", home.projectDir("prjB"));
            assertTrue(local.contains("Run \"job\" " + XMGEStatus.RUN_SUCCESS), local.toString());
            assertTrue(local.contains("unique table files 8"), local.toString());
            assertEquals(local, remote);
        }
    }

    @Test
    void vNodeResultMatchesInProcess(@TempDir Path dir) {
        try (TestHome home = new TestHome(dir)) {
            assertTrue(home.extract("prjA", "cosmetic.csv", VNODE_TYPES) > 0);
            assertTrue(home.extract("prjB", "cosmetic.csv", VNODE_TYPES) > 0);
            List<String> local = vNodeScenario(new XMBDialogVNode(), "prjA");
            List<String> remote = vNodeScenario(new RemoteDialogVNode(), "prjB");
            assertTrue(local.contains("Run " + XMGEStatus.RUN_SUCCESS), local.toString());
            assertEquals(local, remote);
        }
    }

    @Test
    void vNodeWithoutNumericColumnsIsNoRunInBothPaths(@TempDir Path dir) {
        try (TestHome home = new TestHome(dir)) {
            assertTrue(home.extract("prjA", "asso.csv", Map.of()) > 0);
            assertTrue(home.extract("prjB", "asso.csv", Map.of()) > 0);
            List<String> local = vNodeScenario(new XMBDialogVNode(), "prjA");
            List<String> remote = vNodeScenario(new RemoteDialogVNode(), "prjB");
            assertTrue(local.contains("Run " + XMGEStatus.RUN_NORUN), local.toString());
            assertEquals(local, remote);
        }
    }

    // REQ-9: 래퍼(XMCORBATable, XMCORBAFTable)는 REST 프록시를 거칩니다. 서버가 없으면 열기가 실패합니다.
    @Test
    void wrappersGoThroughTheRestProxies(@TempDir Path dir) throws Exception {
        try (TestHome home = new TestHome(dir)) {
            assertTrue(home.extract("prjA", "cosmetic.csv", TABLE_TYPES) > 0);
            assertTrue(home.extract("prjB", "cosmetic.csv", TABLE_TYPES) > 0);
            XMBCORBATable local = new XMBCORBATable();
            local.Initialize(home.userPath(), "prjA", "arc1", 7);
            XMCORBATable wrapper = new XMCORBATable(home.userPath(), "prjB", "arc1", 7);
            assertEquals(0, wrapper.Initialize(null, 8));
            assertEquals(local.GetNumberOfRows(), wrapper.GetRowCount());
            assertEquals(local.GetColumnNames().length, wrapper.GetColumnCount());
            String[][] rows = local.GetAllRows();
            for (int r = 0; r < rows.length; r++) {
                for (int c = 0; c < rows[r].length; c++) {
                    assertEquals(rows[r][c], wrapper.GetValueAt(r, c), "cell " + r + "," + c);
                }
            }
            assertEquals(Arrays.deepToString(rows), Arrays.deepToString(wrapper.GetAllRows()));
            local.Finalize();
            wrapper.Finalize();

            XmRemote.shutdown();
            try {
                assertThrows(XmApiException.class, () -> new XMCORBATable(home.userPath(), "prjB", "arc1", 7));
                assertThrows(XmApiException.class, () -> new XMCORBAFTable("prjB", "arc1"));
            } finally {
                start();
            }
        }
    }
}
