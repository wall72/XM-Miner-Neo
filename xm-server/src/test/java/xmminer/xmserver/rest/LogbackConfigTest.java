package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.util.ContextInitializer;

// 배포본에 든 logback.xml이 로그를 어디로 보내는지 봅니다. INFO 이하는 stdout, WARN과 ERROR는 stderr이고, DEBUG는
// xm.log.level=DEBUG일 때만 나옵니다. 내장 서버의 시작·정지·시작 실패가 로그 설정을 바꾸지 않아야 합니다.
class LogbackConfigTest {

    private static final String LEVEL = "xm.log.level";
    private static final Logger LOG = LoggerFactory.getLogger(LogbackConfigTest.class);

    private String savedLevel;

    @BeforeEach
    void save() {
        savedLevel = System.getProperty(LEVEL);
    }

    @AfterEach
    void restore() throws Exception {
        XmServer.stop();
        configure(savedLevel);
    }

    // JVM이 처음 로그를 남길 때처럼 클래스패스의 설정을 찾아 읽습니다.
    private static void configure(String level) throws Exception {
        if (level == null) {
            System.clearProperty(LEVEL);
        } else {
            System.setProperty(LEVEL, level);
        }
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        context.reset();
        new ContextInitializer(context).autoConfig();
    }

    private record Captured(String out, String err) {
    }

    private static Captured capture(Runnable action) {
        PrintStream out = System.out;
        PrintStream err = System.err;
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        System.setOut(new PrintStream(outBytes, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(errBytes, true, StandardCharsets.UTF_8));
        try {
            action.run();
        } finally {
            System.setOut(out);
            System.setErr(err);
        }
        return new Captured(outBytes.toString(StandardCharsets.UTF_8), errBytes.toString(StandardCharsets.UTF_8));
    }

    // 시각을 떼어 낸 줄들입니다. 시각 형식이 다르면 그대로 남아 비교에 실패합니다.
    private static List<String> lines(String text) {
        return text.lines().map(l -> l.replaceFirst("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3} ", ""))
                .toList();
    }

    private static void assertRouted(boolean debug, String when) {
        Captured c = capture(() -> {
            LOG.debug("추적 {}", 1);
            LOG.info("정보 {}", 2);
            LOG.warn("경고 {}", 3);
            LOG.error("실패", new IllegalStateException("원인"));
        });
        String info = "INFO  LogbackConfigTest - 정보 2";
        assertEquals(debug ? List.of("DEBUG LogbackConfigTest - 추적 1", info) : List.of(info), lines(c.out()),
                "stdout " + when);
        List<String> err = lines(c.err());
        assertEquals(List.of("WARN  LogbackConfigTest - 경고 3", "ERROR LogbackConfigTest - 실패",
                "java.lang.IllegalStateException: 원인"), err.subList(0, Math.min(3, err.size())), "stderr " + when);
        assertTrue(err.size() > 3 && err.get(3).startsWith("\tat "), "stack trace " + when);
    }

    @Test
    void infoGoesToStdoutAndWarnToStderrWithoutDebug() throws Exception {
        configure(null);
        assertRouted(false, "by default");
    }

    @Test
    void theLevelPropertyTurnsDebugOn() throws Exception {
        configure("DEBUG");
        assertRouted(true, "with xm.log.level=DEBUG");
    }

    // 추적을 켜도 다른 라이브러리의 DEBUG는 나오지 않습니다(요청 내용이 섞일 수 있음).
    @Test
    void theLevelPropertyDoesNotTurnOnLibraryDebug() throws Exception {
        configure("DEBUG");
        assertFalse(LoggerFactory.getLogger("org.springframework.web").isDebugEnabled());
        assertFalse(LoggerFactory.getLogger("org.apache.catalina").isDebugEnabled());
    }

    @Test
    void routingSurvivesTheServerLifecycle() throws Exception {
        for (String level : new String[] {null, "DEBUG"}) {
            configure(level);
            boolean debug = level != null;

            XmServer.start(RawHttp.TOKEN);
            assertRouted(debug, "after start, level " + level);
            XmServer.stop();
            assertRouted(debug, "after stop, level " + level);
            assertThrows(IllegalStateException.class,
                    () -> XmServer.start(RawHttp.TOKEN, XmServerLaunchTest.FailingBean.class));
            assertRouted(debug, "after a failed start, level " + level);
        }
    }
}
