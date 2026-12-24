package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.event.MouseEvent;
import java.lang.reflect.Field;

import javax.swing.JPanel;
import javax.swing.JPopupMenu;

import org.junit.jupiter.api.Test;

// SPEC-20261224-linux-popup-menu AC-1
// Linux(X11)는 누를 때 팝업 트리거를 알리므로, 놓을 때는 오른쪽 버튼인지로도 메뉴를 띄워야 합니다.
// 테스트 JVM은 headless라서 JFrame인 XMMinerFrame의 생성자를 부를 수 없습니다. 그래서 생성자 없이 객체만 잡고,
// 놓기 처리에 쓰이는 필드(graphPanel, popupOW, 클릭 상태)만 채워서 실제 graphPanel_mouseReleased를 부릅니다.
class GraphPanelPopupTest {

    private static final JPanel SOURCE = new JPanel();

    private static MouseEvent release(int button, boolean popupTrigger) {
        return new MouseEvent(SOURCE, MouseEvent.MOUSE_RELEASED, 0L, 0, 40, 30, 1, popupTrigger, button);
    }

    /** show를 부른 횟수와 위치만 적는 메뉴입니다. headless에서는 진짜 show가 화면 위치를 얻지 못합니다. */
    static final class RecordingPopup extends JPopupMenu {
        int shown;
        Component invoker;
        int x;
        int y;

        @Override
        public void show(Component invoker, int x, int y) {
            shown++;
            this.invoker = invoker;
            this.x = x;
            this.y = y;
        }
    }

    // @cc:careful sun.misc.Unsafe.allocateInstance로 생성자를 건너뜁니다. 필드 초기값도 돌지 않으므로 쓰는 필드는 여기서 채웁니다.
    private static XMMinerFrame frameWithoutConstructor() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object unsafe = theUnsafe.get(null);
        XMMinerFrame frame = (XMMinerFrame) unsafeClass.getMethod("allocateInstance", Class.class)
                .invoke(unsafe, XMMinerFrame.class);
        frame.graphPanel = frame.new XMGraphPanel(frame);
        frame.popupOW = new RecordingPopup();
        frame.popupArc = new RecordingPopup();
        return frame;
    }

    /** 연결 도구로 노드를 누르고 끈 뒤의 상태입니다(graphPanel_lMousePressed와 graphPanel_mouseDraggedConnect가 남기는 값). */
    private static void pressAndDragInConnectMode(XMMinerFrame frame) {
        frame.m_drawAction = XMMinerFrame.XMDRAWACTION_CONNECT;
        frame.m_bClickDown = true;
        frame.m_bRoamFirst = false;
    }

    private static void assertNoClickState(XMMinerFrame frame) {
        assertFalse(frame.m_bClickDown, "m_bClickDown");
        assertFalse(frame.m_bRoamFirst, "m_bRoamFirst");
        assertEquals(XMMinerFrame.XMDRAWACTION_SELECT, frame.m_drawAction, "m_drawAction");
    }

    @Test
    void rightButtonReleaseWithoutPopupTriggerIsPopup() {
        assertTrue(XMMinerFrame.isPopupRelease(release(MouseEvent.BUTTON3, false)));
    }

    @Test
    void popupTriggerReleaseIsPopup() {
        assertTrue(XMMinerFrame.isPopupRelease(release(MouseEvent.BUTTON3, true)));
    }

    @Test
    void leftAndMiddleButtonReleaseIsNotPopup() {
        assertFalse(XMMinerFrame.isPopupRelease(release(MouseEvent.BUTTON1, false)));
        assertFalse(XMMinerFrame.isPopupRelease(release(MouseEvent.BUTTON2, false)));
    }

    // REQ-1, REQ-3: Linux처럼 놓을 때 팝업 트리거가 없어도 빈 곳 메뉴가 놓은 위치에 한 번 뜨고, 끌기·연결 상태는 남지 않습니다.
    @Test
    void rightButtonReleaseShowsMenuAndEndsDrag() throws Exception {
        XMMinerFrame frame = frameWithoutConstructor();
        pressAndDragInConnectMode(frame);

        frame.graphPanel_mouseReleased(release(MouseEvent.BUTTON3, false));

        RecordingPopup popup = (RecordingPopup) frame.popupOW;
        assertEquals(1, popup.shown);
        assertSame(SOURCE, popup.invoker);
        assertEquals(40, popup.x);
        assertEquals(30, popup.y);
        assertEquals(0, ((RecordingPopup) frame.popupArc).shown);
        assertNoClickState(frame);
    }

    // REQ-3: Windows처럼 놓을 때 팝업 트리거가 오는 경로에서도 메뉴를 띄운 뒤 끌기·연결 상태가 남지 않습니다.
    @Test
    void popupTriggerReleaseShowsMenuAndEndsDrag() throws Exception {
        XMMinerFrame frame = frameWithoutConstructor();
        pressAndDragInConnectMode(frame);

        frame.graphPanel_mouseReleased(release(MouseEvent.BUTTON3, true));

        assertEquals(1, ((RecordingPopup) frame.popupOW).shown);
        assertNoClickState(frame);
    }

    // REQ-2: 왼쪽 버튼을 놓으면 메뉴는 뜨지 않고, 수정 전처럼 클릭 상태를 끝냅니다.
    @Test
    void leftButtonReleaseShowsNoMenu() throws Exception {
        XMMinerFrame frame = frameWithoutConstructor();
        pressAndDragInConnectMode(frame);

        frame.graphPanel_mouseReleased(release(MouseEvent.BUTTON1, false));

        assertEquals(0, ((RecordingPopup) frame.popupOW).shown);
        assertEquals(0, ((RecordingPopup) frame.popupArc).shown);
        assertNoClickState(frame);
    }
}
