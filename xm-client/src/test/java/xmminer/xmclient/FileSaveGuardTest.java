package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.IntSupplier;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.GraphFixtures;
import xmminer.xmclient.xmgraph.XMGraph;

// SPEC-20261226-visible-defects AC-4, AC-5 (REQ-8~REQ-10)
class FileSaveGuardTest {

    /** 창을 띄우지 않고 정해진 파일을 고른 것으로 하는 파일 선택기입니다. */
    static final class FixedChooser extends JFileChooser {
        int shown;
        File chosen;

        @Override
        public int showOpenDialog(java.awt.Component parent) {
            shown++;
            return chosen == null ? CANCEL_OPTION : APPROVE_OPTION;
        }

        @Override
        public File getSelectedFile() {
            return chosen;
        }
    }

    @TempDir
    Path tmp;

    private final List<String> notices = FrameFixtures.notices();
    private final FixedChooser chooser = new FixedChooser();
    private int exits;
    private XMMinerFrame frame;

    @BeforeEach
    void setUp() throws Exception {
        frame = FrameFixtures.frame(notices);
        frame.m_fileChooser = chooser;
        Runnable exit = () -> exits++;
        FrameFixtures.set(frame, "m_exit", exit);
        answerSaveQuestion(JOptionPane.YES_OPTION);
    }

    private void answerSaveQuestion(int answer) throws Exception {
        IntSupplier ask = () -> answer;
        FrameFixtures.set(frame, "m_askSave", ask);
    }

    /** 바뀐 그래프를 엽니다. target이 폴더면 저장이 실패합니다. */
    private XMGraph modifiedGraph(Path target) {
        XMGraph graph = GraphFixtures.graph();
        graph.m_file = target.toFile();
        graph.SetModified(true);
        frame.m_graph = graph;
        return graph;
    }

    private Path unwritable() throws IOException {
        return Files.createDirectory(tmp.resolve("folder.xmf"));
    }

