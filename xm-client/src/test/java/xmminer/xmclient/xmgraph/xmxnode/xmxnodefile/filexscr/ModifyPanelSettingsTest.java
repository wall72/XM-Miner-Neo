package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// SPEC-20261230-file-extractor-fixes AC-4 (REQ-5, REQ-6)
// Properties 창의 구분 기호 라디오는 현재 값이 보이는 읽기 전용이고, 누락데이터 표시는 화면 값이 노드 설정에 남습니다.
class ModifyPanelSettingsTest {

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

    private static XMXNodeFileInfo info(String delimiter, String nullValue) {
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {"DIR0"}, "a.csv");
        info.delimiter = delimiter;
        info.nullvalue = nullValue;
        info.numberOfColumns = -1;
        return info;
    }

    private static ModifyPanel panel(XMXNodeFileInfo info) {
        return new ModifyPanel(null, null, info, null);
    }

    @Test
    void theDelimiterRadiosShowTheValueAndCannotBeChanged() {
        ModifyPanel p = panel(info(";", ""));

        assertTrue(p.jRadioButton_semi.isSelected());
        assertFalse(p.jRadioButton_comma.isEnabled());
        assertFalse(p.jRadioButton_space.isEnabled());
        assertFalse(p.jRadioButton_semi.isEnabled());
        assertFalse(p.jRadioButton_etc.isEnabled());
        assertFalse(p.jTextField_etc.isEditable());
        p.jRadioButton_comma.doClick();
        assertTrue(p.jRadioButton_semi.isSelected());

        ModifyPanel other = panel(info("|", ""));
        assertTrue(other.jRadioButton_etc.isSelected());
        assertEquals("|", other.jTextField_etc.getText());
    }

    @Test
    void aSignTypedAfterChoosingTheRadioIsKept() {
        XMXNodeFileInfo info = info(",", "");
        ModifyPanel p = panel(info);

        p.jRadio_ns_etc.doClick();
        p.jTextField_nullValue.setText("NA");

        assertEquals("NA", info.nullvalue);
        p.jTextField_nullValue.setText("N");
        assertEquals("N", info.nullvalue);
        p.jTextField_nullValue.setText("");
        assertEquals("", info.nullvalue);
    }

    @Test
    void reopeningKeepsTheSpecialSign() {
        XMXNodeFileInfo info = info(",", "NA");

        ModifyPanel p = panel(info);

        assertEquals("NA", info.nullvalue);
        assertEquals("NA", p.jTextField_nullValue.getText());
        assertTrue(p.jRadio_ns_etc.isSelected());
    }

    @Test
    void typingWithAnotherRadioSelectedKeepsThatChoice() {
        XMXNodeFileInfo info = info(",", " ");
        ModifyPanel p = panel(info);

        p.jTextField_nullValue.setText("NA");

        assertEquals(" ", info.nullvalue);
        assertTrue(p.jRadio_ns_space.isSelected());
        p.jRadio_ns_etc.doClick();
        assertEquals("NA", info.nullvalue);
        p.jRadio_ns_none.doClick();
        assertEquals("", info.nullvalue);
    }

    // 임시 파일이 없어 info가 null인 창(TempInfoFilterTest의 모양)에서는 입력을 건너뜁니다.
    @Test
    void typingWithoutInfoDoesNothing() {
        ModifyPanel p = panel(null);

        p.jRadio_ns_etc.setSelected(false);
        p.jTextField_nullValue.setText("NA");

        assertEquals("NA", p.jTextField_nullValue.getText());
    }
}
