package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.AWTKeyStroke;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.table.TableCellRenderer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ComputeCodes;
import xmminer.xmapi.RunStates;
import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.XMText;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute.ColumnComputePanel;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute.XMDNodeColumnCompute;

// SPEC-20270102-column-compute AC-6 (REQ-2, REQ-3, REQ-4, REQ-6, REQ-7)
// headless에서는 JDialog를 만들 수 없으므로 창의 내용(ColumnComputePanel)을 그대로 만들어 단추와 입력란을 움직입니다.
// 진행 창도 만들지 않고 실행 스레드만 돌립니다.
class ColumnComputeNodeTest {

    private static final int NOCHANGE = XMGraphElement.XMGESTAT_EDIT_NOCHANGE;
    private static final int CHANGED = XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE;
    private static final int SUCCESS = XMGraphElement.XMGESTAT_RUN_SUCCESS;
    private static final int ERROR = XMGraphElement.XMGESTAT_RUN_ERROR;
    private static final int NORUN = XMGraphElement.XMGESTAT_RUN_NORUN;

    private static final Map<String, String> TYPES = Map.of("ID", "INTEGER");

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

    private class Node extends XMDNodeColumnCompute {
        Consumer<ColumnComputePanel> user = panel -> { };
        int dialogs;
        int progress;

        Node() {
            super(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE);
        }

        @Override
        protected void showWarning(JFrame frame, String message, String title) {
            warnings.add(message);
        }

        @Override
        protected void showDialog(JFrame frame, ColumnComputePanel panel) {
            dialogs++;
            record(panel);
            onEdt(() -> user.accept(panel));
        }

        @Override
        protected void showProgress(JFrame frame, Thread run) {
            progress++;
            run.start();
            try {
                run.join();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }

        void follow(Thread run, JProgressBar bar, Runnable close) {
            followProgress(run, bar, close);
        }
    }

    private void record(ColumnComputePanel panel) {
        panel.notice = notices::add;
        panel.close = closed::incrementAndGet;
    }

    // 캐럿은 이벤트 스레드에서 고친 글자만 따라갑니다.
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

    private static <T extends Component> T only(Container root, Class<T> type) {
        List<T> found = all(root, type);
        assertEquals(1, found.size(), type.getSimpleName());
        return found.get(0);
    }

    private static JTextField name(ColumnComputePanel p) {
        return only(p, JTextField.class);
    }

    private static JTextArea formula(ColumnComputePanel p) {
        return only(p, JTextArea.class);
    }

    private static JButton button(ColumnComputePanel p, String text) {
        List<JButton> found = all(p, JButton.class).stream().filter(b -> text.equals(b.getText())).toList();
        assertEquals(1, found.size(), "button " + text);
        return found.get(0);
    }

    private static void fill(ColumnComputePanel p, String name, String formula) {
        name(p).setText(name);
        formula(p).setText(formula);
    }

    private static void ok(ColumnComputePanel p) {
        button(p, XMText.get("dnode.ok")).doClick();
    }

    private static void doubleClick(JTable table, int row) {
        int y = row < 0 ? table.getRowHeight() * table.getRowCount() + 5 : table.getRowHeight() * row + 2;
        table.dispatchEvent(new MouseEvent(table, MouseEvent.MOUSE_CLICKED, 0L, 0, 3, y, 2, false, MouseEvent.BUTTON1));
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
        fake.start();
    }

    private ColumnComputePanel panel(String... columns) {
        String[] types = new String[columns.length];
        java.util.Arrays.fill(types, "STRING");
        ColumnComputePanel p = new ColumnComputePanel(new RemoteDNodeColumnCompute(), columns, types, "", "");
        record(p);
        return p;
    }

    // ---- 편집 ----

