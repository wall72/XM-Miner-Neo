package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.ActionEvent;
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

    private static final String REFERENCE = "[NUMBER_OF_COLUMNS]3\n[COLUMN_LIST]id^kind^score\n"
            + "[id]INTEGER^INFINITE^DISCRETE^CARDINAL^not_sorted^not_filtered\n"
            + "[kind]STRING^FINITE^DISCRETE^NOMINAL^not_sorted^filtered\n"
            + "[kind_FILTERING_VALUE]x^y\n"
            + "[score]REAL^INFINITE^CONTINUOUS^CARDINAL^not_sorted^not_filtered\n"
            + "[COLUMN_DELIMITER];\n";

    // '다른 파일 참고' 단추를 눌러 body를 고른 것처럼 하고, 알린 오류를 돌려줍니다.
    private List<String> refer(HeaderSetPanel p, String body) throws Exception {
        Files.writeString(home.resolve(XMAppHome.FILES_DIR).resolve("ref.hdr"), body);
        List<String> errors = new ArrayList<>();
        p.errors = errors::add;
        p.headerChooser = () -> new FilePath(new String[] {"DIR0"}, "ref.hdr");
        p.jButton_ref.doClick();
        return errors;
    }

    private static List<Object> column(HeaderSetPanel p, int row) {
        return List.of(p.jTable_cInfo.getValueAt(row, 0), p.jTable_cInfo.getValueAt(row, 1),
                p.jTable_cInfo.getValueAt(row, 2));
    }

    // SPEC-20261230-file-extractor-fixes AC-9 (REQ-15)
    @Test
    void anotherHeaderGivesNamesTypesAndEnumerations() throws Exception {
        XMXNodeFileInfo info = info();
        info.columnInfo[2].use = false;
        HeaderSetPanel p = panel(info);

        assertEquals(List.of(), refer(p, REFERENCE));

        assertEquals(List.of("id", "INTEGER", true), column(p, 0));
        assertEquals(List.of("kind", "ENUMERATION", true), column(p, 1));
        assertEquals(List.of("score", "FLOAT", true), column(p, 2));
        assertEquals(List.of("name", "color", "size"), names(info), "확인 전에는 설정이 그대로여야 합니다");
        select(p, 1, 1);
        assertEquals(List.of("x", "y"), listed(p));

        p.reflectModifiedInfo();

        assertEquals(List.of("id", "kind", "score"), names(info));
        assertEquals(List.of("kind=x,y"), enums(info));
        assertEquals(",", info.delimiter);
        assertEquals("c.csv", info.srcdata.filename);
        assertEquals("", info.hdrdata.filename);
        assertEquals(",", server.getAllInfo().delimiter);
    }

    @Test
    void cancelAfterReferringKeepsTheOpenedSettings() throws Exception {
        XMXNodeFileInfo info = info();
        HeaderSetPanel p = panel(info);
        refer(p, REFERENCE);
        p.jButton_reflect_actionPerformed(null);

        Dialog_HeaderSet.cancel(new Vector<>(), p);

        assertOpenedSettings(info);
    }

    // AC-9 (REQ-16)
    @Test
    void anotherColumnCountOrAnUnreadableHeaderChangesNothing() throws Exception {
        XMXNodeFileInfo info = info();
        HeaderSetPanel p = panel(info);
        String two = "[NUMBER_OF_COLUMNS]2\n[COLUMN_LIST]a^b\n[a]INTEGER\n[b]INTEGER\n[COLUMN_DELIMITER],\n";

        for (String body : new String[] {two, "not a header\n"}) {
            List<String> errors = refer(p, body);

            assertEquals(1, errors.size(), body + " " + errors);
            assertEquals(List.of("name", "STRING", true), column(p, 0));
        }
        p.reflectModifiedInfo();
        assertEquals(List.of("name", "color", "size"), names(info));
        assertEquals(List.of("color=r,g"), enums(info));
    }

    @Test
    void closingTheFileChoiceChangesNothing() throws Exception {
        HeaderSetPanel p = panel(info());
        List<String> errors = new ArrayList<>();
        p.errors = errors::add;
        p.headerChooser = () -> null;

        p.jButton_ref.doClick();

        assertEquals(List.of(), errors);
        assertEquals(List.of("name", "STRING", true), column(p, 0));
    }

    // SPEC-20261230-column-info-chart-fixes AC-3 (REQ-5, REQ-6)
    // 아래 테스트는 마우스 처리를 부르지 않고 선택만 바꿉니다.
    private static void selectOnly(HeaderSetPanel p, int first, int last) {
        p.jTable_cInfo.setRowSelectionInterval(first, last);
    }

    private static void pressDown(HeaderSetPanel p) {
        p.jTable_cInfo.getActionMap().get("selectNextRow")
                .actionPerformed(new ActionEvent(p.jTable_cInfo, ActionEvent.ACTION_PERFORMED, "down"));
    }

    private static void assertListNotEditable(HeaderSetPanel p) {
        assertFalse(p.jButton_add.isEnabled());
        assertFalse(p.jButton_delete.isEnabled());
        assertFalse(p.jTextArea1.isEnabled());
        assertEquals(List.of(), listed(p));
    }

    @Test
    void anArrowKeyMovesTheEditAreaToTheNewRow() throws Exception {
        XMXNodeFileInfo info = info();
        HeaderSetPanel p = panel(info);
        selectOnly(p, 1, 1);
        assertEquals(List.of("r", "g"), listed(p));
        assertTrue(p.jButton_add.isEnabled());

        pressDown(p);

        assertEquals(2, p.jTable_cInfo.getSelectedRow(), "준비: 방향키가 선택을 옮겨야 합니다");
        assertEquals(List.of(), listed(p));
        assertEquals(2, p.jTable_data.getSelectedColumn());
        p.jTextArea1.setText("s");
        p.jButton_add_actionPerformed(null);
        p.reflectModifiedInfo();
        assertEquals(List.of("color=r,g", "size=s"), enums(info));
    }

    @Test
    void aTypeChosenAfterAnArrowKeyChangesOnlyTheSelectedRow() throws Exception {
        HeaderSetPanel p = panel(info());
        selectOnly(p, 0, 0);
        pressDown(p);
        assertTrue(p.jComboBox_type.isEnabled());

        p.jComboBox_type.setSelectedItem("DATE");

        assertEquals("STRING", p.jTable_cInfo.getValueAt(0, 1));
        assertEquals("DATE", p.jTable_cInfo.getValueAt(1, 1));
    }

    @Test
    void noSelectedRowOrSeveralRowsBlockTheList() throws Exception {
        HeaderSetPanel p = panel(info());
        selectOnly(p, 1, 1);
        assertTrue(p.jButton_add.isEnabled());

        p.jTable_cInfo.clearSelection();

        assertListNotEditable(p);
        assertFalse(p.jComboBox_type.isEnabled());
        assertFalse(p.jRadioButton_use.isEnabled());

        selectOnly(p, 1, 1);
        selectOnly(p, 1, 2);

        assertListNotEditable(p);
    }

    // AC-3 (REQ-7)
    private static void assertUseShown(HeaderSetPanel p, boolean use) {
        assertEquals(use, p.jRadioButton_use.isSelected(), "'사용'");
        assertEquals(!use, p.jRadioButton_notuse.isSelected(), "'사용안함'");
    }

    @Test
    void theRadioShowsWhetherTheSelectedRowIsUsed() throws Exception {
        XMXNodeFileInfo info = info();
        info.columnInfo[1].use = false;
        HeaderSetPanel p = panel(info);

        selectOnly(p, 0, 0);
        assertUseShown(p, true);
        selectOnly(p, 1, 1);
        assertUseShown(p, false);
        selectOnly(p, 2, 2);
        assertUseShown(p, true);

        assertEquals(List.of(true, false, true), uses(p));
    }

    @Test
    void theRadioFollowsAUseValueChangedInTheTable() throws Exception {
        HeaderSetPanel p = panel(info());
        selectOnly(p, 0, 0);

        p.jTable_cInfo.setValueAt(Boolean.FALSE, 0, 2);
        assertUseShown(p, false);
        p.jTable_cInfo.setValueAt(Boolean.TRUE, 0, 2);
        assertUseShown(p, true);

        p.jTable_cInfo.setValueAt(Boolean.FALSE, 1, 2);
        assertUseShown(p, true);
        assertEquals(List.of(true, false, true), uses(p));
    }

    @Test
    void theRadioFollowsTheTableAfterItIsRefilled() throws Exception {
        HeaderSetPanel p = panel(info());
        p.jButton_undo_actionPerformed(null);
        selectOnly(p, 0, 0);

        p.jTable_cInfo.setValueAt(Boolean.FALSE, 0, 2);

        assertUseShown(p, false);
    }

    @Test
    void clickingARadioChangesTheSelectedRow() throws Exception {
        HeaderSetPanel p = panel(info());
        selectOnly(p, 0, 0);

        p.jRadioButton_notuse.doClick();
        assertEquals(List.of(false, true, true), uses(p));
        p.jRadioButton_use.doClick();
        assertEquals(List.of(true, true, true), uses(p));
    }

    private static List<Object> uses(HeaderSetPanel p) {
        return List.of(p.jTable_cInfo.getValueAt(0, 2), p.jTable_cInfo.getValueAt(1, 2),
                p.jTable_cInfo.getValueAt(2, 2));
    }

    // SPEC-20261230-column-info-chart-fixes AC-1 (REQ-1, REQ-2, REQ-3)
    private static final String LISTED_PATTERN = "h:mm a";
    private static final String CUSTOM_PATTERN = "yyyy-MM-dd HH:mm";

    // 날짜 칸은 DATE 행을 골라야 쓸 수 있습니다(REQ-13).
    private static void selectDateRow(HeaderSetPanel p) {
        p.jTable_cInfo.setValueAt("DATE", 0, 1);
        selectOnly(p, 0, 0);
    }

    private static void assertPatternSelected(HeaderSetPanel p, String pattern) {
        selectDateRow(p);
        assertTrue(p.jRadio_dSelect.isSelected(), "'권장 타입 중 택 1'");
        assertEquals(pattern, p.jComboBox_dPattern.getSelectedItem());
        assertEquals("", p.jTextField_dPattern.getText());
        assertTrue(p.jComboBox_dPattern.isEnabled());
        assertFalse(p.jTextField_dPattern.isEnabled());
    }

    private static void assertPatternTyped(HeaderSetPanel p, String pattern) {
        selectDateRow(p);
        assertTrue(p.jRadio_dEdit.isSelected(), "'사용자 편집'");
        assertEquals(pattern, p.jTextField_dPattern.getText());
        assertTrue(p.jTextField_dPattern.isEnabled());
        assertFalse(p.jComboBox_dPattern.isEnabled());
    }

    @Test
    void aListedDatePatternIsShownAndKept() throws Exception {
        XMXNodeFileInfo info = info();
        info.datePattern = LISTED_PATTERN;
        HeaderSetPanel p = panel(info);

        assertPatternSelected(p, LISTED_PATTERN);
        p.reflectModifiedInfo();

        assertEquals(LISTED_PATTERN, info.datePattern);
    }

    @Test
    void anUnlistedDatePatternIsShownAsTypedAndKept() throws Exception {
        XMXNodeFileInfo info = info();
        info.datePattern = CUSTOM_PATTERN;
        HeaderSetPanel p = panel(info);

        assertPatternTyped(p, CUSTOM_PATTERN);
        p.reflectModifiedInfo();

        assertEquals(CUSTOM_PATTERN, info.datePattern);
    }

    @Test
    void anEmptyDatePatternSelectsTheDefault() throws Exception {
        XMXNodeFileInfo info = info();
        info.datePattern = "";
        HeaderSetPanel p = panel(info);

        assertPatternSelected(p, "yyyy-MM-dd");
    }

    @Test
    void undoShowsTheOpenedListedPatternAgain() throws Exception {
        XMXNodeFileInfo info = info();
        info.datePattern = LISTED_PATTERN;
        HeaderSetPanel p = panel(info);
        p.jRadio_dEdit.setSelected(true);
        p.jTextField_dPattern.setText(CUSTOM_PATTERN);
        p.reflectModifiedInfo();

        p.jButton_undo_actionPerformed(null);

        assertPatternSelected(p, LISTED_PATTERN);
        p.reflectModifiedInfo();
        assertEquals(LISTED_PATTERN, info.datePattern);
    }

    @Test
    void undoShowsTheOpenedTypedPatternAgain() throws Exception {
        XMXNodeFileInfo info = info();
        info.datePattern = CUSTOM_PATTERN;
        HeaderSetPanel p = panel(info);
        p.jRadio_dSelect.setSelected(true);
        p.jComboBox_dPattern.setSelectedItem(LISTED_PATTERN);
        p.reflectModifiedInfo();

        p.jButton_undo_actionPerformed(null);

        assertPatternTyped(p, CUSTOM_PATTERN);
        p.reflectModifiedInfo();
        assertEquals(CUSTOM_PATTERN, info.datePattern);
    }

    // SPEC-20261230-column-info-chart-fixes AC-8 (REQ-13)
    // 쓸 수 있을 때에도 콤보와 입력란은 고른 라디오 쪽만 열립니다.
    private static void assertDateArea(HeaderSetPanel p, boolean enabled) {
        assertEquals(enabled, p.jLabel8.isEnabled(), "날짜 칸 제목");
        assertEquals(enabled, p.jRadio_dSelect.isEnabled(), "'권장 타입 중 택 1'");
        assertEquals(enabled, p.jRadio_dEdit.isEnabled(), "'사용자 편집'");
        assertEquals(enabled && p.jRadio_dSelect.isSelected(), p.jComboBox_dPattern.isEnabled(), "패턴 콤보");
        assertEquals(enabled && p.jRadio_dEdit.isSelected(), p.jTextField_dPattern.isEnabled(), "패턴 입력란");
    }

    // 이름(STRING), 색(DATE), 크기(DATE)
    private XMXNodeFileInfo dateInfo() throws Exception {
        XMXNodeFileInfo info = info();
        info.columnInfo[1].type = "DATE";
        info.columnInfo[2].type = "DATE";
        return info;
    }

    @Test
    void theDateAreaIsDisabledWithoutASelection() throws Exception {
        HeaderSetPanel p = panel(dateInfo());
        assertDateArea(p, false);

        p.jRadio_dEdit.setSelected(true);
        assertDateArea(p, false);
        p.jRadio_dSelect.setSelected(true);
        assertDateArea(p, false);
    }

    @Test
    void theDateAreaNeedsEverySelectedRowToBeADate() throws Exception {
        HeaderSetPanel p = panel(dateInfo());

        select(p, 1, 1);
        assertDateArea(p, true);
        p.jRadio_dEdit.setSelected(true);
        assertDateArea(p, true);
        p.jRadio_dSelect.setSelected(true);
        assertDateArea(p, true);
        select(p, 0, 0);
        assertDateArea(p, false);
        pressDown(p);
        assertDateArea(p, true);
        selectOnly(p, 1, 2);
        assertDateArea(p, true);
        p.jButton_all_actionPerformed(null);
        assertDateArea(p, false);
        selectOnly(p, 2, 2);
        p.jTable_cInfo.clearSelection();
        assertDateArea(p, false);
    }

    @Test
    void selectingAllDateRowsEnablesTheDateArea() throws Exception {
        XMXNodeFileInfo info = dateInfo();
        info.columnInfo[0].type = "DATE";
        HeaderSetPanel p = panel(info);

        p.jButton_all_actionPerformed(null);

        assertDateArea(p, true);
    }

    @Test
    void theDateAreaFollowsTheTypeCombo() throws Exception {
        HeaderSetPanel p = panel(info());
        select(p, 0, 0);
        assertDateArea(p, false);

        p.jComboBox_type.setSelectedItem("DATE");
        assertDateArea(p, true);
        p.jComboBox_type.setSelectedItem("STRING");
        assertDateArea(p, false);
        selectOnly(p, 0, 2);
        p.jComboBox_type.setSelectedItem("DATE");
        assertDateArea(p, true);
    }

    @Test
    void theDateAreaFollowsATypeChangedInTheTable() throws Exception {
        HeaderSetPanel p = panel(dateInfo());
        selectOnly(p, 1, 2);

        p.jTable_cInfo.setValueAt("STRING", 2, 1);
        assertDateArea(p, false);
        p.jTable_cInfo.setValueAt("DATE", 2, 1);
        assertDateArea(p, true);
        p.jTable_cInfo.setValueAt("INTEGER", 0, 1);
        assertDateArea(p, true);
    }

    @Test
    void undoAndAnotherHeaderDisableTheDateArea() throws Exception {
        HeaderSetPanel p = panel(dateInfo());
        select(p, 1, 1);

        p.jButton_undo_actionPerformed(null);
        assertDateArea(p, false);
        select(p, 1, 1);
        assertDateArea(p, true);

        refer(p, REFERENCE);
        assertDateArea(p, false);
        p.jTable_cInfo.setValueAt("DATE", 0, 1);
        select(p, 0, 0);
        assertDateArea(p, true);
    }

    @Test
    void confirmingWithADisabledDateAreaKeepsThePattern() throws Exception {
        XMXNodeFileInfo info = info();
        for (String pattern : new String[] {LISTED_PATTERN, CUSTOM_PATTERN}) {
            info.datePattern = pattern;
            HeaderSetPanel p = panel(info);
            assertDateArea(p, false);

            p.reflectModifiedInfo();

            assertEquals(pattern, info.datePattern);
        }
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
