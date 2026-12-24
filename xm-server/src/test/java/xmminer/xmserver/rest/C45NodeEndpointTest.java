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
import xmminer.xmapi.ModelRequest;

// SPEC-20261224-rest-mnode-c45 AC-1 (REQ-1, REQ-2, REQ-3, REQ-4)
// 핸들은 열고 나서 씁니다. 없거나 다른 종류면 404, 잠금을 못 잡으면 409 BUSY이며 레거시를 부르지 않습니다.
// 이름이 앱 홈 안의 한 경로 조각이 아니면 400이고 레거시 호출과 파일 변화가 없습니다.
class C45NodeEndpointTest extends C45NodeTestBase {

    private RecordingC45 recording() {
        RecordingC45 legacy = new RecordingC45();
        TestLegacyFactory.c45s = () -> legacy;
        return legacy;
    }

    // 메타·상태·트리·실행 엔드포인트를 이름만 바꿔 부릅니다. name은 읽기·쓰기에서는 메타 이름입니다.
    private Map<String, RawHttp.Response> metaCalls(String handle, String project, String name) throws IOException {
        Map<String, RawHttp.Response> r = new LinkedHashMap<>();
        r.put("meta-read", read(handle, project, name));
        r.put("meta-write", write(handle, project, file(name, value("k", "v"))));
        return r;
    }

    private Map<String, RawHttp.Response> modelCalls(String handle, String project, String model) throws IOException {
        Map<String, RawHttp.Response> r = new LinkedHashMap<>();
        ModelRequest req = new ModelRequest(project, model);
        r.put("method-status", post(c45(handle, ApiPaths.METHOD_STATUS), req));
        r.put("tree", post(c45(handle, ApiPaths.TREE), req));
        r.put("run", post(c45(handle, ApiPaths.RUN), req));
        return r;
    }

    @Test
    void theFirstCallUsesTheOpenedHandle() throws IOException {
        RecordingC45 legacy = recording();
        String h = openC45();
        assertEquals(1, TestLegacyFactory.CREATED.get());
        writeMeta("arc1", Map.of("NUMBER_OF_ROWS", "4"));
        RawHttp.Response r = read(h, PROJECT, "arc1");
        assertEquals(200, r.status(), r.body());
        assertEquals("{\"value\":[[\"NUMBER_OF_ROWS\",\"v\"]]}", r.body());
        assertTrue(legacy.calls.get() >= 2, "the legacy reader was used");
        assertEquals(1, TestLegacyFactory.CREATED.get());
    }

    @Test
    void unknownAndWrongKindHandlesAre404() throws IOException {
        RecordingC45 legacy = recording();
        openC45();
        writeMeta("arc1", Map.of("NUMBER_OF_ROWS", "4"));
        writeMeta(PAR, goodValues());
        String other = open(ApiPaths.CALCULATES);
        for (String h : List.of("nope", other)) {
            metaCalls(h, PROJECT, "arc1").forEach((what, r) -> assertEquals(404, r.status(), what + " " + r.body()));
            modelCalls(h, PROJECT, MODEL).forEach((what, r) -> assertEquals(404, r.status(), what + " " + r.body()));
            for (String method : new String[] {ApiPaths.PB_MIN, ApiPaths.PB_MAX, ApiPaths.PB_VALUE,
                ApiPaths.STOP_RUNNING, ApiPaths.RUN_STATUS}) {
                assertEquals(404, post(c45(h, method), null).status(), method);
            }
        }
        assertEquals(0, legacy.calls.get());
    }

