package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Point;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.rest.RemoteXNodeFile;
import xmminer.xmclient.rest.XmRemote;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.CorbaAgent;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// SPEC-20261223-file-data-encoding AC-6 (REQ-8, REQ-10, D-7)
// 헤더 선택 패널: 줄을 고르지 않고 주석 줄 지정을 눌러도 예외 없이 값을 그대로 두고,
// 헤더 파일·구분자 라디오 버튼은 마우스가 아닌 방식(doClick)으로 골라도 선택 플래그가 바뀌어야 합니다.
// 앱 홈은 늘 @TempDir 아래이고, 테스트가 끝나면 minerdir를 되돌립니다.
class HeaderSelectPanelTest {

    @TempDir
    Path home;

    private String previousMinerdir;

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

    private RemoteXNodeFile server;

    private HeaderSelectPanel panel() throws Exception {
        return panel("이름,나이\n홍길동,30\n");
    }

    private HeaderSelectPanel panel(String body) throws Exception {
        XMAppHome.prepare(home);
        Files.write(home.resolve(XMAppHome.FILES_DIR).resolve("ko.csv"), body.getBytes(StandardCharsets.UTF_8));
        System.setProperty("minerdir", home.toString());
        // SPEC-20261224-rest-file-xnode REQ-11: 패널은 같은 프로세스의 서버 객체 대신 내장 서버의 REST 프록시를 씁니다.
        XmRemote.startThen(() -> { });
        server = new RemoteXNodeFile();
        server.setProjectInfo(new FilePath(new String[] {home + "/xmminer/user/"}, "test"));
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {"DIR0"}, "ko.csv");
        info.hdrdata = new FilePath(new String[] {"DIR0"}, "");
        info.delimiter = "";
        info.nullvalue = "";
        info.columnNameLinePointer = -1;
        info.ignoreLinePointer = -1;
        server.setAllInfo(info);
        ModifyPanel upper = new ModifyPanel(null, null, null, null);
        upper.info = info;
        return new HeaderSelectPanel(new CorbaAgent(server, "test"), new Point(0, 0), upper);
    }

    private static void previewByComma(HeaderSelectPanel p, int nameLine, int ignoreLine) {
        p.info.columnNameLinePointer = nameLine;
        p.info.ignoreLinePointer = ignoreLine;
        p.jRadioButton_del.doClick();
        p.jRadioButton_comma.setSelected(true);
        p.jButton_preview_actionPerformed(null);
    }

    private FilePath header(String name, String body) throws Exception {
        Files.writeString(home.resolve(XMAppHome.FILES_DIR).resolve(name), body);
        return new FilePath(new String[] {"DIR0"}, name);
    }

    private static final String GOOD_HEADER = "[NUMBER_OF_COLUMNS]2\n[COLUMN_LIST]id^age\n[id]STRING^a^b^c^d^"
            + "not_filtered\n[age]INTEGER\n[COLUMN_DELIMITER],\n";

    // SPEC-20261230-file-extractor-fixes AC-5 (REQ-7)
    @Test
    void headerFilePreviewAppliesTheHeaderColumns() throws Exception {
        HeaderSelectPanel p = panel();
        List<String> errors = new ArrayList<>();
        p.errors = errors::add;
        p.info.hdrdata = header("good.hdr", GOOD_HEADER);
        p.jTextField_hdr.setText("good.hdr");
        p.jRadioButton_header.doClick();

        p.jButton_preview_actionPerformed(null);

        assertEquals(List.of(), errors);
        assertEquals("age", p.info.columnInfo[1].name);
        assertEquals(2, p.jTable_src.getColumnCount());
    }

    // AC-5 (REQ-8)
    @Test
    void headerFilePreviewFailureIsReportedAndKeepsTheSettings() throws Exception {
        HeaderSelectPanel p = panel();
        List<String> errors = new ArrayList<>();
        p.errors = errors::add;
        previewByComma(p, 0, 0);
        p.info.hdrdata = header("bad.hdr", "not a header\n");
        p.jTextField_hdr.setText("bad.hdr");
        p.jRadioButton_header.doClick();

        p.jButton_preview_actionPerformed(null);

        assertEquals(1, errors.size(), "errors " + errors);
        assertEquals("이름", p.info.columnInfo[0].name);
        assertEquals(",", p.info.delimiter);
        assertEquals(0, p.info.columnNameLinePointer);
    }

    // AC-5 (REQ-8): 확인에서 실패하면 창을 열기 전 설정으로 되돌립니다.
    @Test
    void headerFileOkFailureIsReportedAndRestoresTheSettings() throws Exception {
        HeaderSelectPanel p = panel();
        previewByComma(p, 0, 0);
        ModifyPanel upper = p.upperPanel;
        upper.agent = p.agent;
        List<String> errors = new ArrayList<>();
        upper.errors = errors::add;
        upper.save(upper.tmpfilename2);
        // 창에서 헤더 파일을 고른 것처럼 info를 바꿉니다.
        upper.info.hdrdata.filename = "bad.hdr";

        upper.applyHeaderSelection("HEADERFILE", header("bad.hdr", "not a header\n"));

        assertEquals(1, errors.size(), "errors " + errors);
        assertEquals("", upper.info.hdrdata.filename);
        assertEquals(",", upper.info.delimiter);
        assertEquals("", upper.agent.getAllInfo().hdrdata.filename);
    }

    // SPEC-20261230-file-extractor-fixes AC-6 (REQ-9)
    @Test
    void previewSkipsTheNameAndCommentLines() throws Exception {
        HeaderSelectPanel p = panel("제목,x\n이름,나이\n홍길동,30\n");

        previewByComma(p, 1, 1);
        assertEquals("홍길동", p.jTable_src.getValueAt(0, 0));

        previewByComma(p, -1, 1);
        assertEquals("홍길동", p.jTable_src.getValueAt(0, 0));
    }

    // SPEC-20261230-file-extractor-fixes AC-6 (REQ-9): 컬럼 정보 창의 데이터 샘플도 같은 줄부터입니다.
    @Test
    void columnSetSampleStartsAfterTheSkippedLines() throws Exception {
        HeaderSelectPanel p = panel("제목,x\n이름,나이\n홍길동,30\n");
        previewByComma(p, 1, 1);

        HeaderSetPanel set = new HeaderSetPanel(new CorbaAgent(server, "test"), p.info);

        assertEquals("홍길동", set.jTable_data.getValueAt(0, 0));
    }

    @Test
    void commentButtonWithoutASelectedLineKeepsTheValues() throws Exception {
        HeaderSelectPanel p = panel();
        p.info.ignoreLinePointer = 3;
        p.jTextField_comline.setText("1 - 4");
        assertEquals(-1, p.jList_src.getSelectedIndex(), "준비: 목록에 고른 줄이 없어야 합니다");
        assertEquals(0, p.jTable_src.getSelectedRowCount(), "준비: 표에 고른 줄이 없어야 합니다");

        assertDoesNotThrow(() -> p.jButton_setComment_actionPerformed(null));

        assertEquals(3, p.info.ignoreLinePointer);
        assertEquals("1 - 4", p.jTextField_comline.getText());
    }

    // 고른 줄이 있으면 지금처럼 그 줄까지를 주석 줄로 지정합니다.
    @Test
    void commentButtonWithASelectedLineSetsTheIgnorePointer() throws Exception {
        HeaderSelectPanel p = panel();
        p.jList_src.setSelectedIndex(1);

        p.jButton_setComment_actionPerformed(null);

        assertEquals(1, p.info.ignoreLinePointer);
        assertEquals("1 - 2", p.jTextField_comline.getText());
    }

    @Test
    void headerRadioSelectedByDoClickSetsTheHeaderFlag() throws Exception {
        HeaderSelectPanel p = panel();

        p.jRadioButton_header.doClick();

        assertTrue(p.hdrfileExist, "doClick() 뒤 hdrfileExist가 true여야 합니다");
        assertFalse(p.delimiterSelect);
    }

    @Test
    void delimiterRadioSelectedByDoClickSetsTheDelimiterFlag() throws Exception {
        HeaderSelectPanel p = panel();

        p.jRadioButton_del.doClick();

        assertTrue(p.delimiterSelect, "doClick() 뒤 delimiterSelect가 true여야 합니다");
        assertFalse(p.hdrfileExist);
    }
}