    @Test
    void okSavesAndTheNextEditShowsTheSameSettings() {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            assertEquals(20, home.extract("prj", "cosmetic.csv", TYPES));
            Node node = new Node();
            XMGraph g = graph(node);
            node.SetStatRun(SUCCESS);
            node.user = p -> {
                assertEquals("", name(p).getText());
                assertEquals("", formula(p).getText());
                fill(p, "new_age", "(age*3)");
                ok(p);
            };
            assertEquals(CHANGED, node.Edit(null, g));
            assertEquals(List.of(), notices);
            assertEquals(1, closed.get());
            // 저장하면 지난 결과가 없어지므로 성공 색으로 남지 않습니다.
            assertEquals(NORUN, node.GetStatRun());

            node.user = p -> {
                assertEquals("new_age", name(p).getText());
                assertEquals("(age*3)", formula(p).getText());
                button(p, "Cancel").doClick();
            };
            assertEquals(NOCHANGE, node.Edit(null, g));
            assertEquals(2, node.dialogs);

            assertEquals(SUCCESS, node.Run(null, g));
            assertEquals(List.of(), warnings);
            assertTrue(Files.exists(home.projectDir("prj").resolve("data/arc2.data")));
        }
    }

    @Test
    void cancelSavesNothing() throws IOException {
        startFake();
        Node node = new Node();
        node.SetStatRun(SUCCESS);
        node.user = p -> {
            fill(p, "n", "1");
            button(p, "Cancel").doClick();
        };
        assertEquals(NOCHANGE, node.Edit(null, graph(node)));
        assertEquals(SUCCESS, node.GetStatRun());
        assertEquals(1, closed.get());
        assertEquals(0, fake.count(ApiPaths.CHECK_SETTINGS));
        assertEquals(0, fake.count(ApiPaths.SAVE_SETTINGS));
    }

    // 창을 닫기만 해도(X) 저장하지 않은 것입니다.
    @Test
    void closingTheWindowSavesNothing() throws IOException {
        startFake();
        Node node = new Node();
        node.user = p -> fill(p, "n", "1");
        assertEquals(NOCHANGE, node.Edit(null, graph(node)));
        assertEquals(1, node.dialogs);
        assertEquals(0, fake.count(ApiPaths.SAVE_SETTINGS));
    }

    private static List<String> codes() {
        List<String> codes = new ArrayList<>();
        for (Field f : ComputeCodes.class.getFields()) {
            if (f.getType() == String.class && !f.getName().equals("OK")) {
                codes.add(assertDoesNotThrow(() -> (String) f.get(null)));
            }
        }
        return codes;
    }

    @Test
    void aViolationIsExplainedAndNothingIsSaved() throws IOException {
        startFake();
        assertEquals(14, codes().size());
        for (int language : new int[] {0, 1}) {
            XMText.setLanguage(language);
            for (String code : codes()) {
                boolean inFormula = code.startsWith("FORMULA_");
                notices.clear();
                fake.body(ApiPaths.CHECK_SETTINGS,
                        "{\"code\":\"" + code + "\",\"position\":" + (inFormula ? 4 : -1) + "}");
                ColumnComputePanel p = panel("ID", "age");
                onEdt(() -> {
                    fill(p, "n", "1 + @ + 2");
                    ok(p);
                });
                assertEquals(1, notices.size(), code);
                assertFalse(notices.get(0).isBlank(), code);
                if (inFormula) {
                    // 화면의 위치는 1부터 셉니다.
                    assertEquals(4, formula(p).getCaretPosition(), code);
                    assertEquals(!code.equals(ComputeCodes.FORMULA_EMPTY), notices.get(0).contains("5"), code);
                }
                assertEquals(0, closed.get(), code);
                assertFalse(p.isSaved(), code);
            }
        }
        assertEquals(0, fake.count(ApiPaths.SAVE_SETTINGS));
    }

    // 수식 끝의 오류(위치가 글자 수와 같음)와 글자보다 큰 위치에서도 캐럿이 놓입니다.
    @Test
    void thePositionAtTheEndPutsTheCaretAtTheEnd() throws IOException {
        startFake();
        for (int position : new int[] {3, 99}) {
            fake.body(ApiPaths.CHECK_SETTINGS, "{\"code\":\"FORMULA_INCOMPLETE\",\"position\":" + position + "}");
            ColumnComputePanel p = panel("ID");
            onEdt(() -> {
                fill(p, "n", "1 +");
                formula(p).setCaretPosition(0);
                ok(p);
            });
            assertEquals(3, formula(p).getCaretPosition());
        }
    }

