package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RegressionRequest;
import xmminer.xmapi.RegressionResult;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringValue;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261224-rest-mnode-regression AC-2 (REQ-5, REQ-8)
// 실행 시작은 202이고 작업 스레드가 Initialize, InitializeRunning, Run, Finalize를 차례로 부릅니다.
// 스키마는 한 요청에서 Initialize, SetSchema, Finalize입니다. 끝난 뒤와 예외 뒤에 잠금이 남지 않습니다.
@ExtendWith(OutputCaptureExtension.class)
class RegressionNodeRunEndpointTest extends RegressionNodeTestBase {

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    private static final String SENTINEL = "XM_SENTINEL_REGRESSION_EXCEPTION_41";
    private static final String SENTINEL_CAUSE = "XM_SENTINEL_REGRESSION_CAUSE_42";

    private static class BlockingRegression extends RecordingRegression {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        final List<String> threads = new ArrayList<>();
        volatile boolean alive;
        volatile RuntimeException failure;

        @Override
        synchronized void record(String name) {
            super.record(name);
            threads.add(Thread.currentThread().getName());
        }

        @Override
        public int InitializeRunning() {
            alive = true;
            return super.InitializeRunning();
        }

        @Override
        public int Run(String next, String y, String[] x, boolean intercept) {
            record("Run");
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

    private final List<BlockingRegression> made = new ArrayList<>();

    @AfterEach
    void releaseRuns() {
        made.forEach(n -> n.release.countDown());
    }

    private BlockingRegression blocking() {
        BlockingRegression legacy = new BlockingRegression();
        made.add(legacy);
        TestLegacyFactory.regressions = () -> legacy;
        return legacy;
    }

    private RawHttp.Response quick(String path, Object body) throws IOException {
        long start = System.nanoTime();
        RawHttp.Response r = post(path, body);
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(millis < 1000, path + " took " + millis + " ms");
        return r;
    }

    private String description(String h) throws IOException {
        RawHttp.Response r = post(regression(h, ApiPaths.PB_DESCRIPTION), null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), StringValue.class).value();
    }

    @Test
    void runStartsAsynchronouslyAndCallsTheLegacyInOrder() throws Exception {
        writeInput("4");
        BlockingRegression legacy = blocking();
        String h = openRegression();
        // 지난 실행의 진행 설명은 새 실행에 남지 않습니다.
        legacy.setProgress(100, "Finished!");

        RawHttp.Response started = quick(regression(h, ApiPaths.RUN), good());
        assertEquals(202, started.status(), started.body());
        assertTrue(legacy.entered.await(2, TimeUnit.SECONDS), "Run entered");
        assertEquals(List.of("Initialize", "InitializeRunning", "Run"), legacy.order());
        assertEquals(RunStates.RUNNING, runStatus(ApiPaths.REGRESSIONS, h).state());
        assertEquals("", description(h));
        assertEquals(1, value(quick(regression(h, ApiPaths.PB_VALUE), null)));
        legacy.setProgress(30, "Calculating");
        assertEquals("Calculating", description(h));
        assertEquals(30, value(quick(regression(h, ApiPaths.PB_VALUE), null)));
        assertError(quick(regression(h, ApiPaths.RUN), good()), 409, ErrorCodes.RUN_ACTIVE, "second run");
        assertBadRequest(quick(regression(h, ApiPaths.RESULT), null), "result while running");
        assertEquals(204, quick(regression(h, ApiPaths.STOP_RUNNING), null).status());
        RunStatus done = awaitEnd(h);
        assertEquals(RunStates.DONE, done.state());
        assertEquals(0, done.result());
        assertEquals(List.of("Initialize", "InitializeRunning", "Run", "Finalize"), legacy.order());
        assertEquals(List.of("xm-legacy-run"), legacy.threads.stream().distinct().toList());
        // 잠금이 남지 않습니다.
        assertEquals(200, quick(regression(h, ApiPaths.SET_SCHEMA), good()).status());
    }

