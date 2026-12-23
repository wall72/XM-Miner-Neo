package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

// SPEC-20261222-client-build-jfreechart AC-4
// 클래스를 초기화하지 않고 읽기만 합니다. 테스트 JVM은 headless라서 JFrame인 XMMinerFrame은 만들 수 없으므로 만들지 않습니다.
class XMMinerLoadTest {

    @Test
    void mainClassHasPublicStaticMain() throws Exception {
        Class<?> c = Class.forName("xmminer.xmclient.XMMiner", false, getClass().getClassLoader());
        Method main = c.getMethod("main", String[].class);
        assertTrue(Modifier.isPublic(main.getModifiers()));
        assertTrue(Modifier.isStatic(main.getModifiers()));
        assertEquals(void.class, main.getReturnType());
    }

    @Test
    void everyMainClassLoadsWithoutInitialization() throws Exception {
        Path dir = NoLegacyChartReferenceTest.mainClassesDir();
        List<Path> files = NoLegacyChartReferenceTest.classFiles(dir);
        ClassLoader loader = getClass().getClassLoader();
        List<String> failures = new ArrayList<>();
        for (Path f : files) {
            String rel = dir.relativize(f).toString().replace('\\', '/');
            String name = rel.substring(0, rel.length() - ".class".length()).replace('/', '.');
            try {
                Class.forName(name, false, loader);
            } catch (Throwable t) {
                failures.add(name + ": " + t);
            }
        }
        assertTrue(files.size() > 0);
        assertEquals(List.of(), failures);
    }
}