    @Test
    void aFailedSaveIsShownAndNotTreatedAsSaved() throws IOException {
        startFake();
        List<Runnable> failures = List.of(() -> fake.value(ApiPaths.SAVE_SETTINGS, 1),
                () -> fake.refuse(ApiPaths.SAVE_SETTINGS), () -> fake.refuse(ApiPaths.CHECK_SETTINGS));
        for (Runnable failure : failures) {
            failure.run();
            notices.clear();
            ColumnComputePanel p = panel("ID");
            onEdt(() -> {
                fill(p, "n", "1");
                ok(p);
            });
            assertEquals(1, notices.size());
            assertEquals(0, closed.get());
            assertFalse(p.isSaved());
        }
        assertEquals(2, fake.count(ApiPaths.SAVE_SETTINGS));
    }

    // 거절된 프록시에는 이전에 연 상태가 남아 있을 수 있으므로 창을 열지 않습니다.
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

    private static final List<String> BUTTONS = List.of("+", "-", "*", "/", "abs", "acos", "asin", "atan", "cos", "exp",
            "floor", "IEEEremainder", "log", "max", "min", "pow", "random", "rint", "round", "sin", "sqrt", "tan",
            "toDegrees", "toRadians", "(", ")", ",");

    @Test
    void theButtonsFollowTheOriginalOrderInThreeColumns() {
        ColumnComputePanel p = panel("ID");
        List<String> texts = all(p, JButton.class).stream().map(JButton::getText).toList();
        int first = texts.indexOf("+");
        assertTrue(first >= 0, texts.toString());
        assertEquals(BUTTONS, texts.subList(first, first + BUTTONS.size()));
        GridLayout grid = assertInstanceOf(GridLayout.class, button(p, "+").getParent().getLayout());
        assertEquals(3, grid.getColumns());
        assertEquals(BUTTONS.size(), button(p, "+").getParent().getComponentCount());
    }

    @Test
    void buttonsInsertAtTheCaretAndReplaceTheSelection() {
        ColumnComputePanel p = panel("ID");
        onEdt(() -> {
            formula(p).setText("12");
            formula(p).setCaretPosition(1);
            button(p, "+").doClick();
            assertEquals("1+2", formula(p).getText());
            button(p, "abs").doClick();
            assertEquals("1+abs(2", formula(p).getText());
            formula(p).select(2, 6);
            button(p, "-").doClick();
            assertEquals("1+-2", formula(p).getText());
            button(p, "Clear Formula").doClick();
            assertEquals("", formula(p).getText());
            BUTTONS.forEach(b -> {
                formula(p).setText("");
                button(p, b).doClick();
                assertEquals(Character.isLetter(b.charAt(0)) ? b + "(" : b, formula(p).getText());
            });
        });
    }

    @Test
    void theTableShowsNameTypeAndAlias() {
        ColumnComputePanel p = panel("ID", "age");
        JTable table = only(p, JTable.class);
        assertEquals(3, table.getColumnCount());
        assertEquals(List.of("age", "STRING", "C1"),
                List.of(table.getValueAt(1, 0), table.getValueAt(1, 1), table.getValueAt(1, 2)));
        assertFalse(table.isCellEditable(0, 0));
    }

    // 컬럼과 노드 이름은 CSV와 프로젝트 파일에서 옵니다. HTML로 그리면 창을 열기만 해도 img 주소로 요청이 나갑니다.
    private static final String HTML_NAME = "<html><img src='http://127.0.0.1:1/x'>";

    private static void assertLiteral(String text, JComponent shown) {
        assertEquals(text, assertInstanceOf(JLabel.class, shown).getText());
        assertNull(shown.getClientProperty(BasicHTML.propertyKey), text);
    }

