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

    // 개정 4판(REQ-2, AC-2): 작업 폴더의 application.properties·config/는 spring.config.location의 file: 위치로만 읽힙니다.
    // 프로세스 작업 폴더에 파일을 둘 수 없어서 실제로 쓰인 위치 목록에 file:이 없음을 고정합니다.
    @Test
    void configLocationHasNoFileEntries() {
        XmServer.start(RawHttp.TOKEN, EnvironmentProbe.class);
        String location = EnvironmentProbe.configLocation;
        assertTrue(location != null && !location.isBlank(), "spring.config.location is set");
        for (String entry : location.split(",")) {
            assertFalse(entry.trim().contains("file:"), location);
        }
        assertNull(EnvironmentProbe.additionalLocation, "spring.config.additional-location");
    }

    // 테스트 전용 센티널 요청 값(실제 값이 아님).
    private static final String SENTINEL_REQUEST = "XM_SENTINEL_REQUEST_VALUE_46";

    // 정상 요청, 제어 문자가 든 토큰 헤더, 잘못 인코딩된 쿼리, 비정상 경로(..), 필터 밖으로 빠지는 예외를 보냅니다.
    // 서버마다 첫 파싱 오류만 INFO로 적히므로 새로 띄운 서버에 보냅니다. stop이 끝나면 처리 스레드의 로그도 모두 나온 뒤입니다.
    private static void sendRequestsThenStop() throws IOException {
        int port = RawHttp.port(XmServer.start(RawHttp.TOKEN));
        try {
            assertEquals(200, RawHttp.get(port, xmminer.xmapi.ApiPaths.HEALTH).status(), "normal request");
            RawHttp.Response bad = RawHttp.exchange(port, "GET " + xmminer.xmapi.ApiPaths.HEALTH + " HTTP/1.1\r\nHost: "
                    + RawHttp.host(port) + "\r\n" + xmminer.xmapi.ApiHeaders.TOKEN + ": " + SENTINEL_REQUEST + "\u0001"
                    + RawHttp.TOKEN + "\r\nConnection: close\r\n\r\n", null);
            assertEquals(400, bad.status(), "malformed header");
            assertEquals(400, RawHttp.get(port, TestEndpoints.PROBE_PARAM + "?v=%zz" + SENTINEL_REQUEST).status(),
                    "bad query");
            assertEquals(404, RawHttp.get(port, xmminer.xmapi.ApiPaths.BASE + "/../../" + SENTINEL_REQUEST).status(),
                    "dot-dot path");
            assertEquals(500, RawHttp.get(port, TestFailingFilter.FAIL_PATH).status(), "exception escaping a filter");
        } finally {
            XmServer.stop();
        }
    }

    private static void assertNothingLogged(CapturedOutput output) {
        String captured = output.toString();
        assertFalse(captured.contains(RawHttp.TOKEN), "token in stdout/stderr");
        assertFalse(captured.contains(SENTINEL_REQUEST), "request value in stdout/stderr");
        assertFalse(captured.contains(TestFailingFilter.SENTINEL_MESSAGE), "exception message in stdout/stderr");
        assertFalse(captured.contains("at xmminer."), "stack trace in stdout/stderr");
    }

    // JUL 설정을 바꿔 body를 돌리고, 끝나면 JUL 기본 설정과 시작 전 루트 핸들러로 되돌립니다. config가 null이면
    // JUL 기본 설정(새 JVM과 같은 상태)에서 돌립니다.
    private static void withJulConfig(String config, ThrowingRunnable body) throws Exception {
        java.util.logging.LogManager manager = java.util.logging.LogManager.getLogManager();
        java.util.logging.Logger root = java.util.logging.Logger.getLogger("");
        java.util.logging.Handler[] saved = root.getHandlers();
        try {
            if (config == null) {
                manager.readConfiguration();
            } else {
                manager.readConfiguration(new java.io.ByteArrayInputStream(
                        config.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)));
            }
            body.run();
        } finally {
            XmServer.stop();
            manager.readConfiguration();
            for (java.util.logging.Handler h : root.getHandlers()) {
                root.removeHandler(h);
            }
            for (java.util.logging.Handler h : saved) {
                root.addHandler(h);
            }
        }
    }

    @FunctionalInterface
    interface ThrowingRunnable {
        void run() throws Exception;
    }

    // 개정 4판(REQ-2, REQ-6, AC-2): -Djava.util.logging.config.file로 coyote 등을 ALL, ConsoleHandler를 ALL로 켠 JVM을
    // 흉내 냅니다(JVM 시작은 다시 할 수 없어서 같은 내용을 LogManager에 읽힘). 루트 핸들러가 둘이면 Boot가 SLF4J 브리지를
    // 붙이지 않고, 로거에 직접 붙인 핸들러는 Boot가 건드리지 않습니다. 어느 쪽이든 요청 값이 출력되지 않아야 합니다.
    @Test
    void julConfigFileEnablingTomcatLoggersDoesNotPrintRequestValues(CapturedOutput output) throws Exception {
        String levels = "java.util.logging.ConsoleHandler.level=ALL\n"
                + "org.apache.coyote.level=ALL\n"
                + "org.apache.coyote.http11.level=ALL\n"
                + "org.apache.tomcat.util.http.level=ALL\n"
                + "org.apache.catalina.core.ContainerBase.level=ALL\n";
        String[] configs = {
            "handlers=java.util.logging.ConsoleHandler, java.util.logging.StreamHandler\n" + levels,
            "org.apache.coyote.http11.handlers=java.util.logging.ConsoleHandler\n" + levels,
        };
        for (String config : configs) {
            withJulConfig(config, () -> {
                // 새 JVM에서는 설정 파일의 org.apache.coyote.http11.handlers가 로거를 만들 때 붙습니다. 테스트 JVM에는
                // 로거가 이미 있을 수 있어서 같은 핸들러를 직접 붙입니다.
                java.util.logging.Logger http11 = java.util.logging.Logger.getLogger("org.apache.coyote.http11");
                java.util.logging.Handler direct = new java.util.logging.ConsoleHandler();
                direct.setLevel(java.util.logging.Level.ALL);
                if (config.contains("http11.handlers")) {
                    http11.addHandler(direct);
                }
                sendRequestsThenStop();
                // 새 JVM에서 첫 요청 때 처음 로드되는 Tomcat 클래스의 로거(Http11InputBuffer 등)는 서버 시작 뒤에
                // 만들어지고 설정 파일의 레벨(ALL)을 받습니다. 테스트 JVM에서는 이미 있으므로 새 하위 로거로 흉내 냅니다.
                XmServer.start(RawHttp.TOKEN);
                java.util.logging.Logger late =
                        java.util.logging.Logger.getLogger("org.apache.coyote.http11.XmLateLoggerProbe");
                late.setLevel(java.util.logging.Level.ALL);
                late.info("late logger " + SENTINEL_REQUEST);
                XmServer.stop();
                http11.removeHandler(direct);
            });
        }
        assertNothingLogged(output);
    }

    // 개정 4판(AC-2): 서버가 떠 있는 동안 끈 Tomcat JUL 로거의 핸들러와 부모 핸들러 사용 여부는 stop 뒤에 되돌아옵니다.
    // 레벨은 Boot 레벨 전파기도 바꾸므로 여기서는 보지 않습니다.
    @Test
    void stopRestoresSilencedTomcatLoggers() {
        java.util.logging.Logger coyote = java.util.logging.Logger.getLogger("org.apache.coyote");
        java.util.logging.Handler[] savedHandlers = coyote.getHandlers();
        boolean savedUseParent = coyote.getUseParentHandlers();
        java.util.logging.Handler mine = new java.util.logging.StreamHandler();
        try {
            for (java.util.logging.Handler h : savedHandlers) {
                coyote.removeHandler(h);
            }
            coyote.addHandler(mine);
            coyote.setUseParentHandlers(true);
            XmServer.start(RawHttp.TOKEN);
            assertEquals(List.of(), List.of(coyote.getHandlers()), "handlers while running");
            assertFalse(coyote.getUseParentHandlers(), "useParentHandlers while running");
            assertEquals(java.util.logging.Level.OFF, coyote.getLevel(), "level while running");
            XmServer.stop();
            assertEquals(List.of(mine), List.of(coyote.getHandlers()), "handlers after stop");
            assertTrue(coyote.getUseParentHandlers(), "useParentHandlers after stop");
        } finally {
            XmServer.stop();
            coyote.removeHandler(mine);
            for (java.util.logging.Handler h : savedHandlers) {
                coyote.addHandler(h);
            }
            coyote.setUseParentHandlers(savedUseParent);
        }
    }

    // 개정 4판(REQ-2, REQ-6, AC-2): -Dorg.springframework.boot.logging.LoggingSystem=none을 줘도 로그 수준이 바뀌지 않고
    // 요청 값이 출력되지 않습니다. Boot는 이 값을 System.getProperty로 직접 읽으므로 테스트 JVM 안에서 줘도 같습니다.
    // 새 JVM처럼 JUL은 기본 설정, logback은 Boot가 설정하기 전 기본 상태로 되돌린 뒤 시작합니다.
    @Test
    void loggingSystemNoneDoesNotChangeLevelsOrPrintRequestValues(CapturedOutput output) throws Exception {
        String key = "org.springframework.boot.logging.LoggingSystem";
        String saved = System.getProperty(key);
        try {
            System.setProperty(key, "none");
            withJulConfig(null, () -> {
                ch.qos.logback.classic.LoggerContext logback =
                        (ch.qos.logback.classic.LoggerContext) LoggerFactory.getILoggerFactory();
                logback.reset();
                new ch.qos.logback.classic.util.ContextInitializer(logback).autoConfig();
                XmServer.start(RawHttp.TOKEN);
                assertFalse(LoggerFactory.getLogger("org.apache.coyote").isErrorEnabled(), "coyote log level");
                assertFalse(LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME).isDebugEnabled(),
                        "root log level");
                assertEquals(java.util.logging.Level.OFF,
                        java.util.logging.Logger.getLogger("org.apache.coyote").getLevel(), "JUL coyote level");
                assertEquals("none", System.getProperty(key), "property kept while running");
                XmServer.stop();
                sendRequestsThenStop();
            });
        } finally {
            setOrClear(key, saved);
        }
        assertNothingLogged(output);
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
        static String configLocation;
        static String additionalLocation;

        EnvironmentProbe(ConfigurableEnvironment env) {
            List<String> names = new ArrayList<>();
            env.getPropertySources().forEach(s -> names.add(s.getName()));
            sourceNames = names;
            configLocation = env.getProperty("spring.config.location");
            additionalLocation = env.getProperty("spring.config.additional-location");
        }
    }
}
