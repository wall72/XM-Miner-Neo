package xmminer.xmclient.rest;

import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.stream.Stream;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.TableModel;

import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralDialog;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork;

// 신경망 노드·대화상자 테스트가 함께 쓰는 도우미(SPEC-20261224-rest-mnode-neural AC-5, AC-6).
// headless에서는 JDialog 생성자를 돌릴 수 없으므로, 생성자를 거치지 않고 만든 대화상자에 화면 부품을 넣고
// 생성자처럼 bind → 콤보 채우기(jbInit 몫) → openServer 순서로 엽니다.
final class NeuralNodeFields {

    private static final Class<?> NODE = XMMNodeNeuralNetwork.class;
    private static final Class<?> DIALOG = XMMNodeNeuralDialog.class;

    private NeuralNodeFields() {
    }

    // 확인·창 닫기·안내를 기록하는 대화상자입니다.
    static class Dialog extends XMMNodeNeuralDialog {
        int disposed;
        int failures;
        List<String> inputErrors;

        Dialog() {
            super(null, "", false);
        }

        @Override
        public void dispose() {
            disposed++;
        }

        @Override
        protected void showServerFailure() {
            failures++;
        }

        @Override
        protected void showInputError(String message) {
            inputErrors.add(message);
        }
    }

    // prj의 arc1을 읽고 arc2에 쓰는 노드입니다. 값은 XMMNodeNeuralNetwork.Edit가 대화상자 앞에서 두는 것과 같습니다.
    static XMMNodeNeuralNetwork node(String userPath) {
        return bindArcs(new XMMNodeNeuralNetwork(XMGraphElement.XMGESTAT_MNODE_NEURALNETWORK), userPath);
    }

    static <T extends XMMNodeNeuralNetwork> T bindArcs(T node, String userPath) {
        node.ProjectName = "prj";
        node.MetaFileName = "arc1";
        node.m_Projectpath = userPath;
        node.next_node = "arc2";
        set(node, NODE, "m_InArcList", new String[] {"in"});
        set(node, NODE, "m_InArcName", new String[] {"arc1"});
        set(node, NODE, "m_OutArcList", new String[] {"out"});
        set(node, NODE, "m_OutArcName", new String[] {"arc2"});
        set(node, NODE, "m_sMNodeNeuralNetwork", new RemoteMNodeNeuralNetwork());
        return node;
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

    static Object node(XMMNodeNeuralNetwork node, String name) {
        return get(node, NODE, name);
    }

    static Object dialog(Dialog d, String name) {
        return get(d, DIALOG, name);
    }

    // 노드의 설정 값과 실행 상태를 그대로 비교할 수 있게 복사합니다.
    static Map<String, Object> state(XMMNodeNeuralNetwork node) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String name : new String[] {"ms_networkname", "MethodLearn", "MethodTest", "m_sSelectedLearnData",
            "m_sSelectedLearnOutput", "m_ErrorCriteria", "m_EndingEpoch", "m_LearningRate", "m_MomentumRate",
            "m_HiddenLayerNum", "ParameterFileName", "bEdit", "bSaved"}) {
            m.put(name, node(node, name));
        }
        m.put("m_HiddenNode", List.of((String[]) node(node, "m_HiddenNode")));
        for (String name : new String[] {"InputColumnList", "OutputColumnList", "InputColumnType",
            "OutputColumnType", "InputTransMethod", "OutputTransMethod"}) {
            m.put(name, new ArrayList<>((Vector<?>) node(node, name)));
        }
        return m;
    }

    static Dialog open(XMMNodeNeuralNetwork node) {
        Dialog d = QueryNodeFields.withoutConstructor(Dialog.class);
        d.inputErrors = new ArrayList<>();
        for (Field f : DIALOG.getDeclaredFields()) {
            Class<?> type = f.getType();
            boolean component = JComponent.class.isAssignableFrom(type) && type != javax.swing.JLabel.class;
            if (component || type == Vector.class || TableModel.class.isAssignableFrom(type)) {
                set(d, DIALOG, f.getName(), create(type));
            }
        }
        set(d, DIALOG, "m_HiddenNode", new String[3]);
        call(d, "bind", NODE, node);
        for (String box : new String[] {"jComboBox_LearnInput", "jComboBox_TestInput"}) {
            combo(d, box, (String[]) node(node, "m_InArcList"));
        }
        for (String box : new String[] {"jComboBox_LearnOutput", "jComboBox_TestOutput"}) {
            combo(d, box, (String[]) node(node, "m_OutArcList"));
        }
        combo(d, "jComboBox_HiddenLayerNum", "1", "2", "3");
        call(d, "openServer", null, null);
        return d;
    }

    @SuppressWarnings("unchecked")
    private static void combo(Dialog d, String name, String... items) {
        for (String item : items) {
            ((JComboBox<Object>) dialog(d, name)).addItem(item);
        }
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
        call(d, "jButton1_actionPerformed", ActionEvent.class, null);
    }

    static void cancel(Dialog d) {
        call(d, "jButton2_actionPerformed", ActionEvent.class, null);
    }

    // 은닉 노드 수 칸에 값을 넣고 포커스를 옮깁니다.
    static void typeHiddenNodes(Dialog d, String value) {
        ((JTextField) dialog(d, "jTextField_HiddenNodeNum")).setText(value);
        call(d, "jTextField_HiddenNodeNum_focusLost", FocusEvent.class, null);
    }

    static JTable table(Dialog d) {
        return (JTable) dialog(d, "jTable1");
    }

    static void text(Dialog d, String field, String value) {
        ((JTextField) dialog(d, field)).setText(value);
    }

    // 폴더의 모든 파일 내용입니다.
    static Map<String, byte[]> snapshot(Path dir) {
        Map<String, byte[]> m = new LinkedHashMap<>();
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path f : (Iterable<Path>) s.filter(Files::isRegularFile).sorted()::iterator) {
                m.put(dir.relativize(f).toString(), Files.readAllBytes(f));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return m;
    }
}
