package xmminer.xmserver.rest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

// 실행마다 만드는 토큰(SPEC-20261223-rest-foundation REQ-6, D-9).
// 형식: SecureRandom 32바이트 이상을 패딩 없는 Base64url로 쓴 문자열. 메모리로만 넘기고 값을 출력하지 않습니다.
final class LaunchToken {

    static final int MIN_BYTES = 32;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] expected;

    private LaunchToken(String token) {
        this.expected = token.getBytes(StandardCharsets.US_ASCII);
    }

    static String generate() {
        byte[] b = new byte[MIN_BYTES];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    // 형식이 틀리거나 32바이트 미만이면 토큰 값을 싣지 않은 영문 예외를 던집니다.
    static LaunchToken of(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]+") || decodedLength(token) < MIN_BYTES) {
            throw new IllegalArgumentException("Launch token must be at least 32 random bytes in unpadded Base64url");
        }
        return new LaunchToken(token);
    }

    private static int decodedLength(String token) {
        try {
            return Base64.getUrlDecoder().decode(token).length;
        } catch (IllegalArgumentException e) {
            return -1;
        }
    }

    // 상수 시간 비교입니다(길이만 드러남).
    boolean matches(String presented) {
        return presented != null
                && MessageDigest.isEqual(expected, presented.getBytes(StandardCharsets.US_ASCII));
    }

    @Override
    public String toString() {
        return "LaunchToken[redacted]";
    }
}
