package xmminer.xmserver.rest;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.springframework.stereotype.Component;

// 세션과 레거시 객체 핸들의 레지스트리(SPEC-20261223-rest-foundation REQ-7, REQ-8, REQ-9, D-4, D-5).
// 레거시 서버 객체는 정적 상태를 공유하므로 exclusive는 세션과 상관없이 서버 전체에서 하나씩 돕니다.
// concurrent(진행 조회·중지)는 그 잠금을 기다리지 않습니다. 레거시처럼 오래된 값을 볼 수 있습니다.
// 세션·핸들을 검사한 뒤에만 공급자와 호출을 부릅니다.
@Component
public class SessionRegistry {

    public static final int DEFAULT_MAX_SESSIONS = 16;
    public static final int DEFAULT_MAX_HANDLES_PER_SESSION = 1024;

    // 요청 스레드가 exclusive 잠금을 기다리는 최대 시간(SPEC-20261223-rest-table-vnode REQ-6, D-12).
    public static final Duration LOCK_WAIT = Duration.ofSeconds(2);

    // 세션·핸들 ID는 SecureRandom 128비트를 패딩 없는 Base64url로 씁니다(22자).
    private static final int ID_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ReentrantLock exclusiveLock = new ReentrantLock(true);
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final int maxSessions;
    private final int maxHandlesPerSession;

    private static final class Session {
        final Map<String, Object> handles = new ConcurrentHashMap<>();
    }

    public SessionRegistry() {
        this(DEFAULT_MAX_SESSIONS, DEFAULT_MAX_HANDLES_PER_SESSION);
    }

    SessionRegistry(int maxSessions, int maxHandlesPerSession) {
        this.maxSessions = maxSessions;
        this.maxHandlesPerSession = maxHandlesPerSession;
    }

    private static String newId() {
        byte[] b = new byte[ID_BYTES];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private Session session(String sessionId) {
        Session s = sessionId == null ? null : sessions.get(sessionId);
        if (s == null) {
            throw new UnknownSessionException();
        }
        return s;
    }

    public String create() {
        synchronized (sessions) {
            if (sessions.size() >= maxSessions) {
                throw new LimitExceededException();
            }
            String id = newId();
            while (sessions.putIfAbsent(id, new Session()) != null) {
                id = newId();
            }
            return id;
        }
    }

    public void close(String sessionId) {
        if (sessionId == null || sessions.remove(sessionId) == null) {
            throw new UnknownSessionException();
        }
    }

    // 레거시 객체를 exclusive 잠금 안에서 만들고 핸들 ID를 돌려줍니다.
    public String open(String sessionId, Supplier<?> factory) {
        return exclusive(sessionId, () -> {
            Session s = session(sessionId);
            if (s.handles.size() >= maxHandlesPerSession) {
                throw new LimitExceededException();
            }
            Object handle = factory.get();
            String id = newId();
            while (s.handles.putIfAbsent(id, handle) != null) {
                id = newId();
            }
            if (sessions.get(sessionId) != s) {
                // 만드는 동안 세션이 닫혔습니다.
                throw new UnknownSessionException();
            }
            return id;
        });
    }

    public Object handle(String sessionId, String handleId) {
        Object h = handleId == null ? null : session(sessionId).handles.get(handleId);
        if (h == null) {
            throw new UnknownSessionException();
        }
        return h;
    }

    // 종류까지 맞는 핸들을 돌려줍니다. 종류가 다르면 없는 핸들과 같게 404입니다(SPEC-20261223-rest-table-vnode REQ-6).
    public <T> T handle(String sessionId, String handleId, Class<T> type) {
        Object h = handle(sessionId, handleId);
        if (!type.isInstance(h)) {
            throw new UnknownSessionException();
        }
        return type.cast(h);
    }

    // 핸들을 exclusive 잠금 안에서 찾아 finalizer(레거시 Finalize)를 부른 뒤 지웁니다. finalizer가 던져도 지웁니다
    // (SPEC-20261223-rest-table-vnode REQ-5, REQ-6).
    public <T> void closeHandle(String sessionId, String handleId, Class<T> type, Consumer<? super T> finalizer) {
        exclusive(sessionId, () -> {
            Session s = session(sessionId);
            T h = handle(sessionId, handleId, type);
            try {
                finalizer.accept(h);
            } finally {
                s.handles.remove(handleId, h);
            }
            return null;
        });
    }

    // 요청 스레드의 exclusive: 잠금을 LOCK_WAIT까지만 기다리고, 못 잡으면 call을 부르지 않고 BusyException(409)입니다
    // (SPEC-20261223-rest-table-vnode REQ-6, D-12). 시간이 있는 tryLock은 공정 잠금의 대기 순서를 지킵니다.
    // @cc:careful 시간 제한이 없으면 클라이언트가 30초 뒤 포기한 요청이 잠금이 풀린 뒤에 실행됩니다(감사 N2).
    public <T> T exclusive(String sessionId, Supplier<T> call) {
        session(sessionId);
        boolean locked;
        try {
            locked = exclusiveLock.tryLock(LOCK_WAIT.toNanos(), TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusyException();
        }
        if (!locked) {
            throw new BusyException();
        }
        try {
            return call.get();
        } finally {
            exclusiveLock.unlock();
        }
    }

    // 실행 작업 스레드의 exclusive: 시간 제한 없이 기다립니다(D-12). 작업 스레드는 요청 스레드가 아니라서 포기한
    // 클라이언트가 없고, 실행은 이미 202로 받아들였으며 클라이언트는 시간 제한 없이 상태를 폴링합니다(레거시 Run과 같음).
    // 짧은 호출이나 다른 핸들의 실행이 잠금을 잡았다고 받아들인 실행을 FAILED로 끝내지 않습니다.
    public <T> T exclusiveWaiting(String sessionId, Supplier<T> call) {
        session(sessionId);
        exclusiveLock.lock();
        try {
            return call.get();
        } finally {
            exclusiveLock.unlock();
        }
    }

    public <T> T concurrent(String sessionId, Supplier<T> call) {
        session(sessionId);
        return call.get();
    }
}
