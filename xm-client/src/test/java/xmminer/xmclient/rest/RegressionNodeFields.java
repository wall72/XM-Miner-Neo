package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.awt.event.ActionEvent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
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
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.table.TableModel;

import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.xmgraph.XMArc;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMDialogEditMNodeRegression;
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMDialogMNodeRegression;
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMMNodeRegression;
import xmminer.xmclient.xmlib.XMCORBATable;

// 회귀 노드·속성 창 테스트가 함께 쓰는 도우미(SPEC-20261224-rest-mnode-regression AC-3, AC-4).
// headless에서는 JDialog 생성자를 돌릴 수 없으므로, 생성자를 거치지 않고 만든 창에 화면 부품을 넣습니다.
final class RegressionNodeFields {

    private static final Class<?> DIALOG = XMDialogEditMNodeRegression.class;
    private static final Class<?> PROGRESS = XMDialogMNodeRegression.class;

    // x, w, y는 숫자 열, s는 문자 열입니다. y = x + 1이고 w는 상수라서 절편과 함께 쓰면 특이행렬입니다.
    static final String CSV = "x,w,y,s\n1,5,2,a\n2,5,3,b\n3,5,4,c\n4,5,5,d\n";
    static final Map<String, String> TYPES = Map.of("x", "REAL", "w", "REAL", "y", "REAL", "s", "STRING");

    private RegressionNodeFields() {
    }