    @Test
    void aLockedHandleIsBusyAndTheCallNeverRunsLater() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        RecordingC45 legacy = new RecordingC45() {
            @Override
            public void Write_close() {
                calls.incrementAndGet();
                entered.countDown();
                try {
                    release.await(30, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        TestLegacyFactory.c45s = () -> legacy;
        String h = openC45();
        writeMeta("arc1", Map.of("NUMBER_OF_ROWS", "4"));
        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> {
            try {
                return write(h, PROJECT, file("arc2", value("k", "v"))).status();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        int before;
        try {
            assertTrue(entered.await(3, TimeUnit.SECONDS), "Write_close entered");
            before = legacy.calls.get();
            assertError(read(h, PROJECT, "arc1"), 409, ErrorCodes.BUSY, "meta-read");
        } finally {
            release.countDown();
        }
        assertEquals(204, first.get(5, TimeUnit.SECONDS));
        Thread.sleep(200);
        assertEquals(before, legacy.calls.get());
    }

    // 프로젝트 이름, 메타 이름, 모델 이름의 .., 경로 구분, 빈 값, 루트 밖 링크입니다.
    @Test
    void badNamesAre400AndNothingHappens() throws IOException {
        RecordingC45 legacy = recording();
        String h = openC45();
        Files.createSymbolicLink(home.resolve("xmminer/user/out"), outside);
        Files.createSymbolicLink(metaDir().resolve("link.meta"), outside.resolve("x.meta"));
        Files.createSymbolicLink(metaDir().resolve("linked_par.meta"), outside.resolve("x.meta"));
        Files.createFile(outside.resolve("x.meta"));
        List<Path> before = tree();
        for (String bad : new String[] {"..", "a/b", "", "out"}) {
            metaCalls(h, bad, "arc1").forEach((what, r) -> assertInvalidPath(r, what + " project '" + bad + "'"));
            modelCalls(h, bad, MODEL).forEach((what, r) -> assertInvalidPath(r, what + " project '" + bad + "'"));
        }
        for (String bad : new String[] {"..", "a/b", "", "link"}) {
            metaCalls(h, PROJECT, bad).forEach((what, r) -> assertInvalidPath(r, what + " meta '" + bad + "'"));
        }
        for (String bad : new String[] {"..", "a/b", "", "linked"}) {
            modelCalls(h, PROJECT, bad).forEach((what, r) -> assertInvalidPath(r, what + " model '" + bad + "'"));
        }
        assertEquals(0, legacy.calls.get());
        assertEquals(before, tree());
    }

    // 메타 값에 담긴 arc 이름도 이름입니다.
    @Test
    void badArcNamesInMetaValuesAre400() throws IOException {
        RecordingC45 legacy = recording();
        String h = openC45();
        List<Path> before = tree();
        for (String key : new String[] {"LEARNDATA", "TESTDATA", "LEARNRESULT", "TESTRESULT", "LEARNED_ARCNAME",
            "DATA_FILE", "ROW_INDEX"}) {
            for (String bad : new String[] {"..", "a/b", ""}) {
                assertInvalidPath(write(h, PROJECT, file(PAR, value(key, bad))), key + " '" + bad + "'");
                assertInvalidPath(write(h, PROJECT, file(PAR, values(key, "arc1", bad))), key + "s '" + bad + "'");
            }
        }
        assertEquals(0, legacy.calls.get());
        assertEquals(before, tree());
    }

    // 트리 보기는 저장 메타의 학습 arc 이름을 검사한 뒤에 레거시를 부릅니다.
    @Test
    void treeChecksTheStoredArcNames() throws IOException {
        RecordingC45 legacy = recording();
        String h = openC45();
        Files.createDirectories(dataDir());
        Files.createFile(dataDir().resolve(MODEL + ".tree"));
        for (String key : new String[] {"LEARNDATA", "LEARNRESULT"}) {
            Map<String, String> m = goodValues();
            m.put(key, "../../x");
            writeMeta(PAR, m);
            assertInvalidPath(post(c45(h, ApiPaths.TREE), new ModelRequest(PROJECT, MODEL)), key);
        }
        assertEquals(0, legacy.calls.get());
    }

    // 파일이 없으면 레거시 읽기는 NullPointerException이므로 400입니다.
    @Test
    void missingFilesAre400() throws IOException {
        RecordingC45 legacy = recording();
        String h = openC45();
        assertBadRequest(read(h, PROJECT, "none"), "meta-read");
        ModelRequest req = new ModelRequest(PROJECT, "none");
        assertBadRequest(post(c45(h, ApiPaths.METHOD_STATUS), req), "method-status");
        assertBadRequest(post(c45(h, ApiPaths.TREE), req), "tree without meta");
        writeMeta(PAR, goodValues());
        assertBadRequest(post(c45(h, ApiPaths.TREE), new ModelRequest(PROJECT, MODEL)), "no tree file");
        assertEquals(0, legacy.calls.get());
    }
}
