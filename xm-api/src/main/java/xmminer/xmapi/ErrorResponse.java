package xmminer.xmapi;

// 오류 응답 본문: 고정 영문 code와 message만 담습니다(SPEC-20261223-rest-foundation REQ-10).
public record ErrorResponse(String code, String message) {
}
