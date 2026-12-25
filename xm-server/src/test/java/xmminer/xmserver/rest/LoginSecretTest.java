package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261225-db-password-crypto AC-2 (REQ-3, REQ-4)
// 키 파일은 늘 임시 폴더(xmminer.keyfile)에 둡니다. 사용자 홈의 실제 키는 만들지도 읽지도 않습니다.
class LoginSecretTest {

    private static final String PROPERTY = "xmminer.keyfile";
    // 테스트 전용 센티널 값입니다. 실제 자격 증명이 아닙니다.
    private static final String PW = "SENTINEL-PW-TEST 비밀";

    @TempDir
    Path dir;

    private String previous;
    private Path key;

    @BeforeEach
    void useTemporaryKey() {
        previous = System.getProperty(PROPERTY);
        key = dir.resolve("secret-dir/secret.key");
        System.setProperty(PROPERTY, key.toString());
    }

    @AfterEach
    void restore() {
        if (previous == null) {
            System.clearProperty(PROPERTY);
        } else {
            System.setProperty(PROPERTY, previous);
        }
    }

    private static boolean posix() {
        return FileSystems.getDefault().supportedFileAttributeViews().contains("posix");
    }

    private static String mode(Path path) throws IOException {
        return PosixFilePermissions.toString(Files.getPosixFilePermissions(path));
    }

    // 키를 쓸 수 없으면 암호화도 복호화도 실패하고, 원인 문구가 붙지 않습니다.
    private static void assertRefused(String sealed) {
        RuntimeException encrypt = assertThrows(IllegalStateException.class, () -> LoginSecret.encrypt(PW, "a"));
        assertNull(encrypt.getCause());
        RuntimeException decrypt = assertThrows(IllegalStateException.class,
                () -> LoginSecret.decrypt(sealed, "a"));
        assertNull(decrypt.getCause());
    }

    @Test
    void theDefaultKeyIsOutsideTheAppDataFolder() {
        System.clearProperty(PROPERTY);
        Path userHome = Paths.get(System.getProperty("user.home"));
        assertEquals(userHome.resolve(".xmminer-secret/secret.key"), LoginSecret.keyFile());
        assertFalse(LoginSecret.keyFile().startsWith(userHome.resolve(".xmminer")));
    }

    @Test
    void theFirstEncryptionCreatesA32ByteKeyForTheOwnerOnly() throws IOException {
        assertFalse(Files.exists(key));
        String sealed = LoginSecret.encrypt(PW, "d", "u", "i");
        assertEquals(32, Files.size(key));
        assertEquals(PW, LoginSecret.decrypt(sealed, "d", "u", "i"));
        assumeTrue(posix());
        assertEquals("rw-------", mode(key));
        assertEquals("rwx------", mode(key.getParent()));
    }

    @Test
    void anExistingKeyIsKept() throws IOException {
        LoginSecret.encrypt(PW, "a");
        byte[] first = Files.readAllBytes(key);
        LoginSecret.encrypt(PW, "a");
        // 다른 요청이 그 사이에 키를 만든 경우입니다.
        LoginSecret.createKey(key);
        assertArrayEquals(first, Files.readAllBytes(key));
    }

    // 키 자리에는 다 쓴 파일만 놓입니다. 쓰는 도중에 프로세스가 죽어도 0바이트나 부분 키가 남지 않습니다.
    @Test
    void theKeyAppearsOnlyWhenItIsComplete() throws IOException {
        List<Boolean> visibleWhileWriting = new ArrayList<>();
        LoginSecret.createKey(key, (target, bytes) -> {
            Files.write(target, java.util.Arrays.copyOf(bytes, 5));
            visibleWhileWriting.add(Files.exists(key));
            Files.write(target, bytes);
        });
        assertEquals(List.of(false), visibleWhileWriting);
        assertEquals(32, Files.size(key));
        assertOnlyTheKey();
        if (posix()) {
            assertEquals("rw-------", mode(key));
        }
    }

    private void assertOnlyTheKey() throws IOException {
        try (java.util.stream.Stream<Path> files = Files.list(key.getParent())) {
            assertEquals(List.of(key), files.toList());
        }
    }

    @Test
    void aFailedWriteLeavesNoFile() throws IOException {
        assertThrows(IllegalStateException.class, () -> LoginSecret.createKey(key, (target, bytes) -> {
            Files.write(target, java.util.Arrays.copyOf(bytes, 5));
            throw new IOException("disk full");
        }));
        try (java.util.stream.Stream<Path> files = Files.list(key.getParent())) {
            assertEquals(List.of(), files.toList());
        }
    }

    // 쓰는 사이에 다른 프로세스가 키를 놓았으면 그 키를 덮어쓰지 않습니다.
    @Test
    void aKeyPlacedWhileWritingIsNotOverwritten() throws IOException {
        byte[] other = new byte[32];
        java.util.Arrays.fill(other, (byte) 'O');
        LoginSecret.createKey(key, (target, bytes) -> {
            Files.write(target, bytes);
            if (!target.equals(key)) {
                Files.write(key, other);
            }
        });
        assertArrayEquals(other, Files.readAllBytes(key));
        assertOnlyTheKey();
    }

    private static void chmod(Path path, String permissions) throws IOException {
        Files.setPosixFilePermissions(path, PosixFilePermissions.fromString(permissions));
    }

