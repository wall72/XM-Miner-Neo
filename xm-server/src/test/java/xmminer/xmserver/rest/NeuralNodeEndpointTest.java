package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.MetaKeyRequest;
import xmminer.xmapi.MetaValueRequest;
import xmminer.xmapi.MetaValuesRequest;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.ProjectArcRequest;
import xmminer.xmapi.SchemaRequest;

// SPEC-20261224-rest-mnode-neural AC-1 (REQ-1, REQ-2, REQ-3, REQ-4)
// 핸들은 열고 나서 씁니다. 없거나 다른 종류면 404, 잠금을 못 잡으면 409 BUSY이며 레거시를 부르지 않습니다.
// 이름이 앱 홈 안의 한 경로 조각이 아니면 400이고 레거시 호출과 파일 변화가 없습니다.
class NeuralNodeEndpointTest extends NeuralNodeTestBase {

    private RecordingNeural recording() {
        RecordingNeural legacy = new RecordingNeural();
        TestLegacyFactory.neuralNetworks = () -> legacy;
        return legacy;
    }

    // 메타·이름 엔드포인트 전부를 이름 하나만 바꿔 부릅니다.
    private Map<String, RawHttp.Response> calls(String handle, String project, String meta) throws IOException {
        Map<String, RawHttp.Response> r = new LinkedHashMap<>();
        r.put("profile", post(neural(handle, ApiPaths.PROFILE), new MetaKeyRequest(project, meta, "k")));
        r.put("set-profile", post(neural(handle, ApiPaths.SET_PROFILE),
                new MetaValueRequest(project, meta, "k", "v")));
        r.put("set-profiles", post(neural(handle, ApiPaths.SET_PROFILES),
                new MetaValuesRequest(project, meta, "k", new String[] {"v"})));
        r.put("set-schema", post(neural(handle, ApiPaths.SET_SCHEMA), new SchemaRequest(project, meta)));
        r.put("project-name", post(neural(handle, ApiPaths.PROJECT_NAME), new ProjectArcRequest(project, meta)));
        return r;
    }

    @Test
    void theFirstCallUsesTheOpenedHandle() throws IOException {
        RecordingNeural legacy = recording();
        String h = openNeural();
        assertEquals(1, TestLegacyFactory.CREATED.get());
        RawHttp.Response r = post(neural(h, ApiPaths.PROFILE), new MetaKeyRequest(PROJECT, "arc1", "k"));
        assertEquals(200, r.status(), r.body());
        assertEquals("{\"value\":\"v\"}", r.body());
        assertEquals(1, legacy.calls.get());
        assertEquals(1, TestLegacyFactory.CREATED.get());
    }

    @Test
    void unknownAndWrongKindHandlesAre404() throws IOException {
        RecordingNeural legacy = recording();
        openNeural();
        String other = open(ApiPaths.CALCULATES);
        for (String h : List.of("nope", other)) {
            for (RawHttp.Response r : calls(h, PROJECT, "arc1").values()) {
                assertEquals(404, r.status(), h + " " + r.body());
            }
            assertEquals(404, post(neural(h, ApiPaths.PARAMETER_FILE_NAME), new NameRequest(PAR)).status());
            assertEquals(404, post(neural(h, ApiPaths.RUN), null).status());
            assertEquals(404, post(neural(h, ApiPaths.PB_MAX), null).status());
            assertEquals(404, post(neural(h, ApiPaths.STOP_RUNNING), null).status());
        }
        assertEquals(0, legacy.calls.get());
    }

