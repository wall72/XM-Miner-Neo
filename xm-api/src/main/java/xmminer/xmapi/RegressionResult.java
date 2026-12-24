package xmminer.xmapi;

// 성공한 회귀 실행의 계수와 {Y'Y, b'X'Y, 행 수}(SPEC-20261224-rest-mnode-regression REQ-12).
public record RegressionResult(double[] b, double[] ss) {
}
