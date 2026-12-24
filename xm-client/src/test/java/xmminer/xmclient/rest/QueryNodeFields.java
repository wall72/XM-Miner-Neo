package xmminer.xmclient.rest;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import sun.reflect.ReflectionFactory;

// 열 선택·계산·질의 노드·대화상자 테스트가 함께 쓰는 리플렉션 도우미(SPEC-20261224-rest-dnode-query AC-4).
// headless에서는 JDialog 생성자를 돌릴 수 없으므로, 생성자를 거치지 않고 만든 하위 클래스 인스턴스에 필드를 넣습니다.
final class QueryNodeFields {

    private QueryNodeFields() {
    }

    static <T> T withoutConstructor(Class<T> type) {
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

    static Class<?> type(Class<?> owner, String name) {
        return field(owner, name).getType();
    }

    static void set(Object target, Class<?> owner, String name, Object value) {
        try {
            field(owner, name).set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    // 인자 하나(이벤트, null)를 받는 제품 처리기를 그대로 부릅니다.
    static void invoke(Object target, Class<?> owner, String name, Class<?> argument) throws Throwable {
        Method m = owner.getDeclaredMethod(name, argument);
        m.setAccessible(true);
        try {
            m.invoke(target, new Object[] {null});
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    static void invoke(Object target, Class<?> owner, String name) throws Throwable {
        Method m = owner.getDeclaredMethod(name);
        m.setAccessible(true);
        try {
            m.invoke(target);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
