package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Vector;

import javax.swing.UIDefaults;
import javax.swing.undo.UndoManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.XMGraph;

// SPEC-20261225-open-project-guard AC-1, AC-3 (REQ-1, REQ-3)
class ProjectStreamFilterTest {

    @TempDir
    Path tmp;

    private final List<Exception> failures = new ArrayList<>();

    // 노드 목록에 payload를 끼워 넣은 프로젝트 파일입니다.
    @SuppressWarnings("unchecked")
    private File projectWith(Object payload) throws Exception {
        XMGraph graph = new XMGraph();
        Field nodes = XMGraph.class.getDeclaredField("m_allNodes");
        nodes.setAccessible(true);
        ((Vector<Object>) nodes.get(graph)).add(payload);
        File file = tmp.resolve("payload.xmf").toFile();
        XMMinerFrame.writeProject(graph, file);
        return file;
    }

    private void assertRefused(Object payload) throws Exception {
        File file = projectWith(payload);
        XMGraph current = new XMGraph();
        XMGraph after = XMMinerFrame.openProject(current, file, (f, cause) -> failures.add(cause));
        assertSame(current, after, "the file must be refused");
        assertEquals(1, failures.size());
    }

    private void assertOpens(Object payload) throws Exception {
        File file = projectWith(payload);
        XMGraph current = new XMGraph();
        XMGraph after = XMMinerFrame.openProject(current, file, (f, cause) -> failures.add(cause));
        assertEquals(List.of(), failures);
        assertNotSame(current, after);
    }

    @Test
    void urlIsRefused() throws Exception {
        assertRefused(URI.create("http://localhost/").toURL());
    }

    @Test
    void hashMapIsRefused() throws Exception {
        assertRefused(new HashMap<String, String>());
    }

    @Test
    void uiDefaultsIsRefused() throws Exception {
        assertRefused(new UIDefaults());
    }

    @Test
    void undoManagerIsRefused() throws Exception {
        assertRefused(new UndoManager());
    }

    @Test
    void primitiveArraysOpen() throws Exception {
        assertOpens(new Object[] {new byte[3], new int[2][2], new char[] {'a'}});
    }

    private static Object[] nested(int levels) {
        Object[] top = new Object[0];
        for (int i = 1; i < levels; i++) {
            top = new Object[] {top};
        }
        return top;
    }

    @Test
    void streamDeeperThanTheLimitIsRefused() throws Exception {
        assertRefused(nested(120));
    }

    @Test
    void shallowNestingOpens() throws Exception {
        assertOpens(nested(50));
    }

    @Test
    void arrayOfTheLimitLengthOpens() throws Exception {
        assertOpens(new byte[100_000]);
    }

    @Test
    void arrayLongerThanTheLimitIsRefused() throws Exception {
        assertRefused(new byte[100_001]);
    }

    @Test
    void streamWithMoreReferencesThanTheLimitIsRefused() throws Exception {
        Object[] groups = new Object[11];
        int value = 1000;
        for (int g = 0; g < groups.length; g++) {
            Integer[] numbers = new Integer[100_000];
            for (int i = 0; i < numbers.length; i++) {
                numbers[i] = value++;
            }
            groups[g] = numbers;
        }
        assertRefused(groups);
    }

    @Test
    void streamLargerThan64MebibytesIsRefused() throws Exception {
        Object[] blocks = new Object[680];
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = new byte[100_000];
        }
        assertRefused(blocks);
    }

    @Test
    void missingFileStillOpensAsNewProject() throws IOException {
        File file = tmp.resolve("none.xmf").toFile();
        XMGraph after = XMMinerFrame.openProject(new XMGraph(), file, (f, cause) -> failures.add(cause));
        assertEquals(file, after.m_file);
        assertEquals(List.of(), failures);
    }
}
