package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Font;
import java.awt.Insets;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmclient.XMText;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.XMMNodeC45;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule.EpisodeRulePanel;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule.XMMNodeEpisodeRule;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork;
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMMNodeRegression;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodesequencerule.XMMNodeSequenceRule;

// SPEC-20261231-ui-language-m-nodes AC-2 (REQ-1, REQ-2, REQ-3, REQ-4)
// M 노드의 안내, 표 머리글, 콤보 표시가 선택한 언어인지 봅니다. 설정·진행 창(JDialog)은 headless에서 만들 수 없어
// 창 없이 부를 수 있는 부분을 봅니다.
class MNodeLanguageTest {

    @TempDir
    Path tmp;

    private String previousMinerdir;
    private final List<BiConsumer<JFrame, String>> previous = new ArrayList<>();

    @BeforeEach
    void setUp() {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", tmp.toString());
        previous.add(XMMNodeRegression.connectionNotice);
        previous.add(XMMNodeNeuralNetwork.connectionNotice);
        previous.add(XMMNodeAssociationRule.connectionNotice);
        previous.add(XMMNodeSequenceRule.connectionNotice);
        previous.add(XMMNodeC45.connectionNotice);
        previous.add(XMMNodeEpisodeRule.connectionNotice);
    }

    @AfterEach
    void restore() {
        XMText.setLanguage(0);
        XMMNodeRegression.connectionNotice = previous.get(0);
        XMMNodeNeuralNetwork.connectionNotice = previous.get(1);
        XMMNodeAssociationRule.connectionNotice = previous.get(2);
        XMMNodeSequenceRule.connectionNotice = previous.get(3);
        XMMNodeC45.connectionNotice = previous.get(4);
        XMMNodeEpisodeRule.connectionNotice = previous.get(5);
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    // 한글이 있고, 주어진 약어를 빼면 영문자가 없는지입니다.
    private static boolean isKorean(String text, String... allowed) {
        String rest = text;
        for (String term : allowed) {
            rest = rest.replace(term, "");
        }
        return hasHangul(text) && !rest.matches("(?s).*[A-Za-z].*");
    }

    private XMGraph graph() {
        XMGraph g = new XMGraph();
        g.m_file = tmp.resolve("p.xmf").toFile();
        return g;
    }

    private static List<XMNode> mNodes() {
        return List.of(new XMMNodeRegression(XMGraphElement.XMGESTAT_MNODE_REGRESSION),
                new XMMNodeNeuralNetwork(XMGraphElement.XMGESTAT_MNODE_NEURALNETWORK),
                new XMMNodeAssociationRule(XMGraphElement.XMGESTAT_MNODE_ASSOCIATIONRULE),
                new XMMNodeSequenceRule(XMGraphElement.XMGESTAT_MNODE_SEQUENCERULE),
                new XMMNodeC45(XMGraphElement.XMGESTAT_MNODE_C45),
                new XMMNodeEpisodeRule(XMGraphElement.XMGESTAT_MNODE_EPISODERULE));
    }

    private List<String> noInputNotices() {
        List<String> shown = new ArrayList<>();
        BiConsumer<JFrame, String> recorder = (owner, message) -> shown.add(message);
        XMMNodeRegression.connectionNotice = recorder;
        XMMNodeNeuralNetwork.connectionNotice = recorder;
        XMMNodeAssociationRule.connectionNotice = recorder;
        XMMNodeSequenceRule.connectionNotice = recorder;
        XMMNodeC45.connectionNotice = recorder;
        XMMNodeEpisodeRule.connectionNotice = recorder;
        for (XMNode node : mNodes()) {
            XMGraph alone = graph();
            alone.AddNode(node);
            assertDoesNotThrow(() -> node.Edit(null, alone));
        }
        return shown;
    }

    @Test
    void connectionNoticesFollowTheLanguage() {
        XMText.setLanguage(0);
        assertEquals(java.util.Collections.nCopies(6, "No input node is connected."), noInputNotices());

        XMText.setLanguage(1);
        List<String> korean = noInputNotices();
        assertEquals(6, korean.size());
        assertEquals(List.of(), korean.stream().filter(t -> !isKorean(t)).toList());
    }

    private List<String> regressionRunNotices() {
        List<String> shown = new ArrayList<>();
        XMMNodeRegression node = new XMMNodeRegression(XMGraphElement.XMGESTAT_MNODE_REGRESSION) {
            @Override
            protected void showNotice(JFrame frame, String message) {
                shown.add(message);
            }
        };
        XMGraph g = graph();
        g.AddNode(node);
        node.Run(null, g);
        return shown;
    }

    private static final String M_PACKAGE = "xmminer/xmclient/xmgraph/xmmnode/";
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"|//");

