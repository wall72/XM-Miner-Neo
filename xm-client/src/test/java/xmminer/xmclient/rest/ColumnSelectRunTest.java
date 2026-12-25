package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.JFrame;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumnselect.XMDNodeColumnSelect;
import xmminer.xmlib.xmtable.CXMMetaDataReader;
import xmminer.xmlib.xmtable.CXMTableQuerier;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.Keeper;

// SPEC-20261225-file-node-row-count AC-6 (REQ-9, REQ-10)
// 연결된 Column Select 노드의 Run은 서버에 색인 갱신을 요청하고, 실패하면 Run 오류가 됩니다.
class ColumnSelectRunTest {

    // XMGEStatus.RUN_NORUN: 연결되지 않은 노드의 Run은 샘플링·분할 노드처럼 1을 돌려줍니다.
    private static final int NOT_CONNECTED = 1;

    private TestHome home;
    private final List<String> notices = new ArrayList<>();
    private BiConsumer<JFrame, String> notice;

    @BeforeEach
    void start(@TempDir Path dir) {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(dir);
        notice = XMDNodeColumnSelect.connectionNotice;
        XMDNodeColumnSelect.connectionNotice = (owner, message) -> notices.add(message);
    }

    @AfterEach
    void shutdown() {
        XMDNodeColumnSelect.connectionNotice = notice;
        XmRemote.shutdown();
        home.close();
    }

    // arc1(입력 V노드) -> Column Select -> arc2(출력 V노드)
    private record Flow(XMGraph graph, XMDNodeColumnSelect node) {
        int run() {
            return assertDoesNotThrow(() -> node.Run(null, graph));
        }
    }

    private static <T extends XMNode> T add(XMGraph graph, T node, int id) {
        try {
            Field f = XMGraphElement.class.getDeclaredField("m_uniqueId");
            f.setAccessible(true);
            f.setInt(node, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        graph.AddNode(node);
        return node;
    }

    private static void connect(XMGraph graph, XMNode from, XMNode to) {
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        try {
            Class<?> type = Class.forName("xmminer.xmclient.xmgraph.XMArc");
            for (String name : new String[] {"m_fromNode", "m_toNode"}) {
                Field f = type.getDeclaredField(name);
                f.setAccessible(true);
                f.set(arc, name.equals("m_fromNode") ? from : to);
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        graph.AddArc(arc);
    }

    private Flow flow() {
        XMGraph graph = new XMGraph();
        graph.m_file = home.projectDir("prj").resolve("prj.xmf").toFile();
        XMVNode in = add(graph, new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL), 1);
        XMDNodeColumnSelect node =
                add(graph, new XMDNodeColumnSelect(XMGraphElement.XMGESTAT_DNODE_COLUMNSELECT), 3);
        XMVNode out = add(graph, new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL), 2);
        connect(graph, in, node);
        connect(graph, node, out);
        return new Flow(graph, node);
    }

    // 파일 노드의 Properties(임시 메타)까지만 한 상태입니다. extract(1)이 파일 노드 Run입니다.
    private XMBXNodeFile fileNode() {
        XMBXNodeFile file = new XMBXNodeFile();
        file.setProjectInfo(new FilePath(new String[] {"DIR1"}, "prj"));
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {"DIR0"}, "cosmetic.csv");
        info.hdrdata = new FilePath(new String[] {"DIR0"}, "");
        info.nullvalue = "";
        info.datePattern = "yyyy-MM-dd";
        info.ignoreLinePointer = 0;
        info.columnNameLinePointer = 0;
        file.setAllInfo(info);
        file.parcing(",", 0, 0);
        file.getAllInfo().enumList = new EnumerationType[0];
        file.keeper = new Keeper();
        file.createMetafile(1);
        return file;
    }

    private static void configure() {
        XMBDNodeColumnSelect select = new XMBDNodeColumnSelect();
        assertEquals(0, select.setFileStatus("prj", "arc1", "arc2"));
        String[] columns = select.getColumnList();
        select.setNewColumnList(new String[] {columns[0], columns[1]});
        select.close();
    }

    private static List<String> rows(String arc) {
        CXMMetaDataReader reader = new CXMMetaDataReader();
        reader.setFileStatus("prj", arc);
        String[] columns = reader.getProfiles("COLUMN_LIST");
        int n = Integer.parseInt(reader.getProfile("NUMBER_OF_ROWS"));
        reader.close();
        CXMTableQuerier q = new CXMTableQuerier();
        q.setFileStatus("prj", arc, null, columns);
        List<String> rows = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            String[] row = q.getStringArrayInColArray(i);
            rows.add(row[0] + "|" + row[1]);
        }
        q.close();
        return rows;
    }

    private Path file(String name) {
        return home.projectDir("prj").resolve(name);
    }

    @Test
    void runMakesTheTableReadableWhenConfiguredBeforeTheFileRun() {
        XMBXNodeFile file = fileNode();
        configure();
        file.extract(1);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, flow().run());

        assertEquals(rows("arc1"), rows("arc2"));
    }

    @Test
    void runOfAnUnconfiguredNodeSucceedsAndWritesNothing() {
        fileNode().extract(1);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, flow().run());

        assertFalse(Files.exists(file("meta/arc2.meta")));
        assertFalse(Files.exists(file("index/arc2.nidx")));
    }

    @Test
    void runIsAnErrorWhenTheServerReturnsFailure() throws IOException {
        fileNode().extract(1);
        configure();
        Files.delete(file("index/arc1.nidx"));
        byte[] output = Files.readAllBytes(file("index/arc2.nidx"));

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, flow().run());

        assertEquals(Arrays.toString(output), Arrays.toString(Files.readAllBytes(file("index/arc2.nidx"))));
    }

    @Test
    void runIsAnErrorWhenTheCallFails() {
        fileNode().extract(1);
        configure();
        XmRemote.shutdown();

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, flow().run());
    }

    @Test
    void runOfAnUnconnectedNodeTellsAndDoesNotCall() {
        XmRemote.shutdown();
        XMGraph graph = new XMGraph();
        XMDNodeColumnSelect node =
                add(graph, new XMDNodeColumnSelect(XMGraphElement.XMGESTAT_DNODE_COLUMNSELECT), 3);
        assertEquals(NOT_CONNECTED, assertDoesNotThrow(() -> node.Run(null, graph)));

        XMVNode in = add(graph, new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL), 1);
        connect(graph, in, node);
        assertEquals(NOT_CONNECTED, assertDoesNotThrow(() -> node.Run(null, graph)));

        assertEquals(List.of("No input node is connected.", "No output node is connected."), notices);
    }
}
