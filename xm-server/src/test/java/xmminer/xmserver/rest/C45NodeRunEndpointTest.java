package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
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
import xmminer.xmapi.ModelRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.TreeValue;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261224-rest-mnode-c45 AC-3 (REQ-7, REQ-8, REQ-9)
// 실행 시작은 202이고 실행 중 진행 값·중지·상태는 답합니다. 실행 값이 잘못됐으면 레거시 Run을 부르지 않고 FAILED입니다.
@ExtendWith(OutputCaptureExtension.class)
class C45NodeRunEndpointTest extends C45NodeTestBase {

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    private static final String SENTINEL = "XM_SENTINEL_C45_EXCEPTION_85";
    private static final String SENTINEL_CAUSE = "XM_SENTINEL_C45_CAUSE_86";

    // Run만 막고 나머지(이름, 진행 값)는 실제 레거시입니다.
    private static class BlockingC45 extends XMBMNodeC45 {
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
        public void Setm_sProjectName(String project) {
            record("project " + project);
            super.Setm_sProjectName(project);
        }

        @Override
        public void Setms_modelname(String model) {
            record("model " + model);
            super.Setms_modelname(model);
        }

        @Override
        public int GetPBMin() {
            record("GetPBMin");
            return super.GetPBMin();
        }

        @Override
        public int GetPBMax() {
            record("GetPBMax");
            return super.GetPBMax();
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
    }

    private final List<BlockingC45> made = new ArrayList<>();

    @AfterEach
    void releaseRuns() {
        made.forEach(n -> n.release.countDown());
    }

    private BlockingC45 blocking() {
        BlockingC45 legacy = new BlockingC45();
        made.add(legacy);
        TestLegacyFactory.c45s = () -> legacy;
        return legacy;
    }

    private RawHttp.Response quick(String path, Object body) throws IOException {
        long start = System.nanoTime();
        RawHttp.Response r = post(path, body);
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(millis < 1000, path + " took " + millis + " ms");
        return r;
    }

    private void writeData(String rows) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("NUMBER_OF_ROWS", rows);
        writeMeta("arc1", data);
    }

    @Test
    void runStartsAsynchronouslyAndAnswersWhileRunning() throws Exception {
        writeMeta(PAR, goodValues());
        writeData("4");
        BlockingC45 legacy = blocking();
        String h = openC45();
        ModelRequest model = new ModelRequest(PROJECT, MODEL);
        RawHttp.Response started = quick(c45(h, ApiPaths.RUN), model);
        assertEquals(202, started.status(), started.body());
        assertTrue(legacy.entered.await(2, TimeUnit.SECONDS), "Run entered");
        assertEquals(List.of("xm-legacy-run project " + PROJECT, "xm-legacy-run model " + MODEL,
                "xm-legacy-run GetPBMin", "xm-legacy-run GetPBMax", "xm-legacy-run Run"), legacy.order);
        assertEquals(RunStates.RUNNING, runStatus(ApiPaths.C45S, h).state());
        assertEquals(1, value(quick(c45(h, ApiPaths.PB_VALUE), null)));
        assertEquals(1, value(quick(c45(h, ApiPaths.PB_MIN), null)));
        assertEquals(50, value(quick(c45(h, ApiPaths.PB_MAX), null)));
        assertError(quick(c45(h, ApiPaths.RUN), model), 409, ErrorCodes.RUN_ACTIVE, "second run");
        assertEquals(204, quick(c45(h, ApiPaths.STOP_RUNNING), null).status());
        RunStatus done = awaitEnd(h);
        assertEquals(RunStates.DONE, done.state());
        assertEquals(0, done.result());
        assertEquals(1, legacy.runs.get());
    }