    @Test
    void saveWithoutAProjectDoesNothing() throws Exception {
        assertDoesNotThrow(() -> frame.menuFileSave_actionPerformed(null));

        assertEquals(List.of(), notices);
        try (var files = Files.list(tmp)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void exitKeepsTheGraphWhenSavingFails() throws Exception {
        XMGraph graph = modifiedGraph(unwritable());

        frame.fileExit_actionPerformed(null);

        assertEquals(0, exits);
        assertSame(graph, frame.m_graph);
        assertTrue(graph.GetModified());
        assertEquals(1, notices.size(), notices.toString());
    }

    @Test
    void exitProceedsAfterASuccessfulSave() throws Exception {
        Path target = tmp.resolve("p.xmf");
        modifiedGraph(target);

        frame.fileExit_actionPerformed(null);

        assertEquals(1, exits);
        assertTrue(Files.isRegularFile(target));
        assertEquals(List.of(), notices);
    }

    @Test
    void exitWithNoAndCancelAnswers() throws Exception {
        modifiedGraph(tmp.resolve("p.xmf"));
        answerSaveQuestion(JOptionPane.CANCEL_OPTION);
        frame.fileExit_actionPerformed(null);
        assertEquals(0, exits);

        answerSaveQuestion(JOptionPane.NO_OPTION);
        frame.fileExit_actionPerformed(null);
        assertEquals(1, exits);
        assertFalse(Files.exists(tmp.resolve("p.xmf")));
    }

    @Test
    void openKeepsTheGraphWhenSavingFails() throws Exception {
        XMGraph graph = modifiedGraph(unwritable());
        chooser.chosen = tmp.resolve("other.xmf").toFile();

        frame.menuFileOpen_actionPerformed(null);

        assertSame(graph, frame.m_graph);
        assertEquals(0, chooser.shown);
        assertEquals(1, notices.size(), notices.toString());
    }

    @Test
    void openGoesOnAfterASuccessfulSave() throws Exception {
        Path target = tmp.resolve("p.xmf");
        XMGraph graph = modifiedGraph(target);

        frame.menuFileOpen_actionPerformed(null);

        assertEquals(1, chooser.shown);
        assertSame(graph, frame.m_graph);
        assertTrue(Files.isRegularFile(target));
    }

    /** setVisible 호출만 적는 프레임입니다. 생성자를 부르지 않으므로 인자는 쓰이지 않습니다. */
    static final class VisibilityFrame extends XMMinerFrame {
        boolean hidden;

        VisibilityFrame() {
            super(0);
        }

        @Override
        public void setVisible(boolean visible) {
            hidden |= !visible;
        }
    }

    /** 창의 X를 누른 것과 같은 이벤트를 처리합니다. 생성자를 건너뛰므로 JFrame의 기본 닫기 동작을 직접 둡니다. */
    private VisibilityFrame closeWindow(Path target, int answer) throws Exception {
        VisibilityFrame window = FrameFixtures.frame(notices, VisibilityFrame.class);
        window.setDefaultCloseOperation(javax.swing.WindowConstants.HIDE_ON_CLOSE);
        window.m_fileChooser = chooser;
        frame = window;
        Runnable exit = () -> exits++;
        FrameFixtures.set(window, "m_exit", exit);
        answerSaveQuestion(answer);
        modifiedGraph(target);
        window.processWindowEvent(
                new java.awt.event.WindowEvent(window, java.awt.event.WindowEvent.WINDOW_CLOSING));
        return window;
    }

    @Test
    void closingTheWindowKeepsItWhenSavingFails() throws Exception {
        VisibilityFrame window = closeWindow(unwritable(), JOptionPane.YES_OPTION);

        assertFalse(window.hidden);
        assertEquals(0, exits);
    }

    @Test
    void closingTheWindowKeepsItOnCancel() throws Exception {
        VisibilityFrame window = closeWindow(tmp.resolve("p.xmf"), JOptionPane.CANCEL_OPTION);

        assertFalse(window.hidden);
        assertEquals(0, exits);
    }

    @Test
    void closingTheWindowExitsOnNoAndAfterASave() throws Exception {
        closeWindow(tmp.resolve("p.xmf"), JOptionPane.NO_OPTION);
        assertEquals(1, exits);
        assertFalse(Files.exists(tmp.resolve("p.xmf")));

        closeWindow(tmp.resolve("p.xmf"), JOptionPane.YES_OPTION);
        assertEquals(2, exits);
        assertTrue(Files.isRegularFile(tmp.resolve("p.xmf")));
    }

    // AC-5: 파일이 아닌 경로에는 .xmf를 붙이고, 창 제목도 그 경로입니다.
    @Test
    void newNameGetsTheXmfExtension() {
        chooser.chosen = tmp.resolve("abc").toFile();

        frame.menuFileNew_actionPerformed(null);

        assertEquals(tmp.resolve("abc.xmf").toFile(), frame.m_graph.m_file);
        assertEquals("XM-Miner: " + tmp.resolve("abc.xmf"), frame.getTitle());
    }

    private void saveProjectWithOneNode(Path target) throws IOException {
        xmminer.xmclient.xmgraph.XMVNode node = new xmminer.xmclient.xmgraph.XMVNode(
                xmminer.xmclient.xmgraph.XMGraphElement.XMGESTAT_VNODE_NORMAL);
        // 연 뒤 화면 크기를 잴 때 위치와 크기를 씁니다.
        node.m_pos = new java.awt.Point(10, 10);
        node.m_dim = new java.awt.Dimension(48, 48);
        XMGraph saved = GraphFixtures.graph(node);
        XMMinerFrame.writeProject(saved, target.toFile());
    }

    @Test
    void openingTheShortNameReadsTheXmfFile() throws Exception {
        saveProjectWithOneNode(tmp.resolve("abc.xmf"));
        chooser.chosen = tmp.resolve("abc").toFile();

        frame.menuFileOpen_actionPerformed(null);

        assertEquals(tmp.resolve("abc.xmf").toFile(), frame.m_graph.m_file);
        assertEquals(1, frame.m_graph.GetNodeSize());
    }

    @Test
    void aFolderOfTheSameNameDoesNotHideTheXmfFile() throws Exception {
        saveProjectWithOneNode(tmp.resolve("abc.xmf"));
        Files.createDirectory(tmp.resolve("abc"));
        chooser.chosen = tmp.resolve("abc").toFile();

        frame.menuFileOpen_actionPerformed(null);

        assertNotNull(frame.m_graph);
        assertEquals(tmp.resolve("abc.xmf").toFile(), frame.m_graph.m_file);
        assertEquals(1, frame.m_graph.GetNodeSize());
        assertEquals(List.of(), notices);
    }

    @Test
    void anExistingFileKeepsItsName() throws Exception {
        saveProjectWithOneNode(tmp.resolve("plain"));
        chooser.chosen = tmp.resolve("plain").toFile();

        frame.menuFileOpen_actionPerformed(null);

        assertEquals(tmp.resolve("plain").toFile(), frame.m_graph.m_file);
        assertEquals(1, frame.m_graph.GetNodeSize());
    }
}