    private static final Pattern LOG_CALL = Pattern.compile("\\blogger\\.(debug|info|warn|error)\\(");

    // 창 소스에서 주석·로그 줄을 뺀 문자열 리터럴 가운데 한글이거나 banned에 있는 것입니다.
    private static List<String> leftovers(String relative, String... banned) throws IOException {
        List<String> found = new ArrayList<>();
        String source = Files.readString(Path.of(System.getProperty("xm.client.src.dir"), M_PACKAGE + relative));
        for (String line : source.split("\n")) {
            String code = line.strip();
            if (code.startsWith("//") || code.startsWith("*") || code.startsWith("/*")
                    || LOG_CALL.matcher(code).find()) {
                continue;
            }
            Matcher m = LITERAL.matcher(code);
            while (m.find()) {
                if (m.group(1) == null) {
                    break; // 줄 끝 주석의 따옴표는 화면 문구가 아닙니다.
                }
                if (hasHangul(m.group(1)) || List.of(banned).contains(m.group(1))) {
                    found.add(relative + ": " + m.group(1));
                }
            }
        }
        return found;
    }

    // 패키지 밖에서 볼 수 없는 표 모델을 만듭니다.
    private static TableModel model(String className, Class<?>[] types, Object... args) throws Exception {
        Constructor<?> c = Class.forName("xmminer.xmclient.xmgraph.xmmnode." + className)
                .getDeclaredConstructor(types);
        c.setAccessible(true);
        return (TableModel) c.newInstance(args);
    }

