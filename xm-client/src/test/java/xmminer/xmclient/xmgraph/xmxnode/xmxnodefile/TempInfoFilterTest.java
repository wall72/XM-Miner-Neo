package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr.HeaderSetPanel;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr.ModifyPanel;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// SPEC-20261225-open-project-guard AC-6 (REQ-7, REQ-8)
// 편집 취소용 임시 info 파일을 되읽을 때 null·거절·실패는 메모리의 info를 그대로 둡니다. 앱 홈은 늘 @TempDir입니다.
class TempInfoFilterTest {

    @TempDir
    Path home;

    private String previousMinerdir;

    @BeforeEach
    void setMinerdir() throws IOException {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        Files.createDirectories(home.resolve(XMAppHome.USER_DIR));
    }

    @AfterEach
    void restoreMinerdir() {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private Path objectFile(Path file, Object value) throws IOException {
        try (OutputStream out = Files.newOutputStream(file);
                ObjectOutputStream objects = new ObjectOutputStream(out)) {
            objects.writeObject(value);
        }
        return file;
    }

    private static void restore(XMXNodeFile node, String file) throws Exception {
        Method restore = XMXNodeFile.class.getDeclaredMethod("restore", String.class);
        restore.setAccessible(true);
        restore.invoke(node, file);
    }

    @Test
    void nodeKeepsItsInfoWhenTheFileHoldsNull() throws Exception {
        XMXNodeFile node = new XMXNodeFile(XMGraphElement.XMGESTAT_XNODE_FILE);
        XMXNodeFileInfo before = node.info;
        assertNotNull(before);

        restore(node, objectFile(home.resolve("null.tmp"), null).toString());

        assertSame(before, node.info);
    }

    @Test
    void headerSetPanelKeepsItsInfoWhenTheFileHoldsNull() throws Exception {
        HeaderSetPanel panel = new HeaderSetPanel(null, null);
        XMXNodeFileInfo before = new XMXNodeFileInfo();
        panel.info = before;

        panel.restore(objectFile(home.resolve("null.tmp"), null).toString());

        assertSame(before, panel.info);
    }

    @Test
    void modifyPanelKeepsItsInfoWhenTheNamedFileHoldsNull() throws Exception {
        ModifyPanel panel = new ModifyPanel(null, null, null, null);
        XMXNodeFileInfo before = new XMXNodeFileInfo();
        panel.info = before;

        panel.restore(objectFile(home.resolve("null.tmp"), null).toString());

        assertSame(before, panel.info);
    }

    @Test
    void modifyPanelKeepsItsInfoWhenItsOwnTempFileHoldsNull() throws Exception {
        ModifyPanel panel = new ModifyPanel(null, null, null, null);
        XMXNodeFileInfo before = new XMXNodeFileInfo();
        panel.info = before;
        // ModifyPanel의 첫 임시 파일 이름입니다(ModifyPanelTempPathTest가 고정합니다).
        objectFile(home.resolve(XMAppHome.USER_DIR).resolve("xmxnodefile.tmp"), null);

        panel.restore();

        assertSame(before, panel.info);
    }
}
