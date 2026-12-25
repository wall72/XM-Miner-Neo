package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InvalidClassException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.ProjectStreams;
import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr.HeaderSetPanel;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr.ModifyPanel;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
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

    private Object readTempInfo(Object value) throws Exception {
        Path file = objectFile(home.resolve("value.tmp"), value);
        try (ObjectInputStream in = ProjectStreams.tempInfo(Files.newInputStream(file))) {
            return in.readObject();
        }
    }

    @Test
    void infoTypesAndTheirArraysAreRead() throws Exception {
        XMXNodeFile node = new XMXNodeFile(XMGraphElement.XMGESTAT_XNODE_FILE);

        assertEquals(node.info, readTempInfo(node.info));
        assertNotNull(readTempInfo(new FilePath[] {new FilePath(new String[] {"a"}, "b")}));
        assertNotNull(readTempInfo(new XMXNodeFileInfo[] {node.info}));
        assertNotNull(readTempInfo(node.info.columnInfo));
        assertNotNull(readTempInfo(node.info.enumList));
    }

    // 프로젝트 파일에는 허용되는 클래스도 임시 info 파일에서는 거절합니다.
    @Test
    void otherClassesAreRefused() {
        assertThrows(InvalidClassException.class, () -> readTempInfo(new XMGraph()));
        assertThrows(InvalidClassException.class, () -> readTempInfo(new java.awt.Point()));
        assertThrows(InvalidClassException.class, () -> readTempInfo(new Object[0]));
    }

    @Test
    void nodeRestoresAValidFile() throws Exception {
        XMXNodeFile node = new XMXNodeFile(XMGraphElement.XMGESTAT_XNODE_FILE);
        XMXNodeFileInfo saved = node.info;
        String file = objectFile(home.resolve("valid.tmp"), saved).toString();
        node.info = new XMXNodeFileInfo();

        restore(node, file);

        assertEquals(saved, node.info);
    }

    @Test
    void panelsRestoreAValidFile() throws Exception {
        XMXNodeFileInfo saved = new XMXNodeFile(XMGraphElement.XMGESTAT_XNODE_FILE).info;
        String file = objectFile(home.resolve("valid.tmp"), saved).toString();
        HeaderSetPanel header = new HeaderSetPanel(null, null);
        ModifyPanel modify = new ModifyPanel(null, null, null, null);
        objectFile(home.resolve(XMAppHome.USER_DIR).resolve("xmxnodefile.tmp"), saved);

        header.restore(file);
        assertEquals(saved, header.info);
        modify.restore(file);
        assertEquals(saved, modify.info);
        modify.info = null;
        modify.restore();
        assertEquals(saved, modify.info);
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
