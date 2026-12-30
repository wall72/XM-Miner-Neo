package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.rest.RemoteXNodeFile;
import xmminer.xmclient.rest.XmRemote;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.CorbaAgent;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// SPEC-20261230-file-extractor-fixes AC-8 (REQ-13, REQ-14)
// 컬럼 정보 창의 취소와 되돌리기는 창을 연 시점의 설정을 같은 객체에 복원하고, 보이는 Enumeration 편집을 그대로 저장합니다.
class HeaderSetPanelTest {

    private static final String OPENED_PATTERN = "yyyy-MM-dd";

    @TempDir
    Path home;

    private String previousMinerdir;
    private RemoteXNodeFile server;

    @BeforeEach
    void setMinerdir() {
        previousMinerdir = System.getProperty("minerdir");
    }

    @AfterEach
    void restoreMinerdir() {
        XmRemote.shutdown();
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    // 이름(STRING), 색(ENUMERATION, 값 r g), 크기(ENUMERATION, 값 없음)
    private XMXNodeFileInfo info() throws Exception {
        XMAppHome.prepare(home);
        Files.writeString(home.resolve(XMAppHome.FILES_DIR).resolve("c.csv"), "a,r,s\nb,g,l\n",
                StandardCharsets.UTF_8);
        System.setProperty("minerdir", home.toString());
        XmRemote.startThen(() -> { });
        server = new RemoteXNodeFile();
        server.setProjectInfo(new FilePath(new String[] {home + "/xmminer/user/"}, "test"));
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {"DIR0"}, "c.csv");
        info.hdrdata = new FilePath(new String[] {"DIR0"}, "");
        info.delimiter = ",";
        info.nullvalue = "";
        info.datePattern = OPENED_PATTERN;
        info.columnNameLinePointer = -1;
        info.ignoreLinePointer = -1;
        info.numberOfColumns = 3;
        info.columnInfo = new ColumnInfoType[] {new ColumnInfoType("name", "STRING", true),
                new ColumnInfoType("color", "ENUMERATION", true), new ColumnInfoType("size", "ENUMERATION", true)};
        info.enumList = new EnumerationType[] {new EnumerationType("color", new String[] {"r", "g"})};
        server.setAllInfo(info);
        return info;
    }

    private HeaderSetPanel panel(XMXNodeFileInfo info) {
        return new HeaderSetPanel(new CorbaAgent(server, "test"), info);
    }

    private static void select(HeaderSetPanel p, int first, int last) {
        p.jTable_cInfo.setRowSelectionInterval(first, last);
        p.jTable_cInfo_mouseClicked(null);
    }

