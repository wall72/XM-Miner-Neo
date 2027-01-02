package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.Vector;

import javax.swing.JDialog;
import javax.swing.JOptionPane;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import sun.reflect.ReflectionFactory;

import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;

// SPEC-20261225-open-project-guard AC-4 (REQ-4)
// 저장본에 화면 객체(java.awt.Window 하위 객체 등)를 쓰지 않습니다. headless에서는 JDialog를 만들 수 없으므로
// 생성자를 건너뛴 대역을 필드에 넣습니다.
class ProjectSaveContentTest {

    static class FakeDialog extends JDialog {
    }

    // 노드 클래스와 화면 객체가 들어갈 수 있는 필드입니다.
    private static final List<String> SCREEN_FIELDS = List.of(
            "xmdnode.xmdnodesampling.XMDNodeSampling#m_dialog",
            "xmdnode.xmdnodesampling.XMDNodeSampling#optionPane",
            "xmdnode.xmdnodepartitioning.XMDNodePartitioning#m_dialog",
            "xmdnode.xmdnodepartitioning.XMDNodePartitioning#optionPane",
            "xmdnode.xmdnodecalculate.XMDNodeCalculate#m_dialog",
            "xmdnode.xmdnodecalculate.XMDNodeCalculate#dcs",
            "xmdnode.xmdnodecalculate.XMDNodeCalculate#ddq",
            "xmdnode.xmdnodecolumncompute.XMDNodeColumnCompute#m_dialog",
            "xmdnode.xmdnodedataquery.XMDNodeDataQuery#m_dialog",
            "xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule#m_dialog",
            "xmmnode.xmmnodesequencerule.XMMNodeSequenceRule#m_dialog",
            "xmmnode.xmmnodeepisoderule.XMMNodeEpisodeRule#m_dialog",
            "xmmnode.xmmnodec45.XMMNodeC45#m_dialog",
            "xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork#m_dialog");

    private static Field field(String spec) throws Exception {
        String[] parts = spec.split("#");
        Field f = Class.forName("xmminer.xmclient.xmgraph." + parts[0]).getDeclaredField(parts[1]);
        f.setAccessible(true);
        return f;
    }

    private static Object uninitialized(Class<?> type) throws Exception {
        Class<?> concrete = type == JDialog.class ? FakeDialog.class : type;
        return ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(concrete, Object.class.getDeclaredConstructor())
                .newInstance();
    }

    @Test
    void screenFieldsAreTransient() throws Exception {
        for (String spec : SCREEN_FIELDS) {
            assertTrue(Modifier.isTransient(field(spec).getModifiers()), spec);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void savedProjectHasNoScreenObject(@TempDir Path tmp) throws Exception {
        XMGraph graph = new XMGraph();
        Field nodes = XMGraph.class.getDeclaredField("m_allNodes");
        nodes.setAccessible(true);
        Set<String> nodeTypes = new TreeSet<>();
        for (String spec : SCREEN_FIELDS) {
            nodeTypes.add(spec.split("#")[0]);
        }
        Set<String> screenTypes = new TreeSet<>();
        for (String type : nodeTypes) {
            Class<?> nodeClass = Class.forName("xmminer.xmclient.xmgraph." + type);
            var constructor = nodeClass.getDeclaredConstructor(int.class);
            constructor.setAccessible(true);
            XMGraphElement node = (XMGraphElement) constructor.newInstance(0);
            node.FillInitialContent(graph);
            for (String spec : SCREEN_FIELDS) {
                if (spec.startsWith(type + "#")) {
                    Field f = field(spec);
                    Object screen = uninitialized(f.getType() == JOptionPane.class ? JOptionPane.class : f.getType());
                    f.set(node, screen);
                    screenTypes.add(screen.getClass().getName());
                }
            }
            ((Vector<Object>) nodes.get(graph)).add(node);
        }
        assertEquals(10, nodeTypes.size());
        File file = tmp.resolve("saved.xmf").toFile();

        XMMinerFrame.writeProject(graph, file);

        List<String> seen = new ArrayList<>();
        try (ObjectInputStream in = new ObjectInputStream(Files.newInputStream(file.toPath()))) {
            in.setObjectInputFilter(info -> {
                if (info.serialClass() != null) {
                    seen.add(info.serialClass().getName());
                }
                return ObjectInputFilter.Status.UNDECIDED;
            });
            XMGraph read = (XMGraph) in.readObject();
            assertEquals(10, read.GetNodeSize());
            // 다시 연 노드의 화면 필드는 새로 만든 노드처럼 비어 있습니다. 진행 창은 Run이 만든 뒤에만 씁니다.
            for (int i = 0; i < read.GetNodeSize(); i++) {
                Object node = read.GetNodeAt(i);
                for (String spec : SCREEN_FIELDS) {
                    Field f = field(spec);
                    if (f.getDeclaringClass() == node.getClass()) {
                        assertNull(f.get(node), spec);
                    }
                }
            }
        }
        for (String screen : screenTypes) {
            assertTrue(!seen.contains(screen), "saved file carries " + screen);
        }
    }
}
