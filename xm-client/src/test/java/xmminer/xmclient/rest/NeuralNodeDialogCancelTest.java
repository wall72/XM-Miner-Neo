package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import javax.swing.JComboBox;
import javax.swing.JFrame;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.xmgraph.XMArc;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork;

// SPEC-20261224-rest-mnode-neural AC-5 (REQ-10)
// 취소·창 닫기(기본 동작은 숨김이라 취소와 같습니다)·거절에서는 저장 호출이 없고 노드 값과 실행 상태가 그대로입니다.
// 새 노드와 설정한 노드는 실제 내장 서버로 '열기 → 확인 → 저장'과 '열기 → 취소 → 불변'을 확인합니다.
class NeuralNodeDialogCancelTest {

    private static final Map<String, String> TYPES = Map.of("x1", "INTEGER", "x2", "INTEGER", "x3", "INTEGER");

    private TestHome home;
    private FakeNeuralServer fake;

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

    private void realServer(Path dir) {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(dir);
        assertEquals(4, home.extract("prj", "xor.csv", TYPES));
    }

    private void start(FakeNeuralServer.Outcome outcome) throws IOException {
        fake = new FakeNeuralServer(outcome);
        fake.start();
    }

    private NeuralNodeFields.Dialog opened(XMMNodeNeuralNetwork node) {
        NeuralNodeFields.Dialog[] d = new NeuralNodeFields.Dialog[1];
        assertDoesNotThrow(() -> {
            d[0] = NeuralNodeFields.open(node);
        });
        return d[0];
    }

    private static void ok(NeuralNodeFields.Dialog d) {
        assertDoesNotThrow(() -> NeuralNodeFields.ok(d));
    }

    private boolean written(String file) {
        return Files.exists(home.projectDir("prj").resolve(file));
    }

    // 값을 모두 바꾸고 취소합니다.
    private static void changeAndCancel(NeuralNodeFields.Dialog d) {
        NeuralNodeFields.typeHiddenNodes(d, "7");
        NeuralNodeFields.text(d, "jTextField_EndingEpoch", "3");
        NeuralNodeFields.table(d).setValueAt(Boolean.FALSE, 0, 4);
        ((JComboBox<?>) NeuralNodeFields.dialog(d, "jComboBox_HiddenLayerNum")).setSelectedIndex(2);
        NeuralNodeFields.cancel(d);
    }

    @Test
    void aNewNodeIsSavedByOk(@TempDir Path dir) {
        realServer(dir);
        XMMNodeNeuralNetwork node = NeuralNodeFields.node(home.userPath());
        NeuralNodeFields.Dialog d = opened(node);
        assertFalse(d.isOpenRejected());
        assertEquals(3, NeuralNodeFields.table(d).getRowCount());
        ok(d);
        assertTrue(d.isSaved());
        assertEquals(1, d.disposed);
        assertTrue(node.bEdit);
        assertEquals("untitledNetwork_par", node.ParameterFileName);
        assertTrue(written("meta/untitledNetwork_par.meta"), "parameter meta");
        assertTrue(written("meta/arc2.meta"), "result schema");
    }

    @Test
    void aNewNodeIsUnchangedByCancel(@TempDir Path dir) {
        realServer(dir);
        XMMNodeNeuralNetwork node = NeuralNodeFields.node(home.userPath());
        Map<String, Object> state = NeuralNodeFields.state(node);
        Map<String, byte[]> files = NeuralNodeFields.snapshot(home.projectDir("prj"));
        NeuralNodeFields.Dialog d = opened(node);
        changeAndCancel(d);
        assertFalse(d.isSaved());
        assertEquals(state, NeuralNodeFields.state(node));
        assertEquals(files.keySet(), NeuralNodeFields.snapshot(home.projectDir("prj")).keySet());
    }

    @Test
    void aConfiguredNodeKeepsItsValuesByCancelAndIsSavedByOk(@TempDir Path dir) {
        realServer(dir);
        XMMNodeNeuralNetwork node = NeuralNodeFields.node(home.userPath());
        ok(opened(node));
        Map<String, Object> state = NeuralNodeFields.state(node);
        byte[] meta = NeuralNodeFields.snapshot(home.projectDir("prj")).get("meta/untitledNetwork_par.meta");

        changeAndCancel(opened(node));
        assertEquals(state, NeuralNodeFields.state(node));
        assertEquals(new String(meta), new String(NeuralNodeFields.snapshot(home.projectDir("prj"))
                .get("meta/untitledNetwork_par.meta")));

        NeuralNodeFields.Dialog again = opened(node);
        NeuralNodeFields.typeHiddenNodes(again, "5");
        ok(again);
        assertTrue(again.isSaved());
        assertEquals("5", ((String[]) NeuralNodeFields.node(node, "m_HiddenNode"))[0]);
    }

    @Test
    void aRejectedOpenSavesNothing() throws IOException {
        start(FakeNeuralServer.Outcome.BUSY);
        XMMNodeNeuralNetwork node = NeuralNodeFields.node("/unused/");
        Map<String, Object> state = NeuralNodeFields.state(node);
        NeuralNodeFields.Dialog d = opened(node);
        assertTrue(d.isOpenRejected());
        List<String> before = List.copyOf(fake.paths);
        ok(d);
        NeuralNodeFields.cancel(d);
        assertEquals(before, fake.paths);
        assertEquals(2, d.disposed);
        assertFalse(d.isSaved());
        assertEquals(state, NeuralNodeFields.state(node));
    }

