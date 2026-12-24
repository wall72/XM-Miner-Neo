package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.FloatValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.ProjectArcRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SchemaRequest;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetwork;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261224-rest-mnode-neural AC-3 (REQ-7, REQ-8, REQ-9)
// 실행 시작은 202이고 실행 중 진행 값·중지·상태는 답합니다. 실행 값이 잘못됐으면 레거시 Run을 부르지 않고 FAILED입니다.
@ExtendWith(OutputCaptureExtension.class)
class NeuralNodeRunEndpointTest extends NeuralNodeTestBase {

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    private static final String SENTINEL = "XM_SENTINEL_NEURAL_EXCEPTION_75";
    private static final String SENTINEL_CAUSE = "XM_SENTINEL_NEURAL_CAUSE_76";

    // Run만 막고 나머지(이름, 진행 값, 오차)는 실제 레거시입니다.
    private static class BlockingNeural extends XMBMNodeNeuralNetwork {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final AtomicInteger runs = new AtomicInteger();
        final List<String> order = new ArrayList<>();
        volatile boolean alive;
        volatile RuntimeException failure;

        private synchronized void record(String name) {
            order.add(Thread.currentThread().getName() + " " + name);
        }

        @Override
        public int Run() {
            record("Run");
            runs.incrementAndGet();
            alive = true;
            entered.countDown();
            try {
                release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (failure != null) {
                throw failure;
            }
            alive = false;
            return 0;
        }

        @Override
        public boolean IsRunning() {
            return alive;
        }

        @Override
        public void StopRunning() {
            release.countDown();
        }

        @Override
        public int GetPBMin() {
            record("GetPBMin");
            return 1;
        }

        @Override
        public int GetPBMax() {
            record("GetPBMax");
            return 84;
        }
    }

    private final List<BlockingNeural> made = new ArrayList<>();

    @AfterEach
    void releaseRuns() {
        made.forEach(n -> n.release.countDown());
    }

    private BlockingNeural blocking() {
        BlockingNeural legacy = new BlockingNeural();
        made.add(legacy);
        TestLegacyFactory.neuralNetworks = () -> legacy;
        return legacy;
    }

    private String openConfigured() throws IOException {
        String h = openNeural();
        assertEquals(204, post(neural(h, ApiPaths.PARAMETER_FILE_NAME), new NameRequest(PAR)).status());
        assertEquals(204,
                post(neural(h, ApiPaths.PROJECT_NAME), new ProjectArcRequest(PROJECT, "arc3")).status());
        return h;
    }

    private RawHttp.Response quick(String path) throws IOException {
        long start = System.nanoTime();
        RawHttp.Response r = post(path, null);
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(millis < 1000, path + " took " + millis + " ms");
        return r;
    }

    private float tss(String h) throws IOException {
        RawHttp.Response r = post(neural(h, ApiPaths.TSS_VALUE), null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), FloatValue.class).value();
    }

    @Test
    void runStartsAsynchronouslyAndAnswersWhileRunning() throws Exception {
        writeMeta(PAR, goodValues());
        BlockingNeural legacy = blocking();
        String h = openConfigured();
        // 지난 실행의 값은 실행 전에 초기화합니다.
        legacy.setTSSValue(7);
        legacy.SetPBvalue(9);

        RawHttp.Response started = quick(neural(h, ApiPaths.RUN));
        assertEquals(202, started.status(), started.body());
        assertTrue(legacy.entered.await(2, TimeUnit.SECONDS), "Run entered");
        assertEquals(List.of("xm-legacy-run GetPBMin", "xm-legacy-run GetPBMax", "xm-legacy-run Run"),
                legacy.order);
        assertEquals(RunStates.RUNNING, runStatus(ApiPaths.NEURALNETWORKS, h).state());
        assertEquals(0, value(quick(neural(h, ApiPaths.PB_VALUE))));
        assertEquals(0f, tss(h));
        assertEquals(1, value(quick(neural(h, ApiPaths.PB_MIN))));
        assertEquals(84, value(quick(neural(h, ApiPaths.PB_MAX))));
        legacy.setTSSValue(0.25);
        assertEquals(0.25f, tss(h));
        assertError(quick(neural(h, ApiPaths.RUN)), 409, ErrorCodes.RUN_ACTIVE, "second run");
        assertEquals(204, quick(neural(h, ApiPaths.STOP_RUNNING)).status());
        RunStatus done = awaitEnd(h);
        assertEquals(RunStates.DONE, done.state());
        assertEquals(0, done.result());
        assertEquals(1, legacy.runs.get());
    }

    @Test
    void aRunExceptionIsFailedWithoutItsMessage(CapturedOutput output) throws Exception {
        writeMeta(PAR, goodValues());
        BlockingNeural legacy = blocking();
        String h = openConfigured();
        legacy.failure = new IllegalStateException(SENTINEL, new RuntimeException(SENTINEL_CAUSE));
        legacy.release.countDown();
        assertEquals(202, post(neural(h, ApiPaths.RUN), null).status());
        RunStatus failed = awaitEnd(h);
        assertEquals(RunStates.FAILED, failed.state());
        assertEquals(-1, failed.result());
        Thread.sleep(100);
        for (String sentinel : new String[] {SENTINEL, SENTINEL_CAUSE}) {
            assertTrue(bodies.stream().noneMatch(b -> b.contains(sentinel)), "response body");
            assertFalse(output.getAll().contains(sentinel), "captured output");
        }
    }

