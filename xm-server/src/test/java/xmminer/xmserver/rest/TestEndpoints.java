package xmminer.xmserver.rest;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// 테스트 전용 컨트롤러(SPEC-20261223-rest-foundation AC-3, AC-4, AC-7). 테스트 클래스패스에서만 컴포넌트 스캔에 잡힙니다.
// 거절된 요청이 컨트롤러와 역직렬화에 닿지 않았음을 호출 횟수로 셉니다.
@RestController
public class TestEndpoints {

    static final String PROBE = "/api/v1/test/probe";
    static final String FAIL = "/api/v1/test/fail";

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    static final String SENTINEL_MESSAGE = "XM_SENTINEL_EXCEPTION_MESSAGE_42";
    static final String SENTINEL_CAUSE = "XM_SENTINEL_CAUSE_MESSAGE_43";

    static final AtomicInteger CALLS = new AtomicInteger();
    static final AtomicInteger BODIES = new AtomicInteger();

    public record ProbeBody(String v) {
        public ProbeBody {
            BODIES.incrementAndGet();
        }
    }

    static void reset() {
        CALLS.set(0);
        BODIES.set(0);
    }

    @GetMapping(PROBE)
    public Map<String, String> probe() {
        CALLS.incrementAndGet();
        return Map.of("ok", "1");
    }

    @PostMapping(PROBE)
    public Map<String, Integer> probeBody(@RequestBody(required = false) ProbeBody body) {
        CALLS.incrementAndGet();
        return Map.of("length", body == null || body.v() == null ? 0 : body.v().length());
    }

    @GetMapping(FAIL)
    public Map<String, String> fail() {
        throw new IllegalStateException(SENTINEL_MESSAGE, new IllegalArgumentException(SENTINEL_CAUSE));
    }
}
