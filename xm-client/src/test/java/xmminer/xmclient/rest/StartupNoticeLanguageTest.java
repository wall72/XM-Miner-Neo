package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.XMText;

// SPEC-20261230-ui-language AC-3 (REQ-4): 시작 실패 창과 앱 홈 안내는 고른 언어이고, 콘솔용 문구는 영문 그대로입니다.
class StartupNoticeLanguageTest {

    @AfterEach
    void english() {
        XMText.setLanguage(0);
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    @Test
    void startFailedDialogFollowsTheLanguage() {
        XMText.setLanguage(0);
        assertEquals(XmRemote.START_FAILED_MESSAGE, XmRemote.startFailedNotice());

        XMText.setLanguage(1);
        assertTrue(hasHangul(XmRemote.startFailedNotice()), XmRemote.startFailedNotice());
    }

    @Test
    void appHomeDialogFollowsTheLanguageAndTheMessageStaysEnglish(@TempDir Path tmp) throws Exception {
        Path afile = Files.write(tmp.resolve("afile"), new byte[] {1});
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> XMAppHome.prepare(afile));
        String console = e.getMessage();

        XMText.setLanguage(0);
        assertEquals(console, e.getLocalizedMessage());

        XMText.setLanguage(1);
        assertEquals(console, e.getMessage());
        assertNotEquals(console, e.getLocalizedMessage());
        assertTrue(hasHangul(e.getLocalizedMessage()), e.getLocalizedMessage());
        assertTrue(e.getLocalizedMessage().contains(afile.toAbsolutePath().toString()), e.getLocalizedMessage());
    }
}
