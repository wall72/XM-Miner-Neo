package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;

// 레거시 블로킹 Run()을 흉내 내는 실행 프로토콜(SPEC-20261223-rest-table-vnode REQ-7, REQ-10, D-2, D-8).
// 실행 시작(202) 뒤 상태를 폴링해 DONE이면 결과를, FAILED이면 -1을 돌려줍니다.
// 레거시 진행 스레드는 IsRunning()이 false가 되면 창을 닫고, 그 뒤 주 스레드가 Run의 반환 값(m_retRun)을 읽습니다.
// 그래서 이 프록시의 Run이 아직 돌아오지 않았으면 원격 실행이 끝났어도 IsRunning은 true입니다(REQ-10).
// 원격 상태가 FAILED이면 레거시 IsRunning이 true로 남아도 false입니다(D-8: 진행 루프가 끝나지 않는 결함을 피함).
final class RemoteRun {

    // 폴링 간격의 시작과 상한(D-14).
    static final long POLL_START_MILLIS = 50;
    static final long POLL_MAX_MILLIS = 500;

    // 폴링 사이의 대기입니다. 테스트가 대기 시간을 기록할 때 바꿉니다.
    interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private final RemoteHandle handle;
    private volatile boolean localRunning;

    // 테스트 전용 지점: 원격 실행이 끝난 것을 본 뒤, Run이 돌아오기 전에 부릅니다.
    volatile Runnable remoteEnded = () -> { };
    volatile Sleeper sleeper = Thread::sleep;

    RemoteRun(RemoteHandle handle) {
        this.handle = handle;
    }

    // body는 실행 인자(F표의 열 이름), 없으면 null입니다. 레거시처럼 끝날 때까지 기다리고 시간 제한은 없습니다.
    int run(Object body) {
        localRunning = true;
        boolean interrupted = false;
        try {
            RunStatus s = handle.call(ApiPaths.RUN, body, RunStatus.class, XmRemote.SHORT_CALL);
            long delay = POLL_START_MILLIS;
            while (RunStates.RUNNING.equals(s.state())) {
                try {
                    sleeper.sleep(delay);
                    // 실행마다 POLL_START_MILLIS에서 시작해 두 배씩 늘리고 POLL_MAX_MILLIS에서 멈춥니다(D-14, 감사 N4).
                    delay = Math.min(delay * 2, POLL_MAX_MILLIS);
                } catch (InterruptedException e) {
                    // 레거시 Run은 인터럽트로 끝나지 않습니다. 끝난 뒤 인터럽트 상태를 되돌립니다.
                    interrupted = true;
                }
                s = handle.call(ApiPaths.RUN_STATUS, null, RunStatus.class, XmRemote.SHORT_CALL);
            }
            remoteEnded.run();
            return RunStates.DONE.equals(s.state()) ? s.result() : RunStates.FAILED_RESULT;
        } finally {
            localRunning = false;
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    boolean isRunning() {
        if (localRunning) {
            return true;
        }
        RunStatus s = handle.call(ApiPaths.RUN_STATUS, null, RunStatus.class, XmRemote.SHORT_CALL);
        return s.running() && !RunStates.FAILED.equals(s.state());
    }
}