    @Test
    void aRunExceptionIsFailedWithoutItsMessageAndReleasesTheLock(CapturedOutput output) throws Exception {
        writeInput("4");
        BlockingRegression legacy = blocking();
        legacy.failure = new IllegalStateException(SENTINEL, new RuntimeException(SENTINEL_CAUSE));
        legacy.release.countDown();
        String h = openRegression();
        assertEquals(202, post(regression(h, ApiPaths.RUN), good()).status());
        RunStatus failed = awaitEnd(h);
        assertEquals(RunStates.FAILED, failed.state());
        assertEquals(-1, failed.result());
        assertEquals(List.of("Initialize", "InitializeRunning", "Run", "Finalize"), legacy.order());
        assertEquals(200, post(regression(h, ApiPaths.SET_SCHEMA), good()).status());
        assertBadRequest(post(regression(h, ApiPaths.RESULT), null), "result of a failed run");
        Thread.sleep(100);
        for (String sentinel : new String[] {SENTINEL, SENTINEL_CAUSE}) {
            assertTrue(bodies.stream().noneMatch(b -> b.contains(sentinel)), "response body");
            assertFalse(output.getAll().contains(sentinel), "captured output");
        }
    }

    @Test
    void aSchemaExceptionIsAnErrorWithoutItsMessageAndReleasesTheLock(CapturedOutput output) throws Exception {
        writeInput("4");
        RecordingRegression legacy = new RecordingRegression() {
            @Override
            public int SetSchema(String next, String y, String[] x, boolean intercept) {
                record("SetSchema");
                throw new IllegalStateException(SENTINEL);
            }
        };
        TestLegacyFactory.regressions = () -> legacy;
        String h = openRegression();
        assertError(post(regression(h, ApiPaths.SET_SCHEMA), good()), 500, ErrorCodes.INTERNAL, "schema");
        assertEquals(List.of("Initialize", "SetSchema", "Finalize"), legacy.order());
        assertEquals(202, post(regression(h, ApiPaths.RUN), good()).status());
        assertEquals(RunStates.DONE, awaitEnd(h).state());
        assertTrue(bodies.stream().noneMatch(b -> b.contains(SENTINEL)), "response body");
        assertFalse(output.getAll().contains(SENTINEL), "captured output");
    }

    private static XmTestProject project(java.nio.file.Path home, String csv) {
        XmTestProject project = new XmTestProject(home, PROJECT);
        try {
            Files.write(project.sourceDir().resolve("reg.csv"), csv.getBytes(StandardCharsets.US_ASCII));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertTrue(project.extractCsv("reg.csv", 1,
                XmTestProject.types("x", "REAL", "w", "REAL", "y", "REAL", "s", "STRING"), true,
                "yyyy-MM-dd") > 0);
        return project;
    }

    private RegressionResult result(String h) throws IOException {
        RawHttp.Response r = post(regression(h, ApiPaths.RESULT), null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), RegressionResult.class);
    }

    private RunStatus run(String h, RegressionRequest request) throws Exception {
        assertEquals(202, post(regression(h, ApiPaths.RUN), request).status());
        return awaitEnd(h);
    }

    // 실제 레거시: 성공은 결과를 돌려주고, 특이행렬(상수 열과 절편)과 숫자 아닌 값은 성공이 아니며 결과도 없습니다.
    @Test
    void theRealLegacyReturnsResultsOnlyForASuccessfulRun() throws Exception {
        try (XmTestProject p = project(home, "x,w,y,s\n1,5,2,a\n2,5,3,b\n3,5,4,c\n4,5,5,d\n")) {
            String h = openRegression();
            assertEquals(200, post(regression(h, ApiPaths.SET_SCHEMA), request("y", "x")).status());
            RunStatus ok = run(h, request("y", "x"));
            assertEquals(RunStates.DONE, ok.state());
            assertEquals(0, ok.result());
            RegressionResult r = result(h);
            assertEquals(2, r.b().length);
            assertEquals(1.0, r.b()[0], 1e-9);
            assertEquals(1.0, r.b()[1], 1e-9);
            assertArrayEquals(new double[] {54, 54, 4}, r.ss(), 1e-6);

            RunStatus singular = run(h, request("y", "w"));
            assertEquals(RunStates.DONE, singular.state());
            assertEquals(-1, singular.result());
            assertBadRequest(post(regression(h, ApiPaths.RESULT), null), "result of a singular run");

            assertEquals(RunStates.FAILED, run(h, request("y", "s")).state());
            assertBadRequest(post(regression(h, ApiPaths.RESULT), null), "result of a non-numeric run");
            assertTrue(Files.exists(p.data("arc2")));
        }
    }
}
