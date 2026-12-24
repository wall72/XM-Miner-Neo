package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.awt.event.ActionEvent;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import sun.reflect.ReflectionFactory;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.XMDNodePartitioning;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.XMDialogDNodePartitioning;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.XMDNodeSampling;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.XMDialogDNodeSampling;

// SPEC-20261224-rest-dnode-split REQ-10, REQ-11 (감사 N1)
// 분할·샘플링 Edit 대화상자의 Cancel과 창 닫기는 저장이 실패해도 닫히고 "변경 없음"이며, 예외를 던지거나 출력하지 않습니다.
// headless에서는 JDialog 생성자를 돌릴 수 없으므로, 생성자를 거치지 않고 만든 하위 클래스 인스턴스에 필드를 넣고 제품의
// 처리기를 그대로 부릅니다. dispose()만 덮어써 호출을 셉니다.
class DNodeDialogCancelTest {

    private FakeDNodeServer fake;
    private final java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
    private java.io.PrintStream out;
    private java.io.PrintStream err;

    static class Partitioning extends XMDialogDNodePartitioning {
        int disposed;

        Partitioning() {
            super(null, null, false, null, null);
        }

        @Override
        public void dispose() {
            disposed++;
        }
    }

    static class Sampling extends XMDialogDNodeSampling {
        int disposed;

        Sampling() {
            super(null, null, false, null, null);
        }

        @Override
        public void dispose() {
            disposed++;
        }
    }

    @BeforeEach
    void capture() {
        XmRemote.shutdown();
        out = System.out;
        err = System.err;
        java.io.PrintStream sink = new java.io.PrintStream(output, true);
        System.setOut(sink);
        System.setErr(sink);
    }

    @AfterEach
    void restore() {
        System.setOut(out);
        System.setErr(err);
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
    }

    private static <T> T withoutConstructor(Class<T> type) {
        try {
            Constructor<?> c = ReflectionFactory.getReflectionFactory()
                    .newConstructorForSerialization(type, Object.class.getDeclaredConstructor());
            return type.cast(c.newInstance());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Object target, Class<?> owner, String name, Object value) {
        try {
            field(owner, name).set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean get(Object target, Class<?> owner, String name) {
        try {
            return field(owner, name).getBoolean(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void invoke(Object target, Class<?> owner, String name, Class<?> argument) throws Throwable {
        Method m = owner.getDeclaredMethod(name, argument);
        m.setAccessible(true);
        try {
            m.invoke(target, new Object[] {null});
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static Partitioning partitioning() {
        Partitioning d = withoutConstructor(Partitioning.class);
        set(d, XMDialogDNodePartitioning.class, "sdp", new RemoteDNodePartitioning());
        set(d, XMDialogDNodePartitioning.class, "cdp",
                new XMDNodePartitioning(XMGraphElement.XMGESTAT_DNODE_PARTITIONING));
        set(d, XMDialogDNodePartitioning.class, "modified", true);
        return d;
    }

    private static Sampling sampling() {
        Sampling d = withoutConstructor(Sampling.class);
        set(d, XMDialogDNodeSampling.class, "sds", new RemoteDNodeSampling());
        set(d, XMDialogDNodeSampling.class, "cds", new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING));
        set(d, XMDialogDNodeSampling.class, "Modified", true);
        return d;
    }

    private void assertPartitioningClosedUnchanged(String handler, Class<?> event) {
        Partitioning p = partitioning();
        assertDoesNotThrow(() -> invoke(p, XMDialogDNodePartitioning.class, handler, event));
        assertEquals(1, p.disposed, "disposed");
        assertFalse(p.isModified(), "modified");
        assertEquals("", output.toString(), "output");
    }

    private void assertSamplingClosedUnchanged(String handler, Class<?> event) {
        Sampling s = sampling();
        assertDoesNotThrow(() -> invoke(s, XMDialogDNodeSampling.class, handler, event));
        assertEquals(1, s.disposed, "disposed");
        assertFalse(get(s, XMDialogDNodeSampling.class, "Modified"), "modified");
        assertEquals("", output.toString(), "output");
    }

    // 서버에 닿지 않아 저장의 첫 호출부터 실패합니다.
    @Test
    void partitioningCancelClosesWhenSavingFails() {
        assertPartitioningClosedUnchanged("button_cancel_actionPerformed", ActionEvent.class);
    }

    @Test
    void partitioningWindowClosingClosesWhenSavingFails() {
        assertPartitioningClosedUnchanged("this_windowClosing", WindowEvent.class);
    }

    @Test
    void samplingCancelClosesWhenSavingFails() {
        assertSamplingClosedUnchanged("button_cancel_actionPerformed", ActionEvent.class);
    }

    @Test
    void samplingWindowClosingClosesWhenSavingFails() {
        assertSamplingClosedUnchanged("this_windowClosing", WindowEvent.class);
    }

    // 저장이 되는 경우에는 지금처럼 저장하고 닫습니다.
    @Test
    void cancelStillSavesWhenTheServerAccepts() throws IOException {
        fake = new FakeDNodeServer(1, 20, FakeDNodeServer.Outcome.DONE);
        fake.start();
        output.reset();
        assertPartitioningClosedUnchanged("button_cancel_actionPerformed", ActionEvent.class);
        assertSamplingClosedUnchanged("button_cancel_actionPerformed", ActionEvent.class);
        assertEquals(2, fake.count(ApiPaths.CLOSE));
    }
}
