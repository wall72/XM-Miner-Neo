package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.corbautil.FileUploader;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;

// 업로드가 실패하면 false, 성공하면 true이고 파일 전체가 올라갑니다.
class FileUploaderTest {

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

    @Test
    void aMissingSourceFileIsAFailure(@TempDir Path dir) {
        try (TestHome home = new TestHome(dir)) {
            RemoteXNodeFile remote = new RemoteXNodeFile();
            remote.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prj"));

            assertFalse(new FileUploader(remote).upload(dir.resolve("missing.csv").toString(), "up.csv"));
            assertFalse(Files.exists(home.projectDir("prj").resolve("up.csv")));
        }
    }

    @Test
    void aRejectedUploadIsAFailure(@TempDir Path dir, @TempDir Path src) throws Exception {
        try (TestHome home = new TestHome(dir)) {
            Path source = Files.writeString(src.resolve("a.csv"), "a\n1\n");
            RemoteXNodeFile remote = new RemoteXNodeFile();
            remote.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prj"));

            assertFalse(new FileUploader(remote).upload(source.toString(), "../out.csv"));
        }
    }

    @Test
    void aSuccessfulUploadSendsTheWholeFile(@TempDir Path dir, @TempDir Path src) throws Exception {
        try (TestHome home = new TestHome(dir)) {
            Path source = Files.writeString(src.resolve("a.csv"), "a\n1\n");
            RemoteXNodeFile remote = new RemoteXNodeFile();
            remote.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prj"));

            assertTrue(new FileUploader(remote).upload(source.toString(), "up.csv"));
            assertEquals(-1L, Files.mismatch(source, home.projectDir("prj").resolve("up.csv")));
        }
    }
}
