package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import xmminer.xmclient.XMText;

// errorDialog는 받은 메시지를 보여 줍니다. 메시지가 없을 때만 기본 문구입니다.
class CXMDialogErrorTextTest {

    @AfterEach
    void english() {
        XMText.setLanguage(0);
    }

    @Test
    void theGivenMessageIsShown() {
        assertEquals("구분자를 입력해 주십시오.", CXMDialog.errorText("구분자를 입력해 주십시오."));
    }

    // SPEC-20261230-ui-language-file-db AC-3: 기본 문구는 선택한 언어입니다.
    @Test
    void aMissingMessageFallsBackToTheDefaultOfTheLanguage() {
        for (String[] expected : new String[][] {{"File error."}, {"화일 에러입니다."}}) {
            XMText.setLanguage(expected[0].equals("File error.") ? 0 : 1);

            assertEquals(expected[0], CXMDialog.errorText(null));
            assertEquals(expected[0], CXMDialog.errorText(""));
            assertEquals(expected[0], CXMDialog.errorText("   "));
        }
    }
}
