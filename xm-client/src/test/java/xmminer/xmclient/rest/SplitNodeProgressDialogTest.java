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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.XMDNodePartitioning;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.XMDNodeSampling;

// 분할과 샘플링의 모달 진행 창도 실행이 끝나면 이벤트 스레드에서 닫힙니다(DataQueryProgressDialogTest와 같은 까닭).
// headless라 창 대신 기록기를 넣고 진행 스레드의 일을 직접 부릅니다.
class SplitNodeProgressDialogTest {

    enum Kind {
        PARTITIONING, SAMPLING
    }

    // 닫은 때마다 이벤트 스레드였는지를 적습니다.
    private static final List<Boolean> CLOSED = Collections.synchronizedList(new ArrayList<>());

    static class PartitioningDialog extends xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.DNodeDialogPrgBar {
        PartitioningDialog() {
            super(null, null, false, null);
        }

        @Override
        public void dispose() {
            CLOSED.add(SwingUtilities.isEventDispatchThread());
        }
    }

    static class SamplingDialog extends xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.DNodeDialogPrgBar {
        SamplingDialog() {
            super(null, null, false, null);
        }

        @Override
        public void dispose() {
            CLOSED.add(SwingUtilities.isEventDispatchThread());
        }
    }

    // 창을 띄운 노드의 진행 스레드입니다. run은 실행 스레드입니다.
    private static Runnable progress(Kind kind, Thread run) {
        CLOSED.clear();
        if (kind == Kind.PARTITIONING) {
            PartitioningDialog dialog = QueryNodeFields.withoutConstructor(PartitioningDialog.class);
            set(dialog, PartitioningDialog.class.getSuperclass(), "jProgressBar1", new JProgressBar());
            XMDNodePartitioning node = new XMDNodePartitioning(XMGraphElement.XMGESTAT_DNODE_PARTITIONING);
            set(node, XMDNodePartitioning.class, "m_dialog", dialog);
            set(node, XMDNodePartitioning.class, "m_threadRun", run);
            return node.new ThreadProgress();
        }
        SamplingDialog dialog = QueryNodeFields.withoutConstructor(SamplingDialog.class);
        set(dialog, SamplingDialog.class.getSuperclass(), "jProgressBar1", new JProgressBar());
        XMDNodeSampling node = new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING);
        set(node, XMDNodeSampling.class, "m_dialog", dialog);
        set(node, XMDNodeSampling.class, "m_threadRun", run);
        return node.new ThreadProgress();
    }

    private static void flushEvents() throws Exception {
        SwingUtilities.invokeAndWait(() -> { });
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void aRunThatEndsAtOnceClosesTheDialogOnTheEventThread(Kind kind) throws Exception {
        Thread finished = new Thread(() -> { });
        finished.start();
        finished.join();

        assertDoesNotThrow(progress(kind, finished)::run);
        flushEvents();

        assertEquals(List.of(true), CLOSED);
    }

    // 서버 객체가 없어 진행 값을 읽는 호출이 예상하지 못한 예외로 끝납니다. 창은 실행이 끝난 뒤에 닫힙니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void anExceptionWhileReadingTheProgressClosesTheDialogAfterTheRun(Kind kind) throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        Thread running = new Thread(() -> {
            try {
                release.await();
            } catch (InterruptedException e) {
                // 테스트가 끝냅니다.
            }
        });
        running.start();
        List<Throwable> failures = Collections.synchronizedList(new ArrayList<>());
        Thread progress = new Thread(progress(kind, running));
        progress.setUncaughtExceptionHandler((thread, failure) -> failures.add(failure));
        progress.start();
        try {
            progress.join(300);
            flushEvents();
            assertEquals(List.of(), CLOSED);
        } finally {
            release.countDown();
        }
        progress.join(10_000);
        assertFalse(progress.isAlive());
        flushEvents();

        assertEquals(List.of(), failures);
        assertEquals(List.of(true), CLOSED);
    }
}
