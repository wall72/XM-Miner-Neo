package xmminer.xmserver.rest;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import org.springframework.stereotype.Component;

import xmminer.xmserver.ServerText;

// 핸들 컨트롤러가 함께 쓰는 호출 규칙(SPEC-20261223-rest-table-vnode REQ-5, REQ-6, REQ-7, REQ-8).
// 핸들은 잠금 안에서 찾습니다. 그래서 닫히는 중인 핸들의 레거시 객체를 부르지 않고, 없거나 다른 종류면 레거시 메서드를
// 부르기 전에 404입니다. 요청 스레드는 잠금을 2초까지만 기다리고(409 BUSY), 실행 작업 스레드만 끝까지 기다립니다(D-12).
@Component
public class HandleCalls {

    private final SessionRegistry registry;

    public HandleCalls(SessionRegistry registry) {
        this.registry = registry;
    }

    // factory(레거시 객체 생성과 Initialize)는 exclusive 안에서 돕니다.
    <H> String open(String sessionId, Supplier<H> factory) {
        return registry.open(sessionId, factory);
    }

    <H, R> R exclusive(String sessionId, String handleId, Class<H> type, Function<H, R> call) {
        return registry.exclusive(sessionId, () -> call.apply(registry.handle(sessionId, handleId, type)));
    }

    // 진행 값·실행 상태·중지 요청입니다. 실행이 exclusive를 잡고 있어도 기다리지 않습니다.
    <H, R> R concurrent(String sessionId, String handleId, Class<H> type, Function<H, R> call) {
        return registry.concurrent(sessionId, () -> call.apply(registry.handle(sessionId, handleId, type)));
    }

    <H> void close(String sessionId, String handleId, Class<H> type, Consumer<H> finalizer) {
        registry.closeHandle(sessionId, handleId, type, finalizer);
    }

    // 실행 슬롯을 RUNNING으로 두고(이미 RUNNING이면 409), 데몬 작업 스레드에서 exclusive 잠금을 잡은 채 레거시 Run을
    // 부른 뒤 바로 돌아옵니다(202, REQ-7, D-2). Run이 던지면 FAILED·-1이고 예외 메시지·스택 트레이스는 응답에도
    // 표준 출력·오류에도 쓰지 않습니다(REQ-8).
    <H> void startRun(String sessionId, String handleId, Class<H> type, Function<H, RunSlot> slotOf,
            ToIntFunction<H> run) {
        startRun(sessionId, handleId, type, slotOf, h -> { }, run);
    }

    // beforeStart는 슬롯을 RUNNING으로 둔 뒤(두 번째 시작이 409이면 부르지 않음), 202 전에 요청 스레드에서 돕니다.
    // 파일 X노드는 여기서 새 Keeper를 둡니다(SPEC-20261224-rest-file-xnode REQ-6, D-3). 던지면 슬롯은 FAILED입니다.
    <H> void startRun(String sessionId, String handleId, Class<H> type, Function<H, RunSlot> slotOf,
            Consumer<H> beforeStart, ToIntFunction<H> run) {
        H target = concurrent(sessionId, handleId, type, Function.identity());
        RunSlot slot = slotOf.apply(target);
        slot.begin();
        try {
            beforeStart.accept(target);
        } catch (RuntimeException e) {
            slot.fail();
            throw e;
        }
        // 작업 스레드의 진행 설명과 오류 문구는 실행을 시작한 요청의 언어입니다(SPEC-20261231-ui-language-server REQ-4).
        String language = ServerText.language();
        Thread worker = new Thread(() -> {
            ServerText.setLanguage(language);
            try {
                // 작업 스레드는 잠금 대기 시간 없이 기다립니다(SessionRegistry.exclusiveWaiting, D-12).
                slot.finish(registry.exclusiveWaiting(sessionId,
                        () -> run.applyAsInt(registry.handle(sessionId, handleId, type))));
            } catch (Throwable e) {
                slot.fail();
            }
        }, "xm-legacy-run");
        worker.setDaemon(true);
        worker.start();
    }
}
