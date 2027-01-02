package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;

import javax.swing.JFrame;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.RunStates;
import xmminer.xmclient.XMText;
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
// 서버가 실행에 실패하거나 닿지 않으면 분할·샘플링 노드 Run은 실행 오류(XMGESTAT_RUN_ERROR)를 돌려주고, 안내는 부르는
// 쪽(ShowRunError)이 한 번 띄웁니다. 사용자가 중지하거나 진행 창을 닫으면 "실행 안 함"이고 안내가 없습니다.
// 진행 창은 headless에서 만들 수 없으므로 showProgress를 덮어써 실행 스레드 몫(ThreadRun)만 돌립니다.
// 프로젝트의 arc1~arc3 메타는 같은 프로세스 안 레거시 Edit로 만듭니다. 노드가 아직 레거시 객체를 쓰는 판에서도 같은
// 조건으로 돌도록, 필드 타입이 레거시이면 그 Edit 객체를 넣습니다(레거시 Sampling close()는 Edit 객체가 필요함).
class DNodeRunFailureTest {

    private static final Map<String, String> TYPES = Map.of("ID", "INTEGER", "age", "INTEGER");

    private FakeDNodeServer fake;
    private final List<String> warnings = new ArrayList<>();
    // 진행 창이 떠 있는 동안 노드에 할 일입니다.
    private Consumer<XMNode> whileShown = DNodeRunFailureTest::runThread;

    private static void runThread(XMNode node) {
        if (node instanceof XMDNodePartitioning p) {
            p.new ThreadRun().run();
        } else {
            ((XMDNodeSampling) node).new ThreadRun().run();
        }
    }