    @Test
    void aRejectedSaveClosesWithoutChangingTheNode() throws IOException {
        start(FakeNeuralServer.Outcome.SAVE_FAILS);
        XMMNodeNeuralNetwork node = NeuralNodeFields.node("/unused/");
        Map<String, Object> state = NeuralNodeFields.state(node);
        NeuralNodeFields.Dialog d = opened(node);
        NeuralNodeFields.typeHiddenNodes(d, "9");
        ok(d);
        assertEquals(1, d.disposed);
        assertEquals(1, d.failures);
        assertFalse(d.isSaved());
        assertEquals(0, fake.count(ApiPaths.SET_SCHEMA));
        assertEquals(state, NeuralNodeFields.state(node));
    }

    // 입력도 출력도 고르지 않으면 레거시처럼 안내하고 창을 둡니다. 안내 전에 저장하지 않습니다.
    @Test
    void okWithoutColumnsSavesNothing() throws IOException {
        start(FakeNeuralServer.Outcome.DONE);
        XMMNodeNeuralNetwork node = NeuralNodeFields.node("/unused/");
        Map<String, Object> state = NeuralNodeFields.state(node);
        NeuralNodeFields.Dialog d = opened(node);
        for (int row = 0; row < 3; row++) {
            NeuralNodeFields.table(d).setValueAt(Boolean.FALSE, row, 4);
            NeuralNodeFields.table(d).setValueAt(Boolean.FALSE, row, 5);
        }
        ok(d);
        assertEquals(1, d.inputErrors.size());
        assertEquals(0, d.disposed);
        assertEquals(0, fake.count(ApiPaths.SET_PROFILE) + fake.count(ApiPaths.SET_PROFILES));
        assertEquals(state, NeuralNodeFields.state(node));
    }

    // 한쪽만 비어도 마찬가지입니다. 앞선 키만 써지면 노드와 매개변수 메타가 어긋납니다(감사 B1).
    private void assertOneSideWritesNothing(Path dir, int column, int... rows) {
        realServer(dir);
        XMMNodeNeuralNetwork node = NeuralNodeFields.node(home.userPath());
        ok(opened(node));
        Map<String, Object> state = NeuralNodeFields.state(node);
        Map<String, byte[]> files = NeuralNodeFields.snapshot(home.projectDir("prj"));

        NeuralNodeFields.Dialog d = opened(node);
        NeuralNodeFields.text(d, "jTextField_EndingEpoch", "3");
        for (int row : rows) {
            NeuralNodeFields.table(d).setValueAt(Boolean.FALSE, row, column);
        }
        ok(d);
        assertEquals(new String(files.get("meta/untitledNetwork_par.meta")), new String(
                NeuralNodeFields.snapshot(home.projectDir("prj")).get("meta/untitledNetwork_par.meta")));
        assertEquals(1, d.inputErrors.size());
        assertEquals(0, d.disposed);
        assertEquals(0, d.failures);
        assertFalse(d.isSaved());
        assertEquals(state, NeuralNodeFields.state(node));
    }

    @Test
    void okWithOnlyInputColumnsSavesNothing(@TempDir Path dir) {
        assertOneSideWritesNothing(dir, 5, 2);
    }

    @Test
    void okWithOnlyOutputColumnsSavesNothing(@TempDir Path dir) {
        assertOneSideWritesNothing(dir, 4, 0, 1);
    }

    // 대화상자가 저장하지 않았으면 Edit는 변경 없음이고, 그래프에서 온 값도 되돌립니다.
    @Test
    void editWithoutSavingIsNoChange(@TempDir Path dir) throws Exception {
        start(FakeNeuralServer.Outcome.DONE);
        XMMNodeNeuralNetwork node = new XMMNodeNeuralNetwork(XMGraphElement.XMGESTAT_MNODE_NEURALNETWORK) {
            @Override
            public XMNode GetSchema(XMGraph graph) {
                return null;
            }

            @Override
            protected boolean showSettings(JFrame frame) {
                return false;
            }
        };
        XMGraph graph = new XMGraph();
        graph.m_file = dir.resolve("p.xmf").toFile();
        XMVNode in = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        XMVNode out = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        graph.AddNode(in);
        graph.AddNode(node);
        graph.AddNode(out);
        arc(graph, in, node);
        arc(graph, node, out);
        node.next_node = "arc99";
        node.ProjectName = "old";
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, node.Edit(null, graph));
        assertEquals("arc99", node.next_node);
        assertEquals("old", node.ProjectName);
        assertEquals(null, node.MetaFileName);
        assertEquals(null, NeuralNodeFields.node(node, "m_InArcName"));
    }

    private static void arc(XMGraph graph, XMNode from, XMNode to) throws ReflectiveOperationException {
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        set(arc, XMArc.class, "m_fromNode", from);
        set(arc, XMArc.class, "m_toNode", to);
        graph.AddArc(arc);
    }
}
