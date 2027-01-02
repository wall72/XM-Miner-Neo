package xmminer.xmclient.xmlib;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Dimension;
import java.awt.Insets;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

// SPEC-20261224-legacy-progress-tree-ui AC-7 (REQ-7)
// 열린 뒤 크기 보정의 계산(fittedSize)과 진단 출력(debug)을 headless로 확인합니다.
// 기대값은 입력에서 셈합니다: 콘텐츠 선호 크기 + inset, 화면 크기로 자름, 지금 크기보다 줄이지 않음.
class DialogFitTest {

    private static final Dimension SCREEN = new Dimension(1920, 1080);
    // WSLg에서 볼 법한 inset(제목 표시줄 위쪽이 두꺼움). 값은 예시입니다.
    private static final Insets INSETS = new Insets(37, 1, 1, 1);
    private static final Dimension PREF = new Dimension(320, 80);

    private final PrintStream originalOut = System.out;
    private final PrintStream originalErr = System.err;

    @AfterEach
    void restore() {
        System.setOut(originalOut);
        System.setErr(originalErr);
        System.clearProperty(XMDialogFit.DEBUG_PROPERTY);
    }

    private static Dimension fitted(Dimension content, Dimension current) {
        return XMDialogFit.fittedSize(content, PREF, INSETS, current, SCREEN);
    }

    @Test
    void growsHeightWhenContentIsShorterThanPreferred() {
        // pack() 때의 inset이 틀려 높이만 모자란 경우: 너비는 그대로, 높이는 선호 + 위아래 inset
        Dimension current = new Dimension(PREF.width + 2, PREF.height + 2);
        Dimension content = new Dimension(PREF.width, current.height - INSETS.top - INSETS.bottom);
        assertEquals(new Dimension(current.width, PREF.height + INSETS.top + INSETS.bottom),
                fitted(content, current));
    }

    @Test
    void growsBothDimensionsWhenBothAreShort() {
        Dimension current = new Dimension(PREF.width, PREF.height);
        Dimension content = new Dimension(PREF.width - INSETS.left - INSETS.right,
                PREF.height - INSETS.top - INSETS.bottom);
        assertEquals(new Dimension(PREF.width + INSETS.left + INSETS.right,
                PREF.height + INSETS.top + INSETS.bottom), fitted(content, current));
    }

    @Test
    void growsByOnePixelShortfallAtTheEdge() {
        // 경계: 선호보다 1px 작으면 키움(N+1)
        Dimension current = new Dimension(PREF.width + 2, PREF.height + 37);
        Dimension content = new Dimension(PREF.width, PREF.height - 1);
        assertEquals(new Dimension(current.width, PREF.height + INSETS.top + INSETS.bottom),
                fitted(content, current));
    }

    @Test
    void leavesSizeAloneWhenContentMatchesPreferred() {
        // 경계: 선호와 같으면 그대로(N)
        Dimension current = new Dimension(PREF.width + 2, PREF.height + 38);
        assertEquals(current, fitted(new Dimension(PREF), current));
    }

    @Test
    void leavesSizeAloneWhenContentMatchesPreferredButInsetsAreWrong() {
        // 경계: 콘텐츠가 선호와 같으면, 보고된 inset이 틀려 지금 크기가 선호 + inset보다 작아도 그대로
        // 값은 WSLg 화면 확인 기록에서 가져옴: 보정 뒤 content=324x80 pref=320x80 insets=59,38,38,38
        Insets wslg = new Insets(59, 38, 38, 38);
        Dimension content = new Dimension(PREF.width + 4, PREF.height);
        Dimension current = new Dimension(PREF.width + 4, PREF.height + 20);
        assertEquals(current, XMDialogFit.fittedSize(content, PREF, wslg, current, SCREEN));
    }

    @Test
    void shouldFitBelowTheAttemptLimitWhileShowing() {
        // 경계: 마지막으로 허용되는 시도(N = MAX_ATTEMPTS - 1)
        assertTrue(XMDialogFit.shouldFit(XMDialogFit.MAX_ATTEMPTS - 1, true));
        assertTrue(XMDialogFit.shouldFit(0, true));
    }

