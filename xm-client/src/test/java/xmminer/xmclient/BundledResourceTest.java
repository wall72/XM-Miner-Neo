package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

// SPEC-20261222-client-resources-run AC-2
// main 소스의 이미지 이름 리터럴(.gif/.jpg/.png)을 모아, `..`·`./`로 시작하지 않고 클래스패스에서 찾아지는지 봅니다.
// 주석 안의 옛 이름(orange.gif 등)은 코드가 읽지 않으므로 빼고 셉니다.
class BundledResourceTest {

    static final Pattern IMAGE_LITERAL = Pattern.compile("\"([^\"\\\\]*\\.(?:gif|jpg|png))\"");

    // 허용 목록: 원래 저장소에도 없던 이미지입니다. ImageIcon이 빈 아이콘을 만들 뿐 예외가 없어 그대로 둡니다(SPEC D-7).
    static final Map<String, String> ALLOWED_MISSING = Map.of(
            "angel1.gif", "MessageBox 3곳의 아이콘, 레거시 저장소에도 파일이 없음(SPEC-20261222-client-resources-run Non-goals)");

    record Literal(String file, String pkgDir, String name) {
    }

    /** 문자열·문자 리터럴은 남기고 // 와 블록 주석만 지웁니다. 줄바꿈은 남깁니다. */
    static String stripComments(String src) {
        StringBuilder out = new StringBuilder(src.length());
        int i = 0;
        int n = src.length();
        while (i < n) {
            char c = src.charAt(i);
            if (c == '"' || c == '\'') {
                int j = i + 1;
                while (j < n && src.charAt(j) != c && src.charAt(j) != '\n') {
                    j += src.charAt(j) == '\\' ? 2 : 1;
                }
                j = Math.min(j + 1, n);
                out.append(src, i, j);
                i = j;
            } else if (c == '/' && i + 1 < n && src.charAt(i + 1) == '/') {
                while (i < n && src.charAt(i) != '\n') {
                    i++;
                }
            } else if (c == '/' && i + 1 < n && src.charAt(i + 1) == '*') {
                int end = src.indexOf("*/", i + 2);
                int stop = end < 0 ? n : end + 2;
                for (int k = i; k < stop; k++) {
                    if (src.charAt(k) == '\n') {
                        out.append('\n');
                    }
                }
                i = stop;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    static List<String> imageNames(String src) {
        List<String> names = new ArrayList<>();
        Matcher m = IMAGE_LITERAL.matcher(stripComments(src));
        while (m.find()) {
            names.add(m.group(1));
        }
        return names;
    }

    static boolean isRelativeToParentOrCwd(String name) {
        return name.startsWith("../") || name.startsWith("./") || name.contains("/../") || name.contains("/./");
    }

    /** 이름이 `/`로 시작하면 클래스패스 절대 이름, 아니면 그 소스 파일 패키지 기준 이름(Class.getResource 규칙)입니다. */
    static URL find(ClassLoader loader, String pkgDir, String name) {
        String path = name.startsWith("/") ? name.substring(1) : pkgDir + "/" + name;
        return loader.getResource(path);
    }

    static Path srcDir() {
        String dir = System.getProperty("xm.client.src.dir");
        assertTrue(dir != null && !dir.isEmpty(), "xm.client.src.dir 속성이 없습니다(xm-client/build.gradle.kts tasks.test)");
        return Paths.get(dir);
    }

    static List<Literal> literals(Path src) throws IOException {
        List<Path> files;
        try (Stream<Path> s = Files.walk(src)) {
            files = s.filter(p -> p.toString().endsWith(".java")).sorted().collect(Collectors.toList());
        }
        List<Literal> found = new ArrayList<>();
        for (Path f : files) {
            String rel = src.relativize(f).toString().replace('\\', '/');
            String pkgDir = rel.contains("/") ? rel.substring(0, rel.lastIndexOf('/')) : "";
            String text = new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
            for (String name : imageNames(text)) {
                found.add(new Literal(rel, pkgDir, name));
            }
        }
        return found;
    }

    @Test
    void scannerSkipsCommentsAndKeepsStrings() {
        String src = "a = new ImageIcon(\"x/live.gif\"); // new ImageIcon(\"./dead.gif\")\n"
                + "/* getResource(\"../block.jpg\") */ b = \"http://h/p.png\"; c = '\"';\n"
                + "d = null;//new ImageIcon(\"orange.gif\");\n";
        assertEquals(List.of("x/live.gif", "http://h/p.png"), imageNames(src));
    }

    @Test
    void ruleFlagsParentAndCwdNames() {
        assertTrue(isRelativeToParentOrCwd("../../../images/leaf.gif"));
        assertTrue(isRelativeToParentOrCwd("./xmminer/xmclient/images/a.gif"));
        assertTrue(isRelativeToParentOrCwd("/xmminer/xmclient/../images/a.gif"));
        assertTrue(!isRelativeToParentOrCwd("/xmminer/xmclient/images/leaf.gif"));
        assertTrue(!isRelativeToParentOrCwd("images/leaf.gif"));
    }

    @Test
    void everyImageNameInMainSourcesIsOnTheClasspath() throws Exception {
        List<Literal> found = literals(srcDir());
        assertTrue(found.size() > 0, "이미지 리터럴을 하나도 찾지 못했습니다");
        ClassLoader loader = getClass().getClassLoader();
        List<String> relative = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (Literal l : found) {
            if (isRelativeToParentOrCwd(l.name())) {
                relative.add(l.file() + " " + l.name());
            } else if (find(loader, l.pkgDir(), l.name()) == null && !ALLOWED_MISSING.containsKey(l.name())) {
                missing.add(l.file() + " " + l.name());
            }
        }
        assertEquals(List.of(), relative, "`..`·`./` 이름");
        assertEquals(List.of(), missing, "클래스패스에 없는 이름");
    }

    @Test
    void allowListedNamesAreReallyMissing() throws Exception {
        // 허용 목록이 실제 리소스를 가리게 되면 목록에서 빼야 합니다.
        ClassLoader loader = getClass().getClassLoader();
        for (Literal l : literals(srcDir())) {
            if (ALLOWED_MISSING.containsKey(l.name())) {
                assertEquals(null, find(loader, l.pkgDir(), l.name()), l.file());
            }
        }
    }
}
