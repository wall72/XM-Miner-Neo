package xmminer.xmclient.rest;

// DB X노드 호출 실패(SPEC-20261225-rest-db-node D-5). message는 화면에 보일 선택 언어 문구입니다.
public final class DbNodeException extends Exception {

    DbNodeException(String message) {
        super(message);
    }
}
