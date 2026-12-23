package xmminer.xmclient.rest;

import java.time.Duration;

// 프록시 하나가 쥔 서버 핸들(SPEC-20261223-rest-table-vnode REQ-5, D-7). Initialize에서 열고 Finalize에서 닫습니다.
final class RemoteHandle {

    private final String kind;
    private volatile String id;

    RemoteHandle(String kind) {
        this.kind = kind;
    }

    // 핸들을 열고 레거시 Initialize의 반환 값을 돌려줍니다.
    int open(Object request) {
        return 0;
    }

    void close() {
    }

    // body가 null이면 본문 없이 POST합니다. type이 null이면 응답 본문을 읽지 않습니다.
    <T> T call(String method, Object body, Class<T> type, Duration timeout) {
        return null;
    }
}
