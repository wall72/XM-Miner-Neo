package xmminer.xmapi;

// 분할 노드 setFileStatus의 본문(SPEC-20261224-rest-dnode-split REQ-3, REQ-7).
public record PartitioningStatusRequest(String projectName, String previousArc, String trainingArc,
        String validationArc, String job) {
}
