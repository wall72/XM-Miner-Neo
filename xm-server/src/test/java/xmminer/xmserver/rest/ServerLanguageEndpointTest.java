package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.FilterChain;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiHeaders;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.RunStates;
import xmminer.xmserver.ServerText;

// SPEC-20261231-ui-language-server AC-2 (REQ-2, REQ-3, REQ-4, REQ-5)
class ServerLanguageEndpointTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    // language가 null이면 언어 헤더를 보내지 않습니다.
    static RawHttp.Response send(int port, String path, Object body, String language) throws IOException {
        byte[] bytes = body == null ? new byte[0] : JSON.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        List<String> headers = new ArrayList<>(List.of("Content-Length: " + bytes.length));
        if (body != null) {
            headers.add("Content-Type: application/json");
        }
        if (language != null) {
            headers.add(ApiHeaders.LANGUAGE + ": " + language);
        }
        return RawHttp.exchange(port, RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN,
                headers.toArray(String[]::new)), body == null ? null : out -> out.write(bytes));
    }

    @Nested
    class Filter {

        private final LocalAccessFilter filter =
                new LocalAccessFilter(LaunchToken.of(RawHttp.TOKEN), JSON, 1024);

        @AfterEach
        void clear() {
            ServerText.clear();
        }

        private void filter(String language, FilterChain chain) throws Exception {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", ApiPaths.HEALTH);
            request.setLocalPort(80);
            request.addHeader("Host", "127.0.0.1:80");
            request.addHeader(ApiHeaders.TOKEN, RawHttp.TOKEN);
            if (language != null) {
                request.addHeader(ApiHeaders.LANGUAGE, language);
            }
            filter.doFilter(request, new MockHttpServletResponse(), chain);
        }

        private String inside(String language) throws Exception {
            List<String> seen = new ArrayList<>();
            filter(language, (request, response) -> seen.add(ServerText.language()));
            return String.join(",", seen);
        }

        @Test
        void onlyTheKoreanHeaderSelectsKorean() throws Exception {
            assertEquals("ko", inside("ko"));
            for (String other : new String[] {null, "en", "KO", "fr", ""}) {
                ServerText.setLanguage("ko");
                assertEquals("en", inside(other), String.valueOf(other));
            }
        }

        @Test
        void theLanguageDoesNotOutliveTheRequest() throws Exception {
            assertEquals("ko", inside("ko"));
            assertEquals("en", ServerText.language());
            assertThrows(IllegalStateException.class, () -> filter("ko", (request, response) -> {
                assertEquals("ko", ServerText.language());
                throw new IllegalStateException();
            }));
            assertEquals("en", ServerText.language());
        }
    }

    // 실행 스레드는 시작한 요청의 언어를 씁니다(REQ-4).
    @Nested
    class RunThread extends RegressionNodeTestBase {

        @Test
        void theRunThreadKeepsTheLanguageOfTheRunRequest() throws Exception {
            writeInput("4");
            List<String> seen = new ArrayList<>();
            RecordingRegression legacy = new RecordingRegression() {
                @Override
                public int Run(String next, String y, String[] x, boolean intercept) {
                    seen.add(Thread.currentThread().getName() + " " + ServerText.language());
                    return 0;
                }
            };
            TestLegacyFactory.regressions = () -> legacy;
            String h = openRegression();
            for (String language : new String[] {"ko", null}) {
                assertEquals(202, send(port, regression(h, ApiPaths.RUN), good(), language).status());
                assertEquals(RunStates.DONE, awaitEnd(h).state());
            }
            assertEquals(List.of("xm-legacy-run ko", "xm-legacy-run en"), seen);
        }
    }
}
