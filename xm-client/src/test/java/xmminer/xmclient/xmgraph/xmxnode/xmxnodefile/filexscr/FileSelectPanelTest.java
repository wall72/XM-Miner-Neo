package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Point;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.JLabel;
import javax.swing.JTree;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;

// SPEC-20261222-client-resources-run AC-12 (3)
// 파일 X노드 대화상자: 서버 폴더를 고르면 목록이 바뀌고, 빈 폴더와 내 컴퓨터 창에서도 예외가 나지 않아야 합니다.
// 앱 홈과 user.home은 늘 @TempDir 아래로 바꾸고, 테스트가 끝나면 되돌립니다.
class FileSelectPanelTest {

    private String previousMinerdir;
    private String previousUserHome;

    @BeforeEach
    void saveProperties() {
        previousMinerdir = System.getProperty("minerdir");
        previousUserHome = System.getProperty("user.home");
    }

    @AfterEach
    void restoreProperties() {
        restore("minerdir", previousMinerdir);
        restore("user.home", previousUserHome);
    }

    private static void restore(String key, String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }

    private static FileSelectPanel panel(Path home) throws Exception {
        return panel(home, new FilePath(new String[] { "" }, ""));
    }

    private static FileSelectPanel panel(Path home, FilePath selected) throws Exception {
        XMAppHome.prepare(home);
        Files.writeString(home.resolve(XMAppHome.FILES_DIR).resolve("sample.csv"), "a,b\n1,2\n");
        System.setProperty("minerdir", home.toString());
        XMBXNodeFile server = new XMBXNodeFile();
        server.setProjectInfo(new FilePath(new String[] { home + "/xmminer/user/" }, "test"));
        return new FileSelectPanel(null, null, new Point(0, 0), selected, server.getDirectoryInfo());
    }

    // 모델의 루트에서 이름을 따라 내려가 TreePath를 만듭니다.
    private static TreePath path(JTree tree, String... names) {
        TreeModel model = tree.getModel();
        Object node = model.getRoot();
        TreePath path = new TreePath(node);
        for (String name : names) {
            Object next = null;
            for (int i = 0; i < model.getChildCount(node); i++) {
                Object child = model.getChild(node, i);
                if (child.toString().equals(name)) {
                    next = child;
                    break;
                }
            }
            assertNotNull(next, "트리에 없음: " + name);
            node = next;
            path = path.pathByAddingChild(node);
        }
        return path;
    }

    @Test
    void selectingAServerFolderListsItsFiles(@TempDir Path tmp) throws Exception {
        System.setProperty("user.home", tmp.toString());
        FileSelectPanel p = panel(tmp.resolve("h"));
        TreePath dir0 = path(p.jTree_sdir, "DIR0");

        assertDoesNotThrow(() -> p.jTree_sdir.setSelectionPath(dir0));

        assertEquals(1, p.jTable_sdir.getRowCount());
        assertEquals("sample.csv", ((JLabel) p.jTable_sdir.getValueAt(0, 0)).getText());
    }

    @Test
    void selectingAnEmptyServerFolderShowsNoRows(@TempDir Path tmp) throws Exception {
        System.setProperty("user.home", tmp.toString());
        FileSelectPanel p = panel(tmp.resolve("h"));
        TreePath index = path(p.jTree_sdir, "DIR1", "test", "index");

        assertDoesNotThrow(() -> p.jTree_sdir.setSelectionPath(index));

        assertEquals(0, p.jTable_sdir.getRowCount());
    }

    // SPEC-20261223-client-ui-english-dialogs AC-6
    // 서버 트리 선택이 지워져도 예외 없이 지금 보이는 폴더 목록을 그대로 둡니다.
    @Test
    void clearingTheServerTreeSelectionKeepsTheListing(@TempDir Path tmp) throws Exception {
        System.setProperty("user.home", tmp.toString());
        FileSelectPanel p = panel(tmp.resolve("h"));
        p.jTree_sdir.setSelectionPath(path(p.jTree_sdir, "DIR0"));

        assertDoesNotThrow(() -> p.jTree_sdir.clearSelection());

        assertEquals(1, p.jTable_sdir.getRowCount());
        assertEquals("sample.csv", ((JLabel) p.jTable_sdir.getValueAt(0, 0)).getText());
    }

    // SPEC-20261223-client-ui-english-dialogs AC-6
    // 트리 선택이 없을 때 목록의 파일을 눌러도 예외가 없고, 선택한 서버 파일은 바뀌지 않습니다.
    @Test
    void clickingAFileWithoutATreeSelectionKeepsTheSelectedFile(@TempDir Path tmp) throws Exception {
        System.setProperty("user.home", tmp.toString());
        FileSelectPanel p = panel(tmp.resolve("h"));
        p.jTree_sdir.setSelectionPath(path(p.jTree_sdir, "DIR0"));
        assertDoesNotThrow(() -> p.jTree_sdir.clearSelection());
        // 트리 선택이 지워지면 목록 모델을 새로 만들어 행 선택도 풀리므로, 그 뒤에 목록의 파일을 고릅니다.
        p.jTable_sdir.setRowSelectionInterval(0, 0);

        assertDoesNotThrow(() -> p.jTable_sdir_mouseClicked(null));

        assertNull(p.selectedServerFile);
        assertFalse(p.jButton_preview.isEnabled(), "고른 파일이 없으면 미리보기를 켜지 않습니다");
    }

