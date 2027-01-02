package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.awt.HeadlessException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.JFrame;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute.XMDNodeColumnCompute;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumnselect.XMDNodeColumnSelect;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDNodeDataQuery;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.XMDNodePartitioning;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.XMDNodeSampling;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.XMMNodeC45;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule.XMMNodeEpisodeRule;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork;
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMMNodeRegression;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodesequencerule.XMMNodeSequenceRule;

// SPEC-20261223-client-ui-english-dialogs AC-2
// 입력(출력을 쓰는 노드는 출력도)이 연결되지 않은 노드의 Edit는 NPE 없이 안내 메시지로 갑니다.
// 테스트 JVM은 headless라서 안내 JOptionPane이 HeadlessException을 던지는 것이 안내 경로에 닿았다는 표시입니다.
// 앱 홈과 프로젝트 파일은 늘 @TempDir 아래에 둡니다.
// SPEC-20261223-client-ui-english-dialogs AC-2 REQ-3
// ...Recorded 테스트는 노드의 connectionNotice를 기록기로 바꿔 끼워 영문 안내 문구와 XMGESTAT_EDIT_NOCHANGE 반환을 직접 확인합니다.
class XMNodeConnectionGuardTest {

    private static final String NO_INPUT = "No input node is connected.";
    private static final String NO_OUTPUT = "No output node is connected.";

    @TempDir
    Path tmp;

    private String previousMinerdir;

    private final List<String> notices = new ArrayList<>();
    private final BiConsumer<JFrame, String> recorder = (owner, message) -> notices.add(message);

    private BiConsumer<JFrame, String> associationNotice;
    private BiConsumer<JFrame, String> sequenceNotice;
    private BiConsumer<JFrame, String> episodeNotice;
    private BiConsumer<JFrame, String> neuralNotice;
    private BiConsumer<JFrame, String> samplingNotice;
    private BiConsumer<JFrame, String> columnComputeNotice;
    private BiConsumer<JFrame, String> columnSelectNotice;
    private BiConsumer<JFrame, String> dataQueryNotice;
    private BiConsumer<JFrame, String> partitioningNotice;
    private BiConsumer<JFrame, String> regressionNotice;
    private BiConsumer<JFrame, String> c45Notice;
    private BiConsumer<JFrame, String> vNodeNotice;

    // 샘플링·분할 Run이 연결 안내 뒤 돌려주는 기존 오류 값입니다.
    private static final int RUN_CONNECTION_ERROR = 1;

    @BeforeEach
    void setMinerdir() {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", tmp.toString());
        associationNotice = XMMNodeAssociationRule.connectionNotice;
        sequenceNotice = XMMNodeSequenceRule.connectionNotice;
        episodeNotice = XMMNodeEpisodeRule.connectionNotice;
        neuralNotice = XMMNodeNeuralNetwork.connectionNotice;
        samplingNotice = XMDNodeSampling.connectionNotice;
        columnComputeNotice = XMDNodeColumnCompute.connectionNotice;
        columnSelectNotice = XMDNodeColumnSelect.connectionNotice;
        dataQueryNotice = XMDNodeDataQuery.connectionNotice;
        partitioningNotice = XMDNodePartitioning.connectionNotice;
        regressionNotice = XMMNodeRegression.connectionNotice;
        c45Notice = XMMNodeC45.connectionNotice;
        vNodeNotice = XMVNode.connectionNotice;
    }

