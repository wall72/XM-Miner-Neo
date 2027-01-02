package xmminer.xmapi;

// Episode Rule 노드의 설정(SPEC-20270102-episode-rule REQ-2, D-3, D-7). 검사·저장의 본문이고, 저장한 설정을 읽는
// 응답이기도 합니다. 아직 저장하지 않았으면 두 필드는 빈 문자열이고 나머지는 기본값입니다.
// window는 양의 정수, minFrequency와 minConfidence는 백분율이며 입력한 글자 그대로입니다. unit은 EpisodeCodes의
// 단위입니다.
public record EpisodeSettingRequest(String timeField, String eventField, String window, String unit,
        String minFrequency, String minConfidence, int maxLength) {
}
