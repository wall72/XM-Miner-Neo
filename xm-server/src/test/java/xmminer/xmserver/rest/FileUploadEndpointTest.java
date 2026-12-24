package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.SessionResponse;
import xmminer.xmapi.UploadChunkRequest;

// SPEC-20261224-rest-file-xnode AC-4 (REQ-9, REQ-10, D-7)
// 업로드 조각은 프로젝트 폴더의 임시 파일에 이어 쓰고 마지막 조각에서 <DIR1>/<project>/<name>으로 옮깁니다.
// 이름이 한 조각이 아니거나 meta·data·index이거나 실제 경로가 프로젝트 밖이거나 오프셋이 임시 파일 크기와 다르면 400이고,
// 프로젝트 폴더 밖에 파일을 만들지 않으며 임시(.part) 파일을 남기지 않습니다.
class FileUploadEndpointTest {

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private static int port;
    private String sessionId;
    private FileNodeHome home;
    private RecordingXNodeFile recorder;
    private String handle;

    @TempDir
    Path tmp;

    @TempDir
    Path outside;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN, TestLegacyFactory.class));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void openHandle() throws Exception {
        home = new FileNodeHome(tmp);
        Files.writeString(outside.resolve("secret.csv"), "s\n");
        TestLegacyFactory.reset();
        recorder = new RecordingXNodeFile();
        TestLegacyFactory.xNodeFiles = () -> recorder;
        RawHttp.Response r = RawHttp.exchange(port,
                RawHttp.head("POST", ApiPaths.SESSIONS, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        assertEquals(201, r.status(), r.body());
        sessionId = JSON.readValue(r.body(), SessionResponse.class).id();
        RawHttp.Response opened = RawHttp.postJson(port, ApiPaths.handles(sessionId, ApiPaths.XNODEFILES),
                JSON.writeValueAsString(new NameRequest("prj")));
        assertEquals(201, opened.status(), opened.body());
        handle = JSON.readValue(opened.body(), HandleResponse.class).handle();
    }

    @AfterEach
    void closeSession() throws Exception {
        RawHttp.delete(port, ApiPaths.session(sessionId));
        TestLegacyFactory.reset();
        home.close();
    }

    private RawHttp.Response upload(String name, long offset, byte[] data, boolean last) throws IOException {
        return RawHttp.postJson(port, ApiPaths.call(sessionId, ApiPaths.XNODEFILES, handle, ApiPaths.UPLOAD),
                JSON.writeValueAsString(new UploadChunkRequest(name, offset, data, last)));
    }

    private static byte[] bytes(int n) {
        byte[] b = new byte[n];
        new Random(8).nextBytes(b);
        return b;
    }

    private void assertNoPartFiles() {
        for (Path p : FileNodeHome.tree(tmp)) {
            assertFalse(p.getFileName().toString().endsWith(".part"), "temporary file left: " + p);
        }
    }

    @Test
    void threeChunksAreJoinedAndMovedIntoTheProjectFolder() throws Exception {
        byte[] original = bytes(10_000);
        Path source = outside.resolve("source.bin");
        Files.write(source, original);
        Path target = home.project("prj").resolve("up.bin");

        assertEquals(204, upload("up.bin", 0, Arrays.copyOfRange(original, 0, 4000), false).status());
        assertFalse(Files.exists(target), "target before the last chunk");
        assertEquals(204, upload("up.bin", 4000, Arrays.copyOfRange(original, 4000, 8000), false).status());
        assertFalse(Files.exists(target), "target before the last chunk");
        assertEquals(204, upload("up.bin", 8000, Arrays.copyOfRange(original, 8000, 10_000), true).status());

        assertEquals(-1L, Files.mismatch(source, target), "uploaded bytes (cmp)");
        assertNoPartFiles();
        assertEquals(0, recorder.count("fileUpload"), "legacy fileUpload is not used");
    }

    @Test
    void emptyAndSingleChunkUploadsReplaceAnExistingFile() throws Exception {
        Path target = home.project("prj").resolve("a.csv");
        Files.writeString(target, "old contents\n");
        assertEquals(204, upload("a.csv", 0, "new\n".getBytes(StandardCharsets.UTF_8), true).status());
        assertEquals("new\n", Files.readString(target));
        assertEquals(204, upload("empty.csv", 0, new byte[0], true).status());
        assertEquals(0, Files.size(home.project("prj").resolve("empty.csv")));
        assertNoPartFiles();
    }

    @Test
    void badNamesAre400AndCreateNothingOutsideTheProject() throws Exception {
        Path project = home.project("prj");
        Files.createSymbolicLink(project.resolve("evil"), outside.resolve("secret.csv"));
        Files.createDirectories(project.resolve("out"));
        List<Path> before = FileNodeHome.tree(tmp);
        for (String name : new String[] {"../x", "../../x", "a/b", "a\\b", "", ".", "..", "\u0000", "a\u0000b",
                "C:x", null, "meta", "data", "index", "evil", "out"}) {
            String label = String.valueOf(name).replace('\u0000', '0');
            for (boolean last : new boolean[] {false, true}) {
                RawHttp.Response r = upload(name, 0, "x".getBytes(StandardCharsets.UTF_8), last);
                assertEquals(400, r.status(), label + " " + r.body());
                assertEquals(ErrorCodes.INVALID_FILE_PATH, r.error().code(), label);
            }
        }
        assertEquals(before, FileNodeHome.tree(tmp), "files created under the temporary app home");
        assertEquals(List.of(outside, outside.resolve("secret.csv")), FileNodeHome.tree(outside), "files outside");
        assertEquals("s\n", Files.readString(outside.resolve("secret.csv")), "file behind the link");
        assertTrue(Files.isDirectory(project.resolve("meta")), "meta folder");
    }

    @Test
    void offsetGapIs400AndRemovesTheTemporaryFile() throws Exception {
        Path target = home.project("prj").resolve("gap.bin");
        assertEquals(204, upload("gap.bin", 0, bytes(4), false).status());
        RawHttp.Response gap = upload("gap.bin", 6, bytes(4), true);
        assertEquals(400, gap.status(), gap.body());
        assertEquals(ErrorCodes.BAD_REQUEST, gap.error().code());
        assertFalse(Files.exists(target), "target after a rejected chunk");
        assertNoPartFiles();

        // 앞 조각 없이 온 이어 쓰기 조각과 음수 오프셋도 같습니다.
        for (long offset : new long[] {4, -1}) {
            RawHttp.Response r = upload("gap.bin", offset, bytes(4), true);
            assertEquals(400, r.status(), offset + " " + r.body());
            assertEquals(ErrorCodes.BAD_REQUEST, r.error().code());
            assertFalse(Files.exists(target));
            assertNoPartFiles();
        }
        // 거절 뒤 처음부터 다시 올리면 됩니다.
        byte[] again = bytes(8);
        assertEquals(204, upload("gap.bin", 0, Arrays.copyOfRange(again, 0, 4), false).status());
        assertEquals(204, upload("gap.bin", 4, Arrays.copyOfRange(again, 4, 8), true).status());
        assertTrue(Arrays.equals(again, Files.readAllBytes(target)));
    }
}
