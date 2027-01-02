package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;

// SPEC-20261224-rest-dnode-split REQ-9, REQ-10 (감사 N2)
// 실제 레거시 노드로 무작위 비복원 추출을 실행합니다. 실행 반복 범위는 pb-min·pb-max를 부르지 않아도 마지막
// setFileStatus의 메타를 따라야 합니다.
class SplitNodeRunRangeTest extends SplitNodeTestBase {

    // 입력 total행(인덱스 폭 1바이트)과 분할 12:8, 샘플 8의 메타를 씁니다.
    private void writeData(int total, int training, int validation) throws IOException {
        writeInput(total, 0);
        byte[] index = new byte[total];
        for (int i = 0; i < total; i++) {
            index[i] = (byte) (i + 1);
        }
        Files.write(indexFile("arc1"), index);
        writeMeta("arc2", "[NUMBER_OF_ROWS]" + training, "[sampling_index]0", "[sampling_select_option]0");
        writeMeta("arc3", "[NUMBER_OF_ROWS]" + validation);
    }

    private Path indexFile(String arc) {
        return metaDir().resolveSibling("index").resolve(arc + ".nidx");
    }

    private long records(String arc) throws IOException {
        return Files.exists(indexFile(arc)) ? Files.size(indexFile(arc)) : 0;
    }

    private void prepare(String kind, String handle, Object status) throws IOException {
        assertEquals(0, value(post(path(kind, handle, ApiPaths.FILE_STATUS), status)));
    }

    // 실행을 시작해 끝날 때까지 봅니다. 5초 안에 끝나지 않으면 중지시켜 잠금을 풀고 RUNNING을 돌려줍니다.
    private String runToEnd(String kind, String handle) throws Exception {
        assertEquals(202, post(path(kind, handle, ApiPaths.RUN), null).status());
        long deadline = System.nanoTime() + 5_000_000_000L;
        RunStatus s = runStatus(kind, handle);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = runStatus(kind, handle);
        }
        String state = s.state();
        while (RunStates.RUNNING.equals(s.state())) {
            post(path(kind, handle, ApiPaths.STOP_RUNNING), null);
            Thread.sleep(20);
            s = runStatus(kind, handle);
        }
        return state;
    }

    @Test
    void partitioningRunWritesRowsWithoutProgressCalls() throws Exception {
        writeData(20, 12, 8);
        String h = open(ApiPaths.PARTITIONINGS);
        prepare(ApiPaths.PARTITIONINGS, h, partitioningStatus("run"));
        assertEquals(RunStates.DONE, runToEnd(ApiPaths.PARTITIONINGS, h));
        assertEquals(12, records("arc2"), "training");
        assertEquals(8, records("arc3"), "validation");
    }

    @Test
    void samplingRunWritesRowsWithoutProgressCalls() throws Exception {
        writeData(20, 8, 0);
        String h = open(ApiPaths.SAMPLINGS);
        prepare(ApiPaths.SAMPLINGS, h, samplingStatus("run"));
        assertEquals(RunStates.DONE, runToEnd(ApiPaths.SAMPLINGS, h));
        assertEquals(8, records("arc2"), "sample");
    }

    // 입력 색인을 읽지 못한 실행은 행이 없는 성공이 아니라 실패입니다. 같은 핸들로 다시 실행할 수 있습니다.
    private void assertFailsWithoutTheInputIndex(String kind, Object status) throws Exception {
        writeData(20, 5, 5);
        byte[] input = Files.readAllBytes(indexFile("arc1"));
        Files.delete(indexFile("arc1"));
        String h = open(kind);
        prepare(kind, h, status);
        assertEquals(RunStates.FAILED, runToEnd(kind, h));
        assertEquals(RunStates.FAILED_RESULT, runStatus(kind, h).result());
        assertEquals(0, records("arc2"), "rows");

        Files.write(indexFile("arc1"), input);
        prepare(kind, h, status);
        assertEquals(RunStates.DONE, runToEnd(kind, h));
        assertEquals(5, records("arc2"), "rows");
    }

    @Test
    void partitioningRunFailsWithoutTheInputIndex() throws Exception {
        assertFailsWithoutTheInputIndex(ApiPaths.PARTITIONINGS, partitioningStatus("run"));
    }

    @Test
    void samplingRunFailsWithoutTheInputIndex() throws Exception {
        assertFailsWithoutTheInputIndex(ApiPaths.SAMPLINGS, samplingStatus("run"));
    }

    private void assertRangeFollowsTheLastStatus(String kind, Object status) throws Exception {
        writeData(20, 5, 5);
        String h = open(kind);
        prepare(kind, h, status);
        value(post(path(kind, h, ApiPaths.PB_MIN), null));
        value(post(path(kind, h, ApiPaths.PB_MAX), null));
        writeData(10, 5, 5);
        prepare(kind, h, status);
        assertEquals(RunStates.DONE, runToEnd(kind, h));
        assertEquals(5, records("arc2"), "rows");
    }

    @Test
    void partitioningRunEndsAfterTheInputShrank() throws Exception {
        assertRangeFollowsTheLastStatus(ApiPaths.PARTITIONINGS, partitioningStatus("run"));
    }

    @Test
    void samplingRunEndsAfterTheInputShrank() throws Exception {
        assertRangeFollowsTheLastStatus(ApiPaths.SAMPLINGS, samplingStatus("run"));
    }
}
