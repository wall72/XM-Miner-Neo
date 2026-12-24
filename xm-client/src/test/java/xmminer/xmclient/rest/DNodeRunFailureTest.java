package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.JFrame;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.RunStates;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.XMDNodePartitioning;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.XMDNodeSampling;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;

// SPEC-20261224-rest-dnode-split AC-4 (REQ-10)
// 서버가 실행에 실패하거나 닿지 않으면 분할·샘플링 노드 Run은 성공을 돌려주지 않습니다.
// 진행 창은 headless에서 만들 수 없으므로 showProgress를 덮어써 실행 스레드 몫(ThreadRun)만 돌립니다.
// 프로젝트의 arc1~arc3 메타는 같은 프로세스 안 레거시 Edit로 만듭니다. 노드가 아직 레거시 객체를 쓰는 판에서도 같은
// 조건으로 돌도록, 필드 타입이 레거시이면 그 Edit 객체를 넣습니다(레거시 Sampling close()는 Edit 객체가 필요함).
class DNodeRunFailureTest {

    private static final Map<String, String> TYPES = Map.of("\"ID\"", "INTEGER", "\"age\"", "INTEGER");

    private FakeDNodeServer fake;
    private final List<String> warnings = new ArrayList<>();

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
    }

    private final class Partitioning extends XMDNodePartitioning {
        Partitioning() {
            super(XMGraphElement.XMGESTAT_DNODE_PARTITIONING);
        }

        @Override
        protected void showProgress(JFrame frame) {
            new ThreadRun().run();
        }

        @Override
        protected void showWarningDialog(JFrame frame, String msg, String title) {
            warnings.add(msg);
        }
    }

    private final class Sampling extends XMDNodeSampling {
        Sampling() {
            super(XMGraphElement.XMGESTAT_DNODE_SAMPLING);
        }

        @Override
        protected void showProgress(JFrame frame) {
            new ThreadRun().run();
        }

        @Override
        protected void showWarningInputError(JFrame frame, String msg) {
            warnings.add(msg);
        }
    }

    private static void set(Object target, Class<?> owner, String name, Object value) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            if (f.getType().isInstance(value) || f.getType() == java.io.File.class) {
                f.set(target, value);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // 입력 V노드(arc1)와 출력 V노드 outputs개(arc2, arc3)를 잇습니다.
    private static XMGraph graph(Path dir, XMNode node, int outputs) {
        XMGraph g = new XMGraph();
        set(g, XMGraph.class, "m_file", dir.resolve("prj.xmf").toFile());
        g.GetUniqueId();
        XMVNode input = vNode(g);
        g.AddNode(node);
        arc(g, input, node);
        for (int i = 0; i < outputs; i++) {
            arc(g, node, vNode(g));
        }
        return g;
    }

    private static XMVNode vNode(XMGraph g) {
        XMVNode v = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        v.FillInitialContent(g);
        g.AddNode(v);
        return v;
    }

    private static void arc(XMGraph g, XMGraphElement from, XMGraphElement to) {
        XMSArc a = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        Class<?> base = a.getClass().getSuperclass();
        setArc(a, base, "m_fromNode", from);
        setArc(a, base, "m_toNode", to);
        g.AddArc(a);
    }

    private static void setArc(Object a, Class<?> owner, String name, Object value) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            f.set(a, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Run(XMNode node, XMGraph graph, int columns, int rows) {
        int run() {
            return assertDoesNotThrow(() -> node.Run(null, graph));
        }
    }

    private Run partitioning(TestHome home, Path dir) {
        assertTrue(home.extract("prj", "cosmetic.csv", TYPES) > 0);
        XMBDNodePartitioning legacy = new XMBDNodePartitioning();
        assertEquals(0, legacy.setFileStatus("prj", "arc1", "arc2", "arc3", "edit"));
        legacy.setSelectedIndex(0);
        legacy.setTrainingNumber(7);
        legacy.setValidationNumber(13);
        legacy.close();
        Partitioning node = new Partitioning();
        node.setTotalDataNumber(legacy.getTotalRows());
        node.setPartitioningNumberOfTraining(7);
        node.setPartitioningNumberOfTesting(13);
        node.setColumnCount(legacy.getColumnList().length);
        set(node, XMDNodePartitioning.class, "m_sDNodePartitioning", legacy);
        return new Run(node, graph(dir, node, 2), legacy.getColumnList().length, legacy.getTotalRows());
    }

    private Run sampling(TestHome home, Path dir) {
        assertTrue(home.extract("prj", "cosmetic.csv", TYPES) > 0);
        XMBDNodeSampling legacy = new XMBDNodeSampling();
        assertEquals(0, legacy.setFileStatus("prj", "arc1", "arc2", "edit"));
        legacy.setSelectedIndex(0);
        legacy.setSamplingNumber(5);
        legacy.setCheckBoxValue(0);
        legacy.close();
        Sampling node = new Sampling();
        node.setTotalDataNumber(legacy.getTotalRows());
        node.setSamplingNumber(5);
        node.setColumnCount(legacy.getColumnList().length);
        set(node, XMDNodeSampling.class, "m_sDNodeSampling", legacy);
        return new Run(node, graph(dir, node, 1), legacy.getColumnList().length, legacy.getTotalRows());
    }

    private void startFake(Run run, FakeDNodeServer.Outcome outcome) throws IOException {
        fake = new FakeDNodeServer(run.columns(), run.rows(), outcome);
        fake.start();
    }

    private static void assertNotSuccess(int result) {
        assertTrue(result == XMGraphElement.XMGESTAT_RUN_NORUN || result == XMGraphElement.XMGESTAT_RUN_ERROR,
                "node Run returned " + result);
    }

    @Test
    void partitioningIsNotSuccessWhenTheServerIsUnreachable(@TempDir Path dir) {
        try (TestHome home = new TestHome(dir)) {
            assertNotSuccess(partitioning(home, dir).run());
        }
    }

    @Test
    void samplingIsNotSuccessWhenTheServerIsUnreachable(@TempDir Path dir) {
        try (TestHome home = new TestHome(dir)) {
            assertNotSuccess(sampling(home, dir).run());
        }
    }

    @Test
    void partitioningIsNorunWhenTheRemoteRunFails(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = partitioning(home, dir);
            startFake(run, FakeDNodeServer.Outcome.FAILED);
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());
            assertEquals(1, fake.count(ApiPaths.RUN));
        }
    }

    @Test
    void samplingIsNorunWhenTheRemoteRunFails(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = sampling(home, dir);
            startFake(run, FakeDNodeServer.Outcome.FAILED);
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());
            assertEquals(1, fake.count(ApiPaths.RUN));
        }
    }

    @Test
    void partitioningIsNorunWhenARunIsAlreadyActive(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = partitioning(home, dir);
            startFake(run, FakeDNodeServer.Outcome.ACTIVE);
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());
        }
    }

    @Test
    void samplingIsNorunWhenARunIsAlreadyActive(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = sampling(home, dir);
            startFake(run, FakeDNodeServer.Outcome.ACTIVE);
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());
        }
    }

    // 저장 실패(finally의 close)는 성공으로 보이지 않습니다.
    @Test
    void samplingIsErrorWhenSavingAfterTheRunFails(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = sampling(home, dir);
            startFake(run, FakeDNodeServer.Outcome.CLOSE_FAILS);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
        }
    }

    @Test
    void successfulRemoteRunIsStillSuccess(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run p = partitioning(home, dir);
            startFake(p, FakeDNodeServer.Outcome.DONE);
            assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, p.run(), RunStates.DONE);
        }
    }
}
