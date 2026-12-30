package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.FontMetrics;
import java.awt.Insets;
import java.awt.Point;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.UIManager;
import javax.swing.border.TitledBorder;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.XMText;
import xmminer.xmclient.rest.RemoteXNodeFile;
import xmminer.xmclient.rest.XmRemote;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.CorbaAgent;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// SPEC-20261230-ui-language-file-db AC-2, AC-3 (REQ-1, REQ-3, REQ-4, REQ-5)
// headless에서 만들 수 있는 File 노드 패널의 문구가 선택한 언어인지, 타입명 같은 값은 그대로인지, 선호 폭이 글자
// 폭보다 좁지 않은지 봅니다. 창(JDialog)은 만들 수 없어 소스의 문구 리터럴을 봅니다.
class XNodeFileLanguageTest {

    @TempDir
    Path home;

    private String previousMinerdir;
    private String previousUserHome;

    @BeforeEach
    void save() {
        previousMinerdir = System.getProperty("minerdir");
        previousUserHome = System.getProperty("user.home");
    }

    @AfterEach
    void restore() {
        XMText.setLanguage(0);
        XmRemote.shutdown();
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

    private XMXNodeFileInfo info;
    private CorbaAgent agent;
    private XMBXNodeFile legacy;

    private void prepare() throws Exception {
        XMAppHome.prepare(home);
        Files.writeString(home.resolve(XMAppHome.FILES_DIR).resolve("c.csv"), "a,r\nb,g\n", StandardCharsets.UTF_8);
        System.setProperty("minerdir", home.toString());
        System.setProperty("user.home", Files.createDirectories(home.resolve("u")).toString());
        Files.writeString(home.resolve("u/local.csv"), "a\n");
        Files.createDirectories(home.resolve("u/sub"));
        XmRemote.startThen(() -> { });
        RemoteXNodeFile server = new RemoteXNodeFile();
        server.setProjectInfo(new FilePath(new String[] {home + "/xmminer/user/"}, "test"));
        info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {"DIR0"}, "c.csv");
        info.hdrdata = new FilePath(new String[] {"DIR0"}, "");
        info.delimiter = ",";
        info.nullvalue = "";
        info.datePattern = "yyyy-MM-dd";
        info.columnNameLinePointer = -1;
        info.ignoreLinePointer = -1;
        info.numberOfColumns = 2;
        info.columnInfo = new ColumnInfoType[] {new ColumnInfoType("name", "STRING", true),
                new ColumnInfoType("color", "ENUMERATION", true)};
        info.enumList = new EnumerationType[] {new EnumerationType("color", new String[] {"r"})};
        server.setAllInfo(info);
        agent = new CorbaAgent(server, "test");
        legacy = new XMBXNodeFile();
        legacy.setProjectInfo(new FilePath(new String[] {home + "/xmminer/user/"}, "test"));
    }

    private FileSelectPanel fileSelect() {
        return new FileSelectPanel(null, agent, new Point(0, 0), new FilePath(new String[] {""}, ""),
                legacy.getDirectoryInfo());
    }

