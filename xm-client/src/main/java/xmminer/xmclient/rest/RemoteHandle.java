package xmminer.xmclient.rest;

import java.time.Duration;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.HandleResponse;
import xmminer.xmclient.XMText;

// 프록시 하나가 쥔 서버 핸들(SPEC-20261223-rest-table-vnode REQ-5, D-7). Initialize에서 열고 Finalize에서 닫습니다.
// 레거시 V노드처럼 Finalize 뒤 Initialize를 다시 부르면 새 핸들을 엽니다.
final class RemoteHandle {

    private final String kind;
    private volatile String id;

    RemoteHandle(String kind) {
        this.kind = kind;
    }

    // 핸들을 열고 레거시 Initialize의 반환 값을 돌려줍니다(D-6: 긴 호출).
    int open(Object request) {
        XmRemote.Connection c = XmRemote.connection();
        HandleResponse r = c.client().post(ApiPaths.handles(c.sessionId(), kind), request, HandleResponse.class,
                XmRemote.LONG_CALL);
        id = r.handle();
        return r.result();
    }

    // 파일 X노드 프록시는 첫 setProjectInfo에서만 핸들을 엽니다(SPEC-20261224-rest-file-xnode D-2).
    boolean isOpen() {
        return id != null;
    }

    // 열린 핸들이 없으면 아무것도 하지 않습니다.
    void close() {
        String h = id;
        if (h == null) {
            return;
        }
        try {
            XmRemote.Connection c = XmRemote.connection();
            c.client().delete(ApiPaths.handle(c.sessionId(), kind, h), XmRemote.SHORT_CALL);
        } finally {
            id = null;
        }
    }

    // body가 null이면 본문 없이 POST합니다. type이 null이면 응답 본문을 읽지 않습니다.
    <T> T call(String method, Object body, Class<T> type, Duration timeout) {
        String h = id;
        if (h == null) {
            throw new XmApiException(0, ErrorCodes.NOT_FOUND, "No open handle", XMText.get("api.noHandle"));
        }
        XmRemote.Connection c = XmRemote.connection();
        return c.client().post(ApiPaths.call(c.sessionId(), kind, h, method), body, type, timeout);
    }
}
