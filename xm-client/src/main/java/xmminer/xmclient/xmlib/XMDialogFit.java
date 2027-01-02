package xmminer.xmclient.xmlib;

import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 진행 창이 열린 뒤 콘텐츠 영역이 선호 크기보다 작으면 창을 키우는 도우미입니다
 * (SPEC-20261224-legacy-progress-tree-ui REQ-7, D-6).
 *
 * <p>WSLg(X11, Weston xwm)에서는 pack() 때 쓴 창 테두리 inset이 실제와 달라, 창이 뜬 뒤
 * 콘텐츠 영역이 선호 크기보다 작아지고 Stop·취소 버튼이 잘립니다. 창이 열린 뒤에는 peer가
 * 알려 준 inset이 맞으므로, 그때 콘텐츠 선호 크기 + inset으로 창을 키웁니다.
 *
 * <ul>
 * <li>언제: {@code windowOpened}에서 한 번, 이어서 {@code invokeLater}로 한 번 더(창 관리자가
 * inset을 늦게 알려 줄 때). 콘텐츠 영역 크기가 바뀔 때도 다시 봅니다. 모달 창도
 * {@code WINDOW_OPENED}는 모달 루프가 처리합니다(JDK 21 {@code Dialog.conditionalShow}가
 * {@code secondaryLoop.enter()} 전에 올림).</li>
 * <li>키우기만 하고 줄이지 않으며, 화면 크기를 넘지 않습니다. 창의 왼쪽 위 위치는 그대로입니다.</li>
 * <li>실제로 크기를 바꾸는 시도는 {@link #MAX_ATTEMPTS}번까지입니다(창 관리자가 크기를 거절할 때
 * 크기 변경 이벤트가 되풀이되지 않게).</li>
 * </ul>
 */
public final class XMDialogFit {
    private static final Logger logger = LoggerFactory.getLogger(XMDialogFit.class);

    /** 켜면 보정할 때마다 크기를 INFO 로그로 한 줄 남깁니다. 기본은 꺼짐입니다. */
    static final String DEBUG_PROPERTY = "xm.dialogfit.debug";

    /** 한 창에서 크기를 바꾸는 시도의 최대 횟수입니다. */
    static final int MAX_ATTEMPTS = 3;

    private XMDialogFit() {
    }

    /** 진행 창의 jbInit()에서 부릅니다. 창이 열린 뒤 크기를 보정합니다. */
    public static void install(final JDialog dialog) {
        final int[] attempts = {0};
        final Runnable fit = new Runnable() {
            public void run() {
                if (shouldFit(attempts[0], dialog.isShowing()) && fit(dialog)) {
                    attempts[0]++;
                }
            }
        };
        dialog.addWindowListener(new WindowAdapter() {
            public void windowOpened(WindowEvent e) {
                fit.run();
                SwingUtilities.invokeLater(fit);
            }
        });
        dialog.getContentPane().addComponentListener(new ComponentAdapter() {
            public void componentResized(ComponentEvent e) {
                fit.run();
            }
        });
    }

    /**
     * 보정을 시도할지 정합니다. 시도 횟수가 {@link #MAX_ATTEMPTS}보다 적고 창이 화면에 떠 있을 때만
     * true입니다.
     */
    static boolean shouldFit(int attempts, boolean showing) {
        return attempts < MAX_ATTEMPTS && showing;
    }

    /** 지금 크기를 재고 모자라면 키웁니다. 크기를 바꿨으면 true입니다. */
    private static boolean fit(JDialog dialog) {
        Container content = dialog.getContentPane();
        Dimension contentSize = content.getSize();
        Dimension contentPreferred = content.getPreferredSize();
        Insets insets = dialog.getInsets();
        Dimension current = dialog.getSize();
        Dimension next = fittedSize(contentSize, contentPreferred, insets, current, screenSize(dialog));
        debug(dialog.getTitle(), contentSize, contentPreferred, insets, next);
        if (next.equals(current)) {
            return false;
        }
        dialog.setSize(next);
        dialog.validate();
        return true;
    }

    private static Dimension screenSize(JDialog dialog) {
        GraphicsConfiguration gc = dialog.getGraphicsConfiguration();
        if (gc != null) {
            return gc.getBounds().getSize();
        }
        return Toolkit.getDefaultToolkit().getScreenSize();
    }

    /**
     * 보정한 창 크기를 돌려줍니다. 콘텐츠 영역이 선호보다 작은 방향만 선호 + inset으로 키우고,
     * 그 값은 화면 크기에서 자르며, 지금 크기보다 작게는 하지 않습니다.
     */
    static Dimension fittedSize(Dimension contentSize, Dimension contentPreferred, Insets insets,
            Dimension current, Dimension screen) {
        int width = current.width;
        int height = current.height;
        if (contentSize.width < contentPreferred.width) {
            int wanted = Math.min(contentPreferred.width + insets.left + insets.right, screen.width);
            width = Math.max(width, wanted);
        }
        if (contentSize.height < contentPreferred.height) {
            int wanted = Math.min(contentPreferred.height + insets.top + insets.bottom, screen.height);
            height = Math.max(height, wanted);
        }
        return new Dimension(width, height);
    }

    /** {@value #DEBUG_PROPERTY}가 true일 때만 INFO 로그를 한 줄 남깁니다. */
    static void debug(String title, Dimension contentSize, Dimension contentPreferred, Insets insets,
            Dimension result) {
        if (!Boolean.getBoolean(DEBUG_PROPERTY)) {
            return;
        }
        logger.info("XMDialogFit {} content={}x{} pref={}x{} insets={},{},{},{} -> {}x{}",
                title, contentSize.width, contentSize.height, contentPreferred.width, contentPreferred.height,
                insets.top, insets.left, insets.bottom, insets.right, result.width, result.height);
    }
}
