package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

// errorDialog는 받은 메시지를 보여 줍니다. 메시지가 없을 때만 기본 문구입니다.
class CXMDialogErrorTextTest {

    @Test
    void theGivenMessageIsShown() {
        assertEquals("구분자를 입력해 주십시오.", CXMDialog.errorText("구분자를 입력해 주십시오."));
    }

    @Test
    void aMissingMessageFallsBackToTheDefault() {
        assertEquals("화일 에러입니다.", CXMDialog.errorText(null));
        assertEquals("화일 에러입니다.", CXMDialog.errorText(""));
        assertEquals("화일 에러입니다.", CXMDialog.errorText("   "));
    }
}
