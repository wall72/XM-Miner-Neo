package xmminer.xmserver.rest;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 테스트 전용 컨트롤러(SPEC-20261223-rest-foundation AC-3, AC-4, AC-7). 테스트 클래스패스에서만 컴포넌트 스캔에 잡힙니다.
// 거절된 요청이 컨트롤러와 역직렬화에 닿지 않았음을 호출 횟수로 셉니다.
@RestController
public class TestEndpoints {

    static final String PROBE = "/api/v1/test/probe";
    static final String PROBE_RAW = "/api/v1/test/probe-raw";
    static final String PROBE_PARAM = "/api/v1/test/probe-param";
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

    // 어떤 Content-Type이든 받는 엔드포인트입니다. 415가 Spring이 아니라 필터에서 나오는지 가립니다.
    @PostMapping(PROBE_RAW)
    public Map<String, Integer> probeRaw(@RequestBody(required = false) byte[] body) {
        CALLS.incrementAndGet();
        return Map.of("length", body == null ? 0 : body.length);
    }

    // 쿼리 파라미터를 읽는 엔드포인트입니다. Tomcat의 파라미터 해석 오류 로그를 일으킵니다(개정 3판, REQ-10).
    @GetMapping(PROBE_PARAM)
    public Map<String, Integer> probeParam(@RequestParam(name = "v", required = false) String v) {
        CALLS.incrementAndGet();
        return Map.of("length", v == null ? 0 : v.length());
    }

    @GetMapping(FAIL)
    public Map<String, String> fail() {
        throw new IllegalStateException(SENTINEL_MESSAGE, new IllegalArgumentException(SENTINEL_CAUSE));
    }
}
