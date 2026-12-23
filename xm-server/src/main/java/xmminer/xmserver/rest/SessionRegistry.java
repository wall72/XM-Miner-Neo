package xmminer.xmserver.rest;

import java.util.function.Supplier;

import org.springframework.stereotype.Component;

// 세션과 레거시 객체 핸들의 레지스트리(SPEC-20261223-rest-foundation REQ-7, REQ-8, REQ-9, D-4, D-5).
// 골격: 잠금·한도·검사는 아직 없습니다.
@Component
public class SessionRegistry {

    public static final int DEFAULT_MAX_SESSIONS = 16;
    public static final int DEFAULT_MAX_HANDLES_PER_SESSION = 1024;

    public SessionRegistry() {
        this(DEFAULT_MAX_SESSIONS, DEFAULT_MAX_HANDLES_PER_SESSION);
    }

    SessionRegistry(int maxSessions, int maxHandlesPerSession) {
    }

    public String create() {
        return null;
    }

    public void close(String sessionId) {
    }

    public String open(String sessionId, Supplier<?> factory) {
        return null;
    }

    public Object handle(String sessionId, String handleId) {
        return null;
    }

    public <T> T exclusive(String sessionId, Supplier<T> call) {
        return call.get();
    }

    public <T> T concurrent(String sessionId, Supplier<T> call) {
        return call.get();
    }
}
