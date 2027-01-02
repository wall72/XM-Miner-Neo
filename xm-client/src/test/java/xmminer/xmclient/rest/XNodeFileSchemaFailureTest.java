package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.XMText;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute.XMDNodeColumnCompute;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDNodeDataQuery;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.XMDNodePartitioning;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.XMDNodeSampling;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule.XMMNodeEpisodeRule;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork;
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMMNodeRegression;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodedb.XMXNodeDB;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.XMXNodeFile;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// 서버가 임시 메타를 쓰지 못하면 createMetafile은 실패합니다. 파일 노드의 설정은 그 실패를 알리고, 뒤 노드의 설정은
// 파일 노드를 스키마를 가져오지 못한 노드로 안내합니다. 예외가 이벤트 스레드로 빠져나가지 않습니다.
class XNodeFileSchemaFailureTest {

    private TestHome home;
    private XMGraph graph;
    private XMXNodeFile file;
    private XMVNode out;
    private XMDNodeDataQuery next;

    @BeforeEach
    void start(@TempDir Path dir) throws Exception {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(dir);
        Files.writeString(dir.resolve(XMAppHome.FILES_DIR).resolve("source.csv"), "id,name\n1,a\n");
        graph = new XMGraph();
        graph.m_file = home.projectDir("prj").resolve("prj.xmf").toFile();
        file = add(new XMXNodeFile(XMGraphElement.XMGESTAT_XNODE_FILE), 1);
        file.SetName("source");
        out = add(new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL), 2);
        next = add(new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY), 3);

        RemoteXNodeFile server = new RemoteXNodeFile();
        server.setProjectInfo(new FilePath(new String[] {"DIR1"}, "prj"));
        server.setAllInfo(info());
        set(file, XMXNodeFile.class, "m_sXNodeFile", server);
    }

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        home.close();
    }

    private static XMXNodeFileInfo info() {
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {"DIR0"}, "source.csv");
        info.hdrdata = new FilePath(new String[] {"DIR0"}, "");
        info.ignoreLinePointer = 0;
        info.columnNameLinePointer = 0;
        info.delimiter = ",";
        info.nullvalue = "";
        info.datePattern = "yyyy-MM-dd";
        info.numberOfColumns = 2;
        info.columnInfo = new ColumnInfoType[] {new ColumnInfoType("id", "INTEGER", true),
            new ColumnInfoType("name", "STRING", true)};
        info.enumList = new EnumerationType[0];
        return info;
    }

    private <T extends XMNode> T add(T node, int id) {
        set(node, XMGraphElement.class, "m_uniqueId", id);
        graph.AddNode(node);
        return node;
    }

    private void connect(XMNode from, XMNode to) {
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        set(arc, XMSArc.class.getSuperclass(), "m_fromNode", from);
        set(arc, XMSArc.class.getSuperclass(), "m_toNode", to);
        graph.AddArc(arc);
    }

    // 메타 파일 자리에 폴더를 두어 서버가 메타를 쓰지 못하게 합니다.
    private Path blockTheMeta() throws IOException {
        return Files.createDirectories(home.projectDir("prj").resolve("meta/arc2.meta"));
    }

    @Test
    void schemaThatCannotBeWrittenIsReportedOnTheFileNode() throws IOException {
        connect(file, out);
        connect(out, next);
        file.SetStatEdit(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE);
        Path blocked = blockTheMeta();

        assertSame(file, assertDoesNotThrow(() -> next.GetSchema(graph)));
        assertEquals(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE, file.GetStatEdit(), "the next Edit tries again");

        Files.delete(blocked);
        assertNull(next.GetSchema(graph));
        assertEquals(XMGraphElement.XMGESTAT_EDIT_CHANGE, file.GetStatEdit());
    }

    // 프로젝트를 다시 연 DB 노드처럼 스키마를 새로 만들 수 없는 노드(1)는 지금처럼 뒤 노드의 설정을 막지 않습니다.
    @Test
    void aNodeThatOnlyHasNothingToRefreshDoesNotBlockTheNextNode() {
        XMXNodeDB db = add(new XMXNodeDB(XMGraphElement.XMGESTAT_XNODE_DB), 4);
        connect(db, out);
        connect(out, next);
        db.SetStatEdit(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE);

        assertEquals(1, db.SetSchema(graph));
        assertNull(next.GetSchema(graph));
    }

    static Stream<XMNode> nodesThatNeedBothConnections() {
        XMMNodeRegression regression = new XMMNodeRegression(XMGraphElement.XMGESTAT_MNODE_REGRESSION);
        // 변수를 고르지 않은 회귀 노드는 연결을 보기 전에 1을 돌려줍니다.
        set(regression, XMMNodeRegression.class, "m_y", "id");
        set(regression, XMMNodeRegression.class, "m_x", new String[] {"id"});
        return Stream.of(new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING),
                new XMDNodePartitioning(XMGraphElement.XMGESTAT_DNODE_PARTITIONING),
                new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE),
                new XMMNodeAssociationRule(XMGraphElement.XMGESTAT_MNODE_ASSOCIATIONRULE),
                new XMMNodeEpisodeRule(XMGraphElement.XMGESTAT_MNODE_EPISODERULE),
                new XMMNodeNeuralNetwork(XMGraphElement.XMGESTAT_MNODE_NEURALNETWORK), regression);
    }

    // 연결이 빠진 노드는 실패한 노드가 아닙니다. 그 노드의 설정과 실행이 스스로 안내합니다.
    @ParameterizedTest
    @MethodSource("nodesThatNeedBothConnections")
    void aNodeWithoutAnInputDoesNotBlockTheNextNode(XMNode node) {
        add(node, 4);
        connect(node, out);
        connect(out, next);
        node.SetStatEdit(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE);

        assertNull(assertDoesNotThrow(() -> next.GetSchema(graph)));
    }

    // 출력이 없는 노드는 뒤 노드의 길에 있을 수 없으므로, 길을 따라가는 단계를 그 노드에서 바로 부릅니다.
    @ParameterizedTest
    @MethodSource("nodesThatNeedBothConnections")
    void aNodeWithoutAnOutputIsNotAFailedNode(XMNode node) throws Exception {
        add(node, 4);
        connect(out, node);
        node.SetStatEdit(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE);
        Method m = XMNode.class.getDeclaredMethod("GetSchema1", XMGraph.class);
        m.setAccessible(true);

        assertDoesNotThrow(() -> m.invoke(node, graph));

        Field failed = XMNode.class.getDeclaredField("m_errNode");
        failed.setAccessible(true);
        assertNull(failed.get(node));
    }

    @Test
    void aConnectedNodeThatCannotReachTheServerIsReported() {
        XMMNodeRegression regression = (XMMNodeRegression) nodesThatNeedBothConnections().toList().get(6);
        XMVNode in = add(new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL), 5);
        add(regression, 4);
        connect(in, regression);
        connect(regression, out);
        connect(out, next);
        regression.SetStatEdit(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE);
        XmRemote.shutdown();

        assertSame(regression, assertDoesNotThrow(() -> next.GetSchema(graph)));
    }

    // 설정 창에서 확인을 누른 뒤의 일입니다. updateSchema는 private입니다(serialVersionUID를 바꾸지 않으려고).
    private List<String> noticesAfterOk() throws Exception {
        Method m = XMXNodeFile.class.getDeclaredMethod("updateSchema", XMGraph.class, Consumer.class);
        m.setAccessible(true);
        List<String> notices = new ArrayList<>();
        Consumer<String> recorder = notices::add;
        assertDoesNotThrow(() -> m.invoke(file, graph, recorder));
        return notices;
    }

    @Test
    void editTellsThatTheSchemaCannotBeWritten() throws Exception {
        connect(file, out);
        blockTheMeta();

        assertEquals(List.of(XMText.format("notice.cannotGetSchema", "source")), noticesAfterOk());
    }

    @Test
    void editIsSilentWhenTheSchemaIsWritten() throws Exception {
        connect(file, out);

        assertEquals(List.of(), noticesAfterOk());
    }

    // 출력을 잇기 전에 설정하는 것은 정상입니다.
    @Test
    void editIsSilentWithoutAnOutput() throws Exception {
        assertEquals(List.of(), noticesAfterOk());
    }
}
