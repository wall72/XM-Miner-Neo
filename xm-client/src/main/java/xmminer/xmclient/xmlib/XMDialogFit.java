package xmminer.xmclient.xmlib;

import java.awt.Dimension;
import java.awt.Insets;

import javax.swing.JDialog;

/**
 * 진행 창이 열린 뒤 콘텐츠 영역이 선호 크기보다 작으면 창을 키우는 도우미입니다
 * (SPEC-20261224-legacy-progress-tree-ui REQ-7, D-6).
 * 골격: 테스트가 컴파일되도록 동작 없이 둡니다.
 */
public final class XMDialogFit {

    /** 켜면 보정할 때마다 크기를 stderr에 한 줄 씁니다. 기본은 꺼짐입니다. */
    static final String DEBUG_PROPERTY = "xm.dialogfit.debug";

    private XMDialogFit() {
    }

    /** 골격: 아무것도 설치하지 않습니다. */
    public static void install(JDialog dialog) {
    }

    /** 골격: 지금 크기를 그대로 돌려줍니다. */
    static Dimension fittedSize(Dimension contentSize, Dimension contentPreferred, Insets insets,
            Dimension current, Dimension screen) {
        return new Dimension(current);
    }

    /** 골격: 아무것도 쓰지 않습니다. */
    static void debug(String title, Dimension contentSize, Dimension contentPreferred, Insets insets,
            Dimension result) {
    }
}
