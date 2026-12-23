package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.NotSerializableException;
import java.io.ObjectInputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.XMGraph;

// SPEC-20261223-client-ui-english-dialogs AC-7
// 저장본에는 수정 안 됨 상태가 남고(m_bModified는 직렬화되는 필드, D-6), 쓰기가 실패하면 저장 전 상태로 돌아갑니다.
class XMMinerFrameWriteProjectTest {

    // 직렬화할 수 없는 필드가 있어 writeObject 중간에 실패합니다.
    static class UnwritableGraph extends XMGraph {
        Object notSerializable = new Object();
    }

    @Test
    void savedProjectIsUnmodified(@TempDir Path tmp) throws Exception {
        File file = tmp.resolve("p.xmf").toFile();
        XMGraph graph = new XMGraph();
        graph.SetModified(true);

        XMMinerFrame.writeProject(graph, file);

        assertFalse(graph.GetModified());
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(file.toPath()))) {
            XMGraph read = (XMGraph) in.readObject();
            assertFalse(read.GetModified());
        }
    }

    @Test
    void failedWriteRestoresTheModifiedState(@TempDir Path tmp) {
        File file = tmp.resolve("p.xmf").toFile();
        XMGraph graph = new UnwritableGraph();
        graph.SetModified(true);

        assertThrows(NotSerializableException.class, () -> XMMinerFrame.writeProject(graph, file));

        assertTrue(graph.GetModified());
    }

    @Test
    void failedOpenRestoresTheModifiedState(@TempDir Path tmp) {
        File dir = tmp.toFile();
        XMGraph graph = new XMGraph();
        graph.SetModified(true);

        assertThrows(IOException.class, () -> XMMinerFrame.writeProject(graph, dir));

        assertTrue(graph.GetModified());
    }
}
