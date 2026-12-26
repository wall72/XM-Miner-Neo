package xmminer.xmclient;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.function.Consumer;

// 생성자를 부를 수 없는 headless에서 프레임을 만드는 도우미입니다(GraphPanelPopupTest의 방식).
final class FrameFixtures {

    // @cc:careful 생성자를 건너뛰므로 필드 초기값이 돌지 않습니다. 테스트가 쓰는 필드는 여기서 채웁니다.
    static <T> T allocate(Class<T> type) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object unsafe = theUnsafe.get(null);
        return type.cast(unsafeClass.getMethod("allocateInstance", Class.class).invoke(unsafe, type));
    }

    static void set(Object owner, String name, Object value) throws Exception {
        Field field = XMMinerFrame.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }

    /** 안내를 띄우는 대신 notices에 적는 프레임입니다. */
    static XMMinerFrame frame(List<String> notices) throws Exception {
        return frame(notices, XMMinerFrame.class);
    }

    static <T extends XMMinerFrame> T frame(List<String> notices, Class<T> type) throws Exception {
        XMMinerFrame.res = ResourceBundle.getBundle("xmminer.xmclient.XMMinerFrame_Res_En");
        T frame = allocate(type);
        giveObjectLock(frame);
        frame.graphPanel = frame.new XMGraphPanel(frame);
        Consumer<String> record = notices::add;
        set(frame, "m_notice", record);
        return frame;
    }

    // setTitle이 쓰는 Component.objectLock은 생성자에서만 만들어지고, java.desktop은 reflection을 열지 않습니다.
    private static void giveObjectLock(XMMinerFrame frame) throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object unsafe = theUnsafe.get(null);
        Field lock = java.awt.Component.class.getDeclaredField("objectLock");
        long offset = (long) unsafeClass.getMethod("objectFieldOffset", Field.class).invoke(unsafe, lock);
        unsafeClass.getMethod("putObject", Object.class, long.class, Object.class)
                .invoke(unsafe, frame, offset, new Object());
    }

    static List<String> notices() {
        return new ArrayList<>();
    }

    private FrameFixtures() {
    }
}
