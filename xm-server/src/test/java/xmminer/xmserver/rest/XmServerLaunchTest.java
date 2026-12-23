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
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;

// SPEC-20261223-rest-foundation AC-2
// 내장 서버는 127.0.0.1의 빈 포트에만 뜨고, 32바이트 미만 토큰을 거절하며, 시작 실패에 토큰과 원인을 싣지 않습니다.
// 개정 3판: 외부 설정(시스템 속성·환경 변수·작업 폴더 파일)을 읽지 않고 java.awt.headless를 바꾸지 않습니다.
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

    // 개정 3판(REQ-2): 시작은 JVM의 java.awt.headless 값을 바꾸지 않습니다. 없던 값은 없는 채로 남아야 합니다.
    @Test
    void startKeepsHeadlessUnsetFalseOrTrue() {
        String saved = System.getProperty(HEADLESS);
        try {
            for (String before : new String[] {null, "false", "true"}) {
                setOrClear(HEADLESS, before);
                XmServer.start(RawHttp.TOKEN);
                assertEquals(before, System.getProperty(HEADLESS), "after start, was " + before);
                XmServer.stop();
                assertEquals(before, System.getProperty(HEADLESS), "after stop, was " + before);
            }
        } finally {
            setOrClear(HEADLESS, saved);
        }
    }

    // 개정 3판: Tomcat·Boot가 시작 중에 넣는 시스템 속성(catalina.*, PID, *_LOG_CHARSET)을 되돌립니다.
    // 목록은 수정 전 시작 전후 비교로 잰 값입니다. 앞선 테스트가 남긴 값에 기대지 않도록 먼저 지웁니다.
    @Test
    void startAndStopLeaveSystemPropertiesAsBefore() {
        List<String> setByStart = List.of("catalina.base", "catalina.home", "catalina.useNaming", "PID",
                "CONSOLE_LOG_CHARSET", "FILE_LOG_CHARSET");
        Map<String, String> saved = new HashMap<>();
        setByStart.forEach(k -> saved.put(k, System.getProperty(k)));
        try {
            setByStart.forEach(System::clearProperty);
            Properties before = (Properties) System.getProperties().clone();
            XmServer.start(RawHttp.TOKEN);
            assertEquals(before, System.getProperties(), "after start");
            XmServer.stop();
            assertEquals(before, System.getProperties(), "after stop");
        } finally {
            saved.forEach(XmServerLaunchTest::setOrClear);
        }
    }

    // 개정 3판: Boot는 JUL 루트의 ConsoleHandler 하나를 떼고 SLF4J 브리지를 붙입니다.
    // stop 뒤에는 시작 전 핸들러가 그대로 남아야 합니다.
    @Test
    void stopRestoresJulRootHandlers() {
        java.util.logging.Logger root = java.util.logging.Logger.getLogger("");
        java.util.logging.Handler[] saved = root.getHandlers();
        java.util.logging.Handler console = new java.util.logging.ConsoleHandler();
        try {
            for (java.util.logging.Handler h : saved) {
                root.removeHandler(h);
            }
            root.addHandler(console);
            XmServer.start(RawHttp.TOKEN);
            XmServer.stop();
            assertEquals(List.of(console), List.of(root.getHandlers()));
        } finally {
            for (java.util.logging.Handler h : root.getHandlers()) {
                root.removeHandler(h);
            }
            for (java.util.logging.Handler h : saved) {
                root.addHandler(h);
            }
        }
    }

    // 개정 3판(REQ-2): 시스템 속성으로 바인딩·본문 한도·로그 수준·설정 파일 위치를 바꾸려 해도 바뀌지 않습니다.
    @Test
    void systemPropertiesDoNotChangeServerConfig(CapturedOutput output, @TempDir Path dir) throws Exception {
        // 작업 폴더 대신 쓰는 외부 설정 파일입니다(테스트 JVM의 작업 폴더는 바꿀 수 없음).
        Files.writeString(dir.resolve("application.properties"),
                "xm.server.max-body-bytes=10\nlogging.level.root=TRACE\nserver.address=0.0.0.0\n");
        Map<String, String> overrides = Map.of(
                "server.address", "0.0.0.0",
                "xm.server.max-body-bytes", "10",
                "logging.level.root", "TRACE",
                "logging.level.org.apache.coyote", "TRACE",
                "spring.config.additional-location", "file:" + dir.toAbsolutePath() + "/");
        Map<String, String> saved = new HashMap<>();
        overrides.forEach((k, v) -> saved.put(k, System.getProperty(k)));
        try {
            overrides.forEach(System::setProperty);
            int port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
            for (InetAddress a : nonLoopbackAddresses()) {
                try (Socket s = new Socket()) {
                    assertThrows(IOException.class, () -> s.connect(new InetSocketAddress(a, port), 2000),
                            "reachable on a non-loopback address");
                }
            }
            RawHttp.Response r = RawHttp.postJson(port, TestEndpoints.PROBE, "{\"v\":\"0123456789abcdef\"}");
            assertEquals(200, r.status(), "body limit changed by a system property");
            assertFalse(LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).isTraceEnabled(),
                    "root log level changed by a system property");
            assertFalse(LoggerFactory.getLogger("org.apache.coyote").isDebugEnabled(),
                    "coyote log level changed by a system property");
            assertFalse(output.toString().contains(RawHttp.TOKEN), "token in stdout/stderr");
        } finally {
            saved.forEach(XmServerLaunchTest::setOrClear);
        }
    }

    // 개정 3판(REQ-2): 환경 변수·시스템 속성·작업 폴더 파일은 Environment의 출처에 없어야 합니다.
    // 환경 변수와 작업 폴더는 테스트 JVM 안에서 바꿀 수 없어서 출처 이름으로 고정합니다.
    @Test
    void environmentHasNoExternalPropertySources() {
        XmServer.start(RawHttp.TOKEN, EnvironmentProbe.class);
        List<String> names = EnvironmentProbe.sourceNames;
        assertFalse(names.isEmpty());
        for (String name : names) {
            assertFalse(name.equals(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME), name);
            assertFalse(name.equals(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME), name);
            assertFalse(name.contains("file [") || name.contains("file:"), name);
        }
        assertTrue(names.stream().anyMatch(n -> n.contains("class path resource [application.properties]")),
                names.toString());
    }

    // 개정 3판(REQ-2): Boot 기본 설정 위치(config/application.properties 등)는 읽지 않습니다. 작업 폴더는 테스트 JVM
    // 안에서 바꿀 수 없어서, 같은 기본 위치 목록에 드는 classpath:/config/를 임시 폴더로 더해 확인합니다.
    @Test
    void defaultConfigLocationsAreNotRead(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("config"));
        Files.writeString(dir.resolve("config/application.properties"), "xm.server.max-body-bytes=10\n");
        Thread thread = Thread.currentThread();
        ClassLoader saved = thread.getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(new URL[] {dir.toUri().toURL()}, saved)) {
            thread.setContextClassLoader(loader);
            int port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
            RawHttp.Response r = RawHttp.postJson(port, TestEndpoints.PROBE, "{\"v\":\"0123456789abcdef\"}");
            assertEquals(200, r.status(), "body limit changed by config/application.properties");
        } finally {
            thread.setContextClassLoader(saved);
            XmServer.stop();
        }
    }

    static final String HEADLESS = "java.awt.headless";

    static void setOrClear(String key, String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }

    // 시작한 서버의 Environment 출처 이름을 적어 두는 테스트 전용 소스입니다.
    static class EnvironmentProbe {
        static List<String> sourceNames = List.of();

        EnvironmentProbe(ConfigurableEnvironment env) {
            List<String> names = new ArrayList<>();
            env.getPropertySources().forEach(s -> names.add(s.getName()));
            sourceNames = names;
        }
    }
}
