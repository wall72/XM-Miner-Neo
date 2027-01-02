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
import xmminer.xmapi.EpisodeCheckValue;
import xmminer.xmapi.EpisodeCodes;
import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SamplingStatusRequest;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmlib.xmtable.CXMTableSaver;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule.XMBMNodeEpisodeRule;

// SPEC-20270102-episode-rule AC-6 (REQ-2, REQ-3, REQ-4, REQ-7)
// 설정 검사와 저장, 잘못된 입력 400, 잠금 409, 실행 202, 중지와 진행 값을 실제 노드로 봅니다.
@ExtendWith(OutputCaptureExtension.class)
class EpisodeRuleEndpointTest extends SplitNodeTestBase {

    private static final String KIND = ApiPaths.EPISODERULES;
    // 테스트 전용 센티널(실제 값이 아님).
    private static final String SENTINEL = "XM_SENTINEL_EPISODE_82";
    private static final EpisodeSettingRequest GOOD = new EpisodeSettingRequest("t", "e", "3", EpisodeCodes.SECOND,
            "0", "0", 2);
    private static final List<String> RULES = List.of("A|B|2|0.500000|0.666667");

    // 풀 때까지 Run이 시작되지 않는 노드입니다. 그 밖은 실제 노드 그대로입니다.
    private static final class Gated extends XMBMNodeEpisodeRule {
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
    void writeInput() {
        writeColumns("t", "e");
        writeRows("1A", "2B");
    }

    @AfterEach
    void releaseRun() {
        gated.release.countDown();
    }

    private void writeRows(String... rows) {
        CXMTableSaver saver = new CXMTableSaver();
        saver.setFileStatus(PROJECT, "arc1");
        for (String row : rows) {
            saver.createRowData(row.getBytes(), new int[] {1, 1});
        }
        saver.close();
    }

    private void writeColumns(String first, String second) {
        writeMeta("arc1", "[DATA_FILE]arc1", "[ROW_INDEX]arc1", "[NUMBER_OF_ROWS]2", "[NUMBER_OF_COLUMNS]2",
                "[COLUMN_INDEX]1^2", "[COLUMN_LIST]" + first + "^" + second,
                "[" + first + "]INTEGER^INFINITE^DISCRETE^CARDINAL^not_sorted^not_filtered^not_transformed^not_computed",
                "[" + second + "]STRING^FINITE^DISCRETE^NOMINAL^not_sorted^not_filtered^not_transformed^not_computed");
    }

    private static EpisodeSettingRequest with(String time, String event, String window, String unit, String frequency,
            String confidence, int length) {
        return new EpisodeSettingRequest(time, event, window, unit, frequency, confidence, length);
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

    private void save(EpisodeSettingRequest settings) throws IOException {
        assertEquals(0, value(call(edited(), ApiPaths.SAVE_SETTINGS, settings)));
    }

    private EpisodeSettingRequest settings(String handle) throws IOException {
        RawHttp.Response r = call(handle, ApiPaths.SETTINGS, null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), EpisodeSettingRequest.class);
    }