    @Test
    void shouldNotFitAtTheAttemptLimit() {
        // 경계: 처음으로 거절되는 시도(N + 1 = MAX_ATTEMPTS)
        assertFalse(XMDialogFit.shouldFit(XMDialogFit.MAX_ATTEMPTS, true));
    }

    @Test
    void shouldNotFitWhenNotShowing() {
        assertFalse(XMDialogFit.shouldFit(0, false));
    }

    @Test
    void neverShrinksALargerDialog() {
        // 콘텐츠가 넉넉한 큰 창은 줄이지 않음
        Dimension current = new Dimension(800, 600);
        assertEquals(current, fitted(new Dimension(798, 562), current));
    }

    @Test
    void neverShrinksWhenTargetIsSmallerThanCurrent() {
        // 높이가 모자라도 선호 + inset이 지금보다 작으면 지금 크기를 지킴
        Dimension current = new Dimension(PREF.width + 2, PREF.height + 200);
        Dimension content = new Dimension(PREF.width, PREF.height - 10);
        assertEquals(current, fitted(content, current));
    }

    @Test
    void zeroInsetsGrowToPreferredExactly() {
        Dimension current = new Dimension(PREF.width, PREF.height - 30);
        Dimension content = new Dimension(current);
        assertEquals(new Dimension(PREF),
                XMDialogFit.fittedSize(content, PREF, new Insets(0, 0, 0, 0), current, SCREEN));
    }

    @Test
    void clampsGrowthToTheScreen() {
        Dimension pref = new Dimension(3000, 2000);
        Dimension current = new Dimension(400, 300);
        Dimension content = new Dimension(398, 262);
        assertEquals(new Dimension(SCREEN),
                XMDialogFit.fittedSize(content, pref, INSETS, current, SCREEN));
    }

    @Test
    void clampAtTheScreenEdgeKeepsAnExactFit() {
        // 경계: 선호 + inset이 화면과 같으면 그 크기(자르지 않음)
        Dimension pref = new Dimension(SCREEN.width - INSETS.left - INSETS.right,
                SCREEN.height - INSETS.top - INSETS.bottom);
        Dimension current = new Dimension(400, 300);
        assertEquals(new Dimension(SCREEN),
                XMDialogFit.fittedSize(new Dimension(398, 262), pref, INSETS, current, SCREEN));
    }

    @Test
    void clampNeverShrinksADialogAlreadyLargerThanTheScreen() {
        Dimension current = new Dimension(SCREEN.width + 100, SCREEN.height + 100);
        Dimension pref = new Dimension(5000, 5000);
        assertEquals(current,
                XMDialogFit.fittedSize(new Dimension(10, 10), pref, INSETS, current, SCREEN));
    }

    // stdout과 stderr를 함께 잡습니다.
    private static String captureDebug() {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream both = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        System.setOut(both);
        System.setErr(both);
        XMDialogFit.debug("Run", new Dimension(320, 43), new Dimension(320, 80), INSETS,
                new Dimension(322, 118));
        both.flush();
        return buffer.toString(StandardCharsets.UTF_8);
    }

    @Test
    void debugPrintsNothingWhenPropertyIsOff() {
        System.clearProperty(XMDialogFit.DEBUG_PROPERTY);
        assertEquals("", captureDebug());
    }

    @Test
    void debugPrintsOneLineWhenPropertyIsOn() {
        System.setProperty(XMDialogFit.DEBUG_PROPERTY, "true");
        // 속성만 켜도 보이도록 INFO로 남깁니다. 앞의 시각만 빼고 한 줄 전체를 비교합니다.
        assertEquals("INFO  XMDialogFit - XMDialogFit Run content=320x43 pref=320x80 insets=37,1,1,1 -> 322x118"
                + System.lineSeparator(),
                captureDebug().replaceFirst("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3} ", ""));
    }
}
