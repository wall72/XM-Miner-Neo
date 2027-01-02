package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ObjectStreamClass;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

// 프로젝트 파일(.xmf)에 들어갈 수 있는 xmminer 클래스의 serialVersionUID를 고정합니다. 값이 바뀌면 이미 저장된 프로젝트를
// 열 수 없습니다. 값을 적지 않은 클래스는 정적 초기화 블록(static 로거 등) 하나만 생겨도 기본값이 바뀝니다.
// 아래 값은 로거를 넣기 전 코드(38a709b)에서 잰 값입니다. 테스트를 통과시키려고 고치지 않습니다.
class ProjectClassSerialVersionTest {

    private static final String GRAPH = "xmminer.xmclient.xmgraph.";
    private static final String INFO = "xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.";

    private static final Map<String, Long> EXPECTED = Map.ofEntries(
            Map.entry(GRAPH + "XMArc", 8480107662156818505L),
            Map.entry(GRAPH + "XMDNode", -7903700391535791060L),
            Map.entry(GRAPH + "XMDialogGraphElement", 8461533257263769400L),
            Map.entry(GRAPH + "XMGraph", 8236665111824367786L),
            Map.entry(GRAPH + "XMGraphElement", -3875230691506787414L),
            Map.entry(GRAPH + "XMMNode", 1670191585220778037L),
            Map.entry(GRAPH + "XMNode", -2248692077178376610L),
            Map.entry(GRAPH + "XMSArc", -5811911328048624457L),
            Map.entry(GRAPH + "XMVNode", 3926430167362553445L),
            Map.entry(GRAPH + "XMXNode", -6277003106878868449L),
            Map.entry(GRAPH + "xmdnode.xmdnodecalculate.DNodeDialogPrgBar", -2424357603908696791L),
            Map.entry(GRAPH + "xmdnode.xmdnodecalculate.XMDNodeCalculate", 2473130703129113106L),
            Map.entry(GRAPH + "xmdnode.xmdnodecolumncompute.XMDNodeColumnCompute", 1L),
            Map.entry(GRAPH + "xmdnode.xmdnodecolumnselect.XMDNodeColumnSelect", 3760287864428566622L),
            Map.entry(GRAPH + "xmdnode.xmdnodedataquery.DNodeDialogPrgBar", -2362693974937104701L),
            Map.entry(GRAPH + "xmdnode.xmdnodedataquery.XMDNodeDataQuery", 1023272925534370753L),
            Map.entry(GRAPH + "xmdnode.xmdnodepartitioning.DNodeDialogPrgBar", 6343473865121788161L),
            Map.entry(GRAPH + "xmdnode.xmdnodepartitioning.XMDNodePartitioning", -6493695464238069784L),
            Map.entry(GRAPH + "xmdnode.xmdnodesampling.DNodeDialogPrgBar", -3102498916982629965L),
            Map.entry(GRAPH + "xmdnode.xmdnodesampling.XMDNodeSampling", 4575285335040279826L),
            Map.entry(GRAPH + "xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule", -1350209483523709403L),
            Map.entry(GRAPH + "xmmnode.xmmnodec45.XMMNodeC45", -6932503070334165876L),
            Map.entry(GRAPH + "xmmnode.xmmnodeepisoderule.XMMNodeEpisodeRule", 1L),
            Map.entry(GRAPH + "xmmnode.xmmnodeneuralnetwork.NeuralProBar", -2841795847327317055L),
            Map.entry(GRAPH + "xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork", 6702440813465259158L),
            Map.entry(GRAPH + "xmmnode.xmmnoderegression.XMMNodeRegression", 4616383195945006026L),
            Map.entry(GRAPH + "xmmnode.xmmnodesequencerule.XMMNodeSequenceRule", -7693923857424041246L),
            Map.entry(GRAPH + "xmxnode.xmxnodedb.XMXNodeDB", 8789034715353827123L),
            Map.entry(GRAPH + "xmxnode.xmxnodefile.XMXNodeFile", -3169462679518822315L),
            Map.entry(INFO + "ColumnInfoType", 180111980893243141L),
            Map.entry(INFO + "EnumerationType", 6470088283842366077L),
            Map.entry(INFO + "FilePath", 1554675525325162363L),
            Map.entry(INFO + "XMXNodeFileInfo", -7916682808477009718L));

    // 목록에 xmminer 클래스를 더하면 여기에도 값을 적어야 통과합니다.
    @Test
    void projectClassesKeepTheirSerialVersionUid() throws Exception {
        Map<String, Long> actual = new TreeMap<>();
        for (String list : ProjectStreams.PROJECT_LISTS) {
            for (String name : ProjectStreams.classNames(list)) {
                if (name.startsWith("xmminer.")) {
                    Class<?> type = Class.forName(name, false, getClass().getClassLoader());
                    actual.put(name, ObjectStreamClass.lookup(type).getSerialVersionUID());
                }
            }
        }
        assertEquals(new TreeMap<>(EXPECTED), actual);
    }
}