    private static List<String> listed(HeaderSetPanel p) {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < p.jList1.getModel().getSize(); i++) {
            values.add(String.valueOf(p.jList1.getModel().getElementAt(i)));
        }
        return values;
    }

    private static List<String> names(XMXNodeFileInfo info) {
        return Stream.of(info.columnInfo).map(c -> c.name).toList();
    }

    private static List<String> enums(XMXNodeFileInfo info) {
        return Stream.of(info.enumList).map(e -> e.key + "=" + String.join(",", e.values)).sorted().toList();
    }

    private static void assertOpenedSettings(XMXNodeFileInfo info) {
        assertEquals(List.of("name", "color", "size"), names(info));
        assertEquals("STRING", info.columnInfo[0].type);
        assertTrue(info.columnInfo[0].use);
        assertEquals(List.of("color=r,g"), enums(info));
        assertEquals(OPENED_PATTERN, info.datePattern);
    }

    private static void changeAndApply(HeaderSetPanel p) {
        p.jTable_cInfo.setValueAt("id", 0, 0);
        p.jTable_cInfo.setValueAt("INTEGER", 0, 1);
        p.jTable_cInfo.setValueAt(Boolean.FALSE, 0, 2);
        select(p, 1, 1);
        p.jTextArea1.setText("b");
        p.jButton_add_actionPerformed(null);
        p.jButton_reflect_actionPerformed(null);
        p.info.datePattern = "h:mm a";
    }

    @Test
    void cancelAfterApplyRestoresTheOpenedSettingsIntoTheSameObject() throws Exception {
        XMXNodeFileInfo info = info();
        HeaderSetPanel p = panel(info);
        changeAndApply(p);
        assertEquals("id", info.columnInfo[0].name, "준비: 적용이 info를 바꿔야 합니다");
        Vector<Object> values = new Vector<>();

        Dialog_HeaderSet.cancel(values, p);

        assertEquals(List.of("CANCEL"), values);
        assertTrue(p.info == info, "같은 객체여야 합니다");
        assertOpenedSettings(info);
    }

    @Test
    void undoAfterApplyRestoresTheOpenedSettingsOnScreen() throws Exception {
        XMXNodeFileInfo info = info();
        HeaderSetPanel p = panel(info);
        changeAndApply(p);

        p.jButton_undo_actionPerformed(null);

        assertTrue(p.info == info);
        assertOpenedSettings(info);
        assertEquals("name", p.jTable_cInfo.getValueAt(0, 0));
        assertEquals(List.of(), listed(p));
        assertFalse(p.jButton_add.isEnabled());
        select(p, 1, 1);
        assertEquals(List.of("r", "g"), listed(p));
    }

    @Test
    void applyingWithoutASelectionKeepsTheEnumerations() throws Exception {
        XMXNodeFileInfo info = info();
        HeaderSetPanel p = panel(info);

        p.jButton_reflect_actionPerformed(null);

        assertEquals(List.of("color=r,g"), enums(info));
    }

    @Test
    void editedValuesAreSavedWithoutBlankPlaceholders() throws Exception {
        XMXNodeFileInfo info = info();
        HeaderSetPanel p = panel(info);
        select(p, 2, 2);
        assertEquals(List.of(), listed(p));

        p.jTextArea1.setText("s\n\n  \nl\n");
        p.jButton_add_actionPerformed(null);
        p.reflectModifiedInfo();

        assertEquals(List.of("s", "l"), listed(p));
        assertEquals(List.of("color=r,g", "size=s,l"), enums(info));
    }

    @Test
    void anEmptiedListIsNotSaved() throws Exception {
        XMXNodeFileInfo info = info();
        HeaderSetPanel p = panel(info);
        select(p, 1, 1);
        p.jList1.setSelectionInterval(0, 1);

        p.jButton_delete_actionPerformed(null);
        p.reflectModifiedInfo();

        assertEquals(List.of(), listed(p));
        assertEquals(List.of(), enums(info));
    }

    @Test
    void theListCannotBeEditedForSeveralRows() throws Exception {
        HeaderSetPanel p = panel(info());
        select(p, 1, 1);
        assertTrue(p.jButton_add.isEnabled());

        select(p, 1, 2);

        assertFalse(p.jButton_add.isEnabled());
        assertFalse(p.jButton_delete.isEnabled());
        assertFalse(p.jTextArea1.isEnabled());
        assertEquals(List.of(), listed(p));
        p.jComboBox_type.setSelectedItem("ENUMERATION");
        p.jComboBox_type.setSelectedItem("STRING");
        p.jComboBox_type.setSelectedItem("ENUMERATION");
        assertFalse(p.jButton_add.isEnabled());
    }

    @Test
    void aStringRowCannotEditTheList() throws Exception {
        HeaderSetPanel p = panel(info());
        select(p, 1, 1);

        select(p, 0, 0);

        assertFalse(p.jButton_add.isEnabled());
    }

    @Test
    void renamingAColumnMovesItsEnumeration() throws Exception {
        XMXNodeFileInfo info = info();
        HeaderSetPanel p = panel(info);

        p.jTable_cInfo.setValueAt("hue", 1, 0);
        select(p, 1, 1);
        assertEquals(List.of("r", "g"), listed(p));
        p.reflectModifiedInfo();

        assertArrayEquals(new String[] {"name", "hue", "size"}, names(info).toArray(String[]::new));
        assertEquals(List.of("hue=r,g"), enums(info));
    }
}
