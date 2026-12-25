package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RegressionRequest;
import xmminer.xmapi.RunStates;

// SPEC-20261224-rest-mnode-regression AC-1 (REQ-1, REQ-2, REQ-3, REQ-4)
// 핸들은 열고 나서 씁니다. 없거나 다른 종류면 404, 잠금을 못 잡으면 409 BUSY이며 레거시를 부르지 않습니다.
// 이름·메타·y·x가 잘못되면 레거시 호출과 파일 변화 없이 요청(스키마) 또는 실행이 실패합니다.
class RegressionNodeEndpointTest extends RegressionNodeTestBase {

    private RecordingRegression recording() {
        RecordingRegression legacy = new RecordingRegression();
        TestLegacyFactory.regressions = () -> legacy;
        return legacy;
    }

    @Test
    void theOpenedHandleIsUsedByTheNextCalls() throws IOException {
        RecordingRegression legacy = recording();
        writeInput("4");
        String h = openRegression();
        assertEquals(200, post(regression(h, ApiPaths.SET_SCHEMA), good()).status());
        assertEquals(200, post(regression(h, ApiPaths.SET_SCHEMA), good()).status());
        assertEquals(1, TestLegacyFactory.CREATED.get());
        assertEquals(6, legacy.calls.get());
    }

    @Test
    void unknownAndWrongKindHandlesAre404() throws IOException {
        RecordingRegression legacy = recording();
        writeInput("4");
        openRegression();
        String other = open(ApiPaths.CALCULATES);
        for (String h : List.of("nope", other)) {
            for (String method : new String[] {ApiPaths.SET_SCHEMA, ApiPaths.RUN}) {
                assertEquals(404, post(regression(h, method), good()).status(), h + " " + method);
            }
            for (String method : new String[] {ApiPaths.RUN_STATUS, ApiPaths.STOP_RUNNING, ApiPaths.PB_MIN,
                ApiPaths.PB_MAX, ApiPaths.PB_VALUE, ApiPaths.PB_DESCRIPTION, ApiPaths.RESULT}) {
                assertEquals(404, post(regression(h, method), null).status(), h + " " + method);
            }
        }
        assertEquals(0, legacy.calls.get());
    }

    @Test
    void aLockedHandleIsBusyAndTheCallNeverRunsLater() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        RecordingRegression legacy = new RecordingRegression() {
            @Override
            public int SetSchema(String next, String y, String[] x, boolean intercept) {
                record("SetSchema");
                entered.countDown();
                try {
                    release.await(30, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return 0;
            }
        };
        TestLegacyFactory.regressions = () -> legacy;
        writeInput("4");
        String h = openRegression();
        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> {
            try {
                return post(regression(h, ApiPaths.SET_SCHEMA), good()).status();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        try {
            assertTrue(entered.await(3, TimeUnit.SECONDS), "SetSchema entered");
            assertError(post(regression(h, ApiPaths.SET_SCHEMA), good()), 409, ErrorCodes.BUSY, "second schema");
        } finally {
            release.countDown();
        }
        assertEquals(200, first.get(5, TimeUnit.SECONDS));
        Thread.sleep(200);
        assertEquals(List.of("Initialize", "SetSchema", "Finalize"), legacy.order());
    }

    private static RegressionRequest named(String project, String meta, String next) {
        return new RegressionRequest(project, meta, next, "y", new String[] {"x"}, true);
    }

    // 프로젝트·입력·출력 arc 이름의 .., 경로 구분, 빈 값, 루트 밖 링크입니다.
    @Test
    void badNamesAre400AndNothingHappens() throws IOException {
        RecordingRegression legacy = recording();
        writeInput("4");
        String h = openRegression();
        Files.createSymbolicLink(home.resolve("xmminer/user/out"), outside);
        Files.createSymbolicLink(metaDir().resolve("link.meta"), outside.resolve("x.meta"));
        Files.createFile(outside.resolve("x.meta"));
        List<Path> before = tree();
        Map<String, RegressionRequest> cases = new LinkedHashMap<>();
        for (String bad : new String[] {"..", "a/b", "", "out"}) {
            cases.put("project '" + bad + "'", named(bad, "arc1", "arc2"));
        }
        for (String bad : new String[] {"..", "a/b", "", "link"}) {
            cases.put("meta '" + bad + "'", named(PROJECT, bad, "arc2"));
            cases.put("next '" + bad + "'", named(PROJECT, "arc1", bad));
        }
        for (Map.Entry<String, RegressionRequest> c : cases.entrySet()) {
            for (String method : new String[] {ApiPaths.SET_SCHEMA, ApiPaths.RUN}) {
                assertError(post(regression(h, method), c.getValue()), 400, ErrorCodes.INVALID_PATH,
                        method + " " + c.getKey());
            }
        }
        assertEquals(0, legacy.calls.get());
        assertEquals(before, tree());
    }

    private void assertRefused(String h, RecordingRegression legacy, RegressionRequest request, String what)
            throws Exception {
        List<Path> before = tree();
        assertBadRequest(post(regression(h, ApiPaths.SET_SCHEMA), request), "schema " + what);
        assertEquals(202, post(regression(h, ApiPaths.RUN), request).status(), what);
        assertEquals(RunStates.FAILED, awaitEnd(h).state(), what);
        assertEquals(0, legacy.calls.get(), what);
        assertEquals(before, tree(), what);
    }

    @Test
    void missingOrBadInputMetaIsRefused() throws Exception {
        RecordingRegression legacy = recording();
        String h = openRegression();
        assertRefused(h, legacy, good(), "no meta");
        for (String rows : new String[] {null, "null", "0", "-1", "1.5", "x", ""}) {
            writeInput(rows);
            assertRefused(h, legacy, good(), "rows " + rows);
        }
    }

    @Test
    void badColumnsAreRefused() throws Exception {
        RecordingRegression legacy = recording();
        writeInput("4");
        String h = openRegression();
        Map<String, RegressionRequest> cases = new LinkedHashMap<>();
        cases.put("y null", request(null, "x"));
        cases.put("y empty", request("", "x"));
        cases.put("x null", new RegressionRequest(PROJECT, "arc1", "arc2", "y", null, true));
        cases.put("x empty", request("y"));
        cases.put("x element null", request("y", "x", null));
        cases.put("x element empty", request("y", ""));
        cases.put("y in x", request("y", "x", "y"));
        cases.put("x twice", request("y", "x", "x"));
        cases.put("y unknown", request("q", "x"));
        cases.put("x unknown", request("y", "q"));
        cases.put("case differs", request("Y", "x"));
        for (Map.Entry<String, RegressionRequest> c : cases.entrySet()) {
            assertRefused(h, legacy, c.getValue(), c.getKey());
        }
    }

    // 경계값: 행 1개, 입력 열 전부를 씁니다.
    @Test
    void oneRowAndAllColumnsPass() throws Exception {
        RecordingRegression legacy = recording();
        writeInput("1");
        String h = openRegression();
        assertEquals(200, post(regression(h, ApiPaths.SET_SCHEMA), request("y", "x", "z")).status());
        assertEquals(List.of("Initialize", "SetSchema", "Finalize"), legacy.order());
    }
}