    @Test
    void aRunExceptionIsFailedWithoutItsMessage(CapturedOutput output) throws Exception {
        writeMeta(PAR, goodValues());
        writeData("4");
        BlockingC45 legacy = blocking();
        String h = openC45();
        legacy.failure = new IllegalStateException(SENTINEL, new RuntimeException(SENTINEL_CAUSE));
        legacy.release.countDown();
        assertEquals(202, run(h).status());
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

    private Map<String, String> testOnly(String treegen, String status, String... more) {
        Map<String, String> m = with("METHODLEARN", "false", "METHODTEST", "true", "TREEGEN", treegen,
                "METHODSTATUS", status, "LEARNED_ARCNAME", "arc1");
        for (int i = 0; i < more.length; i += 2) {
            m.put(more[i], more[i + 1]);
        }
        return m;
    }

    private void assertFailsWithoutRunning(BlockingC45 legacy, String h, String what) throws Exception {
        assertEquals(202, run(h).status(), what);
        assertEquals(RunStates.FAILED, awaitEnd(h).state(), what);
        assertEquals(0, legacy.runs.get(), what);
    }

    @Test
    void badRunValuesFailWithoutRunningTheLegacy() throws Exception {
        BlockingC45 legacy = blocking();
        legacy.release.countDown();
        String h = openC45();
        writeData("4");
        Map<String, Map<String, String>> cases = new LinkedHashMap<>();
        for (String bad : new String[] {"0", "-0.1", "1.5", "1.0001", "NaN", "Infinity", "x"}) {
            cases.put("CF " + bad, with("CF", bad));
        }
        for (String key : new String[] {"MINOBS", "REDUNDANCY"}) {
            for (String bad : new String[] {"0", "-1", "x", "1.5"}) {
                cases.put(key + " " + bad, with(key, bad));
            }
        }
        for (String bad : new String[] {"-0.01", "1.01", "NaN", "x"}) {
            cases.put("SIGTHRESH " + bad, with("SIGTHRESH", bad));
        }
        for (String key : goodValues().keySet()) {
            cases.put("missing " + key, with(key, null));
        }
        cases.put("status text", with("METHODSTATUS", "x"));
        cases.put("other project path", with("PROJECT_PASS", outside + "/"));
        cases.put("bad learn arc", with("LEARNDATA", "../arc1"));
        cases.put("bad result arc", with("TESTRESULT", "a/b"));
        cases.put("no learn data meta", with("LEARNDATA", "arc9"));
        cases.put("no test data meta", with("METHODTEST", "true", "TESTDATA", "arc9"));
        for (Map.Entry<String, Map<String, String>> c : cases.entrySet()) {
            writeMeta(PAR, c.getValue());
            assertFailsWithoutRunning(legacy, h, c.getKey());
        }
        writeMeta(PAR, goodValues());
        for (String rows : new String[] {"null", "-1", "x", ""}) {
            writeData(rows);
            assertFailsWithoutRunning(legacy, h, "rows '" + rows + "'");
        }
        writeMeta("arc1", Map.of("COLUMN_LIST", "a"));
        assertFailsWithoutRunning(legacy, h, "rows missing");
        Files.delete(metaDir().resolve(PAR + ".meta"));
        assertFailsWithoutRunning(legacy, h, "no parameter meta");
    }

    // 학습 없이 테스트만 하면 그 방식의 학습 결과(파일, 상태, 학습 arc 이름)가 있어야 합니다(D-3).
    @Test
    void testOnlyWithoutALearnedResultFails() throws Exception {
        BlockingC45 legacy = blocking();
        legacy.release.countDown();
        String h = openC45();
        writeData("4");
        Files.createDirectories(dataDir());
        writeMeta(PAR, testOnly("true", "17"));
        assertFailsWithoutRunning(legacy, h, "no tree file");
        writeMeta(PAR, testOnly("false", "33"));
        assertFailsWithoutRunning(legacy, h, "no rule file");
        Files.writeString(dataDir().resolve(MODEL + ".tree"), "x");
        writeMeta(PAR, testOnly("true", "0"));
        assertFailsWithoutRunning(legacy, h, "tree status 0");
        writeMeta(PAR, testOnly("true", "16"));
        assertFailsWithoutRunning(legacy, h, "tree status 16");
        writeMeta(PAR, testOnly("true", "17", "LEARNED_ARCNAME", null));
        assertFailsWithoutRunning(legacy, h, "no learned arc");
        Files.writeString(dataDir().resolve(MODEL + ".rule"), "x");
        writeMeta(PAR, testOnly("false", "18"));
        assertFailsWithoutRunning(legacy, h, "rule status 18");
        writeMeta(PAR, testOnly("false", "32"));
        assertFailsWithoutRunning(legacy, h, "rule status 32");
    }

    @Test
    void valuesAtTheEdgesRun() throws Exception {
        BlockingC45 legacy = blocking();
        legacy.release.countDown();
        String h = openC45();
        writeData("0");
        Files.createDirectories(dataDir());
        Files.writeString(dataDir().resolve(MODEL + ".tree"), "x");
        Files.writeString(dataDir().resolve(MODEL + ".rule"), "x");
        List<Map<String, String>> cases = new ArrayList<>();
        cases.add(goodValues());
        cases.add(with("CF", "1", "MINOBS", "1", "REDUNDANCY", "1", "SIGTHRESH", "0"));
        cases.add(with("CF", "0.0001", "SIGTHRESH", "1", "MINOBS", "100000"));
        cases.add(with("METHODTEST", "true", "TREEGEN", "false"));
        cases.add(testOnly("true", "17"));
        cases.add(testOnly("false", "33"));
        cases.add(with("METHODLEARN", "false", "METHODTEST", "false"));
        int runs = 0;
        for (Map<String, String> c : cases) {
            writeMeta(PAR, c);
            assertEquals(202, run(h).status());
            assertEquals(RunStates.DONE, awaitEnd(h).state(), c.toString());
            assertEquals(++runs, legacy.runs.get(), c.toString());
        }
    }

    // 실제 레거시 노드의 학습과 테스트, 그리고 트리 읽기입니다. 값은 REST 쓰기 한 번으로 저장합니다.
    @Test
    void theRealLegacyLearnsAndItsTreeIsRead() throws Exception {
        try (XmTestProject project = new XmTestProject(home, PROJECT)) {
            long rows = project.extractCsv("c45_data_adult.csv", 1, XmTestProject.types("age", "INTEGER",
                    "fnlwgt", "INTEGER", "education-num", "INTEGER", "capital-gain", "INTEGER", "capital-loss",
                    "INTEGER", "hours-per-week", "INTEGER"), true, "yyyy-MM-dd");
            String h = openC45();
            Map<String, String> values = with("METHODTEST", "true", "COLUMN_LIST", "age^workclass^class",
                    "COLUMN_TYPE", "INTEGER^STRING^STRING");
            writeMeta(PAR, values);
            assertEquals(202, run(h).status());
            RunStatus s = awaitEnd(h);
            assertEquals(RunStates.DONE, s.state());
            assertEquals(0, s.result());
            // 결과 arc 메타는 속성 창이 쓰므로, 여기서는 실행이 쓴 결과 데이터 파일을 봅니다.
            assertTrue(rows > 0);
            assertTrue(Files.size(project.data("arc2")) > 0, "learn result");
            assertTrue(Files.size(project.data("arc3")) > 0, "test result");

            RawHttp.Response tree = post(c45(h, ApiPaths.TREE), new ModelRequest(PROJECT, MODEL));
            assertEquals(200, tree.status(), tree.body());
            TreeValue value = JSON.readValue(tree.body(), TreeValue.class);
            XMBMNodeC45 local = new XMBMNodeC45();
            local.Setm_sProjectName(PROJECT);
            local.Setms_modelname(MODEL);
            assertEquals(local.GetTreeSize(), value.lines().length);
            assertTrue(value.lines().length > 0);
            for (int i = 0; i < value.lines().length; i++) {
                assertEquals(local.GetTreeString(i), value.lines()[i]);
                assertEquals(local.GetIndentNum(i), value.indents()[i]);
            }
            RawHttp.Response status = post(c45(h, ApiPaths.METHOD_STATUS), new ModelRequest(PROJECT, MODEL));
            assertEquals(18, value(status));
        }
    }
}
