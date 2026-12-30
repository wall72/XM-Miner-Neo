package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.InputStream;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;

// SPEC-20261225-rest-cutover AC-7 (REQ-7)
// saved-by-c11d.xmf는 이 변경 전 코드(112c609)의 XMMinerFrame.writeProject가 저장한 파일입니다. 노드 13종
// 전부와 연결 10개를 담습니다. 다시 만들지 않습니다(새 코드로 만들면 호환을 확인하지 못합니다).
class SavedProjectCompatTest {

    private static final String FIXTURE = "saved-by-c11d.xmf";

    // 고치기 전 판이 저장한 그대로의 값입니다: 노드 클래스, 고유 ID, 이름, 위치.
    private static final List<String> NODES = List.of(
            "xmxnode.xmxnodefile.XMXNodeFile 0 file-node 40,50",
            "xmxnode.xmxnodedb.XMXNodeDB 1 DB Extract 100,60",
            "xmdnode.xmdnodesampling.XMDNodeSampling 2 sampling-node 160,70",
            "xmdnode.xmdnodepartitioning.XMDNodePartitioning 3 Partitioning 220,80",
            "xmdnode.xmdnodecalculate.XMDNodeCalculate 4 Calculate 280,90",
            "xmdnode.xmdnodecolumnselect.XMDNodeColumnSelect 5 Column Select 340,100",
            "xmdnode.xmdnodedataquery.XMDNodeDataQuery 6 Data Query 400,110",
            "xmmnode.xmmnoderegression.XMMNodeRegression 7 Regression 460,120",
            "xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule 8 Association 520,130",
            "xmmnode.xmmnodesequencerule.XMMNodeSequenceRule 9 Sequence 580,140",
            "xmmnode.xmmnodec45.XMMNodeC45 10 C45 640,150",
            "xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork 11 NN 700,160",
            "XMVNode 12 Data 760,170");

    // 연결: 시작 노드 ID -> 끝 노드 ID.
    private static final List<String> ARCS = List.of(
            "0->2", "1->6", "2->3", "2->5", "3->7", "3->10", "5->11", "6->8", "6->9", "4->12");

    private static Object value(Object owner, Class<?> declaring, String name) throws Exception {
        Field f = declaring.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }

    private static XMGraph open() throws Exception {
        try (InputStream in = SavedProjectCompatTest.class.getResourceAsStream(FIXTURE)) {
            assertNotNull(in, FIXTURE);
            try (ObjectInputStream objects = new ObjectInputStream(in)) {
                return (XMGraph) objects.readObject();
            }
        }
    }

    @Test
    void savedProjectOpensWithTheSameNodesAndArcs() throws Exception {
        XMGraph graph = open();

        List<String> nodes = new ArrayList<>();
        for (int i = 0; i < graph.GetNodeSize(); i++) {
            XMNode node = (XMNode) graph.GetNodeAt(i);
            nodes.add(node.getClass().getName().substring("xmminer.xmclient.xmgraph.".length()) + " "
                    + node.GetUniqueId() + " " + node.GetName() + " " + node.m_pos.x + "," + node.m_pos.y);
        }
        assertEquals(NODES, nodes);

        Class<?> arcClass = Class.forName("xmminer.xmclient.xmgraph.XMArc");
        List<String> arcs = new ArrayList<>();
        for (int i = 0; i < graph.GetArcSize(); i++) {
            XMGraphElement arc = graph.GetArcAt(i);
            XMGraphElement from = (XMGraphElement) value(arc, arcClass, "m_fromNode");
            XMGraphElement to = (XMGraphElement) value(arc, arcClass, "m_toNode");
            // 연결은 사본이 아니라 그래프의 노드 객체를 가리켜야 합니다.
            assertEquals(from, graph.GetUniqueNode(from.GetUniqueId()));
            assertEquals(to, graph.GetUniqueNode(to.GetUniqueId()));
            arcs.add(from.GetUniqueId() + "->" + to.GetUniqueId());
        }
        assertEquals(ARCS, arcs);
    }

    // 노드의 대화상자 필드는 기본 직렬화 대상이라 저장본에 화면 객체가 섞일 수 있습니다. 그래서 XMMinerFrame의
    // 직렬화 버전도 112c609가 계산하던 값이어야 합니다.
    @Test
    void frameKeepsTheSerialVersionOfTheSavingBuild() {
        assertEquals(-3291480481749689583L,
                java.io.ObjectStreamClass.lookup(XMMinerFrame.class).getSerialVersionUID());
    }

