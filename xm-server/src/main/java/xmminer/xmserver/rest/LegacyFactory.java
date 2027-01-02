package xmminer.xmserver.rest;

import org.springframework.stereotype.Component;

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
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XMBXNodeDB;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmlib.XMBCORBAFTable;
import xmminer.xmserver.xmlib.XMBCORBATable;

// 레거시 서버 객체를 만듭니다(SPEC-20261223-rest-table-vnode REQ-3).
// 테스트는 XmServer.start의 추가 소스로 @Primary 하위 클래스를 넣어 호출을 세거나 실행을 막습니다.
@Component
public class LegacyFactory {

    public XMBCORBATable newTable() {
        return new XMBCORBATable();
    }

    public XMBCORBAFTable newFTable() {
        return new XMBCORBAFTable();
    }

    public XMBDialogVNode newVNode() {
        return new XMBDialogVNode();
    }

    // 파일 X노드(SPEC-20261224-rest-file-xnode REQ-1).
    public XMBXNodeFile newXNodeFile() {
        return new XMBXNodeFile();
    }

    // 분할·샘플링 데이터 노드(SPEC-20261224-rest-dnode-split REQ-1).
    public XMBDNodePartitioning newPartitioning() {
        return new XMBDNodePartitioning();
    }

    public XMBDNodeSampling newSampling() {
        return new XMBDNodeSampling();
    }

    // 열 선택·계산·질의 데이터 노드(SPEC-20261224-rest-dnode-query REQ-1).
    public XMBDNodeColumnSelect newColumnSelect() {
        return new XMBDNodeColumnSelect();
    }

    public XMBDNodeCalculate newCalculate() {
        return new XMBDNodeCalculate();
    }

    public XMBDNodeDataQuery newDataQuery() {
        return new XMBDNodeDataQuery();
    }

    // Column Compute 데이터 노드(SPEC-20270102-column-compute REQ-2).
    public XMBDNodeColumnCompute newColumnCompute() {
        return new XMBDNodeColumnCompute();
    }

    // 신경망 모델 노드(SPEC-20261224-rest-mnode-neural REQ-1).
    public XMBMNodeNeuralNetwork newNeuralNetwork() {
        return new XMBMNodeNeuralNetwork();
    }

    // C4.5 모델 노드(SPEC-20261224-rest-mnode-c45 REQ-1).
    public XMBMNodeC45 newC45() {
        return new XMBMNodeC45();
    }

    // 회귀 모델 노드(SPEC-20261224-rest-mnode-regression REQ-1).
    public XMBMNodeRegression newRegression() {
        return new XMBMNodeRegression();
    }

    // 연관·순차 규칙 모델 노드(SPEC-20261225-rest-mnode-rules REQ-1).
    public XMBMNodeAssociationRule newAssociationRule() {
        return new XMBMNodeAssociationRule();
    }

    public XMBMNodeSequenceRule newSequenceRule() {
        return new XMBMNodeSequenceRule();
    }

    // Episode Rule 모델 노드(SPEC-20270102-episode-rule REQ-2).
    public XMBMNodeEpisodeRule newEpisodeRule() {
        return new XMBMNodeEpisodeRule();
    }

    // DB X노드(SPEC-20261225-rest-db-node REQ-2).
    public XMBXNodeDB newDbNode() {
        return new XMBXNodeDB();
    }
}
