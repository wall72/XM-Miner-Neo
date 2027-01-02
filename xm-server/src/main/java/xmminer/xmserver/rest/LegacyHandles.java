package xmminer.xmserver.rest;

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

    // Column Compute 데이터 노드(SPEC-20270102-column-compute REQ-2, REQ-4). runReady는 지난 setFileStatus가 job=run이고
    // 성공했을 때만 true입니다.
    static final class ColumnCompute {
        final XMBDNodeColumnCompute legacy;
        final RunSlot run = new RunSlot();
        volatile boolean runReady;

        ColumnCompute(XMBDNodeColumnCompute legacy) {
            this.legacy = legacy;
        }
    }

    // Episode Rule 모델 노드(SPEC-20270102-episode-rule REQ-2, REQ-4). runReady의 뜻은 ColumnCompute와 같습니다.
    static final class EpisodeRule {
        final XMBMNodeEpisodeRule legacy;
        final RunSlot run = new RunSlot();
        volatile boolean runReady;

        EpisodeRule(XMBMNodeEpisodeRule legacy) {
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

    // 연관·순차 규칙 모델 노드(SPEC-20261225-rest-mnode-rules REQ-1, REQ-6, REQ-9). 두 레거시 객체는 같은 이름의
    // 메서드를 갖지만 공통 형이 없어 여기서 맞춥니다. stop은 지난 실행 요청 뒤에 중지를 받았다는 표시이고, project·model은
    // 그 요청의 값입니다(순차 레거시는 Run이 m_bStop을 덮어쓰고 중지를 보지 않으므로 REST가 기억합니다).
    abstract static class Rule {
        final RunSlot run = new RunSlot();
        volatile boolean stop;
        volatile String project;
        volatile String model;

        abstract String getProfile(String project, String metaFile, String key);

        abstract void setProfile(String project, String metaFile, String key, String value);

        abstract void setSchema(String project, String ruleArc);

        abstract String isRuleComplete(String project, String parameterFile);

        abstract void prepare(String project, String parameterFile, String ruleArc);

        abstract int runLegacy();

        abstract void stopLegacy();

        abstract boolean isRunning();

        abstract int pbMin();

        abstract int pbMax();

        abstract int pbValue();

        abstract int transNumber();
    }

    static final class Association extends Rule {
        final XMBMNodeAssociationRule legacy;

        Association(XMBMNodeAssociationRule legacy) {
            this.legacy = legacy;
        }

        @Override
        String getProfile(String project, String metaFile, String key) {
            return legacy.getProfile(project, metaFile, key);
        }

        @Override
        void setProfile(String project, String metaFile, String key, String value) {
            legacy.setProfile(project, metaFile, key, value);
        }

        @Override
        void setSchema(String project, String ruleArc) {
            legacy.setSchema(project, ruleArc);
        }

        @Override
        String isRuleComplete(String project, String parameterFile) {
            return legacy.getIsRuleComplete(project, parameterFile);
        }

        @Override
        void prepare(String project, String parameterFile, String ruleArc) {
            legacy.setParameterFileName(parameterFile);
            legacy.setProjectName(project, ruleArc);
        }

        @Override
        int runLegacy() {
            return legacy.Run();
        }

        @Override
        void stopLegacy() {
            legacy.StopRunning();
        }

        @Override
        boolean isRunning() {
            return legacy.IsRunning();
        }

        @Override
        int pbMin() {
            return legacy.GetPBMin();
        }

        @Override
        int pbMax() {
            return legacy.GetPBMax();
        }

        @Override
        int pbValue() {
            return legacy.GetPBValue();
        }

        @Override
        int transNumber() {
            return legacy.getTransNumber();
        }
    }

    static final class Sequence extends Rule {
        final XMBMNodeSequenceRule legacy;

        Sequence(XMBMNodeSequenceRule legacy) {
            this.legacy = legacy;
        }

        @Override
        String getProfile(String project, String metaFile, String key) {
            return legacy.getProfile(project, metaFile, key);
        }

        @Override
        void setProfile(String project, String metaFile, String key, String value) {
            legacy.setProfile(project, metaFile, key, value);
        }

        @Override
        void setSchema(String project, String ruleArc) {
            legacy.setSchema(project, ruleArc);
        }

        @Override
        String isRuleComplete(String project, String parameterFile) {
            return legacy.getIsRuleComplete(project, parameterFile);
        }

        @Override
        void prepare(String project, String parameterFile, String ruleArc) {
            legacy.setParameterFileName(parameterFile);
            legacy.setProjectName(project, ruleArc);
        }

        @Override
        int runLegacy() {
            return legacy.Run();
        }

        // 레거시 StopRunning은 m_bStop만 바꾸고, 켜 두면 순차 반복이 규칙을 쓰지 않고 돌아옵니다. 계산은 끝까지 두고
        // 결과를 REST가 버립니다(D-1).
        @Override
        void stopLegacy() {
        }

        @Override
        boolean isRunning() {
            return legacy.IsRunning();
        }

        @Override
        int pbMin() {
            return legacy.GetPBMin();
        }

        @Override
        int pbMax() {
            return legacy.GetPBMax();
        }

        @Override
        int pbValue() {
            return legacy.GetPBValue();
        }

        @Override
        int transNumber() {
            return legacy.getTransNumber();
        }
    }

    // DB X노드(SPEC-20261225-rest-db-node REQ-2, REQ-10).
    static final class DbNode {
        final XMBXNodeDB legacy;
        final RunSlot run = new RunSlot();

        DbNode(XMBXNodeDB legacy) {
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
