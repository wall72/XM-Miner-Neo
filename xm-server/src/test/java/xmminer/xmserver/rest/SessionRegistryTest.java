package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

// SPEC-20261223-rest-foundation AC-6
// exclusive는 서버 전체에서 한 번에 하나만 돌고, concurrent는 막힌 exclusive를 기다리지 않습니다.
class SessionRegistryTest {

    private static final int THREADS = 8;
    private static final int CALLS_PER_THREAD = 200;

    @Test
    void exclusiveRunsOneAtATimeAcrossSessions() throws Exception {
        SessionRegistry registry = new SessionRegistry();
        List<String> sessions = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            sessions.add(registry.create());
        }
        AtomicInteger active = new AtomicInteger();
        AtomicInteger maxActive = new AtomicInteger();
        AtomicInteger total = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < THREADS; t++) {
                String sid = sessions.get(t);
                futures.add(pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < CALLS_PER_THREAD; i++) {
                        registry.exclusive(sid, () -> {
                            int now = active.incrementAndGet();
                            maxActive.accumulateAndGet(now, Math::max);
                            for (int k = 0; k < 100; k++) {
                                Thread.yield();
                            }
                            total.incrementAndGet();
                            return active.decrementAndGet();
                        });
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> f : futures) {
                f.get(60, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(THREADS * CALLS_PER_THREAD, total.get());
        assertEquals(1, maxActive.get(), "max concurrent exclusive entries");
    }

    @Test
    void concurrentDoesNotWaitForBlockedExclusive() throws Exception {
        SessionRegistry registry = new SessionRegistry();
        String sid = registry.create();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> blocker = pool.submit(() -> registry.exclusive(sid, () -> {
                entered.countDown();
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return null;
            }));
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            Future<String> poll = pool.submit(() -> registry.concurrent(sid, () -> "progress"));
            assertEquals("progress", poll.get(1, TimeUnit.SECONDS));
            release.countDown();
            blocker.get(10, TimeUnit.SECONDS);
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    // SPEC-20261223-rest-table-vnode AC-3 (REQ-5, REQ-6)
    // 종류가 다르면 없는 핸들과 같게 거절하고, 닫기는 종료 함수를 한 번 부른 뒤 핸들을 지웁니다.
    @Test
    void typedHandleRejectsAnotherKind() {
        SessionRegistry registry = new SessionRegistry();
        String sid = registry.create();
        String h = registry.open(sid, () -> "a string handle");
        assertEquals("a string handle", registry.handle(sid, h, String.class));
        assertThrows(UnknownSessionException.class, () -> registry.handle(sid, h, Integer.class));
        assertThrows(UnknownSessionException.class, () -> registry.handle(sid, "nope", String.class));
    }

    @Test
    void closeHandleFinalizesOnceAndRemoves() {
        SessionRegistry registry = new SessionRegistry(16, 1);
        String sid = registry.create();
        AtomicInteger finalized = new AtomicInteger();
        String h = registry.open(sid, () -> "h");

        assertThrows(UnknownSessionException.class,
                () -> registry.closeHandle(sid, h, Integer.class, x -> finalized.incrementAndGet()));
        assertThrows(UnknownSessionException.class,
                () -> registry.closeHandle(sid, "nope", String.class, x -> finalized.incrementAndGet()));
        assertThrows(UnknownSessionException.class,
                () -> registry.closeHandle("nope", h, String.class, x -> finalized.incrementAndGet()));
        assertEquals(0, finalized.get(), "finalizer calls on rejection");
        assertEquals("h", registry.handle(sid, h, String.class));

        registry.closeHandle(sid, h, String.class, x -> finalized.incrementAndGet());
        assertEquals(1, finalized.get());
        assertThrows(UnknownSessionException.class, () -> registry.handle(sid, h));
        assertThrows(UnknownSessionException.class,
                () -> registry.closeHandle(sid, h, String.class, x -> finalized.incrementAndGet()));
        assertEquals(1, finalized.get());
        // 한도 1에서 닫은 자리를 다시 쓸 수 있습니다.
        assertTrue(registry.open(sid, () -> "next") != null);
    }

    @Test
    void closeHandleRemovesEvenWhenFinalizeThrows() {
        SessionRegistry registry = new SessionRegistry();
        String sid = registry.create();
        String h = registry.open(sid, () -> "h");
        assertThrows(IllegalStateException.class, () -> registry.closeHandle(sid, h, String.class, x -> {
            throw new IllegalStateException("x");
        }));
        assertThrows(UnknownSessionException.class, () -> registry.handle(sid, h));
    }

    @Test
    void closeHandleRunsUnderTheExclusiveLock() throws Exception {
        SessionRegistry registry = new SessionRegistry();
        String sid = registry.create();
        String h = registry.open(sid, () -> "h");
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<?> closing = pool.submit(() -> {
                registry.closeHandle(sid, h, String.class, x -> {
                    entered.countDown();
                    try {
                        release.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
                return null;
            });
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            Future<String> other = pool.submit(() -> registry.exclusive(sid, () -> "other"));
            assertThrows(java.util.concurrent.TimeoutException.class, () -> other.get(300, TimeUnit.MILLISECONDS),
                    "exclusive call ran while a handle was being finalized");
            release.countDown();
            closing.get(10, TimeUnit.SECONDS);
            assertEquals("other", other.get(10, TimeUnit.SECONDS));
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void exclusiveReleasesLockWhenCallThrows() throws Exception {
        SessionRegistry registry = new SessionRegistry();
        String sid = registry.create();
        assertThrows(IllegalStateException.class, () -> registry.exclusive(sid, () -> {
            throw new IllegalStateException("x");
        }));
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<String> next = pool.submit(() -> registry.exclusive(sid, () -> "next"));
            assertEquals("next", next.get(1, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }
}
