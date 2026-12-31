package xmminer.xmserver.rest;

// DB X노드의 접속·조회·저장 실패(SPEC-20261225-rest-db-node REQ-3, REQ-6): 409 DB_FAILED.
// @cc:careful message는 응답에 그대로 실립니다. 서버가 만든 ServerText 문구(요청의 언어. 오류 코드, SQLState,
// 행 번호 포함)만 넣고 요청 값이나 드라이버 문구는 넣지 않습니다.
public class DbFailedException extends RuntimeException {

    DbFailedException(String message) {
        super(message, null, false, false);
    }
}
