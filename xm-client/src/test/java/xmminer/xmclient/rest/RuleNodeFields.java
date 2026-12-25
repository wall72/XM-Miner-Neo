package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPopupMenu;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.TableModel;

import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.xmgraph.XMDialogGraphElement;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeassociationrule.assoInputDialog;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodesequencerule.XMMNodeSequenceRule;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodesequencerule.seqInputDialog;
import xmminer.xmclient.xmlib.XMTableModel;

// 연관·순차 규칙 노드와 속성 창 테스트가 함께 쓰는 도우미(SPEC-20261225-rest-mnode-rules AC-3~AC-5).
// headless에서는 JDialog 생성자를 돌릴 수 없으므로, 생성자를 거치지 않고 만든 창에 화면 부품을 넣습니다.
final class RuleNodeFields {

    private RuleNodeFields() {
    }

    // 진행 창 대역입니다. 닫은 횟수를 셉니다.
    static class Progress extends XMDialogGraphElement {
        CountDownLatch disposed;

        Progress() {
            super(null, null, "", false);
        }

        @Override
        public void dispose() {
            disposed.countDown();
        }
    }

    static Progress progress() {
        Progress p = QueryNodeFields.withoutConstructor(Progress.class);
        p.disposed = new CountDownLatch(1);
        p.jProgressBar1 = new JProgressBar();
        return p;
    }

    // 노드가 부르는 창을 기록하는 대역의 상태입니다.
    static final class Screen {
        final List<String> notices = new ArrayList<>();
        final List<String> inputErrors = new ArrayList<>();
        int serverFailures;
        int disposals;
        // 속성 창에서 사용자가 하는 일입니다. 아무것도 하지 않으면 창을 X로 닫은 것과 같습니다.
        Consumer<Object> script = dialog -> { };
        // 진행 창을 띄운 동안 사용자가 하는 일입니다. userCloses면 창을 X로 닫은 것처럼 바로 돌아옵니다.
        Runnable whileShown = () -> { };
        boolean userCloses;
        Progress progress;
        XMTableModel rules;

        JDialog openProgress() {
            progress = progress();
            return progress;
        }