    @Test
    void theTableShowsHtmlInColumnNamesAndTypesAsText() {
        ColumnComputePanel p = new ColumnComputePanel(new RemoteDNodeColumnCompute(), new String[] {HTML_NAME},
                new String[] {HTML_NAME}, HTML_NAME, HTML_NAME);
        JTable table = only(p, JTable.class);
        for (int column = 0; column < table.getColumnCount(); column++) {
            assertLiteral((String) table.getValueAt(0, column),
                    (JComponent) table.prepareRenderer(table.getCellRenderer(0, column), 0, column));
        }
        assertEquals(HTML_NAME, table.getValueAt(0, 0));
        assertEquals(HTML_NAME, table.getValueAt(0, 1));
        // 저장된 이름과 수식은 입력란에만 나옵니다. 입력란은 HTML을 그리지 않습니다.
        assertEquals(HTML_NAME, name(p).getText());
        assertEquals(HTML_NAME, formula(p).getText());
        for (JComponent c : all(p, JComponent.class)) {
            assertNull(c.getClientProperty(BasicHTML.propertyKey), c.getClass().getName());
        }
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
            for (JComponent c : all(new JOptionPane(warnings.get(0)), JComponent.class)) {
                assertNull(c.getClientProperty(BasicHTML.propertyKey), warnings.get(0));
            }
        }
    }

    private static String inserted(ColumnComputePanel p, String before, String after, int row) {
        formula(p).setText(before + after);
        formula(p).setCaretPosition(before.length());
        doubleClick(only(p, JTable.class), row);
        return formula(p).getText();
    }

    @Test
    void doubleClickInsertsTheColumnSoThatItIsReadAsThatColumn() {
        ColumnComputePanel p = panel("age", "a b", "9x", "abs", "C0", "나이_1", "a-b", "a]b", "age");
        onEdt(() -> {
            assertEquals("age", inserted(p, "", "", 0));
            assertEquals("1+age*2", inserted(p, "1+", "*2", 0));
            assertEquals("[a b]", inserted(p, "", "", 1));
            assertEquals("[9x]", inserted(p, "", "", 2));
            assertEquals("[abs]", inserted(p, "", "", 3));
            assertEquals("C0", inserted(p, "", "", 4));
            assertEquals("나이_1", inserted(p, "", "", 5));
            assertEquals("[a-b]", inserted(p, "", "", 6));
            // ]가 든 이름과 앞과 같은 이름은 이름으로 가리킬 수 없어 별칭을 씁니다.
            assertEquals("C7", inserted(p, "", "", 7));
            assertEquals("C8", inserted(p, "", "", 8));
            // 앞뒤 글자나 괄호와 붙으면 다른 이름, 상수, 함수로 읽힙니다.
            assertEquals("x[age]", inserted(p, "x", "", 0));
            assertEquals("2.[age]", inserted(p, "2.", "", 0));
            assertEquals("[age]1", inserted(p, "", "1", 0));
            assertEquals("[age] (", inserted(p, "", " (", 0));
            assertEquals("", inserted(p, "", "", -1), "a click below the rows");
        });
    }

    // 실제 서버가 삽입한 이름을 모두 컬럼으로 읽습니다.
    @Test
    void theServerAcceptsEveryInsertedColumn() throws IOException {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            Files.write(dir.resolve(XMAppHome.FILES_DIR).resolve("names.csv"),
                    List.of("age,a b,9x,abs,C0,a-b,log", "1,2,3,4,5,6,7"), StandardCharsets.UTF_8);
            home.extract("prj", "names.csv", Map.of());
            Node node = new Node();
            node.user = p -> {
                JTable table = only(p, JTable.class);
                assertEquals(7, table.getRowCount());
                name(p).setText("sum");
                for (int row = 0; row < 7; row++) {
                    doubleClick(table, row);
                    if (row < 6) {
                        button(p, "+").doClick();
                    }
                }
                ok(p);
            };
            XMGraph g = graph(node);
            assertEquals(CHANGED, node.Edit(null, g), notices.toString());
            assertEquals(SUCCESS, node.Run(null, g));
            assertTrue(new String(assertDoesNotThrow(
                    () -> Files.readAllBytes(home.projectDir("prj").resolve("data/arc2.data"))),
                    StandardCharsets.ISO_8859_1).contains("28.0"), "1+2+3+4+5+6+7");
        }
    }

    @Test
    void lineBreaksAndTabsDoNotEnterTheFormula() {
        ColumnComputePanel p = panel("ID");
        onEdt(() -> {
            JTextArea area = formula(p);
            area.setText("a\r\n+\tb");
            assertEquals("a + b", area.getText());
            area.setText("ab");
            area.setCaretPosition(1);
            for (String typed : List.of("insert-break", "insert-tab")) {
                area.getActionMap().get(typed).actionPerformed(new ActionEvent(area, 0, ""));
                assertEquals("ab", area.getText(), typed);
            }
            area.replaceSelection("1\n\n2");
            assertEquals("a1 2b", area.getText());
        });
        // Tab은 다음 입력란으로 옮겨 갑니다.
        assertTrue(formula(p).getFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS)
                .contains(AWTKeyStroke.getAWTKeyStroke(KeyEvent.VK_TAB, 0)));
    }

    @Test
    void anInputWithoutColumnsDoesNotBreakTheTable() {
        ColumnComputePanel p = panel();
        JTable table = only(p, JTable.class);
        assertEquals(0, table.getRowCount());
        assertEquals(3, table.getColumnCount());
        assertDoesNotThrow(() -> table.getColumnClass(0));
        onEdt(() -> doubleClick(table, 0));
        assertEquals("", formula(p).getText());
    }

    // ---- 배치 ----

    private static void layout(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container container) {
                layout(container);
            }
        }
    }

    private static void layout(ColumnComputePanel p, Dimension size) {
        p.setSize(size);
        // 스크롤 영역은 안쪽 크기가 정해진 뒤 한 번 더 맞춥니다.
        layout(p);
        layout(p);
    }

    private static List<String> clipped(ColumnComputePanel p) {
        List<JComponent> texts = new ArrayList<>(all(p, JLabel.class));
        texts.addAll(all(p, JButton.class));
        List<String> out = new ArrayList<>();
        for (JComponent c : texts) {
            String text = c instanceof JLabel l ? l.getText() : ((JButton) c).getText();
            Dimension need = c.getPreferredSize();
            // 글자가 없는 단추는 스크롤 막대의 화살표입니다.
            if (text != null && !text.isEmpty() && (c.getWidth() < need.width || c.getHeight() < need.height)) {
                out.add(text + " " + c.getSize() + " < " + need);
            }
        }
        JTable table = only(p, JTable.class);
        for (int i = 0; i < table.getColumnCount(); i++) {
            TableCellRenderer r = table.getTableHeader().getDefaultRenderer();
            int need = r.getTableCellRendererComponent(table, table.getColumnName(i), false, false, -1, i)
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
            ColumnComputePanel p = panel("ID", "age");
            onEdt(() -> {
                Dimension size = p.getPreferredSize();
                layout(p, size);
                assertEquals(List.of(), clipped(p));
                JTable table = only(p, JTable.class);
                int tableWidth = table.getParent().getWidth();
                int tableHeight = table.getParent().getHeight();
                int formulaWidth = formula(p).getParent().getWidth();
                assertTrue(tableHeight > table.getRowHeight() * 5, "rows " + tableHeight);
                layout(p, new Dimension(size.width + 200, size.height + 150));
                assertEquals(List.of(), clipped(p));
                assertEquals(tableWidth + 200, table.getParent().getWidth());
                assertEquals(tableHeight + 150, table.getParent().getHeight());
                assertEquals(formulaWidth + 200, formula(p).getParent().getWidth());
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

        fake.run(RunStates.DONE, 1);
        assertEquals(ERROR, run(new Node()));
        List<String> failed = List.copyOf(warnings);
        assertEquals(1, failed.size());

        fake.run(RunStates.FAILED, RunStates.FAILED_RESULT);
        assertEquals(ERROR, run(new Node()));
        assertEquals(failed, warnings);

        fake.refuse(ApiPaths.RUN);
        assertEquals(ERROR, run(new Node()));
        assertEquals(failed, warnings);
    }

    @Test
    void changedInputColumnsTellTheUserToOpenProperties() throws IOException {
        startFake();
        fake.run(RunStates.DONE, 2);
        assertEquals(ERROR, run(new Node()));
        List<String> during = List.copyOf(warnings);
        assertEquals(1, during.size());
        assertTrue(during.get(0).contains("Properties"), during.toString());

        fake.value(ApiPaths.FILE_STATUS, 2);
        Node node = new Node();
        assertEquals(ERROR, run(node));
        assertEquals(during, warnings);
        assertEquals(0, node.progress);
        assertEquals(1, fake.count(ApiPaths.RUN));
    }

    @Test
    void aStoppedRunIsNotAnError() throws IOException {
        startFake();
        fake.run(RunStates.DONE, 3);
        Node node = new Node();
        fake.beforeRunReply = node::StopRunning;
        assertEquals(NORUN, run(node));
        assertEquals(List.of(), warnings);
    }

    // 중지가 늦어 결과를 다 쓴 실행은 성공입니다.
    @Test
    void aStopThatCameTooLateIsSuccess() throws IOException {
        startFake();
        Node node = new Node();
        fake.beforeRunReply = node::StopRunning;
        assertEquals(SUCCESS, run(node));
    }

    @Test
    void aNodeThatIsNotReadyIsNotRun() throws IOException {
        startFake();
        fake.value(ApiPaths.FILE_STATUS, 1);
        assertEquals(ERROR, run(new Node()));
        assertEquals(1, warnings.size());
        fake.refuse(ApiPaths.FILE_STATUS);
        assertEquals(ERROR, run(new Node()));
        assertEquals(1, warnings.size());
        assertEquals(0, fake.count(ApiPaths.RUN));
        XmRemote.shutdown();
        assertEquals(ERROR, run(new Node()));
    }

    // 진행 창을 X로 닫으면 실행이 끝나기 전에 돌아옵니다. 샘플링처럼 안내 없이 "실행 안 함"입니다.
    @Test
    void closingTheProgressWindowLeavesTheNodeNotRun() throws Exception {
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
        int result = run(node);
        release.countDown();
        assertNotNull(started[0]);
        started[0].join(10_000);
        assertEquals(NORUN, result);
        assertEquals(List.of(), warnings);
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    // 빈 입력은 최댓값이 0입니다. 진행 값을 못 읽어도 실행이 끝나면 창을 닫습니다.
    @Test
    void theProgressWindowClosesForAnEmptyInput() throws Exception {
        startFake();
        fake.value(ApiPaths.PB_MAX, 0);
        fake.value(ApiPaths.PB_VALUE, 0);
        Node node = new Node();
        assertEquals(SUCCESS, run(node));
        for (Runnable state : List.<Runnable>of(() -> { }, () -> fake.refuse(ApiPaths.PB_VALUE))) {
            state.run();
            CountDownLatch release = new CountDownLatch(1);
            Thread running = new Thread(() -> await(release));
            running.start();
            JProgressBar bar = new JProgressBar();
            bar.setStringPainted(true);
            CountDownLatch closedWindow = new CountDownLatch(1);
            Thread follower = new Thread(() -> node.follow(running, bar, closedWindow::countDown));
            follower.start();
            assertFalse(closedWindow.await(300, TimeUnit.MILLISECONDS), "open while running");
            release.countDown();
            assertTrue(closedWindow.await(10, TimeUnit.SECONDS), "closed after the run");
            assertEquals("0%", bar.getString());
        }
    }

    // 실제 서버로 입력 0행과 바뀐 입력을 봅니다.
    @Test
    void anEmptyInputSucceedsAndAChangedInputFailsOnTheRealServer() throws IOException {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            Path source = dir.resolve(XMAppHome.FILES_DIR).resolve("rows.csv");
            Files.write(source, List.of("a,b"), StandardCharsets.UTF_8);
            assertEquals(0, home.extract("prj", "rows.csv", Map.of()));
            Node node = new Node();
            node.user = p -> {
                fill(p, "n", "a*2");
                ok(p);
            };
            XMGraph g = graph(node);
            assertEquals(CHANGED, node.Edit(null, g), notices + " " + warnings);
            Assertions.assertTimeoutPreemptively(Duration.ofSeconds(30),
                    () -> assertEquals(SUCCESS, node.Run(null, g)));

            Files.write(source, List.of("a,c", "1,2"), StandardCharsets.UTF_8);
            assertEquals(1, home.extract("prj", "rows.csv", Map.of()));
            assertEquals(ERROR, node.Run(null, g));
            assertTrue(warnings.get(0).contains("Properties"), warnings.toString());
        }
    }

    // ---- 노드 ----

    @Test
    void theGraphCreatesTheNodeInBothLanguages() {
        XMGraphElement node = XMGraphElement.Create(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE);
        assertInstanceOf(XMDNodeColumnCompute.class, node);
        assertEquals("Column Compute", node.GetText());
        XMText.setLanguage(1);
        assertEquals("컬럼 생성", node.GetText());
        assertEquals("XMDNodeColumnCompute", node.toString());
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
