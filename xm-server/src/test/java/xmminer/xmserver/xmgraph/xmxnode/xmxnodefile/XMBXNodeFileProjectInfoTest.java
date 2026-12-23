package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261222-client-resources-run AC-5
// setProjectInfo가 environment.properties를 minerdir 아래에서 읽고, 읽지 못하면 작업 디렉터리에 프로젝트 폴더를 만들지 않는지 봅니다.
class XMBXNodeFileProjectInfoTest {

    // 작업 디렉터리(xm-server/)에 이 이름의 폴더가 생기면 결함입니다. 고치기 전 레드 단계에서 생긴 폴더는 tearDown이 지웁니다.
    static final String PROJECT = "xmbxnodefile-projectinfo-probe";

    private String previousMinerdir;

    @BeforeEach
    void rememberMinerdir() {
        previousMinerdir = System.getProperty("minerdir");
    }

    @AfterEach
    void restore() throws IOException {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
        Path stray = Paths.get(PROJECT);
        if (Files.exists(stray)) {
            try (Stream<Path> s = Files.walk(stray)) {
                for (Path p : s.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) {
                    Files.delete(p);
                }
            }
        }
    }

    static List<String> list(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString()).sorted().collect(Collectors.toList());
        }
    }

    @Test
    void readsEnvironmentFromMinerdir(@TempDir Path home) throws Exception {
        Path user = Files.createDirectories(home.resolve("xmminer/user"));
        Path files = Files.createDirectories(home.resolve("xmfiles"));
        String env = "DIRECTORY_DELIMITER=/\nNUMBER_OF_DIRECTORIES=2\n"
                + "DIR0=" + files.toString().replace('\\', '/') + "\n"
                + "DIR1=" + user.toString().replace('\\', '/') + "\n";
        Files.write(home.resolve("environment.properties"), env.getBytes(StandardCharsets.UTF_8));
        System.setProperty("minerdir", home.toString());

        XMBXNodeFile node = new XMBXNodeFile();
        node.setProjectInfo(new FilePath(new String[] {"DIR1"}, PROJECT));

        assertFalse(Files.exists(Paths.get(PROJECT)), "작업 디렉터리에 프로젝트 폴더가 생겼습니다");
        assertEquals(List.of("data", "index", "meta"), list(user.resolve(PROJECT)));
        assertEquals(2, node.dirManager.length);
    }

    @Test
    void missingEnvironmentCreatesNoProjectFolder(@TempDir Path home) throws Exception {
        System.setProperty("minerdir", home.toString());

        XMBXNodeFile node = new XMBXNodeFile();
        node.setProjectInfo(new FilePath(new String[] {"DIR1"}, PROJECT));

        assertFalse(Files.exists(Paths.get(PROJECT)), "작업 디렉터리에 프로젝트 폴더가 생겼습니다");
        assertEquals(List.of(), list(home));
    }
}
