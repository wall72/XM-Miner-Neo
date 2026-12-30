package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

// SPEC-20261230-ui-language AC-1 (REQ-1, REQ-2, REQ-3)
// 인자가 없거나 en이면 영문(0), ko이면 한글(1)입니다. 그 밖의 값은 사용법을 표준 오류에 쓰고 영문입니다.
class XMMinerLanguageTest {

    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int language(String... args) {
        PrintStream original = System.err;
        System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
        try {
            return XMMiner.languageOf(args);
        } finally {
            System.setErr(original);
        }
    }

    private String errText() {
        return err.toString(StandardCharsets.UTF_8);
    }

    @Test
    void noArgumentMeansEnglish() {
        assertEquals(0, language());
        assertEquals("", errText());
    }

    @Test
    void enMeansEnglish() {
        assertEquals(0, language("en"));
        assertEquals("", errText());
    }

    @Test
    void koMeansKorean() {
        assertEquals(1, language("ko"));
        assertEquals("", errText());
    }

    @Test
    void onlyTheFirstArgumentCounts() {
        assertEquals(1, language("ko", "en"));
        assertEquals(0, language("en", "ko"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "0", "1", "KO", "fr", "" })
    void otherValuesPrintUsageAndRunInEnglish(String argument) {
        assertEquals(0, language(argument));
        assertTrue(errText().contains("en|ko"), errText());
    }
}
