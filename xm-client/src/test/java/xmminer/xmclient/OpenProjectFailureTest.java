package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.File;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.XMGraph;

// SPEC-20261225-rest-cutover AC-7 (REQ-8)
// 읽기에 실패한 파일은 현재 그래프와 그 저장 경로를 바꾸지 않습니다. 그래서 뒤이은 Save가 그 파일을 덮어쓰지 않습니다.
class OpenProjectFailureTest {

    @TempDir
    Path tmp;

    private final List<File> failed = new ArrayList<>();

    private XMGraph currentGraph() throws IOException {
        XMGraph graph = new XMGraph();
        graph.m_file = tmp.resolve("current.xmf").toFile();
        XMMinerFrame.writeProject(graph, graph.m_file);
        return graph;
    }

    private void assertOpenFailureKeepsTheCurrentProject(Path broken) throws IOException {
        XMGraph current = currentGraph();
        File savePath = current.m_file;
        byte[] before = Files.readAllBytes(broken);

        XMGraph after = XMMinerFrame.openProject(current, broken.toFile(), (file, cause) -> failed.add(file));

        assertSame(current, after, "graph after a failed open");
        assertEquals(savePath, after.m_file, "save path after a failed open");
        assertEquals(List.of(broken.toFile()), failed, "failure notices");
        // 메뉴의 Save는 m_graph를 m_graph.m_file에 씁니다.
        XMMinerFrame.writeProject(after, after.m_file);
        assertArrayEquals(before, Files.readAllBytes(broken), "bytes of the file that failed to open");
    }

    @Test
    void textFileKeepsTheCurrentProject() throws IOException {
        Path broken = Files.writeString(tmp.resolve("broken.xmf"), "not a project");
        assertOpenFailureKeepsTheCurrentProject(broken);
    }

    @Test
    void emptyFileKeepsTheCurrentProject() throws IOException {
        Path broken = Files.createFile(tmp.resolve("empty.xmf"));
        assertOpenFailureKeepsTheCurrentProject(broken);
    }

    @Test
    void truncatedProjectKeepsTheCurrentProject() throws IOException {
        byte[] whole = Files.readAllBytes(currentGraph().m_file.toPath());
        Path broken = Files.write(tmp.resolve("cut.xmf"), java.util.Arrays.copyOf(whole, whole.length / 2));
        assertOpenFailureKeepsTheCurrentProject(broken);
    }

    @Test
    void anotherObjectKeepsTheCurrentProject() throws IOException {
        Path broken = tmp.resolve("string.xmf");
        try (OutputStream out = Files.newOutputStream(broken);
                ObjectOutputStream objects = new ObjectOutputStream(out)) {
            objects.writeObject("a string, not a graph");
        }
        assertOpenFailureKeepsTheCurrentProject(broken);
    }

    private Path objectFile(String name, Object value) throws IOException {
        Path file = tmp.resolve(name);
        try (OutputStream out = Files.newOutputStream(file);
                ObjectOutputStream objects = new ObjectOutputStream(out)) {
            objects.writeObject(value);
        }
        return file;
    }

    // SPEC-20261225-open-project-guard AC-2 (REQ-2): 읽은 값이 null이어도 현재 작업을 지킵니다.
    @Test
    void nullObjectKeepsTheCurrentProject() throws IOException {
        assertOpenFailureKeepsTheCurrentProject(objectFile("null.xmf", null));
    }

    // SPEC-20261225-open-project-guard AC-2 (REQ-2): 필터가 거절한 파일입니다.
    @Test
    void refusedClassKeepsTheCurrentProject() throws Exception {
        XMGraph graph = new XMGraph();
        java.lang.reflect.Field nodes = XMGraph.class.getDeclaredField("m_allNodes");
        nodes.setAccessible(true);
        @SuppressWarnings("unchecked")
        java.util.Vector<Object> vector = (java.util.Vector<Object>) nodes.get(graph);
        vector.add(new java.util.HashMap<String, String>());
        assertOpenFailureKeepsTheCurrentProject(objectFile("refused.xmf", graph));
    }

    // SPEC-20261225-open-project-guard AC-2 (REQ-2): 허용한 클래스만으로도 읽기가 Error로 끝날 수 있습니다.
    // HashSet은 되읽을 때 원소의 hashCode를 부르고, 자기 자신을 담은 Vector의 hashCode는 StackOverflowError입니다.
    @Test
    void stackOverflowWhileReadingKeepsTheCurrentProject() throws Exception {
        java.util.Vector<Object> self = new java.util.Vector<>();
        java.util.HashSet<Object> set = new java.util.HashSet<>();
        set.add(self);
        self.add(self);
        XMGraph graph = new XMGraph();
        java.lang.reflect.Field nodes = XMGraph.class.getDeclaredField("m_allNodes");
        nodes.setAccessible(true);
        @SuppressWarnings("unchecked")
        java.util.Vector<Object> vector = (java.util.Vector<Object>) nodes.get(graph);
        vector.add(set);
        assertOpenFailureKeepsTheCurrentProject(objectFile("overflow.xmf", graph));
    }

    @Test
    void savedProjectReplacesTheCurrentOne() throws IOException {
        XMGraph saved = new XMGraph();
        File file = tmp.resolve("other.xmf").toFile();
        saved.m_file = tmp.resolve("old-name.xmf").toFile();
        XMMinerFrame.writeProject(saved, file);
        XMGraph current = currentGraph();

        XMGraph after = XMMinerFrame.openProject(current, file, (f, cause) -> failed.add(f));

        assertNotSame(current, after);
        assertEquals(file, after.m_file);
        assertEquals(List.of(), failed);
    }

    @Test
    void missingFileStartsANewProjectThere() throws IOException {
        XMGraph current = currentGraph();
        File file = tmp.resolve("new.xmf").toFile();

        XMGraph after = XMMinerFrame.openProject(current, file, (f, cause) -> failed.add(f));

        assertNotSame(current, after);
        assertEquals(file, after.m_file);
        assertEquals(0, after.GetNodeSize());
        assertEquals(List.of(), failed);
    }
}
