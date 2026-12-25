package xmminer.xmapi;

// DB X노드 접속 요청(SPEC-20261225-rest-db-node REQ-4, D-1). 비밀번호는 이 요청 본문에만 실립니다.
// resetSettings가 true면 접속에 성공한 뒤 저장된 열·테이블 설정을 비웁니다.
public record DbConnectRequest(String projectName, String url, String loginId, String password,
        boolean resetSettings) {

    // 접속 정보가 로그나 예외 문구에 실리지 않게 합니다(REQ-6).
    @Override
    public String toString() {
        return "DbConnectRequest[redacted]";
    }
}