    private String check(String handle, EpisodeSettingRequest settings) throws IOException {
        RawHttp.Response r = call(handle, ApiPaths.CHECK_SETTINGS, settings);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), EpisodeCheckValue.class).code();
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
        save(GOOD);
        TestLegacyFactory.episodeRules = () -> gated;
        String handle = open(KIND);
        assertEquals(0, status(handle, "run"));
        start(handle);
        return handle;
    }

    @Test
    void settingsAreCheckedSavedAndMined() throws Exception {
        String handle = edited();
        assertArrayEquals(new String[] {"t", "e"}, strings(handle, ApiPaths.COLUMN_LIST));
        assertArrayEquals(new String[] {"INTEGER", "STRING"}, strings(handle, ApiPaths.COLUMN_TYPE));
        assertEquals(with("", "", "10", EpisodeCodes.MINUTE, "1", "60", 5), settings(handle));
        assertEquals(EpisodeCodes.OK, check(handle, GOOD));
        assertEquals(0, value(call(handle, ApiPaths.SAVE_SETTINGS, GOOD)));
        assertEquals(GOOD, settings(handle));
        assertEquals(GOOD, settings(edited()));
        assertFalse(resultExists());

        String run = open(KIND);
        assertEquals(0, status(run, "run"));
        start(run);
        assertDone(run, 0);
        assertEquals(RULES, TableDump.readRows(PROJECT, "arc2"));
        assertEquals(0, value(call(run, ApiPaths.PB_MIN, null)));
        assertEquals(100, value(call(run, ApiPaths.PB_MAX, null)));
        assertEquals(100, value(call(run, ApiPaths.PB_VALUE, null)));
    }

    // 결과 코드가 그대로 전해져 클라이언트가 이유를 알립니다.
    @Test
    void aFailedRunAnswersItsReason() throws Exception {
        save(GOOD);
        writeRows("xA", "2B");
        String run = open(KIND);
        assertEquals(0, status(run, "run"));
        start(run);
        assertDone(run, EpisodeCodes.RESULT_BAD_TIME);
        writeRows("1A", "2 ");
        start(run);
        assertDone(run, EpisodeCodes.RESULT_EMPTY_EVENT);
        assertFalse(resultExists());
    }

    @Test
    void checkingAnswersTheReason() throws IOException {
        String handle = edited();
        List<Path> before = tree();
        assertEquals(EpisodeCodes.TIME_EMPTY, check(handle, with("", "e", "3", "SECOND", "0", "0", 2)));
        assertEquals(EpisodeCodes.TIME_TYPE, check(handle, with("e", "e", "3", "SECOND", "0", "0", 2)));
        assertEquals(EpisodeCodes.EVENT_UNKNOWN, check(handle, with("t", SENTINEL, "3", "SECOND", "0", "0", 2)));
        assertEquals(EpisodeCodes.UNIT_INVALID, check(handle, with("t", "e", "3", SENTINEL, "0", "0", 2)));
        assertTrue(bodies.stream().noneMatch(b -> b.contains(SENTINEL)));
        assertEquals(before, tree());
    }

    @Test
    void invalidRequestsAre400AndWriteNothing() throws IOException {
        List<Path> before = tree();
        String fresh = open(KIND);
        for (String method : new String[] {ApiPaths.CHECK_SETTINGS, ApiPaths.SAVE_SETTINGS}) {
            assertBadRequest(call(fresh, method, GOOD), "file-status 전 " + method);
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
            for (EpisodeSettingRequest missing : new EpisodeSettingRequest[] {
                with(null, "e", "3", "SECOND", "0", "0", 2), with("t", null, "3", "SECOND", "0", "0", 2),
                with("t", "e", null, "SECOND", "0", "0", 2), with("t", "e", "3", null, "0", "0", 2),
                with("t", "e", "3", "SECOND", null, "0", 2), with("t", "e", "3", "SECOND", "0", null, 2)}) {
                assertBadRequest(call(handle, method, missing), method + missing);
            }
            assertBadRequest(RawHttp.postJson(port, path(KIND, handle, method), "{" + SENTINEL), method);
        }
        for (EpisodeSettingRequest bad : new EpisodeSettingRequest[] {
            with("t\n[DATA_FILE]" + SENTINEL, "e", "3", "SECOND", "0", "0", 2),
            with("t", SENTINEL, "3", "SECOND", "0", "0", 2), with("t", "e", "0", "SECOND", "0", "0", 2),
            with("t", "e", "3", SENTINEL, "0", "0", 2), with("t", "e", "3", "SECOND", "101", "0", 2),
            with("t", "e", "3", "SECOND", "0", "-1", 2), with("t", "e", "3", "SECOND", "0", "0", 9)}) {
            assertBadRequest(call(handle, ApiPaths.SAVE_SETTINGS, bad), bad.toString());
        }
        assertEquals(before, tree());
    }

    // 실행용 file-status가 성공하지 않은 핸들은 실행을 시작하지 않습니다.
    @Test
    void runNeedsARunFileStatusThatSucceeded() throws IOException {
        String handle = open(KIND);
        assertEquals(EpisodeCodes.RESULT_FAILED, status(handle, "run"), "저장한 설정 없음");
        assertBadRequest(call(handle, ApiPaths.RUN, null), "설정 없음");
        save(GOOD);
        assertEquals(0, status(handle, "run"));
        assertEquals(0, status(handle, "edit"));
        assertBadRequest(call(handle, ApiPaths.RUN, null), "edit 뒤");
        writeColumns("t", "f");
        assertEquals(EpisodeCodes.RESULT_CHANGED, status(handle, "run"), "입력 컬럼이 바뀜");
        assertBadRequest(call(handle, ApiPaths.RUN, null), "입력 컬럼이 바뀜");
        assertEquals(RunStates.FAILED, runStatus(KIND, handle).state());
        assertFalse(resultExists());
    }

    @Test
    void anotherKindOfHandleIsNotFound() throws IOException {
        assertEquals(404, call(open(ApiPaths.COLUMNCOMPUTES), ApiPaths.SETTINGS, null).status());
    }

    @Test
    void whileRunningProgressAnswersAndOtherCallsAre409() throws Exception {
        String other = edited();
        String handle = openGated();
        assertTrue(gated.entered.await(2, TimeUnit.SECONDS));
        assertEquals(RunStates.RUNNING, runStatus(KIND, handle).state());
        assertEquals(0, value(call(handle, ApiPaths.PB_MIN, null)));
        assertEquals(100, value(call(handle, ApiPaths.PB_MAX, null)));
        assertEquals(0, value(call(handle, ApiPaths.PB_VALUE, null)));
        RawHttp.Response second = call(handle, ApiPaths.RUN, null);
        assertEquals(409, second.status(), second.body());
        assertEquals(ErrorCodes.RUN_ACTIVE, second.error().code());
        RawHttp.Response busy = call(other, ApiPaths.SAVE_SETTINGS, GOOD);
        assertEquals(409, busy.status(), busy.body());
        assertEquals(ErrorCodes.BUSY, busy.error().code());
        gated.release.countDown();
        assertDone(handle, 0);
        assertEquals(RULES, TableDump.readRows(PROJECT, "arc2"));
    }

    // 계산이 시작되기 전에 온 중지도 지켜지고, 같은 핸들을 다시 실행하면 지난 중지가 남지 않습니다.
    @Test
    void stoppingEndsTheRunAndDoesNotBlockTheNextOne() throws Exception {
        String handle = openGated();
        assertTrue(gated.entered.await(2, TimeUnit.SECONDS));
        assertEquals(204, call(handle, ApiPaths.STOP_RUNNING, null).status());
        gated.release.countDown();
        assertDone(handle, EpisodeCodes.RESULT_STOPPED);
        assertFalse(resultExists());
        start(handle);
        assertDone(handle, 0);
        assertEquals(100, value(call(handle, ApiPaths.PB_VALUE, null)));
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
