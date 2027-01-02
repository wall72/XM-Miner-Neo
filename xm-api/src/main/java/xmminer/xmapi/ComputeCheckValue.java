package xmminer.xmapi;

// 새 컬럼 이름·수식 검사의 결과(SPEC-20270102-column-compute REQ-3).
// code는 ComputeCodes의 값이고, position은 수식 오류의 위치(0부터)입니다. 그 밖은 -1입니다.
public record ComputeCheckValue(String code, int position) {
}
