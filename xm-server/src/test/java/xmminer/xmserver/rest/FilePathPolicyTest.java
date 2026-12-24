package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;

// SPEC-20261224-rest-file-xnode AC-1 (REQ-2, REQ-4, REQ-10, D-6, D-10)
// 파일 X노드 경로 정책: FilePath는 environment.properties의 DIR<i> 루트 아래 실제 경로여야 하고, 프로젝트 이름과 업로드
// 이름은 한 경로 조각이며 실제 경로가 DIR1·프로젝트 폴더 안이어야 합니다. 줄·행 수는 1~10000입니다.
class FilePathPolicyTest {

    @TempDir
    Path tmp;

    @TempDir
    Path outside;

    private FileNodeHome home;

    @BeforeEach
    void prepare() throws Exception {
        home = new FileNodeHome(tmp);
        Files.writeString(home.files.resolve("a.csv"), "a,b\n1,2\n");
        Files.createDirectories(home.files.resolve("sub"));
        Files.writeString(home.files.resolve("sub/b.csv"), "x\n");
        Files.createDirectories(home.project("prj"));
        Files.writeString(outside.resolve("secret.csv"), "s\n");
    }

    @AfterEach
    void restore() {
        home.close();
    }

    private static FilePath fp(String[] path, String filename) {
        return new FilePath(path, filename);
    }

    @Test
    void filesUnderAConfiguredRootAreAllowed() throws Exception {
        Files.createSymbolicLink(home.files.resolve("inner"), home.files.resolve("sub"));
        for (FilePath ok : List.of(fp(new String[] {"DIR0"}, "a.csv"), fp(new String[] {"DIR0", "sub"}, "b.csv"),
                fp(new String[] {"DIR1", "prj"}, "not-yet.csv"), fp(new String[] {"DIR0", "inner"}, "b.csv"),
                fp(new String[] {"DIR0"}, "x.y z"))) {
            assertDoesNotThrow(() -> FilePathPolicy.checkFile(ok), ok.toString());
        }
    }

    @Test
    void badFilePathsAreRejected() throws Exception {
        Files.createSymbolicLink(home.files.resolve("evil"), outside);
        Files.createSymbolicLink(home.files.resolve("out.csv"), outside.resolve("secret.csv"));
        Files.createSymbolicLink(home.files.resolve("broken"), tmp.resolve("missing"));
        List<FilePath> bad = new ArrayList<>();
        bad.add(null);
        bad.add(fp(null, "a.csv"));
        bad.add(fp(new String[0], "a.csv"));
        bad.add(fp(new String[] {null}, "a.csv"));
        bad.add(fp(new String[] {"DIR9"}, "a.csv"));
        bad.add(fp(new String[] {"DIR2"}, "a.csv"));
        bad.add(fp(new String[] {""}, "a.csv"));
        bad.add(fp(new String[] {"DIR0"}, null));
        for (String name : new String[] {"", ".", "..", "a/b", "a\\b", "\u0000", "a\u0000b", "C:x", "a\u007fb",
                "a\nb"}) {
            bad.add(fp(new String[] {"DIR0"}, name));
            bad.add(fp(new String[] {"DIR0", name}, "a.csv"));
        }
        bad.add(fp(new String[] {"DIR0", null}, "a.csv"));
        bad.add(fp(new String[] {"DIR0", "evil"}, "secret.csv"));
        bad.add(fp(new String[] {"DIR0"}, "out.csv"));
        bad.add(fp(new String[] {"DIR0"}, "evil"));
        bad.add(fp(new String[] {"DIR0"}, "broken"));
        bad.add(fp(new String[] {"DIR0", "broken"}, "a.csv"));
        // 감사 N3: 루트 이름은 공백을 다듬지 않고 그대로 찾습니다. 뒤에 공백이 붙은 DIR0은 설정된 루트가 아닙니다.
        bad.add(fp(new String[] {"DIR0 "}, "a.csv"));
        bad.add(fp(new String[] {" DIR0"}, "a.csv"));
        // 감사 N3: path[1..]의 ..은 풀린 경로가 루트 안(DIR0/sub/.. = DIR0)이어도 조각 규칙만으로 거절합니다.
        bad.add(fp(new String[] {"DIR0", "sub", ".."}, "a.csv"));
        bad.add(fp(new String[] {"DIR0", "sub", "."}, "b.csv"));
        for (FilePath f : bad) {
            String label = String.valueOf(f).replace('\u0000', '0');
            assertThrows(InvalidFilePathException.class, () -> FilePathPolicy.checkFile(f), label);
        }
    }

