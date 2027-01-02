package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.DNodeDialogPrgBar;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDNodeDataQuery;

// 모달 진행 창은 실행이 끝나면 이벤트 스레드에서 닫힙니다. 진행 스레드가 바로 닫으면, 창이 뜨기 전에 끝난 실행에서는
// 닫기가 먼저 지나가 창이 남습니다. headless라 창 대신 기록기를 넣고 진행 스레드의 일을 직접 부릅니다.
class DataQueryProgressDialogTest {

    static class Dialog extends DNodeDialogPrgBar {
        // 닫은 때마다 이벤트 스레드였는지를 적습니다.
        List<Boolean> closed;

        Dialog() {
            super(null, null, false, null);
        }

        @Override
        public void dispose() {
            closed.add(SwingUtilities.isEventDispatchThread());
        }
    }

    private final XMDNodeDataQuery node = new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY);
    private Dialog dialog;

    @BeforeEach
    void showADialog() {
        dialog = QueryNodeFields.withoutConstructor(Dialog.class);
        dialog.closed = Collections.synchronizedList(new ArrayList<>());
        set(dialog, DNodeDialogPrgBar.class, "jProgressBar1", new JProgressBar());
        set(node, XMDNodeDataQuery.class, "m_dialog", dialog);
    }

    private void progress() {
        assertDoesNotThrow(() -> node.new ThreadProgress().run());
    }

    private static void flushEvents() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }

    @Test
    void aRunThatEndsAtOnceClosesTheDialogOnTheEventThread() throws Exception {
        Thread finished = new Thread(() -> { });
        finished.start();
        finished.join();
        set(node, XMDNodeDataQuery.class, "m_threadRun", finished);

        progress();
        flushEvents();

        assertEquals(List.of(true), dialog.closed);
    }

    // 서버 객체가 없어 진행 값을 읽는 호출이 예상하지 못한 예외로 끝납니다. 창은 실행이 끝난 뒤에 닫힙니다.
    @Test
    void anExceptionWhileReadingTheProgressClosesTheDialogAfterTheRun() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        Thread running = new Thread(() -> {
            try {
                release.await();
            } catch (InterruptedException e) {
                // 테스트가 끝냅니다.
            }
        });
        running.start();
        set(node, XMDNodeDataQuery.class, "m_threadRun", running);
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        Thread progress = new Thread(node.new ThreadProgress());
        progress.setUncaughtExceptionHandler((thread, failure) -> failures.add(failure));
        progress.start();
        try {
            progress.join(300);
            flushEvents();
            assertEquals(List.of(), dialog.closed);
        } finally {
            release.countDown();
        }
        progress.join(10_000);
        assertFalse(progress.isAlive());
        flushEvents();

        assertEquals(List.of(), failures);
        assertEquals(List.of(true), dialog.closed);
    }
}
