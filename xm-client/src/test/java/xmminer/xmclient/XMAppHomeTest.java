package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261222-client-resources-run AC-3, AC-4
// 앱 홈은 늘 @TempDir 아래에만 만듭니다. 사용자의 실제 홈은 기본 경로 계산 테스트에서도 건드리지 않습니다.
class XMAppHomeTest {

    static byte[] bundled(String name) throws IOException {
        try (InputStream in = XMAppHome.class.getResourceAsStream(XMAppHome.LIBMETA_RESOURCE + name)) {
            assertTrue(in != null, "번들에 없음: " + name);
            return in.readAllBytes();
        }
    }

    static Properties env(Path home) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(home.resolve(XMAppHome.ENV_FILE), StandardCharsets.UTF_8)) {
            p.load(r);
        }
        return p;
    }

    // Windows에서만 구분자 \를 /로 바꿉니다. POSIX에서 \는 폴더 이름의 한 글자입니다(SPEC-20261223-client-ui-english-dialogs REQ-10).
    static String slashed(Path p) {
        String s = p.toAbsolutePath().toString();
        return File.separatorChar == '\\' ? s.replace('\\', '/') : s;
    }

    static Properties legacyEnv(Path home) throws IOException {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(home.resolve(XMAppHome.ENV_FILE))) {
            p.load(in);
        }
        return p;
    }

    // SPEC-20261223-client-ui-english-dialogs AC-8
    // POSIX 폴더 이름의 \는 구분자가 아니므로 그대로 남고, 레거시 판독기가 같은 경로를 읽어야 합니다.
    @Test
    void backslashInAPosixFolderNameRoundTrips(@TempDir Path tmp) throws Exception {
        assumeTrue(File.separatorChar == '/', "POSIX 전용: Windows에서는 \\가 구분자입니다");
        Path home = tmp.resolve("a\\b").resolve(XMAppHome.DEFAULT_DIR);
        XMAppHome.prepare(home);

        Properties p = legacyEnv(home);
        assertEquals(home.resolve(XMAppHome.FILES_DIR).toAbsolutePath().toString(), p.getProperty("DIR0"));
        assertEquals(home.resolve(XMAppHome.USER_DIR).toAbsolutePath().toString(), p.getProperty("DIR1"));
        assertTrue(Files.isDirectory(Paths.get(p.getProperty("DIR0"))));
        assertTrue(Files.isDirectory(Paths.get(p.getProperty("DIR1"))));
        assertEquals(4, p.size());
    }

    // SPEC-20261223-client-ui-english-dialogs AC-8
    // environment.properties가 깨진 심볼릭 링크면 그 링크를 따라가 대상을 만들지 않습니다(CREATE_NEW).
    // exists()로 확인한 뒤 CREATE로 쓰는 구현은 링크 대상을 만들어 이 테스트에 걸립니다.
    @Test
    void brokenSymlinkEnvironmentFileIsNotFollowed(@TempDir Path tmp) throws Exception {
        Path home = Files.createDirectories(tmp.resolve("h"));
        Path target = tmp.resolve("elsewhere.properties");
        Path link = home.resolve(XMAppHome.ENV_FILE);
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException | IOException | SecurityException e) {
            assumeTrue(false, "심볼릭 링크를 만들 수 없는 환경: " + e);
        }

        XMAppHome.prepare(home);

        assertTrue(Files.isSymbolicLink(link));
        assertFalse(Files.exists(target, LinkOption.NOFOLLOW_LINKS));
        assertTrue(Files.isDirectory(home.resolve(XMAppHome.USER_DIR)));
    }

    @Test
    void prepareCreatesTheLayout(@TempDir Path tmp) throws Exception {
        Path home = tmp.resolve("h");
        assertEquals(home.toAbsolutePath(), XMAppHome.prepare(home));

        assertTrue(Files.isDirectory(home.resolve(XMAppHome.USER_DIR)));
        assertTrue(Files.isDirectory(home.resolve(XMAppHome.FILES_DIR)));
        assertEquals(2, XMAppHome.LIBMETA_FILES.size());
        for (String name : XMAppHome.LIBMETA_FILES) {
            assertArrayEquals(bundled(name), Files.readAllBytes(home.resolve(XMAppHome.LIBMETA_DIR).resolve(name)), name);
        }

        Properties p = env(home);
        assertEquals("/", p.getProperty("DIRECTORY_DELIMITER"));
        assertEquals("2", p.getProperty("NUMBER_OF_DIRECTORIES"));
        assertEquals(slashed(home.resolve(XMAppHome.FILES_DIR)), p.getProperty("DIR0"));
        assertEquals(slashed(home.resolve(XMAppHome.USER_DIR)), p.getProperty("DIR1"));
        assertTrue(Paths.get(p.getProperty("DIR0")).isAbsolute());
        assertTrue(Paths.get(p.getProperty("DIR1")).isAbsolute());
        assertEquals(4, p.size());
    }

    // 레거시 판독기(xm-server XMBXNodeFile)는 Properties.load(InputStream), 곧 ISO-8859-1로 읽습니다.
    // 한글이 든 앱 홈에서도 그 방식 그대로 읽은 DIR0/DIR1이 실제 경로와 같아야 합니다.
    @Test
    void legacyInputStreamReaderGetsExactNonAsciiPaths(@TempDir Path tmp) throws Exception {
        Path home = tmp.resolve("홍길동").resolve(XMAppHome.DEFAULT_DIR);
        XMAppHome.prepare(home);

        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(home.resolve(XMAppHome.ENV_FILE))) {
            p.load(in);
        }
        assertEquals("/", p.getProperty("DIRECTORY_DELIMITER"));
        assertEquals("2", p.getProperty("NUMBER_OF_DIRECTORIES"));
        assertEquals(slashed(home.resolve(XMAppHome.FILES_DIR)), p.getProperty("DIR0"));
        assertEquals(slashed(home.resolve(XMAppHome.USER_DIR)), p.getProperty("DIR1"));
        assertTrue(Files.isDirectory(Paths.get(p.getProperty("DIR0"))));
        assertTrue(Files.isDirectory(Paths.get(p.getProperty("DIR1"))));
        assertEquals(4, p.size());
    }

    @Test
    void prepareKeepsExistingFilesAndAddsOnlyMissingOnes(@TempDir Path tmp) throws Exception {
        Path home = tmp.resolve("h");
        XMAppHome.prepare(home);
        Path envFile = home.resolve(XMAppHome.ENV_FILE);
        Path meta = home.resolve(XMAppHome.LIBMETA_DIR).resolve(XMAppHome.LIBMETA_FILES.get(0));
        byte[] editedEnv = "DIRECTORY_DELIMITER=/\nNUMBER_OF_DIRECTORIES=1\nDIR0=/somewhere/else\n".getBytes(StandardCharsets.UTF_8);
        byte[] editedMeta = "edited".getBytes(StandardCharsets.UTF_8);
        Files.write(envFile, editedEnv);
        Files.write(meta, editedMeta);
        Files.delete(home.resolve(XMAppHome.FILES_DIR));

        XMAppHome.prepare(home);

        assertArrayEquals(editedEnv, Files.readAllBytes(envFile));
        assertArrayEquals(editedMeta, Files.readAllBytes(meta));
        assertTrue(Files.isDirectory(home.resolve(XMAppHome.FILES_DIR)));
    }

    @Test
    void defaultHomeIsDotXmminerUnderUserHomeAndNothingIsCreated(@TempDir Path tmp) {
        Path expected = tmp.resolve(XMAppHome.DEFAULT_DIR).toAbsolutePath();
        assertEquals(expected, XMAppHome.resolveHome(null, tmp.toString()));
        assertEquals(expected, XMAppHome.resolveHome("", tmp.toString()));
        assertFalse(Files.exists(expected));
        assertEquals(".xmminer", XMAppHome.DEFAULT_DIR);
    }

    @Test
    void minerdirPropertyWinsAndBecomesAbsolute(@TempDir Path tmp) {
        Path given = tmp.resolve("given");
        assertEquals(given.toAbsolutePath(), XMAppHome.resolveHome(given.toString(), "/unused"));
        assertTrue(XMAppHome.resolveHome("relative-home", "/unused").isAbsolute());
        assertFalse(Files.exists(given));
    }

    @Test
    void failsWhenHomeIsARegularFile(@TempDir Path tmp) throws Exception {
        Path afile = Files.write(tmp.resolve("afile"), new byte[] {1});
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> XMAppHome.prepare(afile));
        assertTrue(e.getMessage().contains(afile.toAbsolutePath().toString()), e.getMessage());
        assertArrayEquals(new byte[] {1}, Files.readAllBytes(afile));
    }

    @Test
    void failsWhenAParentInsideHomeIsARegularFile(@TempDir Path tmp) throws Exception {
        Path home = Files.createDirectories(tmp.resolve("h"));
        Path blocker = Files.write(home.resolve("xmminer"), new byte[] {2});
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> XMAppHome.prepare(home));
        assertTrue(e.getMessage().contains(blocker.toAbsolutePath().toString()), e.getMessage());
    }
}
