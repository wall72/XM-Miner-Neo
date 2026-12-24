package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;

// SPEC-20261224-rest-file-xnode AC-5 (REQ-9, REQ-11, REQ-12, D-7)
// 프록시 fileUpload는 REST 본문 한도(8 MiB)를 넘는 파일도 4 MiB 조각으로 나눠 올리고, 올린 파일은 같은 프로세스 안
// 레거시 fileUpload가 쓴 파일과 바이트가 같습니다. 임시(.part) 파일은 남지 않습니다.
class RemoteXNodeFileUploadTest {

    // 8 MiB 한도와 4 MiB 조각을 모두 넘는 크기(조각 3개)입니다.
    static final int LARGE = 9 * 1024 * 1024 + 1;

    @BeforeAll
    static void start() {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    @AfterAll
    static void stop() {
        XmRemote.shutdown();
    }

    private static byte[] bytes(int n) {
        byte[] b = new byte[n];
        new Random(9).nextBytes(b);
        return b;
    }

    private static void assertNoPartFiles(Path dir) throws Exception {
        try (Stream<Path> s = Files.walk(dir)) {
            s.forEach(p -> assertFalse(p.getFileName().toString().endsWith(".part"), "temporary file left: " + p));
        }
    }

    @Test
    void largeUploadMatchesTheInProcessUpload(@TempDir Path dir, @TempDir Path src) throws Exception {
        try (TestHome home = new TestHome(dir)) {
            byte[] data = bytes(LARGE);
            Path source = Files.write(src.resolve("big.bin"), data);
            XMBXNodeFile local = new XMBXNodeFile();
            local.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prjA"));
            local.fileUpload("big.bin", data);
            RemoteXNodeFile remote = new RemoteXNodeFile();
            remote.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prjB"));
            remote.fileUpload("big.bin", data);

            Path a = home.projectDir("prjA").resolve("big.bin");
            Path b = home.projectDir("prjB").resolve("big.bin");
            assertEquals(LARGE, Files.size(a));
            assertTrue(Files.isRegularFile(b), "REST upload");
            assertEquals(-1L, Files.mismatch(a, b), "uploaded bytes (cmp)");
            assertEquals(-1L, Files.mismatch(source, b), "uploaded bytes against the source (cmp)");
            assertNoPartFiles(dir);
        }
    }

    @Test
    void emptyAndChunkSizedUploadsMatchTheInProcessUpload(@TempDir Path dir) throws Exception {
        try (TestHome home = new TestHome(dir)) {
            XMBXNodeFile local = new XMBXNodeFile();
            local.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prjA"));
            RemoteXNodeFile remote = new RemoteXNodeFile();
            remote.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prjB"));
            for (int n : new int[] {0, 1, 4 * 1024 * 1024, 4 * 1024 * 1024 + 1}) {
                byte[] data = bytes(n);
                local.fileUpload("f" + n, data);
                remote.fileUpload("f" + n, data);
                Path a = home.projectDir("prjA").resolve("f" + n);
                Path b = home.projectDir("prjB").resolve("f" + n);
                assertTrue(Files.isRegularFile(b), "REST upload of " + n + " bytes");
                assertEquals(-1L, Files.mismatch(a, b), n + " bytes (cmp)");
            }
            assertNoPartFiles(dir);
        }
    }
}
