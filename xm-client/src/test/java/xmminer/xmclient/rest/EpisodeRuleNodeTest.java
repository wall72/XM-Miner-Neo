package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.TitledBorder;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.table.TableModel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.EpisodeCodes;
import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmclient.XMText;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule.EpisodeRulePanel;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule.XMMNodeEpisodeRule;
import xmminer.xmclient.xmlib.XMCORBATable;
import xmminer.xmclient.xmlib.XMTableModel;

// SPEC-20270102-episode-rule AC-7 (REQ-2, REQ-3, REQ-5, REQ-6, REQ-7)
// headless에서는 JDialog를 만들 수 없으므로 창의 내용(EpisodeRulePanel)을 그대로 만들어 단추와 입력란을 움직입니다.
// 진행 창도 만들지 않고 실행 스레드만 돌립니다. 입력란과 단추는 화면 읽기 프로그램에 보이는 이름으로 찾습니다.
class EpisodeRuleNodeTest {

    private static final int NOCHANGE = XMGraphElement.XMGESTAT_EDIT_NOCHANGE;
    private static final int CHANGED = XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE;
    private static final int SUCCESS = XMGraphElement.XMGESTAT_RUN_SUCCESS;
    private static final int ERROR = XMGraphElement.XMGESTAT_RUN_ERROR;
    private static final int NORUN = XMGraphElement.XMGESTAT_RUN_NORUN;

    private static final String TIME = "Time Field";
    private static final String EVENT = "Event Field";
    private static final String WINDOW = "Window Width";
    private static final String UNIT = "Window Unit";
    private static final String FREQUENCY = "Minimum Frequency";
    private static final String CONFIDENCE = "Minimum Confidence";
    private static final String LENGTH = "Maximum Length";

    private static final EpisodeSettingRequest DEFAULTS = new EpisodeSettingRequest("", "", "10", EpisodeCodes.MINUTE,
            "1", "60", 5);

    @TempDir
    Path dir;

    private FakeColumnComputeServer fake;
    private final List<String> warnings = new ArrayList<>();
    private final List<String> notices = new ArrayList<>();
    private final AtomicInteger closed = new AtomicInteger();

    @AfterEach
    void shutdown() {
        XMText.setLanguage(0);
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
    }

    private class Node extends XMMNodeEpisodeRule {
        Consumer<EpisodeRulePanel> user = panel -> { };
        int dialogs;
        int progress;

        Node() {
            super(XMGraphElement.XMGESTAT_MNODE_EPISODERULE);
        }

        @Override
        protected void showWarning(JFrame frame, String message, String title) {
            warnings.add(message);
        }

        @Override
        protected void showDialog(JFrame frame, EpisodeRulePanel panel) {
            dialogs++;
            record(panel);
            onEdt(() -> user.accept(panel));
        }

        @Override
        protected void showProgress(JFrame frame, Thread run) {
            progress++;
            run.start();
            join(run);
        }

        void follow(Thread run, JProgressBar bar, Runnable close) {
            followProgress(run, bar, close);
        }
    }

