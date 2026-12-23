package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

// SPEC-20261223-client-ui-english-dialogs AC-1
// 인자가 없거나 0이면 영문(0), 1이면 한국어(1) UI로 시작합니다. 숫자가 아닌 인자는 레거시처럼 예외입니다(D-8).
class XMMinerLanguageTest {

    @Test
    void noArgumentMeansEnglish() {
        assertEquals(0, XMMiner.languageOf(new String[0]));
    }

    @Test
    void oneMeansKorean() {
        assertEquals(1, XMMiner.languageOf(new String[] { "1" }));
    }

    @Test
    void zeroMeansEnglish() {
        assertEquals(0, XMMiner.languageOf(new String[] { "0" }));
    }

    @Test
    void nonNumericArgumentStillFails() {
        assertThrows(NumberFormatException.class, () -> XMMiner.languageOf(new String[] { "en" }));
    }
}
