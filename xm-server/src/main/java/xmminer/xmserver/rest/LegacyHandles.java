package xmminer.xmserver.rest;

import xmminer.xmserver.xmgraph.XMBDialogVNode;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetwork;
import xmminer.xmserver.xmgraph.xmmnode.xmmnoderegression.XMBMNodeRegression;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmlib.XMBCORBAFTable;
import xmminer.xmserver.xmlib.XMBCORBATable;

// 레지스트리에 넣는 핸들 종류별 값(SPEC-20261223-rest-table-vnode REQ-5, REQ-6, REQ-7).
// 종류는 이 클래스로 가립니다. 다른 종류의 핸들 ID로 부르면 404입니다.
final class LegacyHandles {

    private LegacyHandles() {
    }

    static final class Table {
        final XMBCORBATable legacy;

        Table(XMBCORBATable legacy) {
            this.legacy = legacy;
        }
    }

    static final class FTable {
        final XMBCORBAFTable legacy;
        final RunSlot run = new RunSlot();

        FTable(XMBCORBAFTable legacy) {
            this.legacy = legacy;
        }
    }

    // 파일 X노드(SPEC-20261224-rest-file-xnode REQ-1, REQ-3, REQ-6, D-2). 레거시 필드는 package-private이라 REST가
    // 읽지 못하므로, 프로젝트 이름(업로드 위치)과 지난 getLines의 검사한 파일(다음·이전 줄을 쓰는 때 다시 검사)을 둡니다.
    static final class XNodeFile {
        final XMBXNodeFile legacy;
        final RunSlot run = new RunSlot();
        volatile String project;
        volatile FilePath previewFile;

        XNodeFile(XMBXNodeFile legacy, String project) {
            this.legacy = legacy;
            this.project = project;
        }
    }

    // 분할·샘플링 데이터 노드(SPEC-20261224-rest-dnode-split REQ-1, REQ-8, D-5). runReady는 지난 setFileStatus가
    // job=run이고 실행 사전 조건과 레거시 호출이 모두 성공했을 때만 true입니다. false면 실행 시작을 거절합니다.
    static final class Partitioning {
        final XMBDNodePartitioning legacy;
        final RunSlot run = new RunSlot();
        volatile boolean runReady;

        Partitioning(XMBDNodePartitioning legacy) {
            this.legacy = legacy;
        }
    }

    static final class Sampling {
        final XMBDNodeSampling legacy;
        final RunSlot run = new RunSlot();
        volatile boolean runReady;

        Sampling(XMBDNodeSampling legacy) {
            this.legacy = legacy;
        }
    }

    // 열 선택·계산·질의 데이터 노드(SPEC-20261224-rest-dnode-query REQ-1, REQ-5~REQ-7).
    static final class ColumnSelect {
        final XMBDNodeColumnSelect legacy;

        ColumnSelect(XMBDNodeColumnSelect legacy) {
            this.legacy = legacy;
        }
    }

    // columns는 지난 setCalColumnList의 열 수입니다(setCalColumnType의 길이 검사, REQ-6). 없으면 -1입니다.
    static final class Calculate {
        final XMBDNodeCalculate legacy;
        final RunSlot run = new RunSlot();
        volatile int columns = -1;

        Calculate(XMBDNodeCalculate legacy) {
            this.legacy = legacy;
        }
    }

    // columns는 지난 성공한 setFileStatus의 열 수입니다(질의 배열의 길이·열 번호 검사, REQ-6). 없으면 -1입니다.
    static final class DataQuery {
        final XMBDNodeDataQuery legacy;
        final RunSlot run = new RunSlot();
        volatile int columns = -1;

        DataQuery(XMBDNodeDataQuery legacy) {
            this.legacy = legacy;
        }
    }

    // 신경망 모델 노드(SPEC-20261224-rest-mnode-neural REQ-1, REQ-7).
    static final class NeuralNetwork {
        final XMBMNodeNeuralNetwork legacy;
        final RunSlot run = new RunSlot();

        NeuralNetwork(XMBMNodeNeuralNetwork legacy) {
            this.legacy = legacy;
        }
    }

    // C4.5 모델 노드(SPEC-20261224-rest-mnode-c45 REQ-1, REQ-7).
    static final class C45 {
        final XMBMNodeC45 legacy;
        final RunSlot run = new RunSlot();

        C45(XMBMNodeC45 legacy) {
            this.legacy = legacy;
        }
    }

    // 회귀 모델 노드(SPEC-20261224-rest-mnode-regression REQ-1, REQ-5).
    static final class Regression {
        final XMBMNodeRegression legacy;
        final RunSlot run = new RunSlot();

        Regression(XMBMNodeRegression legacy) {
            this.legacy = legacy;
        }
    }

    static final class VNode {
        final XMBDialogVNode legacy;
        final RunSlot run = new RunSlot();

        VNode(XMBDialogVNode legacy) {
            this.legacy = legacy;
        }
    }
}
