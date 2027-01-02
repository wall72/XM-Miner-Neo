package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.IntSupplier;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ErrorCodes;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.XMDialogXNodeFile;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.XMXNodeFile;
import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.CorbaAgent;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// 파일 추출 노드는 추출이 실패하거나, 시작하지 못하거나, 끝 상태를 읽지 못하면 실행 오류입니다. 진행 루프가 어떻게 끝나든
// 진행 창은 닫힙니다. headless에서는 창을 띄울 수 없어, 실행을 시작한 뒤 진행 스레드의 run()을 직접 부릅니다.
class XNodeFileRunFailureTest {

    private static final String SOURCE = "source.csv";

    private TestHome home;
    private Path files;
    private Node node;
    private Dialog dialog;

    // 진행 창 없이 Run을 부릅니다.
    static class Node extends XMXNodeFile {
        Node() {
            super(XMGraphElement.XMGESTAT_XNODE_FILE);
        }

        @Override
        public JDialog CreateDialog(JFrame frame) {
            return null;
        }
    }

    static class Dialog extends XMDialogXNodeFile {
        int closed;

        Dialog() {
            super(null, null, null, false);
        }

        @Override
        public void quit() {
            closed++;
        }
    }

    @BeforeEach
    void start(@TempDir Path dir) {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(dir);
        files = dir.resolve(xmminer.xmclient.XMAppHome.FILES_DIR);
        node = new Node();
        dialog = QueryNodeFields.withoutConstructor(Dialog.class);
        set(dialog, XMDialogXNodeFile.class, "jProgressBar1", new JProgressBar());
        set(node, XMXNodeFile.class, "dialog", dialog);
    }

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        home.close();
    }

    private static XMXNodeFileInfo info(String root) {
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {root}, SOURCE);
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

    private void source() throws IOException {
        Files.writeString(files.resolve(SOURCE), "id,name\n1,a\n");
    }

    // 실행을 시작한 뒤 진행 스레드의 일을 끝까지 돌립니다.
    private void extract() throws Exception {
        RemoteXNodeFile server = new RemoteXNodeFile();
        server.setProjectInfo(new FilePath(new String[] {"DIR1"}, "prj"));
        server.setAllInfo(info("DIR0"));
        server.PerformRunning(1);
        watch(new CorbaAgent(server, "prj"));
    }

    private void watch(CorbaAgent agent) throws Exception {
        set(node, XMXNodeFile.class, "agent", agent);
        assertDoesNotThrow(node::run);
        // 창은 이벤트 스레드에서 닫습니다.
        SwingUtilities.invokeAndWait(() -> { });
    }

    private static CorbaAgent agent(IntSupplier rate) {
        return new CorbaAgent(new RemoteXNodeFile(), "prj") {
            @Override
            public int getRate() {
                return rate.getAsInt();
            }
        };
    }

    private int result() throws Exception {
        Method m = XMXNodeFile.class.getDeclaredMethod("runResult");
        m.setAccessible(true);
        return (int) m.invoke(node);
    }

    private static XmApiException unavailable() {
        return new XmApiException(0, ErrorCodes.UNAVAILABLE, "Server unavailable");
    }

    @Test
    void failedExtractionIsAnErrorAndClosesTheDialog() throws Exception {
        extract();

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, result());
        assertEquals(1, dialog.closed);
    }

    @Test
    void finishedExtractionIsSuccessAlsoAfterAFailure() throws Exception {
        extract();
        source();
        extract();

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, result());
        assertEquals(2, dialog.closed);
    }

    @Test
    void progressThatCannotBeReadIsAnErrorAndClosesTheDialog() throws Exception {
        watch(agent(() -> {
            throw unavailable();
        }));

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, result());
        assertEquals(1, dialog.closed);
    }

    // 핸들을 열지 않은 프록시라 끝 상태를 읽는 호출이 실패합니다.
    @Test
    void endStateThatCannotBeReadIsAnError() throws Exception {
        watch(agent(() -> 100));

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, result());
        assertEquals(1, dialog.closed);
    }

    // 중지는 진행 스레드에 인터럽트를 걸어 읽던 호출이 실패할 수 있습니다.
    @Test
    void stopThatBreaksTheProgressCallIsNotAnError() throws Exception {
        watch(agent(() -> {
            node.requestStop();
            throw unavailable();
        }));

        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, result());
        assertEquals(1, dialog.closed);
    }

    // 진행률은 실패한 추출도 100으로 끝납니다. 끝 상태를 확인하는 사이에 X로 창을 닫으면 아직 결과가 없습니다.
    @Test
    void closingBeforeTheEndStateIsKnownIsNotSuccess() throws Exception {
        List<Integer> seen = new ArrayList<>();
        watch(new CorbaAgent(new RemoteXNodeFile(), "prj") {
            @Override
            public int getRate() {
                return 100;
            }

            @Override
            public boolean isExtracted() {
                seen.add(assertDoesNotThrow(XNodeFileRunFailureTest.this::result));
                return false;
            }
        });

        assertEquals(List.of(XMGraphElement.XMGESTAT_RUN_NORUN), seen);
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, result());
    }

    // X는 창만 닫으므로 앞 실행의 진행 스레드는 계속 돕니다. 그 끝은 새 실행의 결과가 아닙니다.
    @Test
    void theProgressOfAFormerRunDoesNotChangeTheNewResult() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        set(node, XMXNodeFile.class, "agent", agent(() -> {
            entered.countDown();
            assertDoesNotThrow(() -> release.await(30, TimeUnit.SECONDS));
            throw unavailable();
        }));
        Thread former = new Thread(node);
        former.start();
        assertTrue(entered.await(30, TimeUnit.SECONDS));
        source();
        extract();
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, result());

        release.countDown();
        former.join(30_000);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, result());
    }

    // 파일 노드 -> 출력 V노드
    private XMGraph graph() throws Exception {
        XMGraph graph = new XMGraph();
        graph.m_file = home.projectDir("prj").resolve("prj.xmf").toFile();
        XMVNode out = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        graph.AddNode(node);
        graph.AddNode(out);
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        Class<?> type = Class.forName("xmminer.xmclient.xmgraph.XMArc");
        for (String name : new String[] {"m_fromNode", "m_toNode"}) {
            Field f = type.getDeclaredField(name);
            f.setAccessible(true);
            f.set(arc, name.equals("m_fromNode") ? (XMNode) node : out);
        }
        graph.AddArc(arc);
        return graph;
    }

    @Test
    void runIsAnErrorWhenTheServerIsUnreachable() throws Exception {
        XMGraph graph = graph();
        XmRemote.shutdown();

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, assertDoesNotThrow(() -> node.Run(null, graph)));
    }

    // RUN_ACTIVE 같은 시작 거절입니다. 여기서는 서버에 없는 폴더를 원본으로 두어 거절을 만듭니다.
    @Test
    void runIsAnErrorWhenTheStartIsRefused() throws Exception {
        XMGraph graph = graph();
        set(node, XMXNodeFile.class, "info", info("DIR9"));

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, assertDoesNotThrow(() -> node.Run(null, graph)));
        assertTrue(Files.notExists(home.projectDir("prj").resolve("data/arc1.data")));
    }
}