    private static void stop(XMNode node) {
        if (node instanceof XMDNodePartitioning p) {
            p.StopRunning();
        } else {
            ((XMDNodeSampling) node).StopRunning();
        }
    }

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
            whileShown.accept(this);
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
            whileShown.accept(this);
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
    void partitioningIsErrorWhenTheRemoteRunFails(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = partitioning(home, dir);
            startFake(run, FakeDNodeServer.Outcome.FAILED);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
            assertEquals(1, fake.count(ApiPaths.RUN));
        }
    }

    @Test
    void samplingIsErrorWhenTheRemoteRunFails(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = sampling(home, dir);
            startFake(run, FakeDNodeServer.Outcome.FAILED);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
            assertEquals(1, fake.count(ApiPaths.RUN));
        }
    }

    @Test
    void partitioningIsErrorWhenARunIsAlreadyActive(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = partitioning(home, dir);
            startFake(run, FakeDNodeServer.Outcome.ACTIVE);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
        }
    }

    @Test
    void samplingIsErrorWhenARunIsAlreadyActive(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = sampling(home, dir);
            startFake(run, FakeDNodeServer.Outcome.ACTIVE);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
        }
    }

    enum Kind {
        PARTITIONING, SAMPLING
    }

    private Run prepare(Kind kind, TestHome home, Path dir) {
        return kind == Kind.PARTITIONING ? partitioning(home, dir) : sampling(home, dir);
    }

    // 실행 오류는 부르는 쪽이 안내하므로 노드가 먼저 안내하면 창이 두 번 뜹니다.
    @ParameterizedTest
    @CsvSource({"PARTITIONING,FAILED", "PARTITIONING,ACTIVE", "PARTITIONING,BUSY", "SAMPLING,FAILED",
        "SAMPLING,ACTIVE", "SAMPLING,BUSY", "SAMPLING,CLOSE_FAILS"})
    void aFailedRunIsAnErrorWithoutItsOwnNotice(Kind kind, FakeDNodeServer.Outcome outcome, @TempDir Path dir)
            throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = prepare(kind, home, dir);
            startFake(run, outcome);

            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
            assertEquals(List.of(), warnings);
        }
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void anUnreachableServerIsAnErrorWithoutItsOwnNotice(Kind kind, @TempDir Path dir) {
        try (TestHome home = new TestHome(dir)) {
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, prepare(kind, home, dir).run());
            assertEquals(List.of(), warnings);
        }
    }

    // 진행 창이 뜬 뒤에 서버가 멈춥니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void aConnectionLostDuringTheRunIsAnError(Kind kind, @TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = prepare(kind, home, dir);
            startFake(run, FakeDNodeServer.Outcome.DONE);
            whileShown = node -> {
                fake.close();
                runThread(node);
            };

            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
            assertEquals(List.of(), warnings);
        }
    }

    // 실행 설정이 맞지 않는 노드는 이유를 알리는 안내 하나만 띄웁니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void aNodeThatCannotRunShowsOneNotice(Kind kind, @TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = prepare(kind, home, dir);
            startFake(run, FakeDNodeServer.Outcome.NO_META);

            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());
            assertEquals(List.of(XMText.get("dnode.notInitialized")), warnings);
            assertEquals(0, fake.count(ApiPaths.RUN));
        }
    }

    // 중지한 실행은 서버가 성공으로 끝냈든 실패로 끝냈든 "실행 안 함"입니다.
    @ParameterizedTest
    @CsvSource({"PARTITIONING,DONE", "PARTITIONING,FAILED", "SAMPLING,DONE", "SAMPLING,FAILED"})
    void aStoppedRunIsNorunAndSilent(Kind kind, FakeDNodeServer.Outcome outcome, @TempDir Path dir)
            throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = prepare(kind, home, dir);
            startFake(run, outcome);
            whileShown = node -> {
                stop(node);
                runThread(node);
            };

            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());
            assertEquals(1, fake.count(ApiPaths.STOP_RUNNING));
            assertEquals(List.of(), warnings);
        }
    }

    // 서버의 실행은 중지 요청의 응답보다 먼저 끝날 수 있습니다. 중지한 실행은 이전 결과를 그대로 두므로 성공이 아닙니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void aRunThatEndsWhileTheStopIsSentIsNorun(Kind kind, @TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = prepare(kind, home, dir);
            startFake(run, FakeDNodeServer.Outcome.DONE);
            whileShown = node -> {
                fake.onStop = () -> runThread(node);
                stop(node);
            };

            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());
        }
    }

    // 진행 창을 닫으면 실행이 끝나기 전에 돌아옵니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void closingTheProgressWindowIsNorunAndSilent(Kind kind, @TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = prepare(kind, home, dir);
            startFake(run, FakeDNodeServer.Outcome.DONE);
            whileShown = node -> { };

            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());
            assertEquals(List.of(), warnings);
        }
    }

    // 앞 실행의 실패나 중지가 다음 실행의 결과에 남지 않습니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void eachRunStartsWithoutTheStateOfThePreviousRun(Kind kind, @TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = prepare(kind, home, dir);
            startFake(run, FakeDNodeServer.Outcome.FAILED);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());

            whileShown = node -> { };
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());

            whileShown = DNodeRunFailureTest::stop;
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run.run());

            whileShown = DNodeRunFailureTest::runThread;
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
        }
    }

    // 진행 창만 닫은 앞 실행이 아직 돌고 있으면 새 실행은 시작하지 않고 실패입니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void aRunWhileThePreviousOneIsAliveIsAnError(Kind kind, @TempDir Path dir) throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        Thread previous = new Thread(() -> {
            try {
                release.await();
            } catch (InterruptedException e) {
                // 테스트가 끝냅니다.
            }
        });
        previous.start();
        try (TestHome home = new TestHome(dir)) {
            Run run = prepare(kind, home, dir);
            startFake(run, FakeDNodeServer.Outcome.DONE);
            QueryNodeFields.set(run.node(),
                    kind == Kind.PARTITIONING ? XMDNodePartitioning.class : XMDNodeSampling.class, "m_threadRun",
                    previous);

            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
            assertEquals(List.of(), fake.paths);
            assertEquals(List.of(), warnings);
        } finally {
            release.countDown();
        }
    }

    // 실제 서버로 돕니다. 노드는 프로젝트를 다시 연 것처럼 설정 창 없이 실행합니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void aReopenedNodeRunsAndThenReportsAMissingInput(Kind kind, @TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            Run run = prepare(kind, home, dir);
            XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
                throw new AssertionError("start failed with exit " + code);
            }, () -> { });
            assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run.run());
            Path index = home.projectDir("prj").resolve("index");
            byte[] result = Files.readAllBytes(index.resolve("arc2.nidx"));
            Files.delete(index.resolve("arc1.nidx"));

            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run.run());
            assertArrayEquals(result, Files.readAllBytes(index.resolve("arc2.nidx")));
            assertEquals(List.of(), warnings);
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
