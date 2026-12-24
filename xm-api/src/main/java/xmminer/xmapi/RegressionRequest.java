package xmminer.xmapi;

// 회귀 모델의 입력·출력 arc와 설정(SPEC-20261224-rest-mnode-regression REQ-3). 스키마·실행 요청이 씁니다.
public record RegressionRequest(String projectName, String metaFile, String nextMetaFile, String y, String[] x,
        boolean intercept) {
}
