package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;

import tools.jackson.databind.json.JsonMapper;

// SPEC-20261223-rest-foundation AC-5
// 세션 ID는 22자 이상 무작위 값이고, 알 수 없음·닫힘은 404, 한도 초과는 429이며, 거절할 때 공급자는 불리지 않습니다.
class SessionEndpointTest {

    // SPEC D-5의 기본 한도입니다.
    private static final int MAX_SESSIONS = 16;
    private static final int MAX_HANDLES = 1024;

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static int port;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    private static String createViaHttp() throws Exception {
        RawHttp.Response r = RawHttp.exchange(port,
                RawHttp.head("POST", ApiPaths.SESSIONS, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        assertEquals(201, r.status(), r.body());
        String id = JSON.readValue(r.body(), xmminer.xmapi.SessionResponse.class).id();
        assertNotNull(id);
        return id;
    }

    private static void assertIdShape(String id) {
        assertNotNull(id);
        assertTrue(id.length() >= 22, "id length " + id.length());
        assertTrue(id.matches("[A-Za-z0-9_-]+"), "URL-safe id");
    }

    @Test
    void createAndCloseOverHttp() throws Exception {
        String id = createViaHttp();
        assertIdShape(id);
        assertEquals(204, RawHttp.delete(port, ApiPaths.session(id)).status());
        RawHttp.Response again = RawHttp.delete(port, ApiPaths.session(id));
        assertEquals(404, again.status());
        assertEquals(ErrorCodes.NOT_FOUND, again.error().code());
    }

    @Test
    void unknownSessionIs404() throws Exception {
        RawHttp.Response r = RawHttp.delete(port, ApiPaths.session("AAAAAAAAAAAAAAAAAAAAAA"));
        assertEquals(404, r.status());
        assertEquals(ErrorCodes.NOT_FOUND, r.error().code());
    }

    @Test
    void sessionLimitIs429OverHttp() throws Exception {
        List<String> ids = new ArrayList<>();
        try {
            for (int i = 0; i < MAX_SESSIONS; i++) {
                ids.add(createViaHttp());
            }
            RawHttp.Response r = RawHttp.exchange(port,
                    RawHttp.head("POST", ApiPaths.SESSIONS, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"),
                    null);
            assertEquals(429, r.status());
            assertEquals(ErrorCodes.LIMIT_EXCEEDED, r.error().code());
        } finally {
            for (String id : ids) {
                RawHttp.delete(port, ApiPaths.session(id));
            }
        }
        // 닫은 뒤에는 다시 만들 수 있습니다.
        RawHttp.delete(port, ApiPaths.session(createViaHttp()));
    }

    @Test
    void tenThousandIdsAreUnique() {
        SessionRegistry registry = new SessionRegistry();
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            String id = registry.create();
            assertIdShape(id);
            ids.add(id);
            registry.close(id);
        }
        assertEquals(10_000, ids.size());
    }

    @Test
    void sessionLimitAtEdge() {
        SessionRegistry registry = new SessionRegistry();
        for (int i = 0; i < MAX_SESSIONS; i++) {
            assertNotNull(registry.create());
        }
        assertThrows(LimitExceededException.class, registry::create);
    }

    @Test
    void supplierIsNotCalledOnRejection() {
        AtomicInteger calls = new AtomicInteger();
        Supplier<Object> factory = () -> {
            calls.incrementAndGet();
            return new Object();
        };
        SessionRegistry registry = new SessionRegistry(MAX_SESSIONS, 2);

        assertThrows(UnknownSessionException.class, () -> registry.open("unknown", factory));
        assertThrows(UnknownSessionException.class, () -> registry.open(null, factory));
        assertThrows(UnknownSessionException.class, () -> registry.exclusive("unknown", factory));
        assertThrows(UnknownSessionException.class, () -> registry.concurrent("unknown", factory));
        assertEquals(0, calls.get());

        String sid = registry.create();
        String h1 = registry.open(sid, factory);
        String h2 = registry.open(sid, factory);
        assertEquals(2, calls.get());
        assertThrows(LimitExceededException.class, () -> registry.open(sid, factory));
        assertEquals(2, calls.get());
        assertNotNull(registry.handle(sid, h1));
        assertTrue(registry.handle(sid, h1) != registry.handle(sid, h2));
        assertThrows(UnknownSessionException.class, () -> registry.handle(sid, "nope"));

        registry.close(sid);
        assertThrows(UnknownSessionException.class, () -> registry.open(sid, factory));
        assertThrows(UnknownSessionException.class, () -> registry.handle(sid, h1));
        assertThrows(UnknownSessionException.class, () -> registry.exclusive(sid, factory));
        assertThrows(UnknownSessionException.class, () -> registry.close(sid));
        assertEquals(2, calls.get());
    }

    @Test
    void defaultHandleLimitAtEdge() {
        SessionRegistry registry = new SessionRegistry();
        String sid = registry.create();
        Object last = null;
        String lastId = null;
        for (int i = 0; i < MAX_HANDLES; i++) {
            Object o = new Object();
            lastId = registry.open(sid, () -> o);
            last = o;
        }
        assertSame(last, registry.handle(sid, lastId));
        assertThrows(LimitExceededException.class, () -> registry.open(sid, Object::new));
    }
}