    // SPEC-20261225-open-project-guard AC-5 (REQ-6)
    // 변경 전 코드(0d61b04)에서 serialver가 계산한 값입니다. 노드 8개와 저장본에 들어가는 대화상자 6개이고,
    // 값이 바뀌면 옛 저장본이 열리지 않습니다.
    private static final Map<String, Long> PINNED_UIDS = Map.ofEntries(
            Map.entry("xmdnode.xmdnodesampling.XMDNodeSampling", 4575285335040279826L),
            Map.entry("xmdnode.xmdnodepartitioning.XMDNodePartitioning", -6493695464238069784L),
            Map.entry("xmdnode.xmdnodecalculate.XMDNodeCalculate", 2473130703129113106L),
            Map.entry("xmdnode.xmdnodedataquery.XMDNodeDataQuery", 1023272925534370753L),
            // SPEC-20261225-file-node-row-count AC-7 (REQ-11): 1587786판에서 serialver가 계산한 값입니다.
            Map.entry("xmdnode.xmdnodecolumnselect.XMDNodeColumnSelect", 3760287864428566622L),
            Map.entry("xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule", -1350209483523709403L),
            Map.entry("xmmnode.xmmnodesequencerule.XMMNodeSequenceRule", -7693923857424041246L),
            Map.entry("xmmnode.xmmnodec45.XMMNodeC45", -6932503070334165876L),
            Map.entry("xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork", 6702440813465259158L),
            Map.entry("XMDialogGraphElement", 8461533257263769400L),
            Map.entry("xmdnode.xmdnodesampling.DNodeDialogPrgBar", -3102498916982629965L),
            Map.entry("xmdnode.xmdnodepartitioning.DNodeDialogPrgBar", 6343473865121788161L),
            Map.entry("xmdnode.xmdnodecalculate.DNodeDialogPrgBar", -2424357603908696791L),
            Map.entry("xmdnode.xmdnodedataquery.DNodeDialogPrgBar", -2362693974937104701L),
            Map.entry("xmmnode.xmmnodeneuralnetwork.NeuralProBar", -2841795847327317055L));

    // SPEC-20261226-visible-defects AC-7 (REQ-12): 099f3d3판에서 serialver가 계산한 값입니다. 메서드를 고친 클래스입니다.
    @ParameterizedTest
    @CsvSource({
        "XMNode, -2248692077178376610",
        "XMGraph, 8236665111824367786",
        "xmxnode.xmxnodefile.XMXNodeFile, -3169462679518822315",
        "xmmnode.xmmnodeassociationrule.assoInputDialog, 2367826592272753870",
        "xmmnode.xmmnodesequencerule.seqInputDialog, 7719977473689544006",
        // SPEC-20261230-ui-language AC-4: 151a0dd판에서 serialver가 계산한 값입니다.
        "XMVNode, 3926430167362553445",
        "xmxnode.xmxnodedb.XMXNodeDB, 8789034715353827123"
    })
    void changedClassesKeepTheirSerialVersion(String name, long expected) throws Exception {
        Class<?> type = Class.forName("xmminer.xmclient.xmgraph." + name, false, getClass().getClassLoader());
        assertEquals(expected, java.io.ObjectStreamClass.lookup(type).getSerialVersionUID());
    }

    @Test
    void savedClassesKeepTheSerialVersionOfTheSavingBuild() throws Exception {
        Map<String, Long> actual = new HashMap<>();
        for (String name : PINNED_UIDS.keySet()) {
            Class<?> type = Class.forName("xmminer.xmclient.xmgraph." + name, false, getClass().getClassLoader());
            actual.put(name, java.io.ObjectStreamClass.lookup(type).getSerialVersionUID());
        }
        assertEquals(15, actual.size());
        assertEquals(PINNED_UIDS, actual);
    }

    // SPEC-20261225-open-project-guard AC-5 (REQ-5): 메뉴의 Open이 쓰는 경로로도 열립니다.
    @Test
    void savedProjectOpensThroughTheMenuPath() {
        List<Exception> failures = new ArrayList<>();
        XMGraph current = new XMGraph();

        XMGraph graph = XMMinerFrame.openProject(current, fixtureFile(FIXTURE), (file, cause) -> failures.add(cause));

        assertEquals(List.of(), failures);
        assertEquals(13, graph.GetNodeSize());
        assertEquals(10, graph.GetArcSize());
    }

    // SPEC-20261225-open-project-guard AC-5 (REQ-4, REQ-5): 지금 판이 새로 저장한 노드 13종과 연결 10개도
    // 제품 필터(메뉴의 Open 경로)로 열립니다.
    @Test
    void newlySavedProjectOpensThroughTheMenuPath(@TempDir Path tmp) throws Exception {
        List<Exception> failures = new ArrayList<>();
        File saved = tmp.resolve("resaved.xmf").toFile();
        XMMinerFrame.writeProject(open(), saved);
        XMGraph current = new XMGraph();

        XMGraph graph = XMMinerFrame.openProject(current, saved, (file, cause) -> failures.add(cause));

        assertEquals(List.of(), failures);
        assertEquals(13, graph.GetNodeSize());
        assertEquals(10, graph.GetArcSize());
    }