    @AfterEach
    void restoreMinerdir() {
        XMMNodeAssociationRule.connectionNotice = associationNotice;
        XMMNodeSequenceRule.connectionNotice = sequenceNotice;
        XMMNodeEpisodeRule.connectionNotice = episodeNotice;
        XMMNodeNeuralNetwork.connectionNotice = neuralNotice;
        XMDNodeSampling.connectionNotice = samplingNotice;
        XMDNodeColumnCompute.connectionNotice = columnComputeNotice;
        XMDNodeColumnSelect.connectionNotice = columnSelectNotice;
        XMDNodeDataQuery.connectionNotice = dataQueryNotice;
        XMDNodePartitioning.connectionNotice = partitioningNotice;
        XMMNodeRegression.connectionNotice = regressionNotice;
        XMMNodeC45.connectionNotice = c45Notice;
        XMVNode.connectionNotice = vNodeNotice;
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private XMGraph graph() {
        XMGraph g = new XMGraph();
        g.m_file = tmp.resolve("p.xmf").toFile();
        return g;
    }

    // 노드 하나만 있는 그래프: 입력도 출력도 없습니다.
    private void assertNoticeWithoutInput(XMNode node) {
        XMGraph g = graph();
        g.AddNode(node);
        assertThrows(HeadlessException.class, () -> node.Edit(null, g));
    }

    // V노드 하나가 입력으로만 이어진 그래프: 출력이 없습니다.
    private void assertNoticeWithoutOutput(XMNode node) {
        XMGraph g = graph();
        XMVNode input = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        g.AddNode(input);
        g.AddNode(node);
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        arc.m_fromNode = input;
        arc.m_toNode = node;
        g.AddArc(arc);
        assertThrows(HeadlessException.class, () -> node.Edit(null, g));
    }

    // 안내 기록기를 끼운 노드 하나만 있는 그래프: 입력 안내 한 번과 변경 없음이 나와야 합니다.
    private void assertRecordedWithoutInput(XMNode node) {
        XMGraph g = graph();
        g.AddNode(node);
        int result = assertDoesNotThrow(() -> node.Edit(null, g));
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, result);
        assertEquals(List.of(NO_INPUT), notices);
    }

