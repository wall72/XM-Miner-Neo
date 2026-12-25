package xmminer.xmserver.rest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

// DB X노드 저장 비밀번호의 AES-256-GCM 암호화(SPEC-20261225-db-password-crypto REQ-1, REQ-3, REQ-4).
// 값은 base64(IV 12바이트 + 암호문 + 태그 16바이트)이고 bound(드라이버, URL, ID)를 인증 데이터로 묶습니다.
// 키는 앱 데이터 폴더 밖의 파일 32바이트이며 소유자만 읽고 씁니다(POSIX 권한이 있는 파일 시스템).
// @cc:careful 실패는 원인을 붙이지 않은 IllegalStateException입니다. 원인 문구가 응답이나 로그로 나가면 안 됩니다(REQ-10).
final class LoginSecret {

    static final String VERSION = "aesgcm1";

    private static final String KEY_PROPERTY = "xmminer.keyfile";
    private static final int KEY_BYTES = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private LoginSecret() {
    }

    static Path keyFile() {
        String configured = System.getProperty(KEY_PROPERTY);
        return configured == null || configured.isEmpty()
                ? Paths.get(System.getProperty("user.home"), ".xmminer-secret", "secret.key")
                : Paths.get(configured);
    }

    private static FileAttribute<?>[] ownerOnly(Path path, String permissions) {
        return path.getFileSystem().supportedFileAttributeViews().contains("posix")
                ? new FileAttribute<?>[] {
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(permissions))}
                : new FileAttribute<?>[0];
    }

    // 키 바이트를 파일에 쓰는 방법입니다. 테스트가 쓰는 도중에 끊긴 경우를 만듭니다.
    interface KeyWriter {
        void write(Path target, byte[] key) throws IOException;
    }

    static void createKey(Path file) {
        createKey(file, Files::write);
    }

    // 이미 있는 파일은 건드리지 않습니다.
    static void createKey(Path file, KeyWriter writer) {
        try {
            Path folder = file.toAbsolutePath().getParent();
            if (!Files.isDirectory(folder)) {
                Files.createDirectories(folder, ownerOnly(folder, "rwx------"));
            }
            try {
                Files.createFile(file, ownerOnly(file, "rw-------"));
            } catch (FileAlreadyExistsException e) {
                return;
            }
            byte[] key = new byte[KEY_BYTES];
            RANDOM.nextBytes(key);
            try {
                writer.write(file, key);
            } catch (IOException e) {
                // 방금 만든 빈 파일이 남으면 다음에도 키를 만들 수 없습니다.
                Files.deleteIfExists(file);
                throw e;
            }
        } catch (IOException e) {
            throw new IllegalStateException("The key file cannot be created.");
        }
    }

    // 링크, 폴더, FIFO는 열지 않습니다.
    private static byte[] readKey(Path file) {
        if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            try (InputStream in = Files.newInputStream(file)) {
                byte[] key = in.readNBytes(KEY_BYTES + 1);
                if (key.length == KEY_BYTES) {
                    return key;
                }
            } catch (IOException e) {
                throw new IllegalStateException("The key file cannot be read.");
            }
        }
        throw new IllegalStateException("The key file cannot be used.");
    }

    // 같은 프로세스의 요청이 아직 다 쓰지 않은 키를 읽지 않게 만들기와 읽기를 함께 잠급니다.
    private static synchronized byte[] loadOrCreateKey() {
        Path file = keyFile();
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
            createKey(file);
        }
        return readKey(file);
    }

    private static Cipher cipher(int mode, byte[] key, byte[] iv, String[] bound) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, iv));
        // 저장 값은 '^'로 나눈 칸이므로 '^'로 이으면 칸의 경계가 흐려지지 않습니다.
        cipher.updateAAD(String.join("^", bound).getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    static String encrypt(String password, String... bound) {
        byte[] key = loadOrCreateKey();
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        try {
            byte[] sealed = cipher(Cipher.ENCRYPT_MODE, key, iv, bound)
                    .doFinal(password.getBytes(StandardCharsets.UTF_8));
            byte[] value = Arrays.copyOf(iv, IV_BYTES + sealed.length);
            System.arraycopy(sealed, 0, value, IV_BYTES, sealed.length);
            return Base64.getEncoder().encodeToString(value);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("The password cannot be encrypted.");
        }
    }

    // 키를 만들지 않습니다.
    static String decrypt(String sealed, String... bound) {
        byte[] key = readKey(keyFile());
        try {
            byte[] value = Base64.getDecoder().decode(sealed);
            if (value.length < IV_BYTES + TAG_BITS / 8) {
                throw new IllegalStateException("The saved password is damaged.");
            }
            byte[] plain = cipher(Cipher.DECRYPT_MODE, key, Arrays.copyOf(value, IV_BYTES), bound)
                    .doFinal(value, IV_BYTES, value.length - IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("The saved password cannot be decrypted.");
        }
    }
}
