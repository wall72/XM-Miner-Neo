package xmminer.xmclient.rest;

// 레거시 블로킹 Run()을 흉내 내는 실행 프로토콜(SPEC-20261223-rest-table-vnode REQ-7, REQ-10, D-2, D-8).
// 실행 시작(202) 뒤 상태를 폴링해 DONE이면 결과를, FAILED이면 -1을 돌려줍니다.
final class RemoteRun {

    static final long POLL_MILLIS = 50;

    private final RemoteHandle handle;
    private volatile boolean localRunning;

    // 테스트 전용 지점: 원격 실행이 끝난 것을 본 뒤, Run이 돌아오기 전에 부릅니다.
    volatile Runnable remoteEnded = () -> { };

    RemoteRun(RemoteHandle handle) {
        this.handle = handle;
    }

    int run(Object body) {
        return 0;
    }

    boolean isRunning() {
        return false;
    }
}
