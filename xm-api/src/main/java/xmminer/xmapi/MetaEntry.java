package xmminer.xmapi;

// 메타 파일의 키 하나에 쓰는 값(SPEC-20261224-rest-mnode-c45 REQ-5, REQ-6).
// value와 values 가운데 하나만 있습니다. values는 레거시 setProfiles처럼 ^로 이어 씁니다.
public record MetaEntry(String key, String value, String[] values) {
}
