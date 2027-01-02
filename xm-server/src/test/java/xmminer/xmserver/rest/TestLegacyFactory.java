package xmminer.xmserver.rest;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.springframework.context.annotation.Primary;

import xmminer.xmserver.xmgraph.XMBDialogVNode;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute.XMBDNodeColumnCompute;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeassociationrule.XMBMNodeAssociationRule;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule.XMBMNodeEpisodeRule;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodesequencerule.XMBMNodeSequenceRule;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetwork;
import xmminer.xmserver.xmgraph.xmmnode.xmmnoderegression.XMBMNodeRegression;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmlib.XMBCORBAFTable;
import xmminer.xmserver.xmlib.XMBCORBATable;

// 테스트 전용 레거시 객체 공급자(SPEC-20261223-rest-table-vnode AC-2, AC-3, AC-4).
// @Component가 아니라서 컴포넌트 스캔에 잡히지 않고, XmServer.start의 추가 소스로 넣을 때만 쓰입니다.
// 만든 객체 수를 세고, 테스트가 정한 공급자가 있으면 그 객체를 돌려줍니다(없으면 실제 레거시 객체).
@Primary
public class TestLegacyFactory extends LegacyFactory {

    static final AtomicInteger CREATED = new AtomicInteger();

    static volatile Supplier<XMBCORBATable> tables;
    static volatile Supplier<XMBCORBAFTable> fTables;
    static volatile Supplier<XMBDialogVNode> vNodes;
    // 파일 X노드(SPEC-20261224-rest-file-xnode AC-1~AC-4).
    static volatile Supplier<XMBXNodeFile> xNodeFiles;

    // 분할·샘플링 데이터 노드(SPEC-20261224-rest-dnode-split AC-1~AC-3).
    static volatile Supplier<XMBDNodePartitioning> partitionings;
    static volatile Supplier<XMBDNodeSampling> samplings;

    @Override
    public XMBDNodePartitioning newPartitioning() {
        CREATED.incrementAndGet();
        Supplier<XMBDNodePartitioning> s = partitionings;
        return s == null ? super.newPartitioning() : s.get();
    }

    @Override
    public XMBDNodeSampling newSampling() {
        CREATED.incrementAndGet();
        Supplier<XMBDNodeSampling> s = samplings;
        return s == null ? super.newSampling() : s.get();
    }

    // 열 선택·계산·질의 데이터 노드(SPEC-20261224-rest-dnode-query AC-1~AC-3).
    static volatile Supplier<XMBDNodeColumnSelect> columnSelects;
    static volatile Supplier<XMBDNodeCalculate> calculates;
    static volatile Supplier<XMBDNodeDataQuery> dataQueries;

    @Override
    public XMBDNodeColumnSelect newColumnSelect() {
        CREATED.incrementAndGet();
        Supplier<XMBDNodeColumnSelect> s = columnSelects;
        return s == null ? super.newColumnSelect() : s.get();
    }

    @Override
    public XMBDNodeCalculate newCalculate() {
        CREATED.incrementAndGet();
        Supplier<XMBDNodeCalculate> s = calculates;
        return s == null ? super.newCalculate() : s.get();
    }

    @Override
    public XMBDNodeDataQuery newDataQuery() {
        CREATED.incrementAndGet();
        Supplier<XMBDNodeDataQuery> s = dataQueries;
        return s == null ? super.newDataQuery() : s.get();
    }

    // Column Compute 데이터 노드(SPEC-20270102-column-compute AC-5).
    static volatile Supplier<XMBDNodeColumnCompute> columnComputes;

    @Override
    public XMBDNodeColumnCompute newColumnCompute() {
        CREATED.incrementAndGet();
        Supplier<XMBDNodeColumnCompute> s = columnComputes;
        return s == null ? super.newColumnCompute() : s.get();
    }

    // 신경망 모델 노드(SPEC-20261224-rest-mnode-neural AC-1~AC-3).
    static volatile Supplier<XMBMNodeNeuralNetwork> neuralNetworks;

    @Override
    public XMBMNodeNeuralNetwork newNeuralNetwork() {
        CREATED.incrementAndGet();
        Supplier<XMBMNodeNeuralNetwork> s = neuralNetworks;
        return s == null ? super.newNeuralNetwork() : s.get();
    }

    // C4.5 모델 노드(SPEC-20261224-rest-mnode-c45 AC-1~AC-3).
    static volatile Supplier<XMBMNodeC45> c45s;

    @Override
    public XMBMNodeC45 newC45() {
        CREATED.incrementAndGet();
        Supplier<XMBMNodeC45> s = c45s;
        return s == null ? super.newC45() : s.get();
    }

    // 회귀 모델 노드(SPEC-20261224-rest-mnode-regression AC-1, AC-2).
    static volatile Supplier<XMBMNodeRegression> regressions;

    @Override
    public XMBMNodeRegression newRegression() {
        CREATED.incrementAndGet();
        Supplier<XMBMNodeRegression> s = regressions;
        return s == null ? super.newRegression() : s.get();
    }

    // 연관·순차 규칙 모델 노드(SPEC-20261225-rest-mnode-rules AC-1~AC-3).
    static volatile Supplier<XMBMNodeAssociationRule> associationRules;
    static volatile Supplier<XMBMNodeSequenceRule> sequenceRules;

    @Override
    public XMBMNodeAssociationRule newAssociationRule() {
        CREATED.incrementAndGet();
        Supplier<XMBMNodeAssociationRule> s = associationRules;
        return s == null ? super.newAssociationRule() : s.get();
    }

    @Override
    public XMBMNodeSequenceRule newSequenceRule() {
        CREATED.incrementAndGet();
        Supplier<XMBMNodeSequenceRule> s = sequenceRules;
        return s == null ? super.newSequenceRule() : s.get();
    }

    // Episode Rule 모델 노드(SPEC-20270102-episode-rule AC-6).
    static volatile Supplier<XMBMNodeEpisodeRule> episodeRules;

    @Override
    public XMBMNodeEpisodeRule newEpisodeRule() {
        CREATED.incrementAndGet();
        Supplier<XMBMNodeEpisodeRule> s = episodeRules;
        return s == null ? super.newEpisodeRule() : s.get();
    }

    static void reset() {
        CREATED.set(0);
        episodeRules = null;
        associationRules = null;
        sequenceRules = null;
        regressions = null;
        c45s = null;
        neuralNetworks = null;
        columnSelects = null;
        columnComputes = null;
        calculates = null;
        dataQueries = null;
        partitionings = null;
        samplings = null;
        tables = null;
        fTables = null;
        vNodes = null;
        xNodeFiles = null;
    }

    @Override
    public XMBXNodeFile newXNodeFile() {
        CREATED.incrementAndGet();
        Supplier<XMBXNodeFile> s = xNodeFiles;
        return s == null ? super.newXNodeFile() : s.get();
    }

    @Override
    public XMBCORBATable newTable() {
        CREATED.incrementAndGet();
        Supplier<XMBCORBATable> s = tables;
        return s == null ? super.newTable() : s.get();
    }

    @Override
    public XMBCORBAFTable newFTable() {
        CREATED.incrementAndGet();
        Supplier<XMBCORBAFTable> s = fTables;
        return s == null ? super.newFTable() : s.get();
    }

    @Override
    public XMBDialogVNode newVNode() {
        CREATED.incrementAndGet();
        Supplier<XMBDialogVNode> s = vNodes;
        return s == null ? super.newVNode() : s.get();
    }
}