        void showProgress() {
            whileShown.run();
            if (userCloses) {
                return;
            }
            try {
                assertTrue(progress.disposed.await(20, TimeUnit.SECONDS), "the progress window was not closed");
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    static class AssoDialog extends assoInputDialog {
        Screen screen;

        AssoDialog() {
            super(null, "", false);
        }

        void open(XMMNodeAssociationRule node, String project, String path, String meta) throws Exception {
            load(node, project, path, meta);
        }

        @Override
        public void dispose() {
            screen.disposals++;
        }

        @Override
        protected void showInputError(String message) {
            screen.inputErrors.add(message);
        }

        @Override
        protected void showServerFailure() {
            screen.serverFailures++;
        }
    }

    static class SeqDialog extends seqInputDialog {
        Screen screen;

        SeqDialog() {
            super(null, "", false);
        }

        void open(XMMNodeSequenceRule node, String project, String path, String meta) throws Exception {
            load(node, project, path, meta);
        }

        @Override
        public void dispose() {
            screen.disposals++;
        }

        @Override
        protected void showInputError(String message) {
            screen.inputErrors.add(message);
        }

        @Override
        protected void showServerFailure() {
            screen.serverFailures++;
        }
    }

    // 제품 Edit·Run·팝업을 그대로 부르는 노드입니다. 창만 대역으로 바꿉니다.
    static class AssoNode extends XMMNodeAssociationRule {
        final Screen screen = new Screen();

        AssoNode() {
            super(XMGraphElement.XMGESTAT_MNODE_ASSOCIATIONRULE);
        }

        @Override
        public XMNode GetSchema(XMGraph graph) {
            return null;
        }

        @Override
        protected void showSettings(JFrame frame, String project, String path, String meta) throws Exception {
            AssoDialog d = blank(AssoDialog.class);
            d.screen = screen;
            d.open(this, project, path, meta);
            screen.script.accept(d);
        }

        @Override
        protected void showNotice(JFrame frame, String message) {
            screen.notices.add(message);
        }

        @Override
        protected JDialog openProgressDialog(JFrame frame) {
            return screen.openProgress();
        }

        @Override
        protected void showProgressDialog(JDialog d) {
            screen.showProgress();
        }

        @Override
        protected void showRuleDialog(JFrame frame, XMTableModel model) {
            screen.rules = model;
        }
    }

    static class SeqNode extends XMMNodeSequenceRule {
        final Screen screen = new Screen();

        SeqNode() {
            super(XMGraphElement.XMGESTAT_MNODE_SEQUENCERULE);
        }

        @Override
        public XMNode GetSchema(XMGraph graph) {
            return null;
        }

        @Override
        protected void showSettings(JFrame frame, String project, String path, String meta) throws Exception {
            SeqDialog d = blank(SeqDialog.class);
            d.screen = screen;
            d.open(this, project, path, meta);
            screen.script.accept(d);
        }

        @Override
        protected void showNotice(JFrame frame, String message) {
            screen.notices.add(message);
        }

        @Override
        protected JDialog openProgressDialog(JFrame frame) {
            return screen.openProgress();
        }

        @Override
        protected void showProgressDialog(JDialog d) {
            screen.showProgress();
        }

        @Override
        protected void showRuleDialog(JFrame frame, XMTableModel model) {
            screen.rules = model;
        }
    }

    // 생성자를 거치지 않으면 필드 초기화도 돌지 않으므로, 화면 부품과 표 모델 필드를 새로 넣습니다.
    private static <T> T blank(Class<T> type) throws Exception {
        T d = QueryNodeFields.withoutConstructor(type);
        for (Field f : type.getSuperclass().getDeclaredFields()) {
            f.setAccessible(true);
            Class<?> t = f.getType();
            if (t == JTextField.class) {
                f.set(d, new JTextField());
            } else if (t == JLabel.class) {
                f.set(d, new JLabel());
            } else if (t == JButton.class) {
                f.set(d, new JButton());
            } else if (t == JRadioButton.class) {
                f.set(d, new JRadioButton());
            } else if (t == JTable.class) {
                f.set(d, new JTable());
            } else if (t == JComboBox.class) {
                JComboBox<String> box = new JComboBox<>();
                box.addItem("개");
                box.addItem("%");
                f.set(d, box);
            } else if (f.getName().equals("seqModel")) {
                var c = t.getDeclaredConstructor();
                c.setAccessible(true);
                f.set(d, c.newInstance());
            }
        }
        return d;
    }

    static Object get(Object target, String name) {
        try {
            return field(target.getClass(), name).get(target);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static void set(Object target, String name, Object value) {
        try {
            field(target.getClass(), name).set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field field(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                // 부모에서 찾습니다.
            }
        }
        throw new IllegalStateException("no field " + name);
    }

    static void text(Object dialog, String name, String value) {
        ((JTextField) get(dialog, name)).setText(value);
    }

    static String text(Object dialog, String name) {
        return ((JTextField) get(dialog, name)).getText();
    }

    private static void press(Object dialog, String handler) {
        try {
            Method m = dialog.getClass().getSuperclass()
                    .getDeclaredMethod(handler, java.awt.event.ActionEvent.class);
            m.setAccessible(true);
            m.invoke(dialog, (Object) null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e.getCause() == null ? e : e.getCause());
        }
    }

    static void ok(Object dialog) {
        press(dialog, "jButton1_actionPerformed");
    }

    static void cancel(Object dialog) {
        press(dialog, "jButton2_actionPerformed");
    }

    // 행 단위 연관: 고객·품목 열을 고릅니다(DB_TYPE 2).
    static void chooseTransactions(Object dialog, String id, String target) {
        press(dialog, "jRadioButton2_actionPerformed");
        chooseField(dialog, "jButton6_actionPerformed", 2, id);
        chooseField(dialog, "jButton7_actionPerformed", 2, target);
    }

    // 열 단위 연관: 주어진 열만 체크합니다(DB_TYPE 1).
    static void chooseColumns(Object dialog, String... names) {
        press(dialog, "jRadioButton1_actionPerformed");
        TableModel model = (TableModel) get(dialog, "assoModel");
        List<String> wanted = List.of(names);
        for (int i = 0; i < model.getRowCount(); i++) {
            model.setValueAt(wanted.contains((String) model.getValueAt(i, 2)), i, 1);
        }
    }

    static void chooseSequence(Object dialog, String customer, String item, String time) {
        chooseField(dialog, "jButton6_actionPerformed", 1, customer);
        chooseField(dialog, "jButton7_actionPerformed", 1, item);
        chooseField(dialog, "jButton8_actionPerformed", 1, time);
    }

    private static void chooseField(Object dialog, String handler, int nameColumn, String name) {
        JTable table = (JTable) get(dialog, "jTable1");
        for (int i = 0; i < table.getRowCount(); i++) {
            if (name.equals(table.getValueAt(i, nameColumn))) {
                table.setRowSelectionInterval(i, i);
                press(dialog, handler);
                return;
            }
        }
        throw new AssertionError("no column " + name);
    }

    static void support(Object dialog, int type, String value) {
        ((JComboBox<?>) get(dialog, "jComboBox1")).setSelectedIndex(type);
        text(dialog, "jTextField2", value);
    }

    // 노드의 설정 값을 비교할 수 있게 복사합니다.
    static Map<String, Object> state(XMNode node) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String name : new String[] {"bEdit", "bSaved", "ParameterFileName", "model", "transNumber", "min_sup",
            "min_conf", "min_sup_type", "dbType", "selAttributes", "transIDFld", "targetFld", "timeFld",
            "ProjectName", "ProjectPath", "MetaFileName"}) {
            try {
                m.put(name, get(node, name));
            } catch (IllegalStateException e) {
                // 다른 종류의 노드에만 있는 필드입니다.
            }
        }
        return m;
    }

    // arc1 → 노드 → arc2인 그래프입니다. 프로젝트 이름은 파일 이름 prj입니다.
    static XMGraph graph(XMNode node, Path dir) {
        XMGraph graph = new XMGraph();
        graph.m_file = dir.resolve("prj.xmf").toFile();
        XMVNode in = vnode(1);
        XMVNode out = vnode(2);
        graph.AddNode(in);
        graph.AddNode(node);
        graph.AddNode(out);
        RegressionNodeFields.arc(graph, in, node);
        RegressionNodeFields.arc(graph, node, out);
        return graph;
    }

    private static XMVNode vnode(int id) {
        XMVNode v = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        QueryNodeFields.set(v, XMGraphElement.class, "m_uniqueId", id);
        return v;
    }

    // 설정을 마친 노드로 만듭니다(서버를 부르지 않는 가짜 서버 테스트용).
    static void configured(XMNode node, String kind) {
        set(node, "bEdit", true);
        set(node, "ProjectName", "prj");
        set(node, "model", "model01");
        set(node, "ParameterFileName", "model01" + kind + "_par");
    }

    // 팝업의 메뉴 글자입니다. 빈 항목은 ""로 나옵니다.
    static List<String> menu(JPopupMenu popup) {
        List<String> items = new ArrayList<>();
        for (java.awt.Component c : popup.getComponents()) {
            if (c instanceof javax.swing.JMenuItem item) {
                items.add(item.getText());
            }
        }
        return items;
    }

    static final List<String> PLAIN_MENU = List.of("Properties", "Rename", "Run alone", "Run to here");
    static final List<String> RULE_MENU =
            List.of("Properties", "Rename", "Run alone", "Run to here", "Show Rule");

    static void showRule(JPopupMenu popup) {
        for (java.awt.Component c : popup.getComponents()) {
            if (c instanceof javax.swing.JMenuItem item && "Show Rule".equals(item.getText())) {
                item.getActionListeners()[0].actionPerformed(null);
                return;
            }
        }
        throw new AssertionError("no Show Rule item");
    }

    // 샘플을 prj의 arc1로 추출합니다.
    static void extractAssociation(TestHome home) {
        assertTrue(home.extract("prj", "asso.csv", Map.of("TID", "INTEGER")) > 0);
    }

    static void extractSequence(TestHome home) {
        assertTrue(home.extract("prj", "sequence.csv", Map.of("date", "DATE"), "yyyy-MM-dd HH:mm") > 0);
    }

    // 한 고객이 서로 다른 날 서로 다른 품목 8개를 산 표입니다. 지지도 1건이면 순차 길이가 7을 넘어갑니다. 품목 순서는
    // 서버 RuleNodeTestBase.LONG_ITEMS와 같습니다: 레거시 거래 표에서 품목 번호가 차례로 커지는 순서입니다.
    static void extractLongSequence(TestHome home, Path dir) {
        String[] items = {"i7", "i6", "i5", "i1", "i3", "i2", "i4", "i8"};
        StringBuilder csv = new StringBuilder("date,cid,pid\n");
        for (int i = 0; i < items.length; i++) {
            csv.append("2000-01-0").append(i + 1).append(" 10:00,Kim,").append(items[i]).append('\n');
        }
        try {
            Files.writeString(dir.resolve(XMAppHome.FILES_DIR).resolve("long.csv"), csv, StandardCharsets.US_ASCII);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertEquals(8, home.extract("prj", "long.csv", Map.of("date", "DATE"), "yyyy-MM-dd HH:mm"));
    }
}
