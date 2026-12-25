package xmminer.xmclient.rest;

import xmminer.xmapi.LocalServer;

// 시작이 링크 오류를 던지는 로컬 서버입니다(SPEC-20261225-rest-cutover AC-4).
public final class UnlinkableLocalServer implements LocalServer {

    static final String CAUSE = "XM_SENTINEL_LINK_CAUSE_61";

    @Override
    public String newToken() {
        return "token";
    }

    @Override
    public String start(String token) {
        throw new NoClassDefFoundError(CAUSE);
    }

    @Override
    public void stop() {
    }
}
