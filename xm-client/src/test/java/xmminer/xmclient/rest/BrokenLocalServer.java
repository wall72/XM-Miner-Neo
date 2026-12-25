package xmminer.xmclient.rest;

import xmminer.xmapi.LocalServer;

// 생성자가 던지는 로컬 서버입니다(SPEC-20261225-rest-cutover AC-4). ServiceLoader가 만들 수 있게 public입니다.
public final class BrokenLocalServer implements LocalServer {

    static final String CAUSE = "XM_SENTINEL_CONSTRUCT_CAUSE_61";

    static int constructed;

    public BrokenLocalServer() {
        constructed++;
        throw new IllegalStateException(CAUSE);
    }

    @Override
    public String newToken() {
        return "";
    }

    @Override
    public String start(String token) {
        return "";
    }

    @Override
    public void stop() {
    }
}
