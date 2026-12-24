package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.StringTableValue;

// SPEC-20261224-rest-dnode-split AC-2 (REQ-5, REQ-6, REQ-7, REQ-8)
// 설정 값 검증(400)과 job=run의 실행 사전 조건(레거시 실패 값 1, 실행 시작 거절).
class SplitNodeValidationTest extends SplitNodeTestBase {

    private RecordingPartitioning partitioning;
    private RecordingSampling sampling;
    private String p;
    private String s;

    @BeforeEach
    void openHandles() throws IOException {
        TestLegacyFactory.partitionings = () -> partitioning = new RecordingPartitioning();
        TestLegacyFactory.samplings = () -> sampling = new RecordingSampling();
        writeInput(20, 0);
        p = open(ApiPaths.PARTITIONINGS);
        s = open(ApiPaths.SAMPLINGS);
        assertEquals(0, value(post(path(ApiPaths.PARTITIONINGS, p, ApiPaths.FILE_STATUS), partitioningStatus("edit"))));
        assertEquals(0, value(post(path(ApiPaths.SAMPLINGS, s, ApiPaths.FILE_STATUS), samplingStatus("edit"))));
    }

    private void status(String kind, String handle, String method, Object body, int expected) throws IOException {
        RawHttp.Response r = post(path(kind, handle, method), body);
        assertEquals(expected, r.status(), method + " " + r.body());
        if (expected == 400) {
            assertEquals(ErrorCodes.BAD_REQUEST, r.error().code());
        }
    }

