package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filextable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.JLabel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.DirectoryType;

// SPEC-20261222-client-resources-run AC-12 (3)
// 목록을 읽을 수 없는 경로와 빈 폴더는 예외 대신 빈 표가 됩니다.
class DirectoryTableModelTest {

    @Test
    void clientDirectoryListsItsEntries(@TempDir Path tmp) throws Exception {
        Files.writeString(tmp.resolve("a.csv"), "a\n");
        Files.createDirectory(tmp.resolve("sub"));

        assertEquals(2, new DirectoryTableModel(tmp.toString()).getRowCount());
    }

    @Test
    void clientEmptyDirectoryHasNoRows(@TempDir Path tmp) {
        assertEquals(0, new DirectoryTableModel(tmp.toString()).getRowCount());
    }

    @Test
    void clientPathThatCannotBeListedHasNoRows(@TempDir Path tmp) throws Exception {
        Path file = Files.writeString(tmp.resolve("plain.txt"), "x");

        assertEquals(0, new DirectoryTableModel(tmp.resolve("missing").toString()).getRowCount());
        assertEquals(0, new DirectoryTableModel(file.toString()).getRowCount());
    }

    private static DirectoryType folder(String name, String... children) {
        return new DirectoryType(name, "folder", "", "", children);
    }

    @Test
    void serverFolderWithOneChildHasOneRow() {
        DirectoryType[] list = { folder("root", "1"), new DirectoryType("a.csv", "file", "1KB ", "", new String[] { "NONE" }) };

        DirectoryTableModel model = new DirectoryTableModel(list, 0);

        assertEquals(1, model.getRowCount());
        assertEquals("a.csv", ((JLabel) model.getValueAt(0, 0)).getText());
    }

    private static Object fileMark(DirectoryTableModel model, String name) {
        for (int i = 0; i < model.getRowCount(); i++) {
            if (((JLabel) model.getValueAt(i, 0)).getText().equals(name)) {
                return ((JLabel) model.getValueAt(i, 2)).getClientProperty("xm.isFile");
            }
        }
        throw new AssertionError("목록에 없음: " + name);
    }

    // SPEC-20261230-ui-language-file-db AC-2 (REQ-3): 파일인지는 보이는 문구가 아니라 라벨의 표시로 압니다.
    @Test
    void onlyFileRowsAreMarkedAsFiles(@TempDir Path tmp) throws Exception {
        Files.writeString(tmp.resolve("a.csv"), "a\n");
        Files.createDirectory(tmp.resolve("sub"));
        DirectoryTableModel client = new DirectoryTableModel(tmp.toString());
        DirectoryType[] list = { folder("root", "1", "2"),
                new DirectoryType("a.csv", "file", "1KB ", "", new String[] { "NONE" }), folder("sub") };
        DirectoryTableModel server = new DirectoryTableModel(list, 0);

        assertEquals(Boolean.TRUE, fileMark(client, "a.csv"));
        assertNull(fileMark(client, "sub"));
        assertEquals(Boolean.TRUE, fileMark(server, "a.csv"));
        assertNull(fileMark(server, "sub"));
    }

    @Test
    void serverEmptyFolderHasNoRows() {
        DirectoryType[] list = { folder("index") };

        assertEquals(0, new DirectoryTableModel(list, 0).getRowCount());
    }

    @Test
    void serverNodeMarkedNoneHasNoRows() {
        DirectoryType[] list = { folder("unreadable", "NONE") };

        assertEquals(0, new DirectoryTableModel(list, 0).getRowCount());
    }
}