    // 안내 기록기를 끼운 노드에 입력만 이어진 그래프: 출력 안내 한 번과 변경 없음이 나와야 합니다.
    private void assertRecordedWithoutOutput(XMNode node) {
        XMGraph g = graph();
        XMVNode input = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        g.AddNode(input);
        g.AddNode(node);
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        arc.m_fromNode = input;
        arc.m_toNode = node;
        g.AddArc(arc);
        int result = assertDoesNotThrow(() -> node.Edit(null, g));
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, result);
        assertEquals(List.of(NO_OUTPUT), notices);
    }

    // 안내 기록기를 끼운 노드 하나만 있는 그래프의 Run: 입력 안내 한 번과 기존 오류 값이 나와야 합니다.
    private void assertRunRecordedWithoutInput(XMNode node) {
        XMGraph g = graph();
        g.AddNode(node);
        int result = assertDoesNotThrow(() -> node.Run(null, g));
        assertEquals(RUN_CONNECTION_ERROR, result);
        assertEquals(List.of(NO_INPUT), notices);
    }

    // 안내 기록기를 끼운 노드에 입력만 이어진 그래프의 Run: 출력 안내 한 번과 기존 오류 값이 나와야 합니다.
    private void assertRunRecordedWithoutOutput(XMNode node) {
        XMGraph g = graph();
        XMVNode input = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        g.AddNode(input);
        g.AddNode(node);
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        arc.m_fromNode = input;
        arc.m_toNode = node;
        g.AddArc(arc);
        int result = assertDoesNotThrow(() -> node.Run(null, g));
        assertEquals(RUN_CONNECTION_ERROR, result);
        assertEquals(List.of(NO_OUTPUT), notices);
    }

    // 분할 Run은 연결을 보기 전에 분할 설정이 비었는지 먼저 봅니다. 그 검사를 지나도록 설정을 채웁니다.
    private XMDNodePartitioning configuredPartitioning() {
        XMDNodePartitioning node = new XMDNodePartitioning(XMGraphElement.XMGESTAT_DNODE_PARTITIONING);
        node.setTotalDataNumber(10);
        node.setPartitioningNumberOfTraining(7);
        node.setPartitioningNumberOfTesting(3);
        return node;
    }

    // SPEC-20261223-client-ui-english-dialogs AC-2 (개정 2판): 분할·회귀·C4.5·V노드 Edit
    @Test
    void partitioningWithoutInputRecorded() {
        XMDNodePartitioning.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMDNodePartitioning(XMGraphElement.XMGESTAT_DNODE_PARTITIONING));
    }

    @Test
    void partitioningWithoutOutputRecorded() {
        XMDNodePartitioning.connectionNotice = recorder;
        assertRecordedWithoutOutput(new XMDNodePartitioning(XMGraphElement.XMGESTAT_DNODE_PARTITIONING));
    }

    @Test
    void regressionWithoutInputRecorded() {
        XMMNodeRegression.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMMNodeRegression(XMGraphElement.XMGESTAT_MNODE_REGRESSION));
    }

    @Test
    void c45WithoutInputRecorded() {
        XMMNodeC45.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMMNodeC45(XMGraphElement.XMGESTAT_MNODE_C45));
    }

    @Test
    void vNodeWithoutInputRecorded() {
        XMVNode.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL));
    }

    // SPEC-20261223-client-ui-english-dialogs AC-2 (개정 2판): 샘플링·분할 Run
    @Test
    void samplingRunWithoutInputRecorded() {
        XMDNodeSampling.connectionNotice = recorder;
        assertRunRecordedWithoutInput(new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING));
    }

    @Test
    void samplingRunWithoutOutputRecorded() {
        XMDNodeSampling.connectionNotice = recorder;
        assertRunRecordedWithoutOutput(new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING));
    }

    @Test
    void partitioningRunWithoutInputRecorded() {
        XMDNodePartitioning.connectionNotice = recorder;
        assertRunRecordedWithoutInput(configuredPartitioning());
    }

    @Test
    void partitioningRunWithoutOutputRecorded() {
        XMDNodePartitioning.connectionNotice = recorder;
        assertRunRecordedWithoutOutput(configuredPartitioning());
    }

    @Test
    void associationRuleWithoutInputRecorded() {
        XMMNodeAssociationRule.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMMNodeAssociationRule(XMGraphElement.XMGESTAT_MNODE_ASSOCIATIONRULE));
    }

    @Test
    void sequenceRuleWithoutInputRecorded() {
        XMMNodeSequenceRule.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMMNodeSequenceRule(XMGraphElement.XMGESTAT_MNODE_SEQUENCERULE));
    }

    @Test
    void neuralNetworkWithoutInputRecorded() {
        XMMNodeNeuralNetwork.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMMNodeNeuralNetwork(XMGraphElement.XMGESTAT_MNODE_NEURALNETWORK));
    }

    @Test
    void neuralNetworkWithoutOutputRecorded() {
        XMMNodeNeuralNetwork.connectionNotice = recorder;
        assertRecordedWithoutOutput(new XMMNodeNeuralNetwork(XMGraphElement.XMGESTAT_MNODE_NEURALNETWORK));
    }

    @Test
    void samplingWithoutInputRecorded() {
        XMDNodeSampling.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING));
    }

    @Test
    void samplingWithoutOutputRecorded() {
        XMDNodeSampling.connectionNotice = recorder;
        assertRecordedWithoutOutput(new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING));
    }

    // SPEC-20270102-episode-rule AC-9
    @Test
    void episodeRuleWithoutInputRecorded() {
        XMMNodeEpisodeRule.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMMNodeEpisodeRule(XMGraphElement.XMGESTAT_MNODE_EPISODERULE));
    }

    @Test
    void episodeRuleWithoutOutputRecorded() {
        XMMNodeEpisodeRule.connectionNotice = recorder;
        assertRecordedWithoutOutput(new XMMNodeEpisodeRule(XMGraphElement.XMGESTAT_MNODE_EPISODERULE));
    }

    @Test
    void episodeRuleRunWithoutInputRecorded() {
        XMMNodeEpisodeRule.connectionNotice = recorder;
        assertRunRecordedWithoutInput(new XMMNodeEpisodeRule(XMGraphElement.XMGESTAT_MNODE_EPISODERULE));
    }

    @Test
    void episodeRuleRunWithoutOutputRecorded() {
        XMMNodeEpisodeRule.connectionNotice = recorder;
        assertRunRecordedWithoutOutput(new XMMNodeEpisodeRule(XMGraphElement.XMGESTAT_MNODE_EPISODERULE));
    }

    @Test
    void episodeRuleWithoutInput() {
        assertNoticeWithoutInput(new XMMNodeEpisodeRule(XMGraphElement.XMGESTAT_MNODE_EPISODERULE));
    }

    @Test
    void episodeRuleWithoutOutput() {
        assertNoticeWithoutOutput(new XMMNodeEpisodeRule(XMGraphElement.XMGESTAT_MNODE_EPISODERULE));
    }

    // SPEC-20270102-column-compute AC-8
    @Test
    void columnComputeWithoutInputRecorded() {
        XMDNodeColumnCompute.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE));
    }

    @Test
    void columnComputeWithoutOutputRecorded() {
        XMDNodeColumnCompute.connectionNotice = recorder;
        assertRecordedWithoutOutput(new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE));
    }

    @Test
    void columnComputeRunWithoutInputRecorded() {
        XMDNodeColumnCompute.connectionNotice = recorder;
        assertRunRecordedWithoutInput(new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE));
    }

    @Test
    void columnComputeRunWithoutOutputRecorded() {
        XMDNodeColumnCompute.connectionNotice = recorder;
        assertRunRecordedWithoutOutput(new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE));
    }

    @Test
    void columnComputeWithoutInput() {
        assertNoticeWithoutInput(new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE));
    }

    @Test
    void columnComputeWithoutOutput() {
        assertNoticeWithoutOutput(new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE));
    }

    @Test
    void columnSelectWithoutInputRecorded() {
        XMDNodeColumnSelect.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMDNodeColumnSelect(XMGraphElement.XMGESTAT_DNODE_COLUMNSELECT));
    }

    @Test
    void columnSelectWithoutOutputRecorded() {
        XMDNodeColumnSelect.connectionNotice = recorder;
        assertRecordedWithoutOutput(new XMDNodeColumnSelect(XMGraphElement.XMGESTAT_DNODE_COLUMNSELECT));
    }

    @Test
    void dataQueryWithoutInputRecorded() {
        XMDNodeDataQuery.connectionNotice = recorder;
        assertRecordedWithoutInput(new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY));
    }

    @Test
    void dataQueryWithoutOutputRecorded() {
        XMDNodeDataQuery.connectionNotice = recorder;
        assertRecordedWithoutOutput(new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY));
    }

    @Test
    void dataQueryRunWithoutInputRecorded() {
        XMDNodeDataQuery.connectionNotice = recorder;
        assertRunRecordedWithoutInput(new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY));
    }

    @Test
    void dataQueryRunWithoutOutputRecorded() {
        XMDNodeDataQuery.connectionNotice = recorder;
        assertRunRecordedWithoutOutput(new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY));
    }

    @Test
    void associationRuleWithoutInput() {
        assertNoticeWithoutInput(new XMMNodeAssociationRule(XMGraphElement.XMGESTAT_MNODE_ASSOCIATIONRULE));
    }

    @Test
    void sequenceRuleWithoutInput() {
        assertNoticeWithoutInput(new XMMNodeSequenceRule(XMGraphElement.XMGESTAT_MNODE_SEQUENCERULE));
    }

    @Test
    void neuralNetworkWithoutInput() {
        assertNoticeWithoutInput(new XMMNodeNeuralNetwork(XMGraphElement.XMGESTAT_MNODE_NEURALNETWORK));
    }

    @Test
    void neuralNetworkWithoutOutput() {
        assertNoticeWithoutOutput(new XMMNodeNeuralNetwork(XMGraphElement.XMGESTAT_MNODE_NEURALNETWORK));
    }

    @Test
    void samplingWithoutInput() {
        assertNoticeWithoutInput(new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING));
    }

    @Test
    void samplingWithoutOutput() {
        assertNoticeWithoutOutput(new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING));
    }

    @Test
    void columnSelectWithoutInput() {
        assertNoticeWithoutInput(new XMDNodeColumnSelect(XMGraphElement.XMGESTAT_DNODE_COLUMNSELECT));
    }

    @Test
    void columnSelectWithoutOutput() {
        assertNoticeWithoutOutput(new XMDNodeColumnSelect(XMGraphElement.XMGESTAT_DNODE_COLUMNSELECT));
    }

    @Test
    void dataQueryWithoutInput() {
        assertNoticeWithoutInput(new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY));
    }

    @Test
    void dataQueryWithoutOutput() {
        assertNoticeWithoutOutput(new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY));
    }
}
