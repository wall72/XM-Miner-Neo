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
import xmminer.xmapi.CalculateStatusRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NextArcStatusRequest;

// SPEC-20261224-rest-dnode-query AC-1 (REQ-1, REQ-2, REQ-3, REQ-4)
// 핸들 종류·잠금과 setFileStatus의 이름 검증. 거절하면 레거시를 부르지 않고 파일을 만들지 않습니다.
class QueryNodeEndpointTest extends QueryNodeTestBase {

    private final RecordingColumnSelect columnSelect = new RecordingColumnSelect();
    private final RecordingCalculate calculate = new RecordingCalculate();
    private final RecordingDataQuery dataQuery = new RecordingDataQuery();

    @BeforeEach
    void useRecorders() {
        TestLegacyFactory.columnSelects = () -> columnSelect;
        TestLegacyFactory.calculates = () -> calculate;
        TestLegacyFactory.dataQueries = () -> dataQuery;
    }

    private int calls() {
        return columnSelect.calls.get() + calculate.calls.get() + dataQuery.calls.get();
    }

    private void assertRejected(String kind, String handle, Object request) throws IOException {
        List<Path> before = tree();
        RawHttp.Response r = post(path(kind, handle, ApiPaths.FILE_STATUS), request);
        assertEquals(400, r.status(), request + " " + r.body());
        assertEquals(ErrorCodes.INVALID_PATH, r.error().code(), String.valueOf(request));
        assertEquals(before, tree(), "files after " + request);
    }

    @Test
    void namesThatAreNotOneSegmentAreRejected() throws IOException {
        String c = open(ApiPaths.COLUMNSELECTS);
        String a = open(ApiPaths.CALCULATES);
        String q = open(ApiPaths.DATAQUERIES);
        for (String bad : new String[] {"..", "a/b", ""}) {
            assertRejected(ApiPaths.COLUMNSELECTS, c, new NextArcStatusRequest(bad, "arc1", "arc2"));
            assertRejected(ApiPaths.COLUMNSELECTS, c, new NextArcStatusRequest(PROJECT, bad, "arc2"));
            assertRejected(ApiPaths.COLUMNSELECTS, c, new NextArcStatusRequest(PROJECT, "arc1", bad));
            assertRejected(ApiPaths.CALCULATES, a, new CalculateStatusRequest(bad, "arc1"));
            assertRejected(ApiPaths.CALCULATES, a, new CalculateStatusRequest(PROJECT, bad));
            assertRejected(ApiPaths.DATAQUERIES, q, new NextArcStatusRequest(bad, "arc1", "arc2"));
            assertRejected(ApiPaths.DATAQUERIES, q, new NextArcStatusRequest(PROJECT, bad, "arc2"));
            assertRejected(ApiPaths.DATAQUERIES, q, new NextArcStatusRequest(PROJECT, "arc1", bad));
        }
        assertEquals(0, calls());
    }

    @Test
    void linksOutOfTheAppHomeAreRejected() throws IOException {
        Files.createDirectories(outside.resolve("meta"));
        Files.writeString(outside.resolve("meta/arc1.meta"), "[NUMBER_OF_ROWS]3\n");
        Files.createSymbolicLink(home.resolve("xmminer/user/linked"), outside);
        Files.createSymbolicLink(metaDir().resolve("out.meta"), outside.resolve("meta/arc1.meta"));
        // 계산은 <arc>_filtering 메타도 씁니다.
        Files.createSymbolicLink(metaDir().resolve("arc9_filtering.meta"), outside.resolve("meta/arc1.meta"));
        String c = open(ApiPaths.COLUMNSELECTS);
        String a = open(ApiPaths.CALCULATES);
        String q = open(ApiPaths.DATAQUERIES);
        assertRejected(ApiPaths.COLUMNSELECTS, c, new NextArcStatusRequest("linked", "arc1", "arc2"));
        assertRejected(ApiPaths.COLUMNSELECTS, c, new NextArcStatusRequest(PROJECT, "arc1", "out"));
        assertRejected(ApiPaths.CALCULATES, a, new CalculateStatusRequest("linked", "arc1"));
        assertRejected(ApiPaths.CALCULATES, a, new CalculateStatusRequest(PROJECT, "out"));
        assertRejected(ApiPaths.CALCULATES, a, new CalculateStatusRequest(PROJECT, "arc9"));
        assertRejected(ApiPaths.DATAQUERIES, q, new NextArcStatusRequest("linked", "arc1", "arc2"));
        assertRejected(ApiPaths.DATAQUERIES, q, new NextArcStatusRequest(PROJECT, "out", "arc2"));
        assertEquals(0, calls());
    }