    private static void join(Thread run) {
        try {
            run.join(20_000);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        assertFalse(run.isAlive());
    }

    private void record(EpisodeRulePanel panel) {
        panel.notice = notices::add;
        panel.close = closed::incrementAndGet;
    }

    private static void onEdt(Runnable action) {
        try {
            SwingUtilities.invokeAndWait(action);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            throw new AssertionError(e.getCause());
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static <T extends Component> List<T> all(Container root, Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) {
                found.add(type.cast(c));
            }
            if (c instanceof Container container) {
                found.addAll(all(container, type));
            }
        }
        return found;
    }

    private static <T extends Component> T named(Container root, Class<T> type, String name) {
        List<T> found = all(root, type).stream()
                .filter(c -> name.equals(c.getAccessibleContext().getAccessibleName())).toList();
        assertEquals(1, found.size(), type.getSimpleName() + " " + name);
        return found.get(0);
    }

    private static JTextField field(EpisodeRulePanel p, String name) {
        return named(p, JTextField.class, name);
    }

    private static JComboBox<?> combo(EpisodeRulePanel p, String name) {
        return named(p, JComboBox.class, name);
    }

    private static void press(EpisodeRulePanel p, String name) {
        named(p, JButton.class, name).doClick();
    }

    private static JTable table(EpisodeRulePanel p) {
        List<JTable> found = all(p, JTable.class);
        assertEquals(1, found.size());
        return found.get(0);
    }

    // 표에서 행을 고르고 그 필드의 화살표를 누릅니다.
    private static void pick(EpisodeRulePanel p, int row, String field) {
        table(p).setRowSelectionInterval(row, row);
        press(p, "Select as " + field);
    }

    private static void fill(EpisodeRulePanel p, String window, int unit, String frequency, String confidence,
            int length) {
        field(p, WINDOW).setText(window);
        combo(p, UNIT).setSelectedIndex(unit);
        field(p, FREQUENCY).setText(frequency);
        field(p, CONFIDENCE).setText(confidence);
        combo(p, LENGTH).setSelectedItem(length);
    }

    private static List<String> shown(EpisodeRulePanel p) {
        return List.of(field(p, TIME).getText(), field(p, EVENT).getText(), field(p, WINDOW).getText(),
                String.valueOf(combo(p, UNIT).getSelectedItem()), field(p, FREQUENCY).getText(),
                field(p, CONFIDENCE).getText(), String.valueOf(combo(p, LENGTH).getSelectedItem()));
    }

    // ---- 그래프 ----

    private static void set(Object target, Class<?> owner, String name, Object value) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // 입력 데이터 노드(arc1)와 출력 데이터 노드(arc2)를 잇습니다.
    private XMGraph graph(XMNode node) {
        XMGraph g = new XMGraph();
        g.m_file = dir.resolve("prj.xmf").toFile();
        g.GetUniqueId();
        XMVNode input = vNode(g);
        g.AddNode(node);
        arc(g, input, node);
        arc(g, node, vNode(g));
        return g;
    }

    private static XMVNode vNode(XMGraph g) {
        XMVNode v = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        v.FillInitialContent(g);
        g.AddNode(v);
        return v;
    }

    private static void arc(XMGraph g, XMGraphElement from, XMGraphElement to) {
        XMSArc a = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        set(a, XMSArc.class.getSuperclass(), "m_fromNode", from);
        set(a, XMSArc.class.getSuperclass(), "m_toNode", to);
        g.AddArc(a);
    }

    private static void startEmbedded() {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    private void startFake() throws IOException {
        fake = new FakeColumnComputeServer();
        fake.body(ApiPaths.SETTINGS, "{\"timeField\":\"\",\"eventField\":\"\",\"window\":\"10\",\"unit\":\"MINUTE\","
                + "\"minFrequency\":\"1\",\"minConfidence\":\"60\",\"maxLength\":5}");
        check(EpisodeCodes.OK);
        fake.start();
    }

    private void check(String code) {
        fake.body(ApiPaths.CHECK_SETTINGS, "{\"code\":\"" + code + "\"}");
    }

    private EpisodeRulePanel panel(EpisodeSettingRequest settings, String... columns) {
        String[] types = new String[columns.length];
        Arrays.fill(types, "STRING");
        EpisodeRulePanel p = new EpisodeRulePanel(new RemoteMNodeEpisodeRule(), columns, types, settings);
        record(p);
        return p;
    }

    private static void extractLog(TestHome home) {
        assertTrue(home.extract("prj", "log.csv", Map.of("data", "DATE"), "yyyy-MM-dd HH:mm") > 90);
    }

    // ---- 편집 ----

    @Test
    void okSavesAndTheNextEditShowsTheSameSettings() {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            extractLog(home);
            Node node = new Node();
            XMGraph g = graph(node);
            node.SetStatRun(SUCCESS);
            node.user = p -> {
                assertEquals(List.of("", "", "10", "minutes", "1", "60", "5"), shown(p));
                pick(p, 0, TIME);
                pick(p, 1, EVENT);
                fill(p, " 20 ", 1, "1.5", "50", 3);
                press(p, "OK");
            };
            assertEquals(CHANGED, node.Edit(null, g));
            assertEquals(List.of(), notices);
            assertEquals(1, closed.get());
            // 저장하면 지난 결과가 없어지므로 성공 색으로 남지 않습니다.
            assertEquals(NORUN, node.GetStatRun());

            node.user = p -> {
                assertEquals(List.of("data", "site", "20", "minutes", "1.5", "50", "3"), shown(p));
                press(p, "Cancel");
            };
            assertEquals(NOCHANGE, node.Edit(null, g));
            assertEquals(2, node.dialogs);

            assertEquals(SUCCESS, node.Run(null, g));
            assertEquals(List.of(), warnings);
            assertTrue(Files.exists(home.projectDir("prj").resolve("data/arc2.data")));
        }
    }

    // 단위와 길이는 화면 순서가 아니라 값으로 보냅니다.
    @Test
    void theRequestHoldsTheUnitCodeAndTheLength() throws IOException {
        startFake();
        List<String> units = List.of(EpisodeCodes.SECOND, EpisodeCodes.MINUTE, EpisodeCodes.HOUR, EpisodeCodes.DAY);
        for (int i = 0; i < units.size(); i++) {
            int unit = i;
            fake.bodies.clear();
            EpisodeRulePanel p = panel(DEFAULTS, "t", "e");
            onEdt(() -> {
                pick(p, 0, TIME);
                pick(p, 1, EVENT);
                fill(p, "7", unit, "2", "70", 2 + unit * 2);
                press(p, "OK");
            });
            assertTrue(p.isSaved());
            String body = fake.bodies.get(fake.bodies.size() - 1);
            for (String part : List.of("\"timeField\":\"t\"", "\"eventField\":\"e\"", "\"window\":\"7\"",
                    "\"unit\":\"" + units.get(i) + "\"", "\"minFrequency\":\"2\"", "\"minConfidence\":\"70\"",
                    "\"maxLength\":" + (2 + unit * 2))) {
                assertTrue(body.contains(part), part + " in " + body);
            }
            EpisodeRulePanel again = panel(
                    new EpisodeSettingRequest("t", "e", "7", units.get(i), "2", "70", 2 + unit * 2), "t", "e");
            assertEquals(unit, combo(again, UNIT).getSelectedIndex());
            assertEquals(2 + unit * 2, combo(again, LENGTH).getSelectedItem());
        }
        JComboBox<?> lengths = combo(panel(DEFAULTS, "t"), LENGTH);
        assertEquals(List.of(2, 3, 4, 5, 6, 7, 8),
                IntStream.range(0, lengths.getItemCount()).mapToObj(lengths::getItemAt).toList());
    }

    @Test
    void cancelAndClosingTheWindowSaveNothing() throws IOException {
        startFake();
        for (Consumer<EpisodeRulePanel> user : List.<Consumer<EpisodeRulePanel>>of(p -> press(p, "Cancel"), p -> { })) {
            Node node = new Node();
            node.SetStatRun(SUCCESS);
            node.user = p -> {
                pick(p, 0, TIME);
                user.accept(p);
            };
            assertEquals(NOCHANGE, node.Edit(null, graph(node)));
            assertEquals(1, node.dialogs);
            assertEquals(SUCCESS, node.GetStatRun());
        }
        assertEquals(1, closed.get());
        assertEquals(0, fake.count(ApiPaths.CHECK_SETTINGS));
        assertEquals(0, fake.count(ApiPaths.SAVE_SETTINGS));
    }

    // 검사 code마다 안내에 나와야 하는 항목의 이름입니다. {영문, 한글}
    private static Map<String, String[]> fieldOfCode() {
        String[] time = {TIME, "시간 필드"};
        String[] event = {EVENT, "이벤트 필드"};
        String[] window = {WINDOW, "시간 창의 폭"};
        Map<String, String[]> m = new LinkedHashMap<>();
        m.put(EpisodeCodes.TIME_EMPTY, time);
        m.put(EpisodeCodes.TIME_UNKNOWN, time);
        m.put(EpisodeCodes.TIME_TYPE, time);
        m.put(EpisodeCodes.EVENT_EMPTY, event);
        m.put(EpisodeCodes.EVENT_UNKNOWN, event);
        m.put(EpisodeCodes.WINDOW_INVALID, window);
        m.put(EpisodeCodes.WINDOW_TOO_LARGE, window);
        m.put(EpisodeCodes.UNIT_INVALID, new String[] {UNIT, "시간 창의 단위"});
        m.put(EpisodeCodes.FREQUENCY_INVALID, new String[] {FREQUENCY, "최소 빈도"});
        m.put(EpisodeCodes.CONFIDENCE_INVALID, new String[] {CONFIDENCE, "최소 신뢰도"});
        m.put(EpisodeCodes.LENGTH_INVALID, new String[] {LENGTH, "최대 길이"});
        return m;
    }

    private static List<String> codes() {
        List<String> codes = new ArrayList<>();
        for (Field f : EpisodeCodes.class.getFields()) {
            if (f.getType() == String.class
                    && !List.of("OK", "SECOND", "MINUTE", "HOUR", "DAY").contains(f.getName())) {
                codes.add(assertDoesNotThrow(() -> (String) f.get(null)));
            }
        }
        return codes;
    }

    @Test
    void aViolationNamesTheFieldAndKeepsTheWindowOpen() throws IOException {
        startFake();
        assertEquals(List.copyOf(fieldOfCode().keySet()), codes());
        for (int language : new int[] {0, 1}) {
            XMText.setLanguage(language);
            List<String> seen = new ArrayList<>();
            fieldOfCode().forEach((code, label) -> {
                check(code);
                notices.clear();
                EpisodeRulePanel p = panel(DEFAULTS, "t", "e");
                onEdt(() -> press(p, language == 0 ? "OK" : "확인"));
                assertEquals(1, notices.size(), code);
                assertTrue(notices.get(0).toLowerCase().contains(label[language].toLowerCase()),
                        code + " " + notices.get(0));
                assertEquals(0, closed.get(), code);
                assertFalse(p.isSaved());
                seen.add(notices.get(0));
            });
            assertEquals(seen.size(), new HashSet<>(seen).size(), seen.toString());
        }
        assertEquals(0, fake.count(ApiPaths.SAVE_SETTINGS));
    }

    @Test
    void aFailedSaveIsShownAndNotTreatedAsSaved() throws IOException {
        startFake();
        List<Runnable> failures = List.of(() -> fake.value(ApiPaths.SAVE_SETTINGS, 1),
                () -> fake.refuse(ApiPaths.SAVE_SETTINGS), () -> fake.refuse(ApiPaths.CHECK_SETTINGS));
        for (Runnable failure : failures) {
            failure.run();
            notices.clear();
            EpisodeRulePanel p = panel(DEFAULTS, "t");
            onEdt(() -> press(p, "OK"));
            assertEquals(1, notices.size());
            assertEquals(0, closed.get());
            assertFalse(p.isSaved());
        }
        assertEquals(2, fake.count(ApiPaths.SAVE_SETTINGS));
    }

    @Test
    void aRefusedOpenShowsNoDialog() throws IOException {
        startFake();
        List<Runnable> failures = List.of(() -> fake.value(ApiPaths.FILE_STATUS, 1),
                () -> fake.refuse(ApiPaths.FILE_STATUS), () -> {
                    fake.value(ApiPaths.FILE_STATUS, 0);
                    fake.refuse(ApiPaths.COLUMN_LIST);
                });
        for (Runnable failure : failures) {
            failure.run();
            warnings.clear();
            Node node = new Node();
            assertEquals(NOCHANGE, node.Edit(null, graph(node)));
            assertEquals(0, node.dialogs);
            assertEquals(1, warnings.size());
        }
    }

    // ---- 창의 내용 ----

    @Test
    void theTableShowsTheColumnsAndTheArrowsPickFromIt() {
        EpisodeRulePanel p = panel(DEFAULTS, "t", "e");
        JTable table = table(p);
        assertEquals(List.of("No.", "Column Name", "Type"),
                IntStream.range(0, table.getColumnCount()).mapToObj(table::getColumnName).toList());
        assertEquals(List.of("2", "e", "STRING"),
                IntStream.range(0, 3).mapToObj(c -> String.valueOf(table.getValueAt(1, c))).toList());
        assertFalse(table.isCellEditable(0, 1));
        // 고른 행이 없으면 그대로입니다.
        press(p, "Select as " + TIME);
        assertEquals("", field(p, TIME).getText());
        pick(p, 1, TIME);
        pick(p, 0, EVENT);
        assertEquals("e", field(p, TIME).getText());
        assertEquals("t", field(p, EVENT).getText());
        assertFalse(field(p, TIME).isEditable());
        assertFalse(field(p, EVENT).isEditable());
        // 컬럼이 없어도 창은 만들어집니다.
        assertEquals(0, table(panel(DEFAULTS)).getRowCount());
    }

    @Test
    void theWindowSaysWhatASecondIsForAnIntegerColumn() {
        for (int language : new int[] {0, 1}) {
            XMText.setLanguage(language);
            String second = language == 0 ? "integer column" : "정수 컬럼";
            assertEquals(1, all(panel(DEFAULTS, "t"), JLabel.class).stream()
                    .filter(l -> l.getText() != null && l.getText().contains(second)).count());
        }
    }

    // 컬럼과 노드 이름은 CSV와 프로젝트 파일에서 옵니다. HTML로 그리면 창을 열기만 해도 img 주소로 요청이 나갑니다.
    private static final String HTML_NAME = "<html><img src='http://127.0.0.1:1/x'>";

    private static void assertNoHtml(Container root) {
        for (JComponent c : all(root, JComponent.class)) {
            assertNull(c.getClientProperty(BasicHTML.propertyKey), c.getClass().getName());
        }
    }

    @Test
    void columnNamesAndTypesAreShownAsText() {
        EpisodeRulePanel p = new EpisodeRulePanel(new RemoteMNodeEpisodeRule(), new String[] {HTML_NAME},
                new String[] {HTML_NAME}, new EpisodeSettingRequest(HTML_NAME, HTML_NAME, HTML_NAME, HTML_NAME, HTML_NAME,
                        HTML_NAME, 5));
        JTable table = table(p);
        for (int column = 0; column < table.getColumnCount(); column++) {
            JLabel cell = assertInstanceOf(JLabel.class,
                    table.prepareRenderer(table.getCellRenderer(0, column), 0, column));
            assertEquals(String.valueOf(table.getValueAt(0, column)), cell.getText());
            assertNull(cell.getClientProperty(BasicHTML.propertyKey));
        }
        assertEquals(HTML_NAME, table.getValueAt(0, 1));
        assertEquals(HTML_NAME, field(p, TIME).getText());
        pick(p, 0, EVENT);
        assertEquals(HTML_NAME, field(p, EVENT).getText());
        assertNoHtml(p);
    }

    // JOptionPane은 메시지를 줄마다 레이블 하나로 만들므로, 줄바꿈 뒤의 <html>도 HTML로 그립니다.
    @Test
    void theSchemaWarningShowsHtmlInTheNodeNameAsText() {
        XMVNode broken = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        Node node = new Node() {
            @Override
            public XMNode GetSchema(XMGraph graph) {
                return broken;
            }
        };
        XMGraph g = graph(node);
        for (String lineBreak : new String[] {"", "\n", "\r\n"}) {
            broken.SetName("a" + lineBreak + HTML_NAME);
            warnings.clear();
            assertEquals(NOCHANGE, node.Edit(null, g));
            assertEquals(1, warnings.size());
            assertTrue(warnings.get(0).contains(HTML_NAME), warnings.get(0));
            assertNoHtml(new JOptionPane(warnings.get(0)));
        }
    }

    private static void layout(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container container) {
                layout(container);
            }
        }
    }

    private static List<String> clipped(EpisodeRulePanel p) {
        List<String> out = new ArrayList<>();
        for (JComponent c : all(p, JComponent.class)) {
            boolean text = c instanceof JLabel || c instanceof JTextField || c instanceof JComboBox
                    || c instanceof JButton b && b.getText() != null && !b.getText().isEmpty();
            Dimension need = c.getPreferredSize();
            if (text && (c.getWidth() < need.width || c.getHeight() < need.height)) {
                out.add(c.getClass().getSimpleName() + " " + c.getAccessibleContext().getAccessibleName() + " "
                        + c.getSize() + " < " + need);
            }
            if (c instanceof JPanel && c.getBorder() instanceof TitledBorder title
                    && c.getWidth() < title.getMinimumSize(c).width) {
                out.add(title.getTitle());
            }
        }
        JTable table = table(p);
        for (int i = 0; i < table.getColumnCount(); i++) {
            int need = table.getTableHeader().getDefaultRenderer()
                    .getTableCellRendererComponent(table, table.getColumnName(i), false, false, -1, i)
                    .getPreferredSize().width;
            if (table.getColumnModel().getColumn(i).getWidth() < need) {
                out.add("header " + table.getColumnName(i));
            }
        }
        return out;
    }

    @Test
    void noTextIsClippedInEitherLanguageAndTheTableGrowsWithTheWindow() {
        for (int language : new int[] {0, 1}) {
            XMText.setLanguage(language);
            EpisodeRulePanel p = panel(DEFAULTS, "t", "e");
            onEdt(() -> {
                Dimension size = p.getPreferredSize();
                int[] before = new int[2];
                for (int extra : new int[] {0, 150}) {
                    p.setSize(size.width + extra, size.height + extra);
                    layout(p);
                    layout(p);
                    assertEquals(List.of(), clipped(p));
                    Container view = table(p).getParent();
                    assertTrue(view.getHeight() > table(p).getRowHeight() * 5, "rows " + view.getHeight());
                    assertEquals(extra == 0 ? view.getWidth() : before[0] + extra, view.getWidth());
                    assertEquals(extra == 0 ? view.getHeight() : before[1] + extra, view.getHeight());
                    before[0] = view.getWidth();
                    before[1] = view.getHeight();
                }
            });
        }
    }

    // ---- 실행 ----

    private int run(Node node) {
        warnings.clear();
        return assertDoesNotThrow(() -> node.Run(null, graph(node)));
    }

    @Test
    void onlyDoneWithResultZeroIsSuccess() throws IOException {
        startFake();
        assertEquals(SUCCESS, run(new Node()));
        assertEquals(List.of(), warnings);

        fake.run(RunStates.DONE, EpisodeCodes.RESULT_FAILED);
        assertEquals(ERROR, run(new Node()));
        List<String> failed = List.copyOf(warnings);
        assertEquals(1, failed.size());

        for (int unknown : new int[] {-1, 11}) {
            fake.run(RunStates.DONE, unknown);
            assertEquals(ERROR, run(new Node()));
            assertEquals(failed, warnings);
        }
        fake.run(RunStates.FAILED, RunStates.FAILED_RESULT);
        assertEquals(ERROR, run(new Node()));
        assertEquals(failed, warnings);

        fake.refuse(ApiPaths.RUN);
        assertEquals(ERROR, run(new Node()));
        assertEquals(failed, warnings);
    }

    // 실패한 결과 값마다 안내가 다르고, 한도는 무엇을 바꿀지 말합니다. {결과, 영문에 있는 말, 한글에 있는 말}
    private static final Object[][] REASONS = {
        {EpisodeCodes.RESULT_FAILED, "failed", "실패"},
        {EpisodeCodes.RESULT_CHANGED, "Properties", "설정"},
        {EpisodeCodes.RESULT_BAD_TIME, "time", "시각"},
        {EpisodeCodes.RESULT_EMPTY_EVENT, "event", "이벤트"},
        {EpisodeCodes.RESULT_LIMIT_ROWS, "1,000,000", "1,000,000"},
        {EpisodeCodes.RESULT_LIMIT_EVENTS, "100,000", "100,000"},
        {EpisodeCodes.RESULT_LIMIT_WINDOWS, "2,147,483,647", "2,147,483,647"},
        {EpisodeCodes.RESULT_LIMIT_CANDIDATES, "Raise the minimum frequency, narrow the window or shorten the maximum length",
            "최소 빈도를 높이거나, 시간 창을 줄이거나, 최대 길이를 줄여"},
        {EpisodeCodes.RESULT_LIMIT_RULES, "Raise the minimum frequency or the minimum confidence",
            "최소 빈도나 최소 신뢰도를 높이거나"},
    };

    @Test
    void everyFailureHasItsOwnReasonInBothLanguages() throws IOException {
        startFake();
        for (int language : new int[] {0, 1}) {
            XMText.setLanguage(language);
            List<String> seen = new ArrayList<>();
            for (Object[] reason : REASONS) {
                fake.run(RunStates.DONE, (int) reason[0]);
                assertEquals(ERROR, run(new Node()));
                assertEquals(1, warnings.size(), reason[0].toString());
                assertTrue(warnings.get(0).contains((String) reason[1 + language]), reason[0] + " " + warnings);
                seen.add(warnings.get(0));
            }
            assertEquals(REASONS.length, new HashSet<>(seen).size(), seen.toString());
        }
    }

    // 실행 전 file-status가 0이 아니면 실행하지 않고 같은 이유를 알립니다.
    @Test
    void aNodeThatIsNotReadyIsNotRun() throws IOException {
        startFake();
        for (int ready : new int[] {EpisodeCodes.RESULT_FAILED, EpisodeCodes.RESULT_CHANGED,
            EpisodeCodes.RESULT_LIMIT_ROWS}) {
            fake.value(ApiPaths.FILE_STATUS, 0);
            fake.run(RunStates.DONE, ready);
            run(new Node());
            List<String> during = List.copyOf(warnings);
            long runs = fake.count(ApiPaths.RUN);
            fake.value(ApiPaths.FILE_STATUS, ready);
            Node node = new Node();
            assertEquals(ERROR, run(node));
            assertEquals(1, warnings.size());
            assertEquals(during, warnings);
            assertEquals(0, node.progress);
            assertEquals(runs, fake.count(ApiPaths.RUN));
        }
        fake.refuse(ApiPaths.FILE_STATUS);
        assertEquals(ERROR, run(new Node()));
        assertEquals(1, warnings.size());
        XmRemote.shutdown();
        assertEquals(ERROR, run(new Node()));
    }

    @Test
    void aStoppedRunIsNotAnError() throws IOException {
        startFake();
        fake.run(RunStates.DONE, EpisodeCodes.RESULT_STOPPED);
        Node node = new Node();
        fake.beforeRunReply = node::StopRunning;
        assertEquals(NORUN, run(node));
        assertEquals(List.of(), warnings);
    }

    // 진행 창을 X로 닫으면 안내 없이 "실행 안 함"이고, 서버의 계산도 멈춥니다. 계산이 끝나기를 기다리지 않습니다.
    // 멈추는 중에 다시 실행하면 앞 실행의 중지를 지우지 않고 거절합니다.
    @Test
    void closingTheProgressWindowStopsTheRun() throws Exception {
        startFake();
        CountDownLatch release = new CountDownLatch(1);
        fake.beforeRunReply = () -> await(release);
        Thread[] started = new Thread[1];
        Node node = new Node() {
            @Override
            protected void showProgress(JFrame frame, Thread run) {
                started[0] = run;
                run.start();
            }
        };
        XMGraph g = graph(node);
        try {
            assertEquals(NORUN, node.Run(null, g));
            assertNotNull(started[0]);
            assertTrue(started[0].isAlive());
            assertEquals(1, fake.count(ApiPaths.STOP_RUNNING));
            assertEquals(List.of(), warnings);

            assertEquals(ERROR, node.Run(null, g));
            assertEquals(1, warnings.size());
        } finally {
            release.countDown();
        }
        join(started[0]);
        // 실행 요청은 다른 스레드가 보내므로 끝난 뒤에 셉니다. 거절한 실행은 요청을 보내지 않았습니다.
        assertEquals(1, fake.count(ApiPaths.RUN));
        // 접수 전에 닫았으므로 접수 뒤에 한 번 더 보냅니다.
        assertEquals(2, fake.count(ApiPaths.STOP_RUNNING));
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    // 진행 값을 못 읽어도 실행이 끝나면 창을 닫습니다.
    @Test
    void theProgressWindowClosesWhenTheRunEnds() throws Exception {
        startFake();
        fake.value(ApiPaths.PB_VALUE, 5);
        Node node = new Node();
        assertEquals(SUCCESS, run(node));
        List<Integer> shownValues = new ArrayList<>();
        for (Runnable state : List.<Runnable>of(() -> { }, () -> fake.refuse(ApiPaths.PB_VALUE))) {
            state.run();
            CountDownLatch release = new CountDownLatch(1);
            Thread running = new Thread(() -> await(release));
            running.start();
            JProgressBar bar = new JProgressBar();
            CountDownLatch closedWindow = new CountDownLatch(1);
            new Thread(() -> node.follow(running, bar, closedWindow::countDown)).start();
            assertFalse(closedWindow.await(300, TimeUnit.MILLISECONDS), "open while running");
            release.countDown();
            assertTrue(closedWindow.await(10, TimeUnit.SECONDS), "closed after the run");
            assertEquals(20, bar.getMaximum());
            shownValues.add(bar.getValue());
        }
        assertEquals(List.of(5, 0), shownValues);
    }

    // 실제 서버로 빈 이벤트와 바뀐 입력을 봅니다. 이전 결과는 그대로입니다.
    @Test
    void anEmptyEventAndAChangedInputFailOnTheRealServer() throws IOException {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            Map<String, String> types = Map.of("t", "INTEGER");
            rows(home, types, "t,e", "1,A", "2,B");
            Node node = new Node();
            node.user = p -> {
                pick(p, 0, TIME);
                pick(p, 1, EVENT);
                fill(p, "4", 0, "1", "1", 2);
                press(p, "OK");
            };
            XMGraph g = graph(node);
            assertEquals(CHANGED, node.Edit(null, g), notices + " " + warnings);
            assertEquals(SUCCESS, node.Run(null, g));
            Path result = home.projectDir("prj").resolve("data/arc2.data");
            byte[] before = Files.readAllBytes(result);

            rows(home, types, "t,e", "1,A", "2,");
            assertEquals(ERROR, node.Run(null, g));
            rows(home, types, "t,f", "1,A", "2,B");
            assertEquals(ERROR, node.Run(null, g));
            assertEquals(2, warnings.size());
            assertTrue(warnings.get(0).contains("event"), warnings.get(0));
            assertTrue(warnings.get(1).contains("Properties"), warnings.get(1));
            assertEquals(new String(before, StandardCharsets.ISO_8859_1),
                    Files.readString(result, StandardCharsets.ISO_8859_1));
        }
    }

    // 규칙이 없으면 결과 표는 0행입니다(REQ-9). 데이터 노드의 속성 창과 표 창이 읽는 것을 그대로 읽습니다.
    private XMCORBATable emptyResult(TestHome home) throws Exception {
        rows(home, Map.of("t", "INTEGER"), "t,e", "1,A", "100,B");
        Node node = new Node();
        node.user = p -> {
            pick(p, 0, TIME);
            pick(p, 1, EVENT);
            fill(p, "4", 0, "1", "1", 2);
            press(p, "OK");
        };
        XMGraph g = graph(node);
        assertEquals(CHANGED, node.Edit(null, g), notices + " " + warnings);
        assertEquals(SUCCESS, node.Run(null, g), warnings.toString());
        return new XMCORBATable(home.userPath(), "prj", "arc2", 2);
    }

    @Test
    void theNextDataNodeOpensATableWithoutRules() throws Exception {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            XMCORBATable corbaTable = emptyResult(home);
            java.lang.reflect.Constructor<?> series = Class.forName("xmminer.xmclient.xmgraph.XMChartTableModel")
                    .getDeclaredConstructor(XMCORBATable.class, String[].class);
            series.setAccessible(true);
            TableModel properties = (TableModel) series.newInstance(corbaTable, new String[] {"None", "1", "2"});
            assertEquals(List.of("premise", "consequent", "support_num", "support_per", "confidence"),
                    IntStream.range(0, properties.getRowCount()).mapToObj(r -> properties.getValueAt(r, 0)).toList());

            corbaTable.Initialize(null, 100);
            onEdt(() -> {
                JTable table = new JTable(new XMTableModel(corbaTable));
                assertEquals(0, table.getRowCount());
                assertEquals("confidence", table.getColumnName(4));
                // 표 창처럼 스크롤 영역에 넣어 배치하고 그립니다.
                JScrollPane window = new JScrollPane(table);
                window.setColumnHeaderView(table.getTableHeader());
                window.setSize(400, 200);
                layout(window);
                layout(window);
                window.print(new BufferedImage(400, 200, BufferedImage.TYPE_INT_RGB).getGraphics());
                table.dispatchEvent(new MouseEvent(table, MouseEvent.MOUSE_PRESSED, 0L, 0, 3, 3, 1, false,
                        MouseEvent.BUTTON1));
                assertEquals(-1, table.getSelectedRow());
            });
            corbaTable.Finalize();
        }
    }

    // 표 창의 "CSV로 저장" 메뉴는 모든 행을 읽어 머리글 아래에 씁니다.
    @Test
    void aTableWithoutRulesHasNoRowsToExport() throws Exception {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            XMCORBATable corbaTable = emptyResult(home);
            corbaTable.Initialize(null, 100);
            assertEquals(0, new XMTableModel(corbaTable).GetAllRows().length);
            corbaTable.SaveAllRows();
            corbaTable.Finalize();
        }
    }

    private void rows(TestHome home, Map<String, String> types, String... lines) throws IOException {
        Files.write(dir.resolve("xmfiles").resolve("rows.csv"), List.of(lines), StandardCharsets.UTF_8);
        assertEquals(lines.length - 1, home.extract("prj", "rows.csv", types));
    }

    // ---- 노드 ----

    @Test
    void theGraphCreatesTheNodeInBothLanguages() {
        XMGraphElement node = XMGraphElement.Create(XMGraphElement.XMGESTAT_MNODE_EPISODERULE);
        assertInstanceOf(XMMNodeEpisodeRule.class, node);
        assertEquals("Episode Rule", node.GetText());
        XMText.setLanguage(1);
        assertEquals("에피소드규칙", node.GetText());
        assertEquals("XMMNodeEpisodeRule", node.toString());
    }

    @Test
    void theNodeTakesOneInputAndOneOutput() {
        Node node = new Node();
        XMGraph full = graph(node);
        XMVNode other = vNode(full);
        assertEquals(-1, node.OnConnectedFrom(null, full, other));
        assertEquals(-1, node.OnConnectedTo(null, full, other));
        XMGraph empty = new XMGraph();
        empty.AddNode(node);
        assertEquals(0, node.OnConnectedFrom(null, empty, other));
        assertEquals(0, node.OnConnectedTo(null, empty, other));
    }
}