    private Map<String, String> with(String... keysAndValues) {
        Map<String, String> m = goodValues();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            m.put(keysAndValues[i], keysAndValues[i + 1]);
        }
        return m;
    }

    @Test
    void badRunValuesFailWithoutRunningTheLegacy() throws Exception {
        BlockingNeural legacy = blocking();
        legacy.release.countDown();
        String h = openConfigured();
        Map<String, Map<String, String>> cases = new LinkedHashMap<>();
        cases.put("epoch 0", with("ENDINGEPOCH", "0"));
        cases.put("epoch text", with("ENDINGEPOCH", "x"));
        cases.put("learn rows null", with("NUMBER_OF_LEARN_DATA_SET", "null"));
        cases.put("test rows null", with("NUMBER_OF_TEST_DATA_SET", "null"));
        cases.put("negative rows", with("NUMBER_OF_LEARN_DATA_SET", "-1"));
        cases.put("iteration overflow", with("ENDINGEPOCH", "1073741823", "NUMBER_OF_LEARN_DATA_SET", "2"));
        cases.put("epoch max", with("ENDINGEPOCH", "2147483647"));
        cases.put("hidden node 0", with("HIDDENNODE", "0^2^2"));
        cases.put("hidden node 1001", with("HIDDENNODE", "1001^2^2"));
        cases.put("used second layer 0", with("HIDDENLAYERNUM", "2", "HIDDENNODE", "3^0^2"));
        cases.put("too few layer nodes", with("HIDDENLAYERNUM", "3", "HIDDENNODE", "3^3"));
        cases.put("layers 0", with("HIDDENLAYERNUM", "0"));
        cases.put("layers 4", with("HIDDENLAYERNUM", "4", "HIDDENNODE", "1^1^1^1"));
        for (String rate : new String[] {"ERRORCRITERIA", "LEARNINGRATE", "MOMENTUMRATE"}) {
            for (String bad : new String[] {"-0.1", "NaN", "Infinity", "x"}) {
                cases.put(rate + " " + bad, with(rate, bad));
            }
        }
        for (String key : goodValues().keySet()) {
            cases.put("missing " + key, with(key, null));
        }
        cases.put("test without weights", with("METHODLEARN", "false", "METHODTEST", "true"));
        cases.put("other project path", with("PROJECT_PATH", outside + "/"));
        cases.put("other project name", with("PROJECT_NAME", "q"));
        cases.put("bad arc", with("LEARNRESULT", "../arc2"));
        cases.put("bad network", with("NETWORK_NAME", "../net"));
        for (Map.Entry<String, Map<String, String>> c : cases.entrySet()) {
            writeMeta(PAR, c.getValue());
            assertEquals(202, post(neural(h, ApiPaths.RUN), null).status(), c.getKey());
            assertEquals(RunStates.FAILED, awaitEnd(h).state(), c.getKey());
            assertEquals(0, legacy.runs.get(), c.getKey());
        }
    }

    @Test
    void valuesAtTheEdgesRun() throws Exception {
        BlockingNeural legacy = blocking();
        legacy.release.countDown();
        String h = openConfigured();
        Path data = metaDir().resolveSibling("data");
        Files.createDirectories(data);
        List<Map<String, String>> cases = new ArrayList<>();
        cases.add(with("ENDINGEPOCH", "1", "HIDDENNODE", "1"));
        cases.add(with("HIDDENNODE", "1000", "ERRORCRITERIA", "0", "LEARNINGRATE", "0", "MOMENTUMRATE", "0"));
        cases.add(with("HIDDENLAYERNUM", "3", "HIDDENNODE", "1000^1^1000"));
        cases.add(with("HIDDENNODE", "3^0^0"));
        cases.add(with("ENDINGEPOCH", "1073741822", "NUMBER_OF_LEARN_DATA_SET", "2"));
        cases.add(with("METHODTEST", "true"));
        int runs = 0;
        for (Map<String, String> c : cases) {
            writeMeta(PAR, c);
            assertEquals(202, post(neural(h, ApiPaths.RUN), null).status());
            assertEquals(RunStates.DONE, awaitEnd(h).state(), c.toString());
            assertEquals(++runs, legacy.runs.get(), c.toString());
        }
        Files.writeString(data.resolve("net_nn.wqt"), "0.1\r\n");
        writeMeta(PAR, with("METHODLEARN", "false", "METHODTEST", "true"));
        assertEquals(202, post(neural(h, ApiPaths.RUN), null).status());
        assertEquals(RunStates.DONE, awaitEnd(h).state());
        assertEquals(++runs, legacy.runs.get());
    }

    // 실제 레거시 노드의 학습입니다. 호출자가 pb-min·pb-max를 부르지 않아도 끝까지 돌고 결과를 씁니다.
    @Test
    void theRealLegacyLearnsWithoutProgressCalls() throws Exception {
        try (XmTestProject project = new XmTestProject(home, PROJECT)) {
            long rows = project.extractCsv("xor.csv", 1,
                    XmTestProject.types("x1", "INTEGER", "x2", "INTEGER", "x3", "INTEGER"), true, "yyyy-MM-dd");
            writeMeta(PAR, with("PROJECT_PATH", project.userDir() + "/"));
            String h = openConfigured();
            assertEquals(204, post(neural(h, ApiPaths.SET_SCHEMA), new SchemaRequest(PROJECT, PAR)).status());
            assertEquals(202, post(neural(h, ApiPaths.RUN), null).status());
            RunStatus s = awaitEnd(h);
            assertEquals(RunStates.DONE, s.state());
            assertEquals(0, s.result());
            assertEquals(rows, TableDump.readRows(PROJECT, "arc2").size());
            assertTrue(Files.exists(project.projectDir().resolve("data/net_nn.wqt")), "weights");
        }
    }
}