    @Test
    void countsMustBeOneToTenThousand() {
        assertDoesNotThrow(() -> FilePathPolicy.checkCount(1));
        assertDoesNotThrow(() -> FilePathPolicy.checkCount(FilePathPolicy.MAX_COUNT));
        assertEquals(10000, FilePathPolicy.MAX_COUNT);
        for (int n : new int[] {0, -1, FilePathPolicy.MAX_COUNT + 1, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            ResponseStatusException e = assertThrows(ResponseStatusException.class,
                    () -> FilePathPolicy.checkCount(n), "count " + n);
            assertEquals(400, e.getStatusCode().value(), "count " + n);
        }
    }

    @Test
    void projectNamesAreOneSegmentInsideDir1() throws Exception {
        assertEquals(home.project("prj"), FilePathPolicy.checkProject("prj"));
        assertEquals(home.project("new"), FilePathPolicy.checkProject("new"));
        Files.createSymbolicLink(home.user.resolve("evil"), outside);
        Files.createSymbolicLink(home.user.resolve("broken"), tmp.resolve("missing"));
        for (String name : new String[] {"..", ".", "a/b", "a\\b", "", "\u0000", "a\u0000b", "C:x", null, "evil",
                "broken"}) {
            String label = String.valueOf(name).replace('\u0000', '0');
            assertThrows(InvalidNameException.class, () -> FilePathPolicy.checkProject(name), label);
        }
    }

    @Test
    void unreadableEnvironmentRejectsProjectsAndFiles() throws Exception {
        Files.delete(home.environment());
        assertThrows(InvalidNameException.class, () -> FilePathPolicy.checkProject("prj"));
        assertThrows(InvalidFilePathException.class,
                () -> FilePathPolicy.checkFile(fp(new String[] {"DIR0"}, "a.csv")));
        // DIR1이 없는 설정도 읽을 수 없는 설정과 같습니다.
        home.writeEnvironment("NUMBER_OF_DIRECTORIES=1\nDIR0=" + home.files + "\n");
        assertThrows(InvalidNameException.class, () -> FilePathPolicy.checkProject("prj"));
        home.writeEnvironment("NUMBER_OF_DIRECTORIES=x\nDIR0=" + home.files + "\nDIR1=" + home.user + "\n");
        assertThrows(InvalidFilePathException.class,
                () -> FilePathPolicy.checkFile(fp(new String[] {"DIR0"}, "a.csv")));
    }

    // 클라이언트 XMAppHome처럼 \\uXXXX로 적은 한글 루트도 레거시와 같게(ISO-8859-1 Properties) 읽습니다.
    @Test
    void escapedNonAsciiRootIsReadLikeTheLegacy(@TempDir Path other) throws Exception {
        home.close();
        Path korean = other.resolve("자료");
        home = new FileNodeHome(other, korean);
        Files.writeString(korean.resolve("a.csv"), "a\n");
        assertDoesNotThrow(() -> FilePathPolicy.checkFile(fp(new String[] {"DIR0"}, "a.csv")));
    }

    @Test
    void uploadNamesAreOneSegmentInsideTheProject() throws Exception {
        Path project = home.project("prj");
        assertEquals(project.resolve("up.csv"), FilePathPolicy.uploadTarget("prj", "up.csv"));
        Files.createSymbolicLink(project.resolve("evil"), outside.resolve("secret.csv"));
        Files.createDirectories(project.resolve("out"));
        for (String name : new String[] {"../x", "a/b", "a\\b", "", ".", "..", "\u0000", "C:x", null, "meta",
                "data", "index", "evil", "out"}) {
            String label = String.valueOf(name).replace('\u0000', '0');
            assertThrows(InvalidFilePathException.class, () -> FilePathPolicy.uploadTarget("prj", name), label);
        }
        assertThrows(InvalidNameException.class, () -> FilePathPolicy.uploadTarget("..", "up.csv"));
    }
}