    @Test
    void aLockedHandleIsBusyAndTheCallNeverRunsLater() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        RecordingNeural legacy = new RecordingNeural() {
            @Override
            public void setSchema(String project, String parameterFile) {
                calls.incrementAndGet();
                entered.countDown();
                try {
                    release.await(30, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };
        TestLegacyFactory.neuralNetworks = () -> legacy;
        String h = openNeural();
        writeMeta(PAR, goodValues());
        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> {
            try {
                return post(neural(h, ApiPaths.SET_SCHEMA), new SchemaRequest(PROJECT, PAR)).status();
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        try {
            assertTrue(entered.await(3, TimeUnit.SECONDS), "setSchema entered");
            RawHttp.Response busy = post(neural(h, ApiPaths.PROFILE), new MetaKeyRequest(PROJECT, "arc1", "k"));
            assertError(busy, 409, ErrorCodes.BUSY, "profile");
        } finally {
            release.countDown();
        }
        assertEquals(204, first.get(5, TimeUnit.SECONDS));
        Thread.sleep(200);
        assertEquals(1, legacy.calls.get());
    }

    // 프로젝트 이름과 메타 이름의 .., 경로 구분, 빈 값, 루트 밖 링크입니다.
    @Test
    void badNamesAre400AndNothingHappens() throws IOException {
        RecordingNeural legacy = recording();
        String h = openNeural();
        Files.createSymbolicLink(home.resolve("xmminer/user/out"), outside);
        Files.createSymbolicLink(metaDir().resolve("link.meta"), outside.resolve("x.meta"));
        Files.createFile(outside.resolve("x.meta"));
        List<Path> before = tree();
        for (String bad : new String[] {"..", "a/b", "", "out"}) {
            calls(h, bad, "arc1").forEach((what, r) -> assertInvalidPath(r, what + " project '" + bad + "'"));
        }
        for (String bad : new String[] {"..", "a/b", "", "link"}) {
            calls(h, PROJECT, bad).forEach((what, r) -> assertInvalidPath(r, what + " meta '" + bad + "'"));
        }
        for (String bad : new String[] {"..", "a/b", ""}) {
            assertInvalidPath(post(neural(h, ApiPaths.PARAMETER_FILE_NAME), new NameRequest(bad)),
                    "parameter file '" + bad + "'");
        }
        assertEquals(0, legacy.calls.get());
        assertEquals(before, tree());
    }

    // 네트워크 이름과 arc 이름, PROJECT_NAME 값도 이름입니다.
    @Test
    void badNamesInMetaValuesAre400() throws IOException {
        RecordingNeural legacy = recording();
        String h = openNeural();
        List<Path> before = tree();
        for (String key : new String[] {"LEARNDATA", "TESTDATA", "LEARNRESULT", "TESTRESULT", "NETWORK_NAME",
            "PROJECT_NAME"}) {
            for (String bad : new String[] {"..", "a/b", ""}) {
                assertInvalidPath(post(neural(h, ApiPaths.SET_PROFILE),
                        new MetaValueRequest(PROJECT, PAR, key, bad)), key + " '" + bad + "'");
                assertInvalidPath(post(neural(h, ApiPaths.SET_PROFILES),
                        new MetaValuesRequest(PROJECT, PAR, key, new String[] {"arc1", bad})), key + "s");
            }
        }
        assertInvalidPath(post(neural(h, ApiPaths.SET_PROFILE),
                new MetaValueRequest(PROJECT, PAR, "PROJECT_NAME", "other")), "other project");
        assertEquals(0, legacy.calls.get());
        assertEquals(before, tree());
    }

    // 저장 메타의 arc 이름이 잘못됐으면 스키마를 쓰지 않습니다.
    @Test
    void schemaChecksTheStoredArcNames() throws IOException {
        RecordingNeural legacy = recording();
        String h = openNeural();
        List<Map<String, String>> bad = new ArrayList<>();
        for (String key : new String[] {"LEARNDATA", "LEARNRESULT"}) {
            Map<String, String> m = goodValues();
            m.put(key, "../../x");
            bad.add(m);
        }
        Map<String, String> test = goodValues();
        test.put("METHODTEST", "true");
        test.put("TESTRESULT", "a/b");
        bad.add(test);
        for (Map<String, String> values : bad) {
            writeMeta(PAR, values);
            List<Path> before = tree();
            assertInvalidPath(post(neural(h, ApiPaths.SET_SCHEMA), new SchemaRequest(PROJECT, PAR)),
                    values.toString());
            assertEquals(before, tree());
        }
        Map<String, String> missing = goodValues();
        missing.remove("METHODLEARN");
        writeMeta(PAR, missing);
        assertBadRequest(post(neural(h, ApiPaths.SET_SCHEMA), new SchemaRequest(PROJECT, PAR)), "missing");
        assertBadRequest(post(neural(h, ApiPaths.SET_SCHEMA), new SchemaRequest(PROJECT, "none")), "no meta");
        assertEquals(0, legacy.calls.get());
        writeMeta(PAR, goodValues());
        assertEquals(204, post(neural(h, ApiPaths.SET_SCHEMA), new SchemaRequest(PROJECT, PAR)).status());
        assertEquals(1, legacy.calls.get());
    }
}
