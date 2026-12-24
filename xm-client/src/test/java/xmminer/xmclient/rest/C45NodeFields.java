package xmminer.xmclient.rest;

import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.awt.LayoutManager;
import java.awt.event.MouseEvent;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Vector;

import javax.swing.ImageIcon;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.TableModel;

import xmminer.xmclient.xmgraph.XMArc;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.XMMNodeC45;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.XMMNodeC45DLG;

// C4.5 노드·속성 창 테스트가 함께 쓰는 도우미(SPEC-20261224-rest-mnode-c45 AC-5).
// headless에서는 JDialog 생성자를 돌릴 수 없으므로, 생성자를 거치지 않고 만든 대화상자에 화면 부품을 넣고
// 생성자처럼 bind → openServer 순서로 엽니다. 노드는 제품의 Edit로 엽니다(showSettings만 덮어씁니다).
final class C45NodeFields {

    private static final Class<?> NODE = XMMNodeC45.class;
    private static final Class<?> DIALOG = XMMNodeC45DLG.class;

    private C45NodeFields() {
    }

    // 확인·창 닫기·안내를 기록하는 대화상자입니다.
    static class Dialog extends XMMNodeC45DLG {
        int disposed;
        int saveFailures;
        int tableFailures;
        int columnErrors;

        Dialog() {
            super(null, "", false);
        }

        @Override
        public void dispose() {
            disposed++;
        }

        @Override
        protected void attachContent() {
        }

        @Override
        protected void showServerFailure() {
            saveFailures++;
        }

        @Override
        protected void showColumnReadFailure() {
            tableFailures++;
        }

        @Override
        protected void showColumnSelectionError() {
            columnErrors++;
        }
    }

    // 제품 Edit를 그대로 부르는 노드입니다. script는 연 대화상자에서 사용자가 하는 일입니다.
    static class Node extends XMMNodeC45 {
        java.util.function.Consumer<Dialog> script;
        Dialog last;

        Node() {
            super(XMGraphElement.XMGESTAT_MNODE_C45);
        }

        @Override
        public XMNode GetSchema(XMGraph graph) {
            return null;
        }

        @Override
        protected boolean showSettings(javax.swing.JFrame frame) {
            last = open(this);
            if (last.isOpenRejected()) {
                script.accept(last);
                return false;
            }
            script.accept(last);
            return last.isSaved();
        }
    }

    // arc1 → 노드 → arc2(학습 결과), arc3(테스트 결과)인 그래프입니다. 프로젝트 이름은 파일 이름 prj입니다.
    static XMGraph graph(Node node, Path dir) {
        XMGraph graph = new XMGraph();
        graph.m_file = dir.resolve("prj.xmf").toFile();
        XMVNode in = vnode(1);
        XMVNode learn = vnode(2);
        XMVNode test = vnode(3);
        graph.AddNode(in);
        graph.AddNode(node);
        graph.AddNode(learn);
        graph.AddNode(test);
        arc(graph, in, node);
        arc(graph, node, learn);
        arc(graph, node, test);
        return graph;
    }

    private static XMVNode vnode(int id) {
        XMVNode v = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        set(v, XMGraphElement.class, "m_uniqueId", id);
        // 콤보는 표시 이름으로 선택 위치를 찾으므로 노드마다 다른 이름을 둡니다.
        set(v, XMNode.class, "m_name", "data" + id);
        return v;
    }

    private static void arc(XMGraph graph, XMNode from, XMNode to) {
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        set(arc, XMArc.class, "m_fromNode", from);
        set(arc, XMArc.class, "m_toNode", to);
        graph.AddArc(arc);
    }

    static Object get(Object target, Class<?> owner, String name) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static Object dialog(Dialog d, String name) {
        return get(d, DIALOG, name);
    }

    // 노드의 설정 값을 비교할 수 있게 복사합니다.
    static Map<String, Object> state(XMMNodeC45 node) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String name : new String[] {"ms_modelname", "m_bParameterSetting", "m_sProjectName", "m_sProjectPass",
            "m_bMethodSettingChaneg"}) {
            m.put(name, get(node, NODE, name));
        }
        return m;
    }

    static Dialog open(XMMNodeC45 node) {
        Dialog d = QueryNodeFields.withoutConstructor(Dialog.class);
        for (Field f : DIALOG.getDeclaredFields()) {
            Class<?> type = f.getType();
            if (Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            if (JComponent.class.isAssignableFrom(type) || type == Vector.class || type == ImageIcon.class
                    || TableModel.class.isAssignableFrom(type) || LayoutManager.class.isAssignableFrom(type)) {
                set(d, DIALOG, f.getName(), create(type));
            }
        }
        call(d, "bind", NODE, node);
        call(d, "openServer", null, null);
        return d;
    }

    private static Object create(Class<?> type) {
        try {
            Constructor<?> c = type.getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(type.getName(), e);
        }
    }

    // parameter가 null이면 인자 없는 메서드입니다.
    private static void call(Dialog d, String name, Class<?> parameter, Object argument) {
        try {
            Method m = parameter == null ? DIALOG.getDeclaredMethod(name) : DIALOG.getDeclaredMethod(name, parameter);
            m.setAccessible(true);
            if (parameter == null) {
                m.invoke(d);
            } else {
                m.invoke(d, argument);
            }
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
        call(d, "jButton_ok_mouseClicked", MouseEvent.class, null);
    }

    static void cancel(Dialog d) {
        call(d, "jButton_caccel_mouseClicked", MouseEvent.class, null);
    }

    static void text(Dialog d, String field, String value) {
        ((JTextField) dialog(d, field)).setText(value);
    }

    static void testBox(Dialog d, boolean selected) {
        ((JCheckBox) dialog(d, "jCheckBox_Test")).setSelected(selected);
    }

    static JTable table(Dialog d) {
        return (JTable) dialog(d, "jTable_Column");
    }
}
