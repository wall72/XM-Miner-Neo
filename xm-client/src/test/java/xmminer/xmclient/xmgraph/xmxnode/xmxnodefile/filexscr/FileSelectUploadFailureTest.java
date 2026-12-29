package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Point;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.rest.RemoteXNodeFile;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.CorbaAgent;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;

// 업로드가 실패하면 성공 안내 대신 실패 창을 띄우고, 탭과 선택은 그대로입니다.
// 핸들을 열지 않은 프록시는 업로드가 늘 실패합니다. 앱 홈과 user.home은 @TempDir 아래입니다.
class FileSelectUploadFailureTest {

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

    @Test
    void aFailedUploadShowsTheFailureAndKeepsTheTabAndSelection(@TempDir Path tmp) throws Exception {
        Path userHome = Files.createDirectory(tmp.resolve("u"));
        Files.writeString(userHome.resolve("local.csv"), "a\n");
        System.setProperty("user.home", userHome.toString());
        Path home = tmp.resolve("h");
        XMAppHome.prepare(home);
        System.setProperty("minerdir", home.toString());
        XMBXNodeFile server = new XMBXNodeFile();
        server.setProjectInfo(new FilePath(new String[] { home + "/xmminer/user/" }, "test"));
        List<String> shown = new ArrayList<>();
        FileSelectPanel p = new FileSelectPanel(null, null, new Point(0, 0), new FilePath(new String[] { "" }, ""),
                server.getDirectoryInfo()) {
            @Override
            void showUploadDone() {
                shown.add("done");
            }

            @Override
            void showUploadFailed() {
                shown.add("failed");
            }
        };
        p.agent = new CorbaAgent(new RemoteXNodeFile(), "test");
        p.jTabbedPane1.setSelectedIndex(1);
        for (int i = 0; i < p.jTable_cdir.getRowCount(); i++) {
            if (((JLabel) p.jTable_cdir.getValueAt(i, 0)).getText().equals("local.csv")) {
                p.jTable_cdir.setRowSelectionInterval(i, i);
            }
        }
        p.jTable_cdir_mouseClicked(null);
        int row = p.jTable_cdir.getSelectedRow();
        String name = p.jTextField_name.getText();

        p.jButton_upload_actionPerformed(null);

        assertEquals(List.of("failed"), shown);
        assertEquals(1, p.jTabbedPane1.getSelectedIndex());
        assertEquals(row, p.jTable_cdir.getSelectedRow());
        assertEquals(name, p.jTextField_name.getText());
    }
}