    @Test
    void validNamesReachTheLegacyObjectOfTheHandle() throws IOException {
        String c = open(ApiPaths.COLUMNSELECTS);
        String a = open(ApiPaths.CALCULATES);
        String q = open(ApiPaths.DATAQUERIES);
        assertEquals(0, value(post(path(ApiPaths.COLUMNSELECTS, c, ApiPaths.FILE_STATUS), nextStatus())));
        assertEquals(204, post(path(ApiPaths.CALCULATES, a, ApiPaths.FILE_STATUS), calculateStatus()).status());
        assertEquals(0, value(post(path(ApiPaths.DATAQUERIES, q, ApiPaths.FILE_STATUS), nextStatus())));
        assertEquals(1, columnSelect.calls.get());
        assertEquals(1, calculate.calls.get());
        assertEquals(1, dataQuery.calls.get());
    }

    @Test
    void missingOrOtherKindHandlesAreNotFound() throws IOException {
        String c = open(ApiPaths.COLUMNSELECTS);
        String a = open(ApiPaths.CALCULATES);
        String q = open(ApiPaths.DATAQUERIES);
        for (RawHttp.Response r : List.of(
                post(path(ApiPaths.COLUMNSELECTS, "AAAAAAAAAAAAAAAAAAAAAA", ApiPaths.FILE_STATUS), nextStatus()),
                post(path(ApiPaths.COLUMNSELECTS, q, ApiPaths.FILE_STATUS), nextStatus()),
                post(path(ApiPaths.CALCULATES, c, ApiPaths.FILE_STATUS), calculateStatus()),
                post(path(ApiPaths.DATAQUERIES, a, ApiPaths.FILE_STATUS), nextStatus()),
                post(path(ApiPaths.DATAQUERIES, c, ApiPaths.RUN), null),
                post(path(ApiPaths.CALCULATES, q, ApiPaths.RUN), null))) {
            assertEquals(404, r.status(), r.body());
            assertEquals(ErrorCodes.NOT_FOUND, r.error().code());
        }
        assertEquals(0, calls());
    }

    // 풀어 줄 때까지 setFileStatus가 잠금을 잡고 있습니다.
    private static final class Holding extends RecordingColumnSelect {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);

        @Override
        public int setFileStatus(String project, String previous, String next) {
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
        Holding holding = new Holding();
        TestLegacyFactory.columnSelects = () -> holding;
        String c = open(ApiPaths.COLUMNSELECTS);
        String q = open(ApiPaths.DATAQUERIES);
        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> {
            try {
                return RawHttp.postJson(port, path(ApiPaths.COLUMNSELECTS, c, ApiPaths.FILE_STATUS),
                        JSON.writeValueAsString(nextStatus())).status();
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        try {
            assertEquals(true, holding.entered.await(2, TimeUnit.SECONDS), "first call holds the lock");
            RawHttp.Response busy = post(path(ApiPaths.DATAQUERIES, q, ApiPaths.TRANS_STATUS), new IntValue(1));
            assertEquals(409, busy.status(), busy.body());
            assertEquals(ErrorCodes.BUSY, busy.error().code());
        } finally {
            holding.release.countDown();
        }
        assertEquals(200, first.get(5, TimeUnit.SECONDS));
        assertEquals(0, dataQuery.calls.get(), "rejected call must not run later");
    }
}