    // 이미 있는 키와 폴더의 느슨한 권한은 읽을 때 좁힙니다. 저장과 접속 두 길 모두입니다.
    @Test
    void loosePermissionsAreNarrowed() throws IOException {
        assumeTrue(posix());
        String sealed = LoginSecret.encrypt(PW, "a");
        for (boolean reading : new boolean[] {false, true}) {
            chmod(key, "rw-r--r--");
            chmod(key.getParent(), "rwxr-xr-x");
            if (reading) {
                assertEquals(PW, LoginSecret.decrypt(sealed, "a"));
            } else {
                LoginSecret.encrypt(PW, "a");
            }
            assertEquals("rw-------", mode(key), "reading " + reading);
            assertEquals("rwx------", mode(key.getParent()), "reading " + reading);
        }
        // 소유자 권한은 넓히지 않습니다.
        chmod(key, "r--r-----");
        LoginSecret.decrypt(sealed, "a");
        assertEquals("r--------", mode(key));
    }

    @Test
    void twoKeysAreNotTheSame() throws IOException {
        LoginSecret.createKey(key);
        LoginSecret.createKey(dir.resolve("other/secret.key"));
        assertNotEquals(java.util.Arrays.toString(Files.readAllBytes(key)),
                java.util.Arrays.toString(Files.readAllBytes(dir.resolve("other/secret.key"))));
    }

    @Test
    void theSealedValueIsBoundAndDiffersEveryTime() {
        String sealed = LoginSecret.encrypt(PW, "d", "u", "i");
        assertNotEquals(sealed, LoginSecret.encrypt(PW, "d", "u", "i"));
        assertFalse(sealed.contains("^"));
        for (String[] other : new String[][] {{"x", "u", "i"}, {"d", "x", "i"}, {"d", "u", "x"}, {"d", "u"}}) {
            assertThrows(IllegalStateException.class, () -> LoginSecret.decrypt(sealed, other));
        }
    }

    @Test
    void aKeyOfTheWrongSizeIsNeitherUsedNorOverwritten() throws IOException {
        String sealed = LoginSecret.encrypt(PW, "a");
        for (int size : new int[] {0, 16, 31, 33}) {
            byte[] wrong = new byte[size];
            Files.write(key, wrong);
            assertRefused(sealed);
            assertArrayEquals(wrong, Files.readAllBytes(key), "size " + size);
        }
    }

    @Test
    void decryptingNeverCreatesAKey() throws IOException {
        String sealed = LoginSecret.encrypt(PW, "a");
        Files.delete(key);
        assertThrows(IllegalStateException.class, () -> LoginSecret.decrypt(sealed, "a"));
        assertFalse(Files.exists(key));
    }

    @Test
    void aKeyThatIsALinkIsRefused() throws IOException {
        String sealed = LoginSecret.encrypt(PW, "a");
        Path real = dir.resolve("real.key");
        Files.move(key, real);
        assumeTrue(posix());
        Files.createSymbolicLink(key, real);
        assertRefused(sealed);
        Files.delete(real);
        assertRefused(sealed);
        assertFalse(Files.exists(real), "a dangling link was written through");
        assertTrue(Files.isSymbolicLink(key));
    }

    @Test
    @Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void aKeyThatIsNotARegularFileIsRefused() throws Exception {
        String sealed = LoginSecret.encrypt(PW, "a");
        Files.delete(key);
        Files.createDirectory(key);
        assertRefused(sealed);
        Files.delete(key);
        assumeTrue(posix());
        assertEquals(0, new ProcessBuilder("mkfifo", key.toString()).start().waitFor());
        assertRefused(sealed);
        assertFalse(Files.isRegularFile(key, LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    void aFolderThatCannotBeMadeOrWrittenFails() throws IOException {
        Path file = Files.writeString(dir.resolve("plain"), "x");
        System.setProperty(PROPERTY, file.resolve("secret.key").toString());
        assertThrows(IllegalStateException.class, () -> LoginSecret.encrypt(PW, "a"));

        assumeTrue(posix());
        Path locked = Files.createDirectory(dir.resolve("locked"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("r-x------")));
        assumeTrue(!Files.isWritable(locked), "root");
        System.setProperty(PROPERTY, locked.resolve("new/secret.key").toString());
        assertThrows(IllegalStateException.class, () -> LoginSecret.encrypt(PW, "a"));
        assertFalse(Files.exists(locked.resolve("new")));
    }

    @Test
    void aMissingParentIsCreated() {
        System.setProperty(PROPERTY, dir.resolve("a/b/c/secret.key").toString());
        LoginSecret.encrypt(PW, "a");
        assertTrue(Files.isRegularFile(dir.resolve("a/b/c/secret.key")));
    }

    // POSIX 권한이 없는 파일 시스템에서도 키는 만들어집니다.
    @Test
    void aFileSystemWithoutPosixPermissionsStillGetsAKey() throws IOException {
        URI zip = URI.create("jar:" + dir.resolve("fs.zip").toUri());
        try (FileSystem fs = FileSystems.newFileSystem(zip, Map.of("create", "true"))) {
            assertFalse(fs.supportedFileAttributeViews().contains("posix"));
            Path inZip = fs.getPath("/k/secret.key");
            LoginSecret.createKey(inZip);
            assertEquals(32, Files.size(inZip));
        }
    }

    // 여러 요청이 함께 첫 키를 만들어도 모두 같은 키를 씁니다.
    @Test
    void concurrentFirstUseSharesOneKey() throws Exception {
        for (int round = 0; round < 20; round++) {
            System.setProperty(PROPERTY, dir.resolve("round" + round + "/secret.key").toString());
            List<CompletableFuture<String>> all = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                all.add(CompletableFuture.supplyAsync(() -> LoginSecret.encrypt(PW, "a")));
            }
            for (CompletableFuture<String> sealed : all) {
                assertEquals(PW, LoginSecret.decrypt(sealed.get(10, TimeUnit.SECONDS), "a"));
            }
        }
    }
}
