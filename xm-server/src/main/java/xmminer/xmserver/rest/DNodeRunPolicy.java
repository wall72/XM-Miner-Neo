package xmminer.xmserver.rest;

import xmminer.xmserver.xmgraph.xmdnode.xmdatamanage.CXMPartitioningRunMetaDataReader;
import xmminer.xmserver.xmgraph.xmdnode.xmdatamanage.CXMSamplingRunMetaDataReader;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;

// 분할·샘플링 실행 사전 조건(SPEC-20261224-rest-dnode-split REQ-7, REQ-8, D-3). 레거시 job=run의 setFileStatus가 읽는
// 메타를 같은 리더로 먼저 읽어, 끝나지 않거나 0으로 나누거나 범위를 벗어나는 값이면 false입니다. 메타를 읽지 못해도
// false입니다(레거시도 1을 돌려줌). 호출자는 exclusive 잠금 안에서 부릅니다.
// @cc:careful 레거시 실행 코드(XMBDNodePartitioning.randomPartition·orderedPartition, XMBDNodeSampling의 추출)의
// 반복 조건을 따릅니다. 그 코드를 바꾸면 여기 조건도 함께 봅니다.
final class DNodeRunPolicy {

    private static final int ORDERED = 1;

    private DNodeRunPolicy() {
    }

    static boolean partitioning(String project, String previousArc, String trainingArc, String validationArc) {
        CXMPartitioningRunMetaDataReader r = new CXMPartitioningRunMetaDataReader();
        if (r.setMetaData(project, previousArc, trainingArc, validationArc, "XMDNodePartitioning") != 0) {
            return false;
        }
        int total = r.getTotalRows();
        int training = r.getTrainingNumber();
        int validation = r.getValidationNumber();
        if (training < 0 || validation < 0 || (long) training + validation > total) {
            return false;
        }
        return r.getPartitionIndex() != ORDERED
                || (ranges(r.getTrainingValue(), total) && ranges(r.getValidationValue(), total));
    }

    // 구간마다 1 ≤ 시작 ≤ 끝 ≤ 전체이고, 한쪽 길이 합이 전체 이하입니다.
    private static boolean ranges(int[][] ranges, int total) {
        long sum = 0;
        for (int[] range : ranges) {
            if (range[0] < 1 || range[0] > range[1] || range[1] > total) {
                return false;
            }
            sum += (long) range[1] - range[0] + 1;
        }
        return sum <= total;
    }

    static boolean sampling(String project, String previousArc, String nextArc) {
        CXMSamplingRunMetaDataReader r = new CXMSamplingRunMetaDataReader();
        if (r.setMetaData(project, previousArc, nextArc, "XMDNodeSampling") != 0) {
            return false;
        }
        return XMBDNodeSampling.canSample(r.getTotalRows(), r.getSamplingNumber(), r.getSelectedIndex(),
                r.getCboxIndex(), r.getClusteringNumber());
    }
}
