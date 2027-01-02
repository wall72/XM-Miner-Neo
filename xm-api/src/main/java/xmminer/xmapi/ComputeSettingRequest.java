package xmminer.xmapi;

// Column Compute 노드의 새 컬럼 이름과 수식(SPEC-20270102-column-compute REQ-2, REQ-3).
// 검사·저장의 본문이고, 저장한 설정을 읽는 응답이기도 합니다(아직 없으면 둘 다 빈 문자열).
public record ComputeSettingRequest(String name, String formula) {
}
