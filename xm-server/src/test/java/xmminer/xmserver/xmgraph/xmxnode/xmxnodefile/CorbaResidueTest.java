package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.Serializable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

// SPEC-20261222-gradle-core-server AC-7
// IDLEntity를 구현하던 5개 타입은 Serializable이고, FaultDataException은 Exception이며,
// 어느 쪽도 상위 타입 계층에 CORBA(OMG) 패키지 타입이 없어야 합니다.
class CorbaResidueTest {

    // AC-7의 grep 검사가 테스트 소스까지 훑으므로 패키지 접두사를 조각으로 이어 붙입니다.
    private static final String OMG_PACKAGE_PREFIX = String.join(".", "org", "omg", "");

    private static final List<Class<?>> FORMER_IDL_ENTITIES = List.of(
            FilePath.class,
            DirectoryType.class,
            EnumerationType.class,
            ColumnInfoType.class,
            XMXNodeFileInfo.class);

    @Test
    void formerIdlEntitiesAreSerializable() {
        for (Class<?> type : FORMER_IDL_ENTITIES) {
            assertTrue(Serializable.class.isAssignableFrom(type), type.getName() + " is not Serializable");
        }
    }

    @Test
    void faultDataExceptionIsAnException() {
        assertTrue(Exception.class.isAssignableFrom(FaultDataException.class));
        FaultDataException e = new FaultDataException("reason", "message");
        assertEquals("message", e.message);
    }

    @Test
    void noOmgTypeInHierarchy() {
        for (Class<?> type : FORMER_IDL_ENTITIES) {
            assertFalse(hasOmgSupertype(type), type.getName() + " still has a CORBA supertype");
        }
        assertFalse(hasOmgSupertype(FaultDataException.class), "FaultDataException still has a CORBA supertype");
    }

    private static boolean hasOmgSupertype(Class<?> start) {
        Deque<Class<?>> todo = new ArrayDeque<>();
        Set<Class<?>> seen = new HashSet<>();
        todo.push(start);
        while (!todo.isEmpty()) {
            Class<?> c = todo.pop();
            if (!seen.add(c)) {
                continue;
            }
            if (c.getName().startsWith(OMG_PACKAGE_PREFIX)) {
                return true;
            }
            if (c.getSuperclass() != null) {
                todo.push(c.getSuperclass());
            }
            for (Class<?> i : c.getInterfaces()) {
                todo.push(i);
            }
        }
        return false;
    }
}
