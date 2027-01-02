package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ComputeCheckValue;
import xmminer.xmapi.ComputeCodes;
import xmminer.xmapi.ComputeSettingRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SamplingStatusRequest;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmlib.xmtable.CXMTableSaver;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute.XMBDNodeColumnCompute;

// SPEC-20270102-column-compute AC-5 (REQ-2, REQ-3, REQ-4, REQ-7)
// 설정 검사와 저장, 잘못된 입력 400, 잠금 409, 실행 202, 중지와 진행 값을 실제 노드로 봅니다.
@ExtendWith(OutputCaptureExtension.class)
class ColumnComputeEndpointTest extends SplitNodeTestBase {

    private static final String KIND = ApiPaths.COLUMNCOMPUTES;
    // 테스트 전용 센티널(실제 값이 아님).
    private static final String SENTINEL = "XM_SENTINEL_COMPUTE_81";

    // 풀 때까지 Run이 시작되지 않는 노드입니다. 그 밖은 실제 노드 그대로입니다.
    private static final class Gated extends XMBDNodeColumnCompute {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);
        volatile RuntimeException failure;

        @Override
        public int Run() {
            entered.countDown();
            try {
                release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            if (failure != null) {
                throw failure;
            }
            return super.Run();
        }
    }

    private final Gated gated = new Gated();

    @BeforeEach
    void writeTable() {
        writeColumns("a", "b");
        CXMTableSaver saver = new CXMTableSaver();
        saver.setFileStatus(PROJECT, "arc1");
        saver.createRowData("3x".getBytes(), new int[] {1, 1});
        saver.createRowData("45".getBytes(), new int[] {1, 1});
        saver.close();
    }

    @AfterEach
    void releaseRun() {
        gated.release.countDown();
    }

    private void writeColumns(String first, String second) {
        writeMeta("arc1", "[DATA_FILE]arc1", "[ROW_INDEX]arc1", "[NUMBER_OF_ROWS]2", "[NUMBER_OF_COLUMNS]2",
                "[COLUMN_INDEX]1^2", "[COLUMN_LIST]" + first + "^" + second,
                "[" + first + "]INTEGER^INFINITE^DISCRETE^CARDINAL^not_sorted^not_filtered^not_transformed^not_computed",
                "[" + second + "]STRING^FINITE^DISCRETE^NOMINAL^not_sorted^not_filtered^not_transformed^not_computed");
    }

    private RawHttp.Response call(String handle, String method, Object body) throws IOException {
        return post(path(KIND, handle, method), body);
    }

    private int status(String handle, String job) throws IOException {
        return value(call(handle, ApiPaths.FILE_STATUS, samplingStatus(job)));
    }

    private String edited() throws IOException {
        String handle = open(KIND);
        assertEquals(0, status(handle, "edit"));
        return handle;
    }

    private void save(String name, String formula) throws IOException {
        assertEquals(0, value(call(edited(), ApiPaths.SAVE_SETTINGS, new ComputeSettingRequest(name, formula))));
    }

