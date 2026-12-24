package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import javax.swing.JFrame;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.XMMNodeC45;

// SPEC-20261224-rest-mnode-c45 AC-5 (REQ-10)
// 취소·거절·저장 실패에서는 노드 값이 그대로이고 메타가 바뀌지 않습니다.
// 새 노드와 설정한 노드는 실제 내장 서버로 '열기 → 확인 → 저장'과 '열기 → 취소 → 불변'을 확인합니다.
class C45NodeDialogCancelTest {

    private static final Map<String, String> TYPES = Map.of("age", "INTEGER", "fnlwgt", "INTEGER",
            "education-num", "INTEGER", "capital-gain", "INTEGER", "capital-loss", "INTEGER", "hours-per-week",
            "INTEGER");
    private static final String PAR = "meta/untitledModel_par.meta";

    private TestHome home;
    private FakeC45Server fake;
    private Path dir;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
        if (home != null) {
            home.close();
        }
    }

    private void realServer(Path tmp) {
        dir = tmp;
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(tmp);
        assertTrue(home.extract("prj", "c45_data_adult.csv", TYPES) > 0);
    }

    private void start(FakeC45Server.Outcome outcome, Path tmp) throws IOException {
        dir = tmp;
        fake = new FakeC45Server(outcome);
        fake.start();
    }

    private int edit(C45NodeFields.Node node, XMGraph graph, java.util.function.Consumer<C45NodeFields.Dialog> script) {
        node.script = script;
        int[] result = new int[1];
        assertDoesNotThrow(() -> {
            result[0] = node.Edit(null, graph);
        });
        return result[0];
    }

    private Map<String, byte[]> files() {
        return NeuralNodeFields.snapshot(home.projectDir("prj"));
    }

    private String par() {
        return new String(files().get(PAR));
    }

    private static void ok(C45NodeFields.Dialog d) {
        assertDoesNotThrow(() -> C45NodeFields.ok(d));
    }

    private static void changeAndCancel(C45NodeFields.Dialog d) {
        C45NodeFields.text(d, "jTextField_modelname2", "other");
        C45NodeFields.text(d, "jTextField_cf", "0.5");
        C45NodeFields.cancel(d);
    }

    @Test
    void aNewNodeIsSavedByOk(@TempDir Path tmp) {
        realServer(tmp);
        C45NodeFields.Node node = new C45NodeFields.Node();
        int result = edit(node, C45NodeFields.graph(node, dir), d -> {
            assertFalse(d.isOpenRejected());
            assertEquals(15, C45NodeFields.table(d).getRowCount());
            // 새 노드는 두 출력을 모두 첫 결과 arc로 고르므로, 사용자가 테스트 출력을 두 번째로 바꿉니다.
            ((javax.swing.JComboBox<?>) C45NodeFields.dialog(d, "jComboBoxTestOutput")).setSelectedIndex(1);
            ok(d);
        });
        assertEquals(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE, result);
        assertTrue(node.last.isSaved());
        assertEquals(1, node.last.disposed);
        assertTrue(node.Getm_bParameterSetting());
        assertTrue(par().contains("[PROJECT_PASS]" + home.userPath() + "\n"), par());
        assertTrue(files().containsKey("meta/arc2.meta"), "learn result meta");
        assertTrue(files().containsKey("meta/arc3.meta"), "test result meta");
    }

    @Test
    void aNewNodeIsUnchangedByCancel(@TempDir Path tmp) {
        realServer(tmp);
        C45NodeFields.Node node = new C45NodeFields.Node();
        XMGraph graph = C45NodeFields.graph(node, dir);
        Map<String, Object> state = C45NodeFields.state(node);
        Map<String, byte[]> files = files();
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, edit(node, graph, C45NodeDialogCancelTest::changeAndCancel));
        assertEquals(state, C45NodeFields.state(node));
        assertEquals(files.keySet(), files().keySet());
    }

    @Test
    void aConfiguredNodeKeepsItsValuesByCancelAndIsSavedByOk(@TempDir Path tmp) {
        realServer(tmp);
        C45NodeFields.Node node = new C45NodeFields.Node();
        XMGraph graph = C45NodeFields.graph(node, dir);
        edit(node, graph, C45NodeDialogCancelTest::ok);
        Map<String, Object> state = C45NodeFields.state(node);
        String meta = par();

        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, edit(node, graph, d -> {
            assertFalse(d.isOpenRejected());
            assertEquals(15, C45NodeFields.table(d).getRowCount());
            changeAndCancel(d);
        }));
        assertEquals(state, C45NodeFields.state(node));
        assertEquals(meta, par());

        edit(node, graph, d -> {
            C45NodeFields.text(d, "jTextField_cf", "0.5");
            ok(d);
        });
        assertTrue(node.last.isSaved());
        assertTrue(par().contains("[CF]0.5\n"), par());
    }

    // 붙여 넣은 탭이 든 모델 이름은 서버가 거절하고, 어느 메타도 만들거나 바꾸지 않습니다.
    @Test
    void aRejectedModelNameWritesNothing(@TempDir Path tmp) {
        realServer(tmp);
        C45NodeFields.Node node = new C45NodeFields.Node();
        XMGraph graph = C45NodeFields.graph(node, dir);
        Map<String, Object> state = C45NodeFields.state(node);
        Map<String, byte[]> files = files();
        int result = edit(node, graph, d -> {
            C45NodeFields.text(d, "jTextField_modelname2", "m\tx");
            ok(d);
        });
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, result);
        assertFalse(node.last.isSaved());
        assertEquals(1, node.last.saveFailures);
        assertEquals(1, node.last.disposed);
        assertEquals(state, C45NodeFields.state(node));
        assertEquals(files.keySet(), files().keySet());
    }

    // '.'·'..'은 저장할 수 있어도 다시 열 수 없는 모델 이름이므로 저장부터 거절합니다(REQ-4).
    @Test
    void aDotModelNameWritesNothing(@TempDir Path tmp) {
        realServer(tmp);
        C45NodeFields.Node node = new C45NodeFields.Node();
        XMGraph graph = C45NodeFields.graph(node, dir);
        Map<String, Object> state = C45NodeFields.state(node);
        Map<String, byte[]> files = files();
        for (String model : new String[] {".", ".."}) {
            edit(node, graph, d -> {
                C45NodeFields.text(d, "jTextField_modelname2", model);
                ok(d);
            });
            assertFalse(node.last.isSaved(), model);
            assertEquals(1, node.last.saveFailures, model);
            assertEquals(state, C45NodeFields.state(node), model);
            assertEquals(files.keySet(), files().keySet(), model);
        }
    }

    // 상태를 한 번 읽은 노드에서 다음 조회가 실패하면, 지난 상태의 결과 항목을 넣지 않습니다(REQ-10).
    @Test
    void aFailedStatusReadAfterASuccessfulOneAddsNoResultItems(@TempDir Path tmp) throws IOException {
        realServer(tmp);
        Path par = home.projectDir("prj").resolve(PAR);
        Files.writeString(par, "[METHODSTATUS]18\n");
        C45NodeFields.Node node = new C45NodeFields.Node();
        node.Setm_bParameterSetting(true);
        QueryNodeFields.set(node, XMMNodeC45.class, "m_sProjectName", "prj");
        List<String> common = List.of("Properties", "Rename", "-", "Add Data", "-", "Run alone", "Run to here");
        List<String> withResults = new ArrayList<>(common);
        withResults.addAll(List.of("-", "Show Tree", "Result Learn", "Result Test"));
        BiConsumer<JFrame, String> original = XMMNodeC45.serverNotice;
        List<String> notices = new ArrayList<>();
        XMMNodeC45.serverNotice = (owner, message) -> notices.add(message);
        try {
            assertEquals(withResults, items(node));
            assertEquals(List.of(), notices);
            Files.delete(par);
            assertEquals(common, items(node));
            assertEquals(1, notices.size());
        } finally {
            XMMNodeC45.serverNotice = original;
        }
    }

    // 팝업의 항목 글자입니다. 구분선은 "-"입니다.
    private static List<String> items(XMMNodeC45 node) {
        List<String> items = new ArrayList<>();
        for (java.awt.Component c : node.CreatePopupMenu(null, new XMGraph()).getComponents()) {
            items.add(c instanceof javax.swing.JMenuItem item ? item.getText() : "-");
        }
        return items;
    }

    // 저장의 뒤쪽 파일(결과 arc 메타)에 쓰는 값이 거절되면, 앞의 매개변수 메타도 쓰지 않습니다(REQ-6).
    @Test
    void aRejectedResultMetaLeavesTheParameterMetaUnchanged(@TempDir Path tmp) throws IOException {
        realServer(tmp);
        C45NodeFields.Node node = new C45NodeFields.Node();
        XMGraph graph = C45NodeFields.graph(node, dir);
        edit(node, graph, C45NodeDialogCancelTest::ok);
        String meta = par();
        Path input = home.projectDir("prj").resolve("meta/arc1.meta");
        List<String> lines = new ArrayList<>(Files.readAllLines(input));
        lines.replaceAll(line -> line.startsWith("[age]") ? line + "\t" : line);
        Files.write(input, lines);

        edit(node, graph, d -> {
            C45NodeFields.text(d, "jTextField_cf", "0.5");
            ok(d);
        });
        assertFalse(node.last.isSaved());
        assertEquals(1, node.last.saveFailures);
        assertEquals(meta, par());
    }

    // 입력 arc의 메타가 없으면 창은 열리되 표가 비고, 확인은 칼럼 안내를 띄우며 저장하지 않습니다.
    @Test
    void anUnreadableInputKeepsTheWindowAndSavesNothing(@TempDir Path tmp) throws IOException {
        realServer(tmp);
        Files.delete(home.projectDir("prj").resolve("meta/arc1.meta"));
        C45NodeFields.Node node = new C45NodeFields.Node();
        XMGraph graph = C45NodeFields.graph(node, dir);
        Map<String, byte[]> files = files();
        edit(node, graph, d -> {
            assertFalse(d.isOpenRejected());
            assertEquals(1, d.tableFailures);
            ok(d);
            assertEquals(1, d.columnErrors);
            assertEquals(0, d.disposed);
        });
        assertFalse(node.last.isSaved());
        assertEquals(files.keySet(), files().keySet());
    }

    @Test
    void aRejectedOpenSavesNothing(@TempDir Path tmp) throws IOException {
        start(FakeC45Server.Outcome.BUSY, tmp);
        C45NodeFields.Node node = new C45NodeFields.Node();
        node.Setm_bParameterSetting(true);
        XMGraph graph = C45NodeFields.graph(node, dir);
        Map<String, Object> state = C45NodeFields.state(node);
        int result = edit(node, graph, d -> {
            assertTrue(d.isOpenRejected());
            List<String> before = List.copyOf(fake.paths);
            ok(d);
            C45NodeFields.cancel(d);
            assertEquals(before, fake.paths);
            assertEquals(2, d.disposed);
        });
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, result);
        assertFalse(node.last.isSaved());
        assertEquals(state, C45NodeFields.state(node));
    }

    // 저장이 거절되면 창을 닫고 노드를 바꾸지 않습니다. 쓰기 요청은 한 번입니다.
    @Test
    void aRejectedSaveClosesWithoutChangingTheNode(@TempDir Path tmp) throws IOException {
        start(FakeC45Server.Outcome.SAVE_FAILS, tmp);
        C45NodeFields.Node node = new C45NodeFields.Node();
        XMGraph graph = C45NodeFields.graph(node, dir);
        Map<String, Object> state = C45NodeFields.state(node);
        // 가짜 서버는 meta-read를 모르므로 표를 손으로 채웁니다.
        edit(node, graph, d -> {
            fillColumns(d);
            ok(d);
        });
        assertEquals(1, node.last.disposed);
        assertEquals(1, node.last.saveFailures);
        assertFalse(node.last.isSaved());
        assertEquals(1, fake.count(ApiPaths.META_WRITE));
        assertEquals(state, C45NodeFields.state(node));
    }

    // 학습·테스트를 모두 꺼서 입력 meta를 읽지 않고, 세 열(입력, 입력, 출력)을 표에 넣습니다.
    private static void fillColumns(C45NodeFields.Dialog d) {
        java.util.Vector<String> names = new java.util.Vector<>(List.of("a", "b", "c"));
        java.util.Vector<String> types = new java.util.Vector<>(List.of("STRING", "STRING", "STRING"));
        try {
            Object model = C45NodeFields.dialog(d, "C45Table");
            var set = model.getClass().getDeclaredMethod("setData", java.util.Vector.class, java.util.Vector.class);
            set.setAccessible(true);
            set.invoke(model, names, types);
            for (Object[] field : new Object[][] {{"v_sColumn_list", names}, {"v_sColumn_type", types},
                {"num_attributes", 3}}) {
                QueryNodeFields.set(d, xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.XMMNodeC45DLG.class,
                        (String) field[0], field[1]);
            }
            ((javax.swing.JCheckBox) C45NodeFields.dialog(d, "jCheckBox_Learn")).setSelected(false);
            C45NodeFields.testBox(d, false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void aFailedStatusReadInThePopupOnlyShowsANotice() throws IOException {
        fake = new FakeC45Server(FakeC45Server.Outcome.BUSY);
        fake.start();
        C45NodeFields.Node node = new C45NodeFields.Node();
        node.Setm_bParameterSetting(true);
        BiConsumer<JFrame, String> original = XMMNodeC45.serverNotice;
        List<String> notices = new ArrayList<>();
        XMMNodeC45.serverNotice = (owner, message) -> notices.add(message);
        try {
            assertDoesNotThrow(() -> node.CreatePopupMenu(null, new XMGraph()));
        } finally {
            XMMNodeC45.serverNotice = original;
        }
        assertEquals(1, notices.size());
    }

    // 저장하지 않았으면 Edit는 변경 없음이고, 그래프에서 온 값도 되돌립니다.
    @Test
    void editWithoutSavingIsNoChange(@TempDir Path tmp) throws IOException {
        start(FakeC45Server.Outcome.DONE, tmp);
        C45NodeFields.Node node = new C45NodeFields.Node() {
            @Override
            protected boolean showSettings(JFrame frame) {
                return false;
            }
        };
        XMGraph graph = C45NodeFields.graph(node, dir);
        Map<String, Object> state = C45NodeFields.state(node);
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, node.Edit(null, graph));
        assertEquals(state, C45NodeFields.state(node));
        assertEquals(List.of(), fake.paths);
    }
}
