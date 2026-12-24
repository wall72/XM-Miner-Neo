package xmminer.xmserver.rest;

import xmminer.xmserver.xmgraph.xmdnode.xmdatamanage.CXMPartitioningRunMetaDataReader;
import xmminer.xmserver.xmgraph.xmdnode.xmdatamanage.CXMSamplingRunMetaDataReader;

// 분할·샘플링 실행 사전 조건(SPEC-20261224-rest-dnode-split REQ-7, REQ-8, D-3). 레거시 job=run의 setFileStatus가 읽는
// 메타를 같은 리더로 먼저 읽어, 끝나지 않거나 0으로 나누거나 범위를 벗어나는 값이면 false입니다. 메타를 읽지 못해도
// false입니다(레거시도 1을 돌려줌). 호출자는 exclusive 잠금 안에서 부릅니다.
// @cc:careful 레거시 실행 코드(XMBDNodePartitioning.randomPartition·orderedPartition, XMBDNodeSampling의 추출)의
// 반복 조건을 따릅니다. 그 코드를 바꾸면 여기 조건도 함께 봅니다.
final class DNodeRunPolicy {

    private static final int ORDERED = 1;
    private static final int CLUSTER = 1;
    private static final int SYSTEMATIC = 2;
    private static final int WITHOUT_REPLACEMENT = 0;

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
        int total = r.getTotalRows();
        int number = r.getSamplingNumber();
        int method = r.getSelectedIndex();
        boolean withoutReplacement = r.getCboxIndex() == WITHOUT_REPLACEMENT;
        if (number < 1) {
            return false;
        }
        // 체계적 추출은 K = 전체 / 샘플 수가 1 이상이어야 합니다.
        if ((withoutReplacement || method == SYSTEMATIC) && number > total) {
            return false;
        }
        if (method != CLUSTER) {
            return true;
        }
        int clusters = r.getClusteringNumber();
        if (clusters < 1 || clusters > total) {
            return false;
        }
        return !withoutReplacement || sharesFit(total, number, clusters);
    }

    // 비복원 군집 추출: 몫은 number / clusters(앞의 number % clusters개 군집은 1 더), 군집 크기는
    // total / clusters(마지막 군집은 나머지 포함)입니다. 마지막 군집은 몫에 1이 더해지지 않고 크기가 가장 작지 않으므로,
    // 가장 큰 몫(첫 군집)이 가장 작은 크기에 들어가면 모두 들어갑니다.
    private static boolean sharesFit(int total, int number, int clusters) {
        int largestShare = number / clusters + (number % clusters > 0 ? 1 : 0);
        return largestShare <= total / clusters;
    }
}