    private ComputeSettingRequest settings(String handle) throws IOException {
        RawHttp.Response r = call(handle, ApiPaths.SETTINGS, null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), ComputeSettingRequest.class);
    }

    private ComputeCheckValue check(String handle, String name, String formula) throws IOException {
        RawHttp.Response r = call(handle, ApiPaths.CHECK_SETTINGS, new ComputeSettingRequest(name, formula));
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), ComputeCheckValue.class);
    }

    private String[] strings(String handle, String method) throws IOException {
        RawHttp.Response r = call(handle, method, null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), StringArrayValue.class).value();
    }

    private void start(String handle) throws IOException {
        long begin = System.nanoTime();
        RawHttp.Response r = call(handle, ApiPaths.RUN, null);
        assertEquals(202, r.status(), r.body());
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - begin) < 1000, "202를 기다리지 않음");
    }

    private RunStatus awaitEnd(String handle) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        RunStatus s = runStatus(KIND, handle);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = runStatus(KIND, handle);
        }
        return s;
    }

    private void assertDone(String handle, int result) throws Exception {
        assertEquals(new RunStatus(RunStates.DONE, result, false), awaitEnd(handle));
    }

    private void assertBadRequest(RawHttp.Response r, String what) {
        assertEquals(400, r.status(), what + " " + r.body());
        assertFalse(r.body().contains(SENTINEL), what);
    }

    private boolean resultExists() {
        return Files.exists(metaDir().resolveSibling("data").resolve("arc2.data"));
    }

    private String openGated() throws IOException {
        save("n", "a*2");
        TestLegacyFactory.columnComputes = () -> gated;
        String handle = open(KIND);
        assertEquals(0, status(handle, "run"));
        start(handle);
        return handle;
    }

    @Test
    void settingsAreCheckedSavedAndComputed() throws Exception {
        String handle = edited();
        assertArrayEquals(new String[] {"a", "b"}, strings(handle, ApiPaths.COLUMN_LIST));
        assertArrayEquals(new String[] {"INTEGER", "STRING"}, strings(handle, ApiPaths.COLUMN_TYPE));
        assertEquals(new ComputeSettingRequest("", ""), settings(handle));
        assertEquals(new ComputeCheckValue(ComputeCodes.OK, -1), check(handle, "합", "a+b"));
        assertEquals(0, value(call(handle, ApiPaths.SAVE_SETTINGS, new ComputeSettingRequest("합", "a+b"))));
        assertEquals(new ComputeSettingRequest("합", "a+b"), settings(handle));
        assertEquals(new ComputeSettingRequest("합", "a+b"), settings(edited()));
        assertFalse(resultExists());

        String run = open(KIND);
        assertEquals(0, status(run, "run"));
        start(run);
        assertDone(run, 0);
        assertEquals(List.of("3|x|", "4|5|9.0"), TableDump.readRows(PROJECT, "arc2"));
        assertEquals(0, value(call(run, ApiPaths.PB_MIN, null)));
        assertEquals(2, value(call(run, ApiPaths.PB_MAX, null)));
        assertEquals(2, value(call(run, ApiPaths.PB_VALUE, null)));
    }

    @Test
    void checkingAnswersTheReasonAndThePosition() throws IOException {
        String handle = edited();
        List<Path> before = tree();
        assertEquals(new ComputeCheckValue(ComputeCodes.NAME_EMPTY, -1), check(handle, "", "a"));
        assertEquals(new ComputeCheckValue(ComputeCodes.NAME_DUPLICATE, -1), check(handle, "b", "a"));
        assertEquals(new ComputeCheckValue(ComputeCodes.FORMULA_EMPTY, 0), check(handle, "n", ""));
        assertEquals(new ComputeCheckValue(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 2), check(handle, "n", "a+" + SENTINEL));
        assertTrue(bodies.stream().noneMatch(b -> b.contains(SENTINEL)));
        assertEquals(before, tree());
    }

    @Test
    void invalidRequestsAre400AndWriteNothing() throws IOException {
        List<Path> before = tree();
        String fresh = open(KIND);
        ComputeSettingRequest good = new ComputeSettingRequest("n", "a");
        for (String method : new String[] {ApiPaths.CHECK_SETTINGS, ApiPaths.SAVE_SETTINGS}) {
            assertBadRequest(call(fresh, method, good), "file-status 전 " + method);
        }
        for (String method : new String[] {ApiPaths.SETTINGS, ApiPaths.COLUMN_LIST, ApiPaths.COLUMN_TYPE, ApiPaths.RUN}) {
            assertBadRequest(call(fresh, method, null), "file-status 전 " + method);
        }
        for (SamplingStatusRequest bad : new SamplingStatusRequest[] {
            new SamplingStatusRequest("../" + SENTINEL, "arc1", "arc2", "edit"),
            new SamplingStatusRequest(PROJECT, "../" + SENTINEL, "arc2", "edit"),
            new SamplingStatusRequest(PROJECT, "arc1", "a/" + SENTINEL, "edit"),
            new SamplingStatusRequest(PROJECT, "arc1", null, "edit"),
            new SamplingStatusRequest(PROJECT, "arc1", "arc2", SENTINEL),
            new SamplingStatusRequest(PROJECT, "arc1", "arc2", null)}) {
            assertBadRequest(call(fresh, ApiPaths.FILE_STATUS, bad), bad.toString());
        }
        String handle = edited();
        for (String method : new String[] {ApiPaths.CHECK_SETTINGS, ApiPaths.SAVE_SETTINGS}) {
            assertBadRequest(call(handle, method, new ComputeSettingRequest(null, "a")), method);
            assertBadRequest(call(handle, method, new ComputeSettingRequest("n", null)), method);
            assertBadRequest(RawHttp.postJson(port, path(KIND, handle, method), "{" + SENTINEL), method);
        }
        for (ComputeSettingRequest bad : new ComputeSettingRequest[] {new ComputeSettingRequest("a", "a"),
            new ComputeSettingRequest("DATA_FILE", "a"), new ComputeSettingRequest("n", SENTINEL),
            new ComputeSettingRequest("n", "a\n[DATA_FILE]" + SENTINEL)}) {
            assertBadRequest(call(handle, ApiPaths.SAVE_SETTINGS, bad), bad.toString());
        }
        assertEquals(before, tree());
    }

    @Test
    void aNameIsLimitedTo255Characters() throws IOException {
        String handle = edited();
        String longest = "가".repeat(255);
        List<Path> before = tree();
        assertEquals(new ComputeCheckValue(ComputeCodes.NAME_INVALID, -1), check(handle, longest + "나", "a"));
        assertBadRequest(call(handle, ApiPaths.SAVE_SETTINGS, new ComputeSettingRequest(longest + "나", "a")), "256자");
        assertEquals(before, tree());
        assertEquals(new ComputeCheckValue(ComputeCodes.OK, -1), check(handle, longest, "a"));
        assertEquals(0, value(call(handle, ApiPaths.SAVE_SETTINGS, new ComputeSettingRequest(longest, "a"))));
        assertEquals(longest, settings(edited()).name());
    }

    // 실행용 file-status가 성공하지 않은 핸들은 실행을 시작하지 않습니다.
    @Test
    void runNeedsARunFileStatusThatSucceeded() throws IOException {
        String handle = open(KIND);
        assertEquals(1, status(handle, "run"), "저장한 설정 없음");
        assertBadRequest(call(handle, ApiPaths.RUN, null), "설정 없음");
        save("n", "a*2");
        assertEquals(0, status(handle, "run"));
        assertEquals(0, status(handle, "edit"));
        assertBadRequest(call(handle, ApiPaths.RUN, null), "edit 뒤");
        writeColumns("a", "c");
        assertEquals(2, status(handle, "run"), "입력 컬럼이 바뀜");
        assertBadRequest(call(handle, ApiPaths.RUN, null), "입력 컬럼이 바뀜");
        assertEquals(RunStates.FAILED, runStatus(KIND, handle).state());
        assertFalse(resultExists());
    }

    @Test
    void anotherKindOfHandleIsNotFound() throws IOException {
        assertEquals(404, call(open(ApiPaths.SAMPLINGS), ApiPaths.SETTINGS, null).status());
    }

    @Test
    void whileRunningProgressAnswersAndOtherCallsAre409() throws Exception {
        String other = edited();
        String handle = openGated();
        assertTrue(gated.entered.await(2, TimeUnit.SECONDS));
        assertEquals(RunStates.RUNNING, runStatus(KIND, handle).state());
        assertEquals(0, value(call(handle, ApiPaths.PB_MIN, null)));
        assertEquals(2, value(call(handle, ApiPaths.PB_MAX, null)));
        assertEquals(0, value(call(handle, ApiPaths.PB_VALUE, null)));
        RawHttp.Response second = call(handle, ApiPaths.RUN, null);
        assertEquals(409, second.status(), second.body());
        assertEquals(ErrorCodes.RUN_ACTIVE, second.error().code());
        RawHttp.Response busy = call(other, ApiPaths.SAVE_SETTINGS, new ComputeSettingRequest("m", "a"));
        assertEquals(409, busy.status(), busy.body());
        assertEquals(ErrorCodes.BUSY, busy.error().code());
        gated.release.countDown();
        assertDone(handle, 0);
        assertEquals(List.of("3|x|6.0", "4|5|8.0"), TableDump.readRows(PROJECT, "arc2"));
    }

    // 계산이 시작되기 전에 온 중지도 지켜지고, 같은 핸들을 다시 실행하면 지난 중지가 남지 않습니다.
    @Test
    void stoppingEndsTheRunAndDoesNotBlockTheNextOne() throws Exception {
        String handle = openGated();
        assertTrue(gated.entered.await(2, TimeUnit.SECONDS));
        assertEquals(204, call(handle, ApiPaths.STOP_RUNNING, null).status());
        gated.release.countDown();
        assertDone(handle, XMBDNodeColumnCompute.STOPPED);
        assertFalse(resultExists());
        start(handle);
        assertDone(handle, 0);
        assertEquals(2, value(call(handle, ApiPaths.PB_VALUE, null)));
        assertTrue(resultExists());
    }

    @Test
    void aRunExceptionIsFailedWithoutItsMessage(CapturedOutput output) throws Exception {
        gated.failure = new IllegalStateException(SENTINEL);
        gated.release.countDown();
        String handle = openGated();
        assertEquals(new RunStatus(RunStates.FAILED, RunStates.FAILED_RESULT, false), awaitEnd(handle));
        assertTrue(bodies.stream().noneMatch(b -> b.contains(SENTINEL)));
        assertFalse(output.getAll().contains(SENTINEL));
    }
}
