package xmminer.xmapi;

// 앱과 같은 JVM에서 띄우는 REST 서버입니다(SPEC-20261225-rest-cutover REQ-3). 구현은 서버 모듈이 ServiceLoader로
// 등록하고, 클라이언트는 서버 모듈에 컴파일 의존 없이 이 인터페이스로만 부릅니다.
public interface LocalServer {

    // 서버를 띄울 때 넘기는 세션 토큰을 만듭니다.
    String newToken();

    // 서버를 띄우고 기본 URL을 돌려줍니다.
    String start(String token);

    void stop();
}
