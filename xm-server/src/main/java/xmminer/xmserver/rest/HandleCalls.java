package xmminer.xmserver.rest;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import org.springframework.stereotype.Component;

import xmminer.xmapi.RunStatus;

// 핸들 컨트롤러가 함께 쓰는 호출 규칙(SPEC-20261223-rest-table-vnode REQ-5, REQ-6, REQ-7, REQ-8).
@Component
public class HandleCalls {

    private final SessionRegistry registry;

    public HandleCalls(SessionRegistry registry) {
        this.registry = registry;
    }

    <H> String open(String sessionId, Supplier<H> factory) {
        return null;
    }

    <H, R> R exclusive(String sessionId, String handleId, Class<H> type, Function<H, R> call) {
        return null;
    }

    <H, R> R concurrent(String sessionId, String handleId, Class<H> type, Function<H, R> call) {
        return null;
    }

    <H> void close(String sessionId, String handleId, Class<H> type, Consumer<H> finalizer) {
    }

    <H> RunStatus startRun(String sessionId, String handleId, Class<H> type, Function<H, RunSlot> slot,
            ToIntFunction<H> run) {
        return null;
    }
}