    // 패널이 보이는 고정 문구입니다. 표의 칸, 목록, 입력란, 타입·패턴 콤보는 데이터 값이라 넣지 않습니다.
    private static void collect(Component c, List<String> texts, List<JComponent> sized) {
        if (c instanceof JLabel label) {
            add(texts, label.getText());
            sized.add(label);
        }
        if (c instanceof AbstractButton button) {
            add(texts, button.getText());
            sized.add(button);
        }
        if (c instanceof JComponent component && component.getBorder() instanceof TitledBorder titled) {
            add(texts, titled.getTitle());
        }
        if (c instanceof JTabbedPane tabs) {
            for (int i = 0; i < tabs.getTabCount(); i++) {
                add(texts, tabs.getTitleAt(i));
            }
        }
        if (c instanceof JTable table) {
            for (int i = 0; i < table.getColumnCount(); i++) {
                add(texts, table.getColumnName(i));
            }
            return;
        }
        if (c instanceof JComboBox || c instanceof JTree) {
            return;
        }
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                collect(child, texts, sized);
            }
        }
    }

    private static void add(List<String> texts, String text) {
        if (text != null && !text.isBlank()) {
            texts.add(text.strip());
        }
    }

    // 값으로 보이는 글자(파일 이름, 컬럼 이름), 누락데이터 예시, 약어입니다.
    private static final String VALUES = "c\\.csv|^name$|^color$|\\(a, ?,b\\)|CName_\\d+|KB|ID|URL";

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    private static void assertLanguage(int language, List<String> texts) {
        assertFalse(texts.isEmpty());
        List<String> wrong = texts.stream()
                .filter(text -> language == 1 ? text.replaceAll(VALUES, "").matches("(?s).*[A-Za-z].*")
                        : hasHangul(text))
                .toList();
        assertEquals(List.of(), wrong);
    }

    private static String text(JComponent c) {
        return c instanceof JLabel label ? label.getText() : ((AbstractButton) c).getText();
    }

    private static int textWidthNeeded(JComponent c) {
        FontMetrics metrics = c.getFontMetrics(c.getFont());
        Insets insets = c.getInsets();
        int width = metrics.stringWidth(text(c)) + insets.left + insets.right;
        if (c instanceof JRadioButton radio) {
            Icon icon = UIManager.getIcon("RadioButton.icon");
            width += icon.getIconWidth() + radio.getIconTextGap();
        }
        return width;
    }

    private static void check(int language, Component panel) {
        List<String> texts = new ArrayList<>();
        List<JComponent> sized = new ArrayList<>();
        collect(panel, texts, sized);
        assertLanguage(language, texts);
        List<String> narrow = new ArrayList<>();
        for (JComponent c : sized) {
            if (text(c) != null && !text(c).isBlank() && c.getPreferredSize().width < textWidthNeeded(c)) {
                narrow.add(text(c) + " " + c.getPreferredSize().width + "<" + textWidthNeeded(c));
            }
        }
        assertEquals(List.of(), narrow);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void fileSelectPanelFollowsTheLanguage(int language) throws Exception {
        XMText.setLanguage(language);
        prepare();
        FileSelectPanel p = fileSelect();

        check(language, p);
        List<String> more = new ArrayList<>();
        for (int i = 0; i < p.jComboBox_loc.getItemCount(); i++) {
            more.add((String) p.jComboBox_loc.getItemAt(i));
        }
        more.add(p.jTree_cdir.getModel().getRoot().toString());
        more.add(((JLabel) p.jTable_cdir.getValueAt(0, 2)).getText());
        more.add(((JLabel) p.jTable_cdir.getValueAt(1, 2)).getText());
        assertLanguage(language, more);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void headerSetPanelFollowsTheLanguageAndKeepsTypeNames(int language) throws Exception {
        XMText.setLanguage(language);
        prepare();
        HeaderSetPanel p = new HeaderSetPanel(agent, info);

        check(language, p);
        List<String> types = new ArrayList<>();
        for (int i = 0; i < p.jComboBox_type.getItemCount(); i++) {
            types.add((String) p.jComboBox_type.getItemAt(i));
        }
        assertEquals(List.of("INTEGER", "FLOAT", "ENUMERATION", "STRING", "DATE"), types);
        assertEquals("ENUMERATION", p.jTable_cInfo.getValueAt(1, 1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void headerSelectPanelFollowsTheLanguage(int language) throws Exception {
        XMText.setLanguage(language);
        prepare();
        ModifyPanel upper = new ModifyPanel(null, agent, info, new Point(0, 0));

        check(language, new HeaderSelectPanel(agent, new Point(0, 0), upper));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void modifyPanelFollowsTheLanguage(int language) throws Exception {
        XMText.setLanguage(language);
        prepare();

        check(language, new ModifyPanel(null, agent, info, new Point(0, 0)));
    }

    private static TreePath path(JTree tree, String name) {
        TreeModel model = tree.getModel();
        Object root = model.getRoot();
        for (int i = 0; i < model.getChildCount(root); i++) {
            if (model.getChild(root, i).toString().equals(name)) {
                return new TreePath(root).pathByAddingChild(model.getChild(root, i));
            }
        }
        throw new AssertionError("트리에 없음: " + name);
    }

    private static int row(JTable table, String name) {
        for (int i = 0; i < table.getRowCount(); i++) {
            if (((JLabel) table.getValueAt(i, 0)).getText().equals(name)) {
                return i;
            }
        }
        throw new AssertionError("목록에 없음: " + name);
    }

    // 파일 행은 미리보기와(내 컴퓨터는 업로드까지) 되고 폴더 행은 안 됩니다.
    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void filesCanBePickedAndFoldersCannot(int language) throws Exception {
        XMText.setLanguage(language);
        prepare();
        FileSelectPanel p = fileSelect();

        p.jTree_sdir.setSelectionPath(path(p.jTree_sdir, "DIR1"));
        p.jTable_sdir.setRowSelectionInterval(0, 0);
        p.jTable_sdir_mouseClicked(null);
        assertNull(p.selectedServerFile);
        assertFalse(p.jButton_preview.isEnabled());

        p.jTree_sdir.setSelectionPath(path(p.jTree_sdir, "DIR0"));
        p.jTable_sdir.setRowSelectionInterval(0, 0);
        p.jTable_sdir_mouseClicked(null);
        assertNotNull(p.selectedServerFile);
        assertArrayEquals(new String[] {"DIR0"}, p.selectedServerFile.path);
        assertTrue(p.jButton_preview.isEnabled());

        p.jButton_upload.setEnabled(false);
        int folder = row(p.jTable_cdir, "sub");
        p.jTable_cdir.setRowSelectionInterval(folder, folder);
        p.jTable_cdir_mouseClicked(null);
        assertNull(p.selectedClientFile);
        assertFalse(p.jButton_upload.isEnabled());

        int file = row(p.jTable_cdir, "local.csv");
        p.jTable_cdir.setRowSelectionInterval(file, file);
        p.jTable_cdir_mouseClicked(null);
        assertNotNull(p.selectedClientFile);
        assertTrue(p.jButton_preview.isEnabled());
        assertTrue(p.jButton_upload.isEnabled());
    }

    // 헤더·구분자를 고르지 않고 확인을 누를 때의 안내입니다. 창은 headless에서 만들 수 없어 문구만 봅니다.
    @Test
    void theNeedTargetNoticeHasOneObjectParticle() {
        XMText.setLanguage(1);

        assertEquals("대상 파일이나 구분자를 선택해 주십시오.", XMText.get("file.head.needTarget"));
    }

    // 창 제목, 버튼, 안내 문구를 코드에 직접 적은 곳입니다.
    private static final Pattern LITERAL = Pattern.compile(
            "(setText\\(|setTitle\\(|super\\(\\w+, |showInputDialog\\(|Dialog\\([^\"\\n]*?, |errors?\\.accept\\()"
                    + "\\s*\"[^\"]*[A-Za-z가-힣]");

    @Test
    void fileNodeWindowsTakeTheirTextFromTheBundle() throws Exception {
        Path node = Path.of(System.getProperty("xm.client.src.dir"),
                "xmminer/xmclient/xmgraph/xmxnode/xmxnodefile");
        List<String> found = new ArrayList<>();
        for (String name : List.of("XMXNodeFile.java", "XMDialogXNodeFile.java", "xmscrutil/CXMDialog.java",
                "filexscr/Dialog_FileSelect.java", "filexscr/Dialog_HeaderSelect.java",
                "filexscr/Dialog_HeaderSet.java", "filexscr/Dialog_Preview.java", "filexscr/ModifyDialog.java",
                "filexscr/ModifyPanel.java", "filexscr/FileSelectPanel.java")) {
            for (String line : Files.readAllLines(node.resolve(name), StandardCharsets.UTF_8)) {
                if (!line.strip().startsWith("//") && LITERAL.matcher(line).find()) {
                    found.add(name + ": " + line.strip());
                }
            }
        }
        assertEquals(List.of(), found);
    }
}
