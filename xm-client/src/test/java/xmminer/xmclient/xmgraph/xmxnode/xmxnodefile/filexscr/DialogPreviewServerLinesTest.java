package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JList;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ErrorCodes;
import xmminer.xmclient.rest.XmApiException;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FaultDataException;

// 서버 미리보기(처음, Next, Previous)가 실패하면 Next/Previous를 끕니다. 창은 만들지 않습니다.
class DialogPreviewServerLinesTest {

    private final JList<Object> list = new JList<>();
    private final JButton previous = new JButton();
    private final JButton next = new JButton();
    private final List<String> errors = new ArrayList<>();

    private void show(Dialog_Preview.LinesCall call) {
        Dialog_Preview.showServerLines(call, list, previous, next, errors::add);
    }

    private void assertButtons(boolean enabled) {
        assertEquals(enabled, previous.isEnabled(), "previous");
        assertEquals(enabled, next.isEnabled(), "next");
    }

    @Test
    void linesAreShownAndTheButtonsStayOn() {
        show(() -> new String[] {"a", "b"});

        assertEquals(2, list.getModel().getSize());
        assertTrue(errors.isEmpty(), errors.toString());
        assertButtons(true);
    }

    @Test
    void aRejectedFileShowsAnErrorAndTurnsTheButtonsOff() {
        show(() -> {
            throw new XmApiException(400, ErrorCodes.INVALID_FILE_PATH, "Invalid file path.");
        });

        assertEquals(1, errors.size());
        assertFalse(errors.get(0).isEmpty());
        assertButtons(false);
    }

    @Test
    void aFaultShowsItsMessageAndTurnsTheButtonsOff() {
        show(() -> {
            throw new FaultDataException("fault");
        });

        assertEquals(List.of("fault"), errors);
        assertButtons(false);
    }

    @Test
    void anOtherFailureIsRethrownAndTurnsTheButtonsOff() {
        assertThrows(XmApiException.class, () -> show(() -> {
            throw new XmApiException(0, ErrorCodes.UNAVAILABLE, "Server unavailable");
        }));

        assertButtons(false);
    }
}
