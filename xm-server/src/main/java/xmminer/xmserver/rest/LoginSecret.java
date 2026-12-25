package xmminer.xmserver.rest;

import java.nio.file.Path;

// DB X노드 저장 비밀번호의 암호화(SPEC-20261225-db-password-crypto REQ-1, REQ-3, REQ-4). 골격입니다.
final class LoginSecret {

    static final String VERSION = "aesgcm1";

    private LoginSecret() {
    }

    static Path keyFile() {
        throw new UnsupportedOperationException();
    }

    static void createKey(Path file) {
        throw new UnsupportedOperationException();
    }

    static String encrypt(String password, String... bound) {
        throw new UnsupportedOperationException();
    }

    static String decrypt(String sealed, String... bound) {
        throw new UnsupportedOperationException();
    }
}
