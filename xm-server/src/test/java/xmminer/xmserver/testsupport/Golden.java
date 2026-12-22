package xmminer.xmserver.testsupport;

import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 골든 파일 비교(SPEC-20261222-server-characterization REQ-5..REQ-8).
 *
 * <p>덤프와 골든을 모두 CRLF를 LF로 바꾸고 끝 줄바꿈을 하나로 맞춘 뒤 문자열로 정확히 비교합니다.
 * 갱신 모드({@code -PupdateGolden=true})에서만 골든을 씁니다.
 */
public final class Golden {

    private Golden() {
    }

    /** 빌드가 넘겨준 골든 폴더와 갱신 모드로 비교합니다. */
    public static void assertMatches(String name, String actual) {
        String dir = System.getProperty("xm.golden.dir");
        if (dir == null || dir.isEmpty()) {
            fail("시스템 속성 xm.golden.dir가 없습니다(빌드의 tasks.test 설정).");
        }
        check(Paths.get(dir), name, actual, Boolean.parseBoolean(System.getProperty("xm.golden.update", "false")));
    }

    /** CRLF를 LF로 바꾸고 끝의 줄바꿈을 모두 지운 뒤 하나만 붙입니다. */
    public static String normalize(String text) {
        String s = text.replace("\r\n", "\n");
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '\n') {
            end--;
        }
        return s.substring(0, end) + "\n";
    }

    public static void check(Path goldenDir, String name, String actual, boolean update) {
        Path file = goldenDir.resolve(name);
        String normalized = normalize(actual);
        try {
            if (update) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, normalized, StandardCharsets.UTF_8);
                return;
            }
            if (!Files.isRegularFile(file)) {
                fail("골든 파일이 없습니다: " + file + " (-PupdateGolden=true로 만든 뒤 검토해 커밋하세요)");
            }
            String expected = normalize(Files.readString(file, StandardCharsets.UTF_8));
            if (!expected.equals(normalized)) {
                fail(firstDifference(name, expected, normalized));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String firstDifference(String name, String expected, String actual) {
        String[] e = expected.split("\n", -1);
        String[] a = actual.split("\n", -1);
        int n = Math.min(e.length, a.length);
        int i = 0;
        while (i < n && e[i].equals(a[i])) {
            i++;
        }
        String exp = i < e.length ? e[i] : "<파일 끝>";
        String act = i < a.length ? a[i] : "<파일 끝>";
        return "골든 " + name + "와 다릅니다. 처음 다른 줄 " + (i + 1) + "\n  expected: " + exp + "\n  actual:   " + act;
    }
}