    @Test
    void negativeCountsAreRejectedAndZeroIsAccepted() throws IOException {
        for (String method : new String[] {ApiPaths.TRAINING_NUMBER, ApiPaths.VALIDATION_NUMBER}) {
            status(ApiPaths.PARTITIONINGS, p, method, new IntValue(-1), 400);
        }
        for (String method : new String[] {ApiPaths.SAMPLING_NUMBER, ApiPaths.CLUSTERING_NUMBER}) {
            status(ApiPaths.SAMPLINGS, s, method, new IntValue(-1), 400);
        }
        assertEquals(0, partitioning.setters.get() + sampling.setters.get());
        status(ApiPaths.PARTITIONINGS, p, ApiPaths.TRAINING_NUMBER, new IntValue(0), 204);
        status(ApiPaths.PARTITIONINGS, p, ApiPaths.VALIDATION_NUMBER, new IntValue(0), 204);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.SAMPLING_NUMBER, new IntValue(0), 204);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.CLUSTERING_NUMBER, new IntValue(0), 204);
        assertEquals(2, partitioning.setters.get());
        assertEquals(2, sampling.setters.get());
    }

    @Test
    void tabAndCheckBoxOutsideTheirValuesAreRejected() throws IOException {
        status(ApiPaths.PARTITIONINGS, p, ApiPaths.SELECTED_INDEX, new IntValue(-1), 400);
        status(ApiPaths.PARTITIONINGS, p, ApiPaths.SELECTED_INDEX, new IntValue(2), 400);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.SELECTED_INDEX, new IntValue(-1), 400);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.SELECTED_INDEX, new IntValue(3), 400);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.CHECK_BOX_VALUE, new IntValue(-1), 400);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.CHECK_BOX_VALUE, new IntValue(2), 400);
        assertEquals(0, partitioning.setters.get() + sampling.setters.get());
        status(ApiPaths.PARTITIONINGS, p, ApiPaths.SELECTED_INDEX, new IntValue(1), 204);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.SELECTED_INDEX, new IntValue(2), 204);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.CHECK_BOX_VALUE, new IntValue(1), 204);
    }

    private static String[][] pairs(int n) {
        String[][] out = new String[n][];
        Arrays.fill(out, new String[] {"1", "1"});
        return out;
    }

    @Test
    void rangesThatAreNotNumberPairsAreRejected() throws IOException {
        String[][][] bad = {
            null, {{"1", "a"}}, {{"", "2"}}, {{"1"}}, {{"1", "2", "3"}}, {null}, {{null, "2"}}, pairs(10001)};
        for (String method : new String[] {ApiPaths.TRAINING_VALUE, ApiPaths.VALIDATION_VALUE}) {
            for (String[][] value : bad) {
                status(ApiPaths.PARTITIONINGS, p, method, new StringTableValue(value), 400);
            }
        }
        assertEquals(0, partitioning.setters.get());
        status(ApiPaths.PARTITIONINGS, p, ApiPaths.TRAINING_VALUE, new StringTableValue(pairs(10000)), 204);
        status(ApiPaths.PARTITIONINGS, p, ApiPaths.VALIDATION_VALUE, new StringTableValue(pairs(1)), 204);
        assertEquals(2, partitioning.setters.get());
    }

    // job=run: 거절이면 값 1, 레거시 setFileStatus와 Run 호출 0회, 실행 시작 400입니다.
    private void assertRun(String kind, String handle, Object request, boolean allowed, String label)
            throws IOException {
        boolean split = ApiPaths.PARTITIONINGS.equals(kind);
        int before = split ? partitioning.statuses.get() : sampling.statuses.get();
        assertEquals(allowed ? 0 : 1, value(post(path(kind, handle, ApiPaths.FILE_STATUS), request)), label);
        assertEquals(before + (allowed ? 1 : 0), split ? partitioning.statuses.get() : sampling.statuses.get(), label);
        if (!allowed) {
            RawHttp.Response r = post(path(kind, handle, ApiPaths.RUN), null);
            assertEquals(400, r.status(), label + " " + r.body());
            assertEquals(0, split ? partitioning.runs.get() : sampling.runs.get(), label);
        }
    }

    private void random(int total, int training, int validation, boolean allowed) throws IOException {
        writeInput(total, 0);
        writeMeta("arc2", "[NUMBER_OF_ROWS]" + training);
        writeMeta("arc3", "[NUMBER_OF_ROWS]" + validation);
        assertRun(ApiPaths.PARTITIONINGS, p, partitioningStatus("run"), allowed,
                "random " + total + " " + training + "+" + validation);
    }

    @Test
    void randomPartitioningNeedsTrainingPlusValidationWithinTotal() throws IOException {
        random(20, 7, 14, false);
        random(20, 21, 0, false);
        random(20, -1, 5, false);
        random(20, Integer.MAX_VALUE, Integer.MAX_VALUE, false);
        random(20, 7, 13, true);
        random(20, 20, 0, true);
    }

    // training·validation은 "시작^끝^…" 꼴의 저장된 구간입니다. 행 수(NUMBER_OF_ROWS)는 2+2로 작게 둡니다.
    private void sequential(String training, String validation, boolean allowed) throws IOException {
        writeInput(20, 1);
        writeMeta("arc2", "[NUMBER_OF_ROWS]2", "[ordered_training_number]" + training);
        writeMeta("arc3", "[NUMBER_OF_ROWS]2", "[ordered_validation_number]" + validation);
        assertRun(ApiPaths.PARTITIONINGS, p, partitioningStatus("run"), allowed,
                "sequential " + training + " / " + validation);
    }

    @Test
    void sequentialRangesStayInsideTheData() throws IOException {
        sequential("0^2", "3^4", false);
        sequential("1^2", "3^21", false);
        sequential("5^4", "1^2", false);
        sequential("1^12^1^12", "1^2", false);
        sequential("1^2", "1^12^1^12", false);
        sequential("1^20", "1^20", true);
        sequential("1^1", "20^20", true);
        writeInput(20, 1);
        writeMeta("arc2", "[NUMBER_OF_ROWS]11", "[ordered_training_number]1^11");
        writeMeta("arc3", "[NUMBER_OF_ROWS]10", "[ordered_validation_number]1^10");
        assertRun(ApiPaths.PARTITIONINGS, p, partitioningStatus("run"), false, "sequential rows 11+10 of 20");
    }

    private void sample(int total, int number, int tab, int replacement, int clusters, boolean allowed)
            throws IOException {
        writeInput(total, 0);
        writeMeta("arc2", "[NUMBER_OF_ROWS]" + number, "[sampling_index]" + tab,
                "[sampling_select_option]" + replacement, "[sampling_cluster_number]" + clusters);
        assertRun(ApiPaths.SAMPLINGS, s, samplingStatus("run"), allowed,
                "total " + total + " n " + number + " tab " + tab + " replace " + replacement + " k " + clusters);
    }

    @Test
    void sampleNumberIsAtLeastOneAndWithinTotalWithoutReplacement() throws IOException {
        sample(20, 0, 0, 0, 1, false);
        sample(20, 0, 0, 1, 1, false);
        sample(20, -3, 0, 1, 1, false);
        sample(20, 21, 0, 0, 1, false);
        sample(20, 21, 2, 0, 1, false);
        sample(20, 21, 2, 1, 1, false);
        sample(20, 20, 0, 0, 1, true);
        sample(20, 20, 2, 0, 1, true);
        sample(20, 1, 0, 0, 1, true);
        // 복원 추출은 전체 초과를 지금처럼 허용합니다.
        sample(20, 21, 0, 1, 1, true);
        sample(20, 21, 1, 1, 4, true);
    }

    @Test
    void clusterNumberAndShareStayInsideTheData() throws IOException {
        sample(20, 5, 1, 1, 0, false);
        sample(20, 5, 1, 1, 21, false);
        sample(20, 5, 1, 0, 0, false);
        sample(20, 5, 1, 1, 20, true);
        sample(20, 20, 1, 0, 20, true);
        // 10행을 4군집(2,2,2,4)으로: 몫 3,2,2,2는 첫 군집을 넘고 2,2,2,2는 들어갑니다.
        sample(10, 9, 1, 0, 4, false);
        sample(10, 8, 1, 0, 4, true);
        // 3군집(3,3,4): 몫 4,3,3은 넘고 3,3,3은 들어갑니다.
        sample(10, 10, 1, 0, 3, false);
        sample(10, 9, 1, 0, 3, true);
        // 복원 추출은 몫을 보지 않습니다.
        sample(10, 10, 1, 1, 3, true);
    }

    @Test
    void settingsSavedThroughTheEndpointsAreCheckedAtRun() throws IOException {
        status(ApiPaths.SAMPLINGS, s, ApiPaths.SELECTED_INDEX, new IntValue(0), 204);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.SAMPLING_NUMBER, new IntValue(21), 204);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.CHECK_BOX_VALUE, new IntValue(0), 204);
        status(ApiPaths.SAMPLINGS, s, ApiPaths.CLOSE, null, 204);
        assertRun(ApiPaths.SAMPLINGS, s, samplingStatus("run"), false, "saved n 21 of 20");
    }
}
