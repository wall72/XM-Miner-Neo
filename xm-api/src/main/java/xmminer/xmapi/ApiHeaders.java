package xmminer.xmapi;

// 실행 토큰 헤더(SPEC-20261223-rest-foundation REQ-5, D-9).
public final class ApiHeaders {

    public static final String TOKEN = "X-XM-Token";

    // 클라이언트의 화면 언어(ko·en). 서버가 만드는 화면 문구의 언어를 정합니다(SPEC-20261231-ui-language-server D-1).
    public static final String LANGUAGE = "X-XM-Language";

    private ApiHeaders() {
    }
}
