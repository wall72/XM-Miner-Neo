package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

// SPEC-20261223-rest-foundation AC-2
// 내장 서버는 127.0.0.1의 빈 포트에만 뜨고, 32바이트 미만 토큰을 거절하며, 시작 실패에 토큰과 원인을 싣지 않습니다.
@ExtendWith(OutputCaptureExtension.class)
class XmServerLaunchTest {

    private static final Pattern BASE_URL = Pattern.compile("http://127\\.0\\.0\\.1:(\\d+)");

    @AfterEach
    void stopServer() {
        XmServer.stop();
    }

    static String tokenOfBytes(int n) {
        byte[] b = new byte[n];
        for (int i = 0; i < n; i++) {
            b[i] = (byte) ('a' + i % 26);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    // 루프백이 아닌 이 PC의 IPv4 주소들입니다.
    static List<InetAddress> nonLoopbackAddresses() throws IOException {
        List<InetAddress> out = new ArrayList<>();
        for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!nif.isUp() || nif.isLoopback()) {
                continue;
            }
            for (InetAddress a : Collections.list(nif.getInetAddresses())) {
                if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                    out.add(a);
                }
            }
        }
        return out;
    }

    @Test
    void startsOnLoopbackEphemeralPortWithBaseUrl() throws IOException {
        String url = XmServer.start(RawHttp.TOKEN);
        Matcher m = BASE_URL.matcher(url);
        assertTrue(m.matches(), "base URL format");
        int port = Integer.parseInt(m.group(1));
        assertNotEquals(0, port);

        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 2000);
        }
        // 다른 인터페이스 주소로는 닿지 않아야 합니다(0.0.0.0 바인딩이면 연결됨).
        for (InetAddress a : nonLoopbackAddresses()) {
            try (Socket s = new Socket()) {
                assertThrows(IOException.class, () -> s.connect(new InetSocketAddress(a, port), 2000),
                        "reachable on a non-loopback address");
            }
        }
    }

    @Test
    void acceptsTokenOfExactly32Bytes() {
        String url = XmServer.start(tokenOfBytes(32));
        assertTrue(BASE_URL.matcher(url).matches());
    }

    @Test
    void rejectsTokensShorterThan32BytesOrMalformed(CapturedOutput output) {
        String short31 = tokenOfBytes(31);
        for (String bad : new String[] {short31, "", null, "not base64 !!" + RawHttp.TOKEN}) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> XmServer.start(bad));
            assertTrue(e.getMessage().matches("[ -~]+"), "English message");
            assertFalse(e.getMessage().contains(short31));
            assertFalse(e.getMessage().contains(RawHttp.TOKEN));
        }
        assertFalse(output.toString().contains(RawHttp.TOKEN));
    }

    @Test
    void newTokenIsAtLeast32RandomBytesBase64url() {
        String a = XmServer.newToken();
        String b = XmServer.newToken();
        assertTrue(Base64.getUrlDecoder().decode(a).length >= 32);
        assertTrue(a.matches("[A-Za-z0-9_-]+"));
        assertNotEquals(a, b);
    }

    // 시작 실패를 일으키는 테스트 전용 소스입니다. 원인 메시지에 토큰 센티널을 넣습니다.
    static class FailingBean {
        FailingBean() {
            throw new IllegalStateException("boom " + RawHttp.TOKEN);
        }
    }

    @Test
    void startFailureHidesTokenAndCause(CapturedOutput output) {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> XmServer.start(RawHttp.TOKEN, FailingBean.class));
        assertTrue(e.getMessage().matches("[ -~]+"), "English message");
        assertFalse(e.getMessage().contains(RawHttp.TOKEN));
        assertFalse(e.getMessage().contains("boom"));
        assertNull(e.getCause());
        assertEquals(0, e.getSuppressed().length);
        String captured = output.toString();
        assertFalse(captured.contains(RawHttp.TOKEN), "token in stdout/stderr");
        assertFalse(captured.contains("boom "), "cause message in stdout/stderr");

        // 실패 뒤에도 다시 시작할 수 있어야 합니다.
        assertTrue(BASE_URL.matcher(XmServer.start(RawHttp.TOKEN)).matches());
    }
}
