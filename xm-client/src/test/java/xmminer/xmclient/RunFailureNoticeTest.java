package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.util.List;

import org.junit.jupiter.api.Test;

import xmminer.xmclient.xmgraph.GraphFixtures;
import xmminer.xmclient.xmgraph.GraphFixtures.FakeNode;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;

// SPEC-20261226-visible-defects AC-1, AC-2 (REQ-1~REQ-6)
class RunFailureNoticeTest {

    private static final int OK = XMGraphElement.XMGESTAT_RUN_SUCCESS;
    private static final int ERROR = XMGraphElement.XMGESTAT_RUN_ERROR;
    private static final int NORUN = XMGraphElement.XMGESTAT_RUN_NORUN;

    private final List<String> notices = FrameFixtures.notices();

    private XMMinerFrame frameWith(XMGraph graph) throws Exception {
        XMMinerFrame frame = FrameFixtures.frame(notices);
        frame.m_graph = graph;
        return frame;
    }

    private static String runningError(String name) {
        return "Running error at " + name + ".";
    }

    @Test
    void runReportsTheErrorNode() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        XMGraph graph = GraphFixtures.graph(a);
        frameWith(graph).menuRunRun_actionPerformed(null);

        assertEquals(List.of(runningError("A")), notices);
        assertEquals(ERROR, a.GetStatRun());
        assertTrue(graph.GetModified());
    }

    @Test
    void rerunReportsTheErrorNode() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        a.SetStatRun(OK);
        XMGraph graph = GraphFixtures.graph(a);
        frameWith(graph).menuRunRerun_actionPerformed(null);

        assertEquals(List.of(runningError("A")), notices);
        assertTrue(graph.GetModified());
    }

    @Test
    void runToHereReportsTheErrorNode() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        FakeNode b = new FakeNode("B", OK);
        XMGraph graph = GraphFixtures.graph(a, b);
        GraphFixtures.connect(graph, a, b);
        GraphFixtures.select(b);
        frameWith(graph).menuRunRunToHere_actionPerformed(null);

        assertEquals(List.of(runningError("A")), notices);
        assertEquals(0, b.runs);
        assertTrue(graph.GetModified());
    }

    @Test
    void popupRunToHereReportsTheErrorNode() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        XMGraph graph = GraphFixtures.graph(a);
        XMMinerFrame frame = frameWith(graph);
        a.new popupNodeRun2Here_actionPerformed(frame, graph, a).actionPerformed(null);

        assertEquals(List.of(runningError("A")), notices);
    }

    @Test
    void norunResultIsNotReported() throws Exception {
        FakeNode a = new FakeNode("A", NORUN);
        XMGraph graph = GraphFixtures.graph(a);
        XMMinerFrame frame = frameWith(graph);
        GraphFixtures.select(a);
        frame.menuRunRun_actionPerformed(null);
        frame.menuRunRerun_actionPerformed(null);
        frame.menuRunRunToHere_actionPerformed(null);
        frame.menuRunRunAlone_actionPerformed(null);

        assertEquals(List.of(), notices);
        assertEquals(4, a.runs);
    }

    @Test
    void otherBranchesStillRunAndTheFirstFailureIsReported() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        FakeNode b = new FakeNode("B", OK);
        FakeNode c = new FakeNode("C", ERROR);
        XMGraph graph = GraphFixtures.graph(a, b, c);
        frameWith(graph).menuRunRun_actionPerformed(null);

        assertEquals(1, b.runs);
        assertEquals(1, c.runs);
        assertEquals(List.of(runningError("A")), notices);
    }

    // 실패한 노드에 기대는 다른 말단 가지는 실행하지 않고, 실패한 노드도 다시 실행하지 않습니다.
    @Test
    void branchesBelowTheFailedNodeAreNotRun() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        FakeNode b = new FakeNode("B", OK);
        FakeNode c = new FakeNode("C", OK);
        XMGraph graph = GraphFixtures.graph(a, b, c);
        GraphFixtures.connect(graph, a, b);
        GraphFixtures.connect(graph, a, c);
        frameWith(graph).menuRunRun_actionPerformed(null);

        assertEquals(1, a.runs);
        assertEquals(0, b.runs);
        assertEquals(0, c.runs);
        assertEquals(List.of(runningError("A")), notices);
    }

    // 중지·미설정(NORUN) 노드도 한 번의 실행에서는 다시 실행하지 않고 그 아래를 실행하지 않습니다.
    @Test
    void aSharedNorunNodeRunsOncePerRunAndBlocksItsBranches() throws Exception {
        FakeNode a = new FakeNode("A", NORUN);
        FakeNode b = new FakeNode("B", OK);
        FakeNode c = new FakeNode("C", OK);
        FakeNode other = new FakeNode("D", OK);
        XMGraph graph = GraphFixtures.graph(a, b, c, other);
        GraphFixtures.connect(graph, a, b);
        GraphFixtures.connect(graph, a, c);
        XMMinerFrame frame = frameWith(graph);
        frame.menuRunRun_actionPerformed(null);

        assertEquals(1, a.runs);
        assertEquals(0, b.runs);
        assertEquals(0, c.runs);
        assertEquals(1, other.runs);
        assertEquals(List.of(), notices);

        a.result = OK;
        frame.menuRunRun_actionPerformed(null);

        assertEquals(2, a.runs);
        assertEquals(1, b.runs);
        assertEquals(1, c.runs);
    }

    @Test
    void theNextRunTriesTheFailedNodeAgain() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        FakeNode b = new FakeNode("B", OK);
        XMGraph graph = GraphFixtures.graph(a, b);
        GraphFixtures.connect(graph, a, b);
        XMMinerFrame frame = frameWith(graph);
        frame.menuRunRun_actionPerformed(null);
        a.result = OK;
        frame.menuRunRerun_actionPerformed(null);

        assertEquals(2, a.runs);
        assertEquals(1, b.runs);
        assertEquals(List.of(runningError("A")), notices);
    }

    @Test
    void criticalChangeStillStopsAtOnce() throws Exception {
        FakeNode source = new FakeNode("X", OK);
        source.SetStatEdit(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE);
        FakeNode middle = new FakeNode("V", OK);
        FakeNode leaf = new FakeNode("M", OK);
        FakeNode other = new FakeNode("B", OK);
        XMGraph graph = GraphFixtures.graph(source, middle, leaf, other);
        GraphFixtures.connect(graph, source, middle);
        GraphFixtures.connect(graph, middle, leaf);
        frameWith(graph).menuRunRun_actionPerformed(null);

        assertEquals(List.of("Crtical change found at X."), notices);
        assertEquals(0, other.runs);
        assertEquals(0, leaf.runs);
    }

    // 중대 변경 표시가 남은 노드도 실행이 실패하면 실행 오류로 알립니다.
    @Test
    void failureOfACriticallyChangedNodeIsARunningError() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        a.SetStatEdit(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE);
        frameWith(GraphFixtures.graph(a)).menuRunRun_actionPerformed(null);

        assertEquals(List.of(runningError("A")), notices);
    }

    // AC-2: 성공 색이던 노드가 ERROR 뒤 오류 색이 되고 안내가 한 번 뜹니다.
    @Test
    void menuRunAloneErrorTurnsTheNodeRedAndNotifiesOnce() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        a.SetStatRun(OK);
        XMGraph graph = GraphFixtures.graph(a);
        GraphFixtures.select(a);
        frameWith(graph).menuRunRunAlone_actionPerformed(null);

        assertEquals(Color.red, a.GetColor());
        assertEquals(List.of(runningError("A")), notices);
    }

    @Test
    void menuRunAloneNorunClearsTheSuccessColorWithoutNotice() throws Exception {
        FakeNode a = new FakeNode("A", NORUN);
        a.SetStatRun(OK);
        XMGraph graph = GraphFixtures.graph(a);
        GraphFixtures.select(a);
        frameWith(graph).menuRunRunAlone_actionPerformed(null);

        assertEquals(Color.lightGray, a.GetColor());
        assertEquals(List.of(), notices);
    }

    @Test
    void menuRunAloneSuccessMarksTheNodeAndTheProject() throws Exception {
        FakeNode a = new FakeNode("A", OK);
        a.SetStatEdit(XMGraphElement.XMGESTAT_EDIT_CHANGE);
        XMGraph graph = GraphFixtures.graph(a);
        GraphFixtures.select(a);
        frameWith(graph).menuRunRunAlone_actionPerformed(null);

        assertEquals(Color.cyan, a.GetColor());
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, a.GetStatEdit());
        assertTrue(graph.GetModified());
        assertEquals(List.of(), notices);
    }

    @Test
    void popupRunAloneErrorTurnsTheNodeRedAndNotifiesOnce() throws Exception {
        FakeNode a = new FakeNode("A", ERROR);
        a.SetStatRun(OK);
        XMGraph graph = GraphFixtures.graph(a);
        XMMinerFrame frame = frameWith(graph);
        XMNode node = a;
        node.new popupNodeRunAlone_actionPerformed(frame, graph, node).actionPerformed(null);

        assertEquals(Color.red, a.GetColor());
        assertEquals(List.of(runningError("A")), notices);
    }
}
