package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.PartitioningStatusRequest;
import xmminer.xmapi.SamplingStatusRequest;

// SPEC-20261224-rest-dnode-split AC-1 (REQ-1, REQ-2, REQ-3, REQ-4)
// 핸들 종류·잠금과 setFileStatus의 이름·job 검증. 거절하면 레거시를 부르지 않고 파일을 만들지 않습니다.
class SplitNodeEndpointTest extends SplitNodeTestBase {

    private final RecordingPartitioning partitioning = new RecordingPartitioning();
    private final RecordingSampling sampling = new RecordingSampling();

    @BeforeEach
    void useRecorders() {
        TestLegacyFactory.partitionings = () -> partitioning;
        TestLegacyFactory.samplings = () -> sampling;
        writeInput(20, 0);
    }

    private void assertRejected(String kind, String handle, Object request, String code) throws IOException {
        List<Path> before = tree();
        RawHttp.Response r = post(path(kind, handle, ApiPaths.FILE_STATUS), request);
        assertEquals(400, r.status(), request + " " + r.body());
        assertEquals(code, r.error().code(), String.valueOf(request));
        assertEquals(before, tree(), "files after " + request);
    }

    @Test
    void namesThatAreNotOneSegmentAreRejected() throws IOException {
        String p = open(ApiPaths.PARTITIONINGS);
        String s = open(ApiPaths.SAMPLINGS);
        for (String bad : new String[] {"..", "a/b", ""}) {
            assertRejected(ApiPaths.PARTITIONINGS, p,
                    new PartitioningStatusRequest(bad, "arc1", "arc2", "arc3", "edit"), ErrorCodes.INVALID_PATH);
            assertRejected(ApiPaths.PARTITIONINGS, p,
                    new PartitioningStatusRequest(PROJECT, bad, "arc2", "arc3", "edit"), ErrorCodes.INVALID_PATH);
            assertRejected(ApiPaths.PARTITIONINGS, p,
                    new PartitioningStatusRequest(PROJECT, "arc1", bad, "arc3", "edit"), ErrorCodes.INVALID_PATH);
            assertRejected(ApiPaths.PARTITIONINGS, p,
                    new PartitioningStatusRequest(PROJECT, "arc1", "arc2", bad, "run"), ErrorCodes.INVALID_PATH);
            assertRejected(ApiPaths.SAMPLINGS, s,
                    new SamplingStatusRequest(bad, "arc1", "arc2", "edit"), ErrorCodes.INVALID_PATH);
            assertRejected(ApiPaths.SAMPLINGS, s,
                    new SamplingStatusRequest(PROJECT, bad, "arc2", "edit"), ErrorCodes.INVALID_PATH);
            assertRejected(ApiPaths.SAMPLINGS, s,
                    new SamplingStatusRequest(PROJECT, "arc1", bad, "run"), ErrorCodes.INVALID_PATH);
        }
        assertEquals(0, partitioning.statuses.get() + sampling.statuses.get());
    }

    @Test
    void linksOutOfTheAppHomeAreRejected() throws IOException {
        Files.createDirectories(outside.resolve("meta"));
        Files.writeString(outside.resolve("meta/arc1.meta"), "[NUMBER_OF_ROWS]3\n");
        Files.createSymbolicLink(home.resolve("xmminer/user/linked"), outside);
        Files.createSymbolicLink(metaDir().resolve("out.meta"), outside.resolve("meta/arc1.meta"));
        String p = open(ApiPaths.PARTITIONINGS);
        String s = open(ApiPaths.SAMPLINGS);
        assertRejected(ApiPaths.PARTITIONINGS, p,
                new PartitioningStatusRequest("linked", "arc1", "arc2", "arc3", "edit"), ErrorCodes.INVALID_PATH);
        assertRejected(ApiPaths.PARTITIONINGS, p,
                new PartitioningStatusRequest(PROJECT, "arc1", "arc2", "out", "edit"), ErrorCodes.INVALID_PATH);
        assertRejected(ApiPaths.SAMPLINGS, s,
                new SamplingStatusRequest("linked", "arc1", "arc2", "edit"), ErrorCodes.INVALID_PATH);
        assertRejected(ApiPaths.SAMPLINGS, s,
                new SamplingStatusRequest(PROJECT, "arc1", "out", "edit"), ErrorCodes.INVALID_PATH);
        assertEquals(0, partitioning.statuses.get() + sampling.statuses.get());
    }