    static File fixtureFile(String name) {
        try {
            return new File(SavedProjectCompatTest.class.getResource(name).toURI());
        } catch (java.net.URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    // SPEC-20261225-open-project-guard AC-5 (REQ-5)
    // saved-by-c11d-progress.xmf는 변경 전 코드(0d61b04)가 진행 창을 m_dialog에 둔 노드 8개를 저장한 테스트
    // 데이터입니다(가짜 AWT peer로 만들었고 도구는 저장소에 없습니다). headless에서는 Window를 되읽을 수 없어
    // 객체를 만들지 않고, 스트림에 적힌 클래스 기술자를 모두 필터에 넣어 봅니다.
    private static final String PROGRESS_FIXTURE = "saved-by-c11d-progress.xmf";

    private static final Pattern CLASS_NAME = Pattern.compile(
            "\\[+L[\\w.$]+;|\\[+[BCDFIJSZ]|[A-Za-z_][\\w$]*(\\.[\\w$]+)+");

    // TC_CLASSDESC(0x72), 이름(2바이트 길이 + UTF), serialVersionUID(8바이트), 플래그 순서를 찾습니다.
    private static Set<String> classDescriptors(String fixture) throws Exception {
        byte[] bytes = Files.readAllBytes(fixtureFile(fixture).toPath());
        Set<String> names = new TreeSet<>();
        for (int i = 0; i + 12 < bytes.length; i++) {
            if (bytes[i] != 0x72) {
                continue;
            }
            int length = ((bytes[i + 1] & 0xff) << 8) | (bytes[i + 2] & 0xff);
            int flags = i + 3 + length + 8;
            if (length == 0 || flags >= bytes.length || (bytes[flags] & ~0x1f) != 0 || (bytes[flags] & 0x06) == 0) {
                continue;
            }
            String name = new String(bytes, i + 3, length, StandardCharsets.UTF_8);
            if (CLASS_NAME.matcher(name).matches()) {
                names.add(name);
            }
        }
        return names;
    }

    // 위의 훑기가 JDK가 읽는 클래스를 빠뜨리지 않는지, headless에서 읽을 수 있는 픽스처로 확인합니다.
    @Test
    void descriptorScanFindsEveryClassTheReaderSees() throws Exception {
        Set<String> seen = new TreeSet<>();
        try (ObjectInputStream objects = new ObjectInputStream(
                Files.newInputStream(fixtureFile(FIXTURE).toPath()))) {
            objects.setObjectInputFilter(info -> {
                if (info.serialClass() != null) {
                    seen.add(info.serialClass().getName());
                }
                return ObjectInputFilter.Status.UNDECIDED;
            });
            objects.readObject();
        }
        seen.remove("[Ljava.util.Map$Entry;");
        Set<String> scanned = classDescriptors(FIXTURE);
        assertTrue(scanned.containsAll(seen), () -> "not found by the scan: " + seen);
    }

    // saved-by-c11d-progress-display.xmf는 같은 변경 전 코드의 진행 창 8개를 실제 화면(X11)에서 pack()까지만
    // 하고 저장한 것입니다. 화면 도구 모음이 붙인 java.awt.SystemColor가 들어 있습니다.
    @ParameterizedTest
    @ValueSource(strings = {PROGRESS_FIXTURE, "saved-by-c11d-progress-display.xmf"})
    void everyClassInTheProgressDialogFixtureIsAllowed(String fixture) throws Exception {
        Set<String> scanned = classDescriptors(fixture);
        // 진행 창이 정말 들어 있는 픽스처여야 합니다.
        for (String dialog : List.of("XMDialogGraphElement", "xmdnode.xmdnodesampling.DNodeDialogPrgBar",
                "xmdnode.xmdnodepartitioning.DNodeDialogPrgBar", "xmdnode.xmdnodecalculate.DNodeDialogPrgBar",
                "xmdnode.xmdnodedataquery.DNodeDialogPrgBar", "xmmnode.xmmnodeneuralnetwork.NeuralProBar")) {
            assertTrue(scanned.contains("xmminer.xmclient.xmgraph." + dialog), dialog);
        }
        Set<String> allowed = new TreeSet<>();
        for (String list : ProjectStreams.PROJECT_LISTS) {
            allowed.addAll(ProjectStreams.classNames(list));
        }
        Set<String> refused = new TreeSet<>(scanned);
        refused.removeAll(allowed);
        refused.removeIf(name -> name.matches("\\[+[BCDFIJSZ]"));
        assertEquals(Set.of(), refused);
        // Hashtable과 HashSet은 읽을 때 이 배열 타입을 필터에 묻습니다. 스트림에는 기술자가 없습니다.
        assertTrue(allowed.contains("[Ljava.util.Map$Entry;"));
    }

    @Test
    void savedProjectKeepsNodeSettings() throws Exception {
        XMGraph graph = open();

        Object file = graph.GetUniqueNode(0);
        Object info = value(file, file.getClass(), "info");
        assertEquals(";", value(info, info.getClass(), "delimiter"));
        assertEquals(3, value(info, info.getClass(), "numberOfColumns"));
        Object sampling = graph.GetUniqueNode(2);
        assertEquals(17, value(sampling, sampling.getClass(), "sampling_number"));
        Object neural = graph.GetUniqueNode(11);
        assertEquals(321, value(neural, neural.getClass(), "m_EndingEpoch"));
    }
}