    // SPEC-20261223-client-ui-english-dialogs AC-6
    // 이미 고른 파일로 다시 열면 그 파일이 선택된 채로 뜹니다.
    @Test
    void reopeningWithAnExistingFileSelectsIt(@TempDir Path tmp) throws Exception {
        System.setProperty("user.home", tmp.toString());
        FileSelectPanel p = panel(tmp.resolve("h"), new FilePath(new String[] { "DIR0" }, "sample.csv"));

        assertNotNull(p.selectedServerFile);
        assertArrayEquals(new String[] { "DIR0" }, p.selectedServerFile.path);
        assertEquals("sample.csv", p.selectedServerFile.filename);
        assertEquals(0, p.jTable_sdir.getSelectedRow());
    }

    // 업로드 뒤에도 서버 트리에서 다른 폴더를 고르면 목록과 선택 파일 경로가 그 폴더를 따라갑니다.
    @Test
    void theServerTreeStillWorksAfterAnUpload(@TempDir Path tmp) throws Exception {
        System.setProperty("user.home", tmp.toString());
        Path home = tmp.resolve("h");
        FileSelectPanel p = panel(home);
        Files.writeString(home.resolve("xmminer/user/test/up.csv"), "a\n1\n");
        XMBXNodeFile server = new XMBXNodeFile();
        server.setProjectInfo(new FilePath(new String[] { home + "/xmminer/user/" }, "test"));

        p.showUploadedFile(server.getDirectoryInfo(), "test", "up.csv");

        assertNotNull(p.selectedServerFile);
        assertArrayEquals(new String[] { "DIR1", "test" }, p.selectedServerFile.path);
        assertEquals("up.csv", p.selectedServerFile.filename);

        p.jTree_sdir.setSelectionPath(path(p.jTree_sdir, "DIR0"));

        assertEquals(1, p.jTable_sdir.getRowCount());
        assertEquals("sample.csv", ((JLabel) p.jTable_sdir.getValueAt(0, 0)).getText());
        p.jTable_sdir.setRowSelectionInterval(0, 0);
        p.jTable_sdir_mouseClicked(null);
        assertArrayEquals(new String[] { "DIR0" }, p.selectedServerFile.path);
        assertEquals("sample.csv", p.selectedServerFile.filename);
    }

    // SPEC-20261230-ui-language-file-db AC-2 (REQ-3): 형식 칸의 문구가 바뀌어도 파일은 파일로 고릅니다.
    @Test
    void aFileIsPickedWhateverItsTypeColumnSays(@TempDir Path tmp) throws Exception {
        Path userHome = Files.createDirectory(tmp.resolve("u"));
        Files.writeString(userHome.resolve("local.csv"), "a\n");
        System.setProperty("user.home", userHome.toString());
        FileSelectPanel p = panel(tmp.resolve("h"));

        p.jTree_sdir.setSelectionPath(path(p.jTree_sdir, "DIR0"));
        ((JLabel) p.jTable_sdir.getValueAt(0, 2)).setText("x");
        p.jTable_sdir.setRowSelectionInterval(0, 0);
        p.jTable_sdir_mouseClicked(null);
        assertNotNull(p.selectedServerFile);

        int row = 0;
        while (!((JLabel) p.jTable_cdir.getValueAt(row, 0)).getText().equals("local.csv")) {
            row++;
        }
        ((JLabel) p.jTable_cdir.getValueAt(row, 2)).setText("x");
        p.jTable_cdir.setRowSelectionInterval(row, row);
        p.jTable_cdir_mouseClicked(null);
        assertNotNull(p.selectedClientFile);
    }

    @Test
    void myComputerPaneListsTheUserHome(@TempDir Path tmp) throws Exception {
        Path userHome = Files.createDirectory(tmp.resolve("u"));
        Files.writeString(userHome.resolve("local.csv"), "a\n");
        Files.createDirectory(userHome.resolve("sub"));
        System.setProperty("user.home", userHome.toString());

        FileSelectPanel p = panel(tmp.resolve("h"));

        assertEquals(userHome.toString(), p.selectedClientDirTreeNode);
        java.util.List<String> shown = new java.util.ArrayList<>();
        for (int i = 0; i < p.jTable_cdir.getRowCount(); i++) {
            shown.add(((JLabel) p.jTable_cdir.getValueAt(i, 0)).getText());
        }
        java.util.Collections.sort(shown);
        // JDK가 user.home 아래에 .java(환경설정 저장소)를 만들 수 있으므로 기댓값은 폴더의 실제 목록입니다.
        java.util.List<String> listed = new java.util.ArrayList<>();
        try (java.util.stream.Stream<Path> s = Files.list(userHome)) {
            s.forEach(f -> listed.add(f.getFileName().toString()));
        }
        java.util.Collections.sort(listed);
        assertEquals(listed, shown);
        assertTrue(shown.containsAll(java.util.List.of("local.csv", "sub")), shown.toString());
    }
}