    @Test
    void unknownJobsAreRejected() throws IOException {
        String p = open(ApiPaths.PARTITIONINGS);
        String s = open(ApiPaths.SAMPLINGS);
        for (String job : new String[] {"delete", "", null}) {
            assertRejected(ApiPaths.PARTITIONINGS, p, partitioningStatus(job), ErrorCodes.BAD_REQUEST);
            assertRejected(ApiPaths.SAMPLINGS, s, samplingStatus(job), ErrorCodes.BAD_REQUEST);
        }
        assertEquals(0, partitioning.statuses.get() + sampling.statuses.get());
    }

    @Test
    void validEditReachesTheLegacyObjectOfTheHandle() throws IOException {
        String p = open(ApiPaths.PARTITIONINGS);
        String s = open(ApiPaths.SAMPLINGS);
        assertEquals(0, value(post(path(ApiPaths.PARTITIONINGS, p, ApiPaths.FILE_STATUS), partitioningStatus("edit"))));
        assertEquals(0, value(post(path(ApiPaths.SAMPLINGS, s, ApiPaths.FILE_STATUS), samplingStatus("edit"))));
        assertEquals(20, value(post(path(ApiPaths.PARTITIONINGS, p, ApiPaths.TOTAL_ROWS), null)));
        assertEquals(20, value(post(path(ApiPaths.SAMPLINGS, s, ApiPaths.TOTAL_ROWS), null)));
        assertEquals(1, partitioning.statuses.get());
        assertEquals(1, sampling.statuses.get());
    }

    @Test
    void missingOrOtherKindHandlesAreNotFound() throws IOException {
        String p = open(ApiPaths.PARTITIONINGS);
        String s = open(ApiPaths.SAMPLINGS);
        for (RawHttp.Response r : List.of(
                post(path(ApiPaths.PARTITIONINGS, "AAAAAAAAAAAAAAAAAAAAAA", ApiPaths.FILE_STATUS),
                        partitioningStatus("edit")),
                post(path(ApiPaths.PARTITIONINGS, s, ApiPaths.FILE_STATUS), partitioningStatus("edit")),
                post(path(ApiPaths.SAMPLINGS, p, ApiPaths.FILE_STATUS), samplingStatus("edit")),
                post(path(ApiPaths.SAMPLINGS, p, ApiPaths.SAMPLING_NUMBER), new IntValue(1)),
                post(path(ApiPaths.PARTITIONINGS, s, ApiPaths.RUN), null))) {
            assertEquals(404, r.status(), r.body());
            assertEquals(ErrorCodes.NOT_FOUND, r.error().code());
        }
        assertEquals(0, partitioning.statuses.get() + sampling.statuses.get() + sampling.setters.get());
    }

    // 풀어 줄 때까지 setFileStatus가 잠금을 잡고 있습니다.
    private static final class HoldingPartitioning extends RecordingPartitioning {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);

        @Override
        public int setFileStatus(String project, String previous, String training, String validation, String job) {
            entered.countDown();
            try {
                release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return 0;
        }
    }

    @Test
    void lockNotAcquiredIsBusyAndTheLegacyMethodIsNeverCalled() throws Exception {
        HoldingPartitioning holding = new HoldingPartitioning();
        TestLegacyFactory.partitionings = () -> holding;
        String p = open(ApiPaths.PARTITIONINGS);
        String s = open(ApiPaths.SAMPLINGS);
        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> {
            try {
                return RawHttp.postJson(port, path(ApiPaths.PARTITIONINGS, p, ApiPaths.FILE_STATUS),
                        JSON.writeValueAsString(partitioningStatus("edit"))).status();
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        try {
            assertEquals(true, holding.entered.await(2, TimeUnit.SECONDS), "first call holds the lock");
            RawHttp.Response busy = post(path(ApiPaths.SAMPLINGS, s, ApiPaths.FILE_STATUS), samplingStatus("edit"));
            assertEquals(409, busy.status(), busy.body());
            assertEquals(ErrorCodes.BUSY, busy.error().code());
        } finally {
            holding.release.countDown();
        }
        assertEquals(200, first.get(5, TimeUnit.SECONDS));
        assertEquals(0, sampling.statuses.get(), "rejected call must not run later");
    }
}
