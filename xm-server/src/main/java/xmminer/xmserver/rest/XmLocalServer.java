package xmminer.xmserver.rest;

import xmminer.xmapi.LocalServer;

// 클라이언트가 ServiceLoader로 찾는 로컬 서버 구현입니다(SPEC-20261225-rest-cutover REQ-3). 등록은
// META-INF/services/xmminer.xmapi.LocalServer이고, 일은 XmServer가 합니다.
public final class XmLocalServer implements LocalServer {

    @Override
    public String newToken() {
        return XmServer.newToken();
    }

    @Override
    public String start(String token) {
        return XmServer.start(token);
    }

    @Override
    public void stop() {
        XmServer.stop();
    }
}