    // csv를 prj의 arc1로 추출합니다.
    static void extract(TestHome home, Path dir, String csv, Map<String, String> types) {
        try {
            Files.writeString(dir.resolve(XMAppHome.FILES_DIR).resolve("reg.csv"), csv, StandardCharsets.US_ASCII);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertTrue(home.extract("prj", "reg.csv", types) > 0);
        // 추출 도우미가 넘긴 형은 메타에 남지 않으므로, 속성 창이 숫자 열을 고를 수 있게 메타를 고칩니다.
        Path meta = home.projectDir("prj").resolve("meta/arc1.meta");
        try {
            String text = Files.readString(meta, StandardCharsets.UTF_8);
            for (Map.Entry<String, String> type : types.entrySet()) {
                text = text.replace("[" + type.getKey() + "]STRING^", "[" + type.getKey() + "]" + type.getValue() + "^");
            }
            Files.writeString(meta, text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static class Progress extends XMDialogMNodeRegression {
        CountDownLatch disposed;
        AtomicInteger disposals;
        volatile boolean disposedOnEventThread;

        Progress() {
            super(null, null);
        }

        @Override
        public void dispose() {
            disposedOnEventThread = SwingUtilities.isEventDispatchThread();
            disposals.incrementAndGet();
            disposed.countDown();
        }
    }

    static Progress progress() {
        Progress p = QueryNodeFields.withoutConstructor(Progress.class);
        p.disposed = new CountDownLatch(1);
        p.disposals = new AtomicInteger();
        set(p, PROGRESS, "progressBarMain", new JProgressBar());
        set(p, PROGRESS, "labelDescription", new JLabel());
        return p;
    }

    // 확인·창 닫기·안내를 기록하는 속성 창입니다.
    static class Dialog extends XMDialogEditMNodeRegression {
        int disposed;
        int serverFailures;
        List<String> inputErrors;

        Dialog() throws Exception {
            super(null, "", null, null, false);
        }

        @Override
        public void dispose() {
            disposed++;
        }

        @Override
        protected void showInputError(String message) {
            inputErrors.add(message);
        }

        @Override
        protected void showServerFailure() {
            serverFailures++;
        }
    }

    // 제품 Edit·Run을 그대로 부르는 노드입니다. 창만 대역으로 바꿉니다.
    static class Node extends XMMNodeRegression {
        java.util.function.Consumer<Dialog> script;
        Dialog last;
        final List<String> notices = new ArrayList<>();
        // 진행 창을 띄운 동안 사용자가 하는 일입니다. userCloses면 창을 X로 닫은 것처럼 바로 돌아옵니다.
        Runnable whileShown = () -> { };
        boolean userCloses;
        Progress dialog;

        Node() {
            super(XMGraphElement.XMGESTAT_MNODE_REGRESSION);
        }

        @Override
        public XMNode GetSchema(XMGraph graph) {
            return null;
        }

        @Override
        protected void showSettings(JFrame frame, XMGraph graph) throws Exception {
            last = open(this, graph);
            script.accept(last);
        }

        @Override
        protected void showNotice(JFrame frame, String message) {
            notices.add(message);
        }

        @Override
        protected JDialog openProgressDialog(JFrame frame) {
            dialog = progress();
            return dialog;
        }

        @Override
        protected void showProgressDialog(JDialog d) {
            whileShown.run();
            if (userCloses) {
                return;
            }
            try {
                assertTrue(dialog.disposed.await(20, TimeUnit.SECONDS), "the progress window was not closed");
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    // arc1 → 노드 → arc2인 그래프입니다. 프로젝트 이름은 파일 이름 prj입니다.
    static XMGraph graph(XMMNodeRegression node, Path dir) {
        XMGraph graph = new XMGraph();
        graph.m_file = dir.resolve("prj.xmf").toFile();
        XMVNode in = vnode(1);
        XMVNode out = vnode(2);
        graph.AddNode(in);
        graph.AddNode(node);
        graph.AddNode(out);
        arc(graph, in, node);
        arc(graph, node, out);
        return graph;
    }

    private static XMVNode vnode(int id) {
        XMVNode v = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        set(v, XMGraphElement.class, "m_uniqueId", id);
        return v;
    }

    static void arc(XMGraph graph, XMNode from, XMNode to) {
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        set(arc, XMArc.class, "m_fromNode", from);
        set(arc, XMArc.class, "m_toNode", to);
        graph.AddArc(arc);
    }

    static Dialog open(XMMNodeRegression node, XMGraph graph) throws Exception {
        Dialog d = QueryNodeFields.withoutConstructor(Dialog.class);
        d.inputErrors = new ArrayList<>();
        String[] selection = {"<NONE>", "Y", "X"};
        set(d, DIALOG, "m_node", node);
        set(d, DIALOG, "m_projectPath", graph.GetDirectory());
        set(d, DIALOG, "m_projectName", graph.GetProjectName());
        set(d, DIALOG, "m_metaFilename", "arc1");
        set(d, DIALOG, "m_variableSelection", selection);
        XMCORBATable table = new XMCORBATable(graph.GetDirectory(), graph.GetProjectName(), "arc1",
                node.GetUniqueId());
        Constructor<?> model = Class
                .forName("xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMEditRegressionTableModel")
                .getDeclaredConstructor(XMMNodeRegression.class, XMCORBATable.class, String[].class);
        model.setAccessible(true);
        set(d, DIALOG, "m_editRegressionTableModel", model.newInstance(node, table, selection));
        table.Finalize();
        JCheckBox intercept = new JCheckBox();
        intercept.setSelected(node.m_bIntercept);
        set(d, DIALOG, "checkBoxEditMNodeRegressionBasicCenterIntercept", intercept);
        return d;
    }

    private static Object field(Dialog d, String name) {
        try {
            Field f = DIALOG.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(d);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // 열 순서대로 "Y", "X", "<NONE>"을 고릅니다. 열 수가 다르면 실패입니다.
    static void select(Dialog d, String... choices) {
        TableModel table = (TableModel) field(d, "m_editRegressionTableModel");
        assertEquals(table.getRowCount(), choices.length);
        // Y를 고르면 모델이 다른 Y를 X로 바꾸므로 Y를 먼저 둡니다.
        for (int i = 0; i < choices.length; i++) {
            if (choices[i].equals("Y")) {
                table.setValueAt("Y", i, 2);
            }
        }
        for (int i = 0; i < choices.length; i++) {
            if (!choices[i].equals("Y")) {
                table.setValueAt(choices[i], i, 2);
            }
        }
    }

    static void intercept(Dialog d, boolean selected) {
        ((JCheckBox) field(d, "checkBoxEditMNodeRegressionBasicCenterIntercept")).setSelected(selected);
    }

    private static void press(Dialog d, String name) {
        try {
            Method m = DIALOG.getDeclaredMethod(name, ActionEvent.class);
            m.setAccessible(true);
            m.invoke(d, (Object) null);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) {
                throw r;
            }
            throw new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void ok(Dialog d) {
        press(d, "buttonEditMNodeRegressionBasicOK_actionPerformed");
    }

    static void cancel(Dialog d) {
        press(d, "buttonEditMNodeRegressionBasicCancel_actionPerformed");
    }

    // 노드의 설정 값을 비교할 수 있게 복사합니다.
    static Map<String, Object> state(XMMNodeRegression node) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("m_y", node.m_y);
        m.put("m_x", node.m_x == null ? null : List.of(node.m_x));
        m.put("m_bIntercept", node.m_bIntercept);
        return m;
    }
}