    private static List<String> headers(TableModel model) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < model.getColumnCount(); i++) {
            names.add(model.getColumnName(i));
        }
        return names;
    }

    private static TableModel regressionResult() throws Exception {
        XMMNodeRegression node = new XMMNodeRegression(XMGraphElement.XMGESTAT_MNODE_REGRESSION);
        node.m_x = new String[] {"x"};
        node.m_b = new double[] {1.5, 2.5};
        node.m_bIntercept = true;
        return model("xmmnoderegression.XMShowRegressionTableModel", new Class<?>[] {XMMNodeRegression.class}, node);
    }

    @Test
    void regressionResultTableFollowsTheLanguage() throws Exception {
        XMText.setLanguage(0);
        assertEquals(List.of("Variables", "B(estimated)"), headers(regressionResult()));
        assertEquals("Intercept", regressionResult().getValueAt(0, 0));

        XMText.setLanguage(1);
        assertEquals(List.of(), headers(regressionResult()).stream().filter(t -> !isKorean(t, "B")).toList());
        assertTrue(isKorean((String) regressionResult().getValueAt(0, 0)));
        // 모델 값과 열 이름은 그대로입니다(REQ-3).
        assertEquals("x", regressionResult().getValueAt(1, 0));
        assertEquals(1.5, regressionResult().getValueAt(0, 1));
    }

    @Test
    void regressionWindowsKeepNoHardcodedText() throws IOException {
        List<String> found = new ArrayList<>();
        found.addAll(leftovers("xmmnoderegression/XMDialogEditMNodeRegression.java", "Select Series", "Intercept",
                "Basic", "Variable Y is not specified.", "Variables Xs are not specified.", "Data was not prepared.",
                "Series", "Type", "Axis"));
        found.addAll(leftovers("xmmnoderegression/XMDialogShowMNodeRegression.java", "OK", "Estimated B", "Source",
                "Regression", "Residual", "Total", "B (est\\'d)", "Analysis of Variance", "Variables",
                "B(estimated)"));
        found.addAll(leftovers("xmmnoderegression/XMDialogMNodeRegression.java", "Description"));
        assertEquals(List.of(), found);
    }

    private static TableModel neuralColumns() throws Exception {
        TableModel table = model("xmmnodeneuralnetwork.NeuralTableModel", new Class<?>[0]);
        Method setData = table.getClass().getDeclaredMethod("setData", Vector.class, Vector.class);
        setData.setAccessible(true);
        setData.invoke(table, new Vector<>(List.of("a", "b")), new Vector<>(List.of("STRING", "INTEGER")));
        return table;
    }

    @Test
    void neuralTableHeadersFollowTheLanguage() throws Exception {
        XMText.setLanguage(0);
        assertEquals(List.of("No.", "Column Name", "Data Type", "Transform", "Input", "Output", "Unused(X)"),
                headers(neuralColumns()));

        XMText.setLanguage(1);
        assertEquals(List.of(), headers(neuralColumns()).stream().filter(t -> !isKorean(t, "X")).toList());
        // 변환함수 값은 언어와 관계없이 그대로입니다(REQ-3).
        assertEquals("One of N Codes", neuralColumns().getValueAt(0, 3));
        assertEquals("Normalize", neuralColumns().getValueAt(1, 3));
    }

    private static Object neuralStatic(String name) throws Exception {
        Method m = Class.forName("xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.NeuralTableModel")
                .getDeclaredMethod(name);
        m.setAccessible(true);
        return m.invoke(null);
    }

    // 표와 콤보에 보이는 글자만 번역하고, 콤보에서 고른 값은 영문입니다.
    @Test
    @SuppressWarnings("unchecked")
    void neuralTransformNamesAreTranslatedOnlyOnScreen() throws Exception {
        for (int language = 0; language <= 1; language++) {
            XMText.setLanguage(language);
            TableCellRenderer cell = (TableCellRenderer) neuralStatic("categoryRenderer");
            JComboBox<String> box = (JComboBox<String>) neuralStatic("categoryBox");
            for (String value : List.of("One of N Codes", "Boolean", "Normalize")) {
                String inTable = ((JLabel) cell.getTableCellRendererComponent(new JTable(), value, false, false,
                        0, 0)).getText();
                String inList = ((JLabel) box.getRenderer().getListCellRendererComponent(new JList<>(), value, 0,
                        false, false)).getText();
                assertEquals(inTable, inList);
                if (language == 0) {
                    assertEquals(value, inTable);
                } else {
                    assertTrue(isKorean(inTable, "N"), inTable);
                }
                box.setSelectedItem(value);
                assertEquals(value, box.getSelectedItem());
            }
        }
    }

    @Test
    void neuralWindowsKeepNoHardcodedText() throws IOException {
        List<String> found = new ArrayList<>();
        found.addAll(leftovers("xmmnodeneuralnetwork/XMMNodeNeuralDialog.java",
                "Cannot save the node settings to the server.", "HiddenLayer #"));
        found.addAll(leftovers("xmmnodeneuralnetwork/NeuralProBar.java"));
        found.addAll(leftovers("xmmnodeneuralnetwork/MessageBox.java"));
        assertEquals(List.of(), found);
    }

    @Test
    void associationAndSequenceTableHeadersFollowTheLanguage() throws Exception {
        XMText.setLanguage(0);
        assertEquals(List.of("No.", "Select", "Column Name", "Type"),
                headers(model("xmmnodeassociationrule.assoTableModel", new Class<?>[0])));
        assertEquals(List.of("No.", "Column Name", "Type"),
                headers(model("xmmnodesequencerule.seqTableModel", new Class<?>[0])));

        XMText.setLanguage(1);
        for (String name : List.of("xmmnodeassociationrule.assoTableModel", "xmmnodesequencerule.seqTableModel")) {
            assertEquals(List.of(), headers(model(name, new Class<?>[0])).stream().filter(t -> !isKorean(t)).toList());
        }
    }

    @Test
    void associationAndSequenceWindowsKeepNoHardcodedText() throws IOException {
        List<String> found = new ArrayList<>();
        found.addAll(leftovers("xmmnodeassociationrule/assoInputDialog.java",
                "Minimum Support                          ", "Minimum Confidence                    ", "All", "None",
                "Invert", "Items", "Data was not prepared."));
        found.addAll(leftovers("xmmnodesequencerule/seqInputDialog.java",
                "Minimum Support                           ", "Minimum Confidence                     ",
                "Data was not prepared."));
        found.addAll(leftovers("xmmnodeassociationrule/MessageBox.java"));
        found.addAll(leftovers("xmmnodesequencerule/MessageBox.java"));
        assertEquals(List.of(), found);
    }

    // SPEC-20270102-episode-rule AC-9 (REQ-11). 창의 모든 글자가 선택한 언어입니다. 값의 이름과 %는 그대로입니다.
    @Test
    void episodeWindowFollowsTheLanguage() {
        for (int language = 0; language <= 1; language++) {
            XMText.setLanguage(language);
            EpisodeRulePanel panel = new EpisodeRulePanel(null, new String[] {"1"}, new String[] {"2"},
                    new EpisodeSettingRequest("", "", "10", "MINUTE", "1", "60", 5));
            List<String> texts = new ArrayList<>();
            collect(panel, texts);
            assertTrue(texts.size() > 15, texts.toString());
            boolean korean = language == 1;
            assertEquals(List.of(), texts.stream()
                    .filter(t -> !t.matches("[0-9%→.]*") && (korean ? !isKorean(t) : hasHangul(t))).toList());
        }
    }

    private static void collect(java.awt.Container root, List<String> texts) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof JComponent j && j.getBorder() instanceof javax.swing.border.TitledBorder border) {
                texts.add(border.getTitle());
            }
            if (c instanceof JComponent j && j.getToolTipText() != null) {
                texts.add(j.getToolTipText());
            }
            if (c instanceof JLabel label && label.getText() != null) {
                texts.add(label.getText());
            } else if (c instanceof AbstractButton button && button.getText() != null) {
                texts.add(button.getText());
            } else if (c instanceof JComboBox<?> box) {
                for (int i = 0; i < box.getItemCount(); i++) {
                    texts.add(String.valueOf(box.getItemAt(i)));
                }
            } else if (c instanceof JTable table) {
                texts.addAll(headers(table.getModel()));
            }
            if (c instanceof java.awt.Container container) {
                collect(container, texts);
            }
        }
    }

    @Test
    void episodeWindowKeepsNoHardcodedText() throws IOException {
        List<String> found = new ArrayList<>();
        for (String file : List.of("EpisodeRulePanel", "XMMNodeEpisodeRule", "XMDialogMNodeEpisodeRule")) {
            found.addAll(leftovers("xmmnodeepisoderule/" + file + ".java", "Time Field", "Event Field", "OK",
                    "Cancel", "Episode Rule", "Window Width"));
        }
        assertEquals(List.of(), found);
    }

    @Test
    void c45TableHeadersFollowTheLanguage() throws Exception {
        XMText.setLanguage(0);
        assertEquals(List.of("No.", "Column Name", "Data Type", "Input", "Output", "Not Used"),
                headers(model("xmmnodec45.C45TableModel", new Class<?>[0])));

        XMText.setLanguage(1);
        assertEquals(List.of(), headers(model("xmmnodec45.C45TableModel", new Class<?>[0])).stream()
                .filter(t -> !isKorean(t)).toList());
    }

    private static Field field(Class<?> type, String name) throws Exception {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getName().equals(name)) {
                    f.setAccessible(true);
                    return f;
                }
            }
        }
        throw new NoSuchFieldException(name);
    }

    // JDialog는 headless에서 만들 수 없어, 생성자 없이 만든 객체에서 콤보 항목 배열을 채웁니다.
    // 화면 배열만 번역하고, 저장 때 비교하는 arc 배열과 상수는 영문입니다(REQ-3).
    @Test
    void c45ComboPlaceholdersAreTranslatedOnlyOnScreen() throws Exception {
        Field theUnsafe = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        Object unsafe = theUnsafe.get(null);
        Class<?> dialog = Class.forName("xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.XMMNodeC45DLG");
        XMMNodeC45 node = new XMMNodeC45(XMGraphElement.XMGESTAT_MNODE_C45);
        field(XMMNodeC45.class, "m_cGraph").set(node, graph());
        for (int language = 0; language <= 1; language++) {
            XMText.setLanguage(language);
            Object window = unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, dialog);
            field(dialog, "NodeC45").set(window, node);
            // {배열 이름, 채우는 메서드, 영문 문구}
            for (String[] combo : new String[][] {{"LearnData", "LearnData", "NO INPUT DATA"},
                    {"LearnOutput", "LearnResult", "NO OUTPUT DATA"}, {"TestData", "TestData", "NO INPUT DATA"},
                    {"TestOutput", "TestResult", "NO OUTPUT DATA"}}) {
                Method fill = dialog.getDeclaredMethod("Setm_s" + combo[1], boolean.class);
                fill.setAccessible(true);
                fill.invoke(window, false);
                String shown = ((String[]) field(dialog, "m_s" + combo[0]).get(window))[0];
                if (language == 0) {
                    assertEquals(combo[2], shown);
                } else {
                    assertTrue(isKorean(shown), shown);
                }
                assertEquals(combo[2], ((String[]) field(dialog, "m_s" + combo[0] + "Arc").get(window))[0]);
            }
        }
    }

    @Test
    void c45WindowsKeepNoHardcodedText() throws IOException {
        List<String> found = new ArrayList<>();
        found.addAll(leftovers("xmmnodec45/XMMNodeC45DLG.java", "Cannot save the node settings to the server.",
                "Cannot read the input columns from the server.", "Decision Tree", "REDUNNDANCY"));
        found.addAll(leftovers("xmmnodec45/TreeDLG.java", "File", "Print...", "Close"));
        found.addAll(leftovers("xmmnodec45/MessageBox.java"));
        assertEquals(List.of(), found);
    }

    private static String source(String relative) throws IOException {
        return Files.readString(Path.of(System.getProperty("xm.client.src.dir"), M_PACKAGE + relative));
    }

    private static int number(String relative, String regex) throws IOException {
        Matcher m = Pattern.compile(regex).matcher(source(relative));
        assertTrue(m.find(), relative + " " + regex);
        return Integer.parseInt(m.group(1));
    }

    // 창 소스의 고정 폭과 그 자리에 넣는 문구입니다. {파일, 변수, 컴포넌트, XMText 키, 글꼴}
    // 컴포넌트는 L(라벨) B(버튼) R(라디오) C(체크박스), 글꼴은 P(Dialog 보통 12) D(Metal 기본)입니다.
    private static final String ASSO = "xmmnodeassociationrule/assoInputDialog.java";
    private static final String SEQ = "xmmnodesequencerule/seqInputDialog.java";
    private static final String NEURAL = "xmmnodeneuralnetwork/XMMNodeNeuralDialog.java";
    private static final String REG = "xmmnoderegression/XMDialogEditMNodeRegression.java";
    private static final String C45 = "xmmnodec45/XMMNodeC45DLG.java";
    private static final String[][] FIXED_WIDTHS = {
        {ASSO, "jLabel2", "L", "mnode.modelName", "P"},
        {ASSO, "jLabel4", "L", "mnode.minSupport", "D"},
        {ASSO, "jLabel5", "L", "mnode.minConfidence", "D"},
        {ASSO, "jLabel6", "L", "mnode.instanceCount", "P"},
        {ASSO, "jLabel10", "L", "mnode.items", "P"},
        {ASSO, "jLabel11", "L", "mnode.transactionCount", "P"},
        {ASSO, "jButton1", "B", "mnode.ok", "P"},
        {ASSO, "jButton2", "B", "mnode.cancel", "P"},
        {ASSO, "jButton3", "B", "mnode.all", "D"},
        {ASSO, "jButton4", "B", "mnode.none", "D"},
        {ASSO, "jButton5", "B", "mnode.invert", "D"},
        {ASSO, "jRadioButton1", "R", "mnode.rowTransactions", "P"},
        {ASSO, "jRadioButton2", "R", "mnode.columnTransactions", "P"},
        {SEQ, "jLabel3", "L", "mnode.customerId", "P"},
        {SEQ, "jLabel4", "L", "mnode.minSupport", "P"},
        {SEQ, "jLabel5", "L", "mnode.minConfidence", "P"},
        {SEQ, "jLabel6", "L", "mnode.instanceCount", "P"},
        {SEQ, "jLabel8", "L", "mnode.columnCount", "P"},
        {SEQ, "jLabel10", "L", "mnode.productField", "P"},
        {SEQ, "jLabel11", "L", "mnode.timeField", "P"},
        {SEQ, "jLabel12", "L", "mnode.transactionCount", "P"},
        {SEQ, "jButton1", "B", "mnode.ok", "P"},
        {SEQ, "jButton2", "B", "mnode.cancel", "P"},
        {NEURAL, "jButton1", "B", "mnode.ok", "P"},
        {NEURAL, "jButton2", "B", "mnode.cancel", "P"},
        {NEURAL, "jLabel2", "L", "mnode.nn.networkName", "P"},
        {NEURAL, "jLabel12", "L", "mnode.nn.hiddenNodeCount", "P"},
        {"xmmnodeneuralnetwork/NeuralProBar.java", "jLabel_TSS", "L", "mnode.nn.tss", "D"},
        {REG, "buttonEditMNodeRegressionBasicOK", "B", "mnode.ok", "D"},
        {REG, "buttonEditMNodeRegressionBasicCancel", "B", "mnode.cancel", "D"},
        // 회귀 창의 변수 선택 라벨과 절편 체크박스는 BorderLayout이 패널 폭으로 늘려 고정 폭에 잘리지 않습니다.
        {C45, "jButton_ok", "B", "mnode.ok", "P"},
        {C45, "jButton_caccel", "B", "mnode.cancel", "P"},
        {C45, "jLabel_modelname", "L", "mnode.modelName", "P"},
        {C45, "jCheckBox_Test", "C", "mnode.test", "P"},
    };

    private static JComponent component(String kind, String text) {
        return switch (kind) {
            case "B" -> new JButton(text);
            case "R" -> new JRadioButton(text);
            case "C" -> new JCheckBox(text);
            default -> new JLabel(text);
        };
    }

    @Test
    void fixedWidthTextsFitInBothLanguages() throws Exception {
        UIManager.setLookAndFeel(new MetalLookAndFeel());
        List<String> clipped = new ArrayList<>();
        for (int language = 0; language <= 1; language++) {
            XMText.setLanguage(language);
            for (String[] row : FIXED_WIDTHS) {
                int width = number(row[0], "\\b" + row[1] + "\\.setPreferredSize\\(new Dimension\\((\\d+),");
                JComponent c = component(row[2], XMText.get(row[3]));
                if (row[4].equals("P")) {
                    c.setFont(new Font("Dialog", Font.PLAIN, 12));
                }
                Matcher margin = Pattern.compile("\\b" + row[1]
                        + "\\.setMargin\\(new Insets\\((\\d+), (\\d+), (\\d+), (\\d+)\\)\\)").matcher(source(row[0]));
                if (c instanceof AbstractButton button && margin.find()) {
                    button.setMargin(new Insets(Integer.parseInt(margin.group(1)), Integer.parseInt(margin.group(2)),
                            Integer.parseInt(margin.group(3)), Integer.parseInt(margin.group(4))));
                }
                int need = c.getPreferredSize().width;
                if (need > width) {
                    clipped.add(language + " " + row[0] + " " + row[1] + " " + need + ">" + width);
                }
            }
        }
        assertEquals(List.of(), clipped);
    }

    private static void fitHeader(List<String> clipped, String where, String text, int width) {
        int need = new JTableHeader().getDefaultRenderer()
                .getTableCellRendererComponent(new JTable(), text, false, false, -1, 0).getPreferredSize().width;
        if (need > width) {
            clipped.add(where + " " + text + " " + need + ">" + width);
        }
    }

    @Test
    void tableHeadersFitTheirColumnWidthsInBothLanguages() throws Exception {
        UIManager.setLookAndFeel(new MetalLookAndFeel());
        List<String> clipped = new ArrayList<>();
        for (int language = 0; language <= 1; language++) {
            XMText.setLanguage(language);
            int first = number(C45, "column\\.setPreferredWidth\\((\\d+)\\)");
            int rest = number(C45, "else\\s+column\\.setPreferredWidth\\((\\d+)\\)");
            List<String> c45 = headers(model("xmmnodec45.C45TableModel", new Class<?>[0]));
            for (int i = 0; i < c45.size(); i++) {
                fitHeader(clipped, language + " c45", c45.get(i), i == 0 ? first : rest);
            }
            TableModel neural = neuralColumns();
            Object[] formats = (Object[]) field(neural.getClass(), "m_columns").get(null);
            for (int i = 0; i < formats.length; i++) {
                fitHeader(clipped, language + " neural", neural.getColumnName(i),
                        (int) field(formats[i].getClass(), "m_width").get(formats[i]));
            }
            List<String> asso = headers(model("xmmnodeassociationrule.assoTableModel", new Class<?>[0]));
            int[] assoWidths = {number(ASSO, "(\\d+)\\); //No\\. column"), number(ASSO, "(\\d+)\\); //checkbox"),
                    120, 80};
            for (int i = 0; i < asso.size(); i++) {
                fitHeader(clipped, language + " asso", asso.get(i), assoWidths[i]);
            }
        }
        assertEquals(List.of(), clipped);
    }

    @Test
    void regressionRunNoticeFollowsTheLanguage() {
        XMText.setLanguage(0);
        assertEquals(List.of("Variables Y and X are not specified."), regressionRunNotices());

        XMText.setLanguage(1);
        List<String> korean = regressionRunNotices();
        assertEquals(1, korean.size());
        assertTrue(isKorean(korean.get(0), "X", "Y"), korean.get(0));
    }
}
