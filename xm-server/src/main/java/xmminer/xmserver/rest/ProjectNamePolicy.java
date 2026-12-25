package xmminer.xmserver.rest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;

// 프로젝트 이름과 메타(표) 이름의 검증(SPEC-20261223-rest-table-vnode REQ-4, D-10).
// 레거시 코드는 <minerdir>/xmminer/user/<project>/meta/<meta>.meta처럼 문자열을 이어 경로를 만듭니다.
// 1) 두 이름은 한 경로 조각이어야 합니다: 빈 값·.·..이 아니고 /, \, :, 제어 문자(NUL 포함)가 없습니다.
// 2) 프로젝트 폴더와 메타 파일의 실제 경로가 <minerdir>/xmminer/user 안이어야 합니다. 아직 없는 경로는 가장 깊은 기존
//    조상(링크 자체 포함)의 실제 경로에 나머지를 붙여 봅니다. 끊어진 링크는 실제 경로를 알 수 없어 거절합니다.
// 검사는 파일을 만들지 않고, 거절할 때 이름 값을 싣지 않습니다.
// @cc:careful 프로젝트 안의 data/·index/·out/ 링크는 보지 않습니다. 앱 홈에 링크를 만들 수 있는 사람만 만들 수 있는 경우입니다.
final class ProjectNamePolicy {

    static final String USER_DIR = "/xmminer/user/";
    static final String DB_META = "xnodedb";

    private ProjectNamePolicy() {
    }

    private static String minerdir() {
        String m = System.getProperty("minerdir");
        if (m == null || m.isEmpty()) {
            throw new IllegalStateException("minerdir is not set");
        }
        return m;
    }

    // <minerdir>/xmminer/user입니다.
    static Path userRoot() {
        return Paths.get(minerdir(), "xmminer", "user");
    }

    // 레거시 코드가 projectPath로 쓰는 문자열 <minerdir>/xmminer/user/입니다(CXMMetaDataReader의 root_path와 같은 꼴,
    // REQ-12). XMBCORBATable.SaveAllRows는 projectPath + projectName + "/out"으로 씁니다.
    static String userPath() {
        return minerdir() + USER_DIR;
    }

    static void check(String projectName, String metaFilename) {
        check(userRoot(), projectName, metaFilename);
    }

    static void check(Path userRoot, String projectName, String metaFilename) {
        segment(metaFilename);
        // DB X노드의 메타는 접속 비밀번호를 담으므로 어떤 REST 요청도 이름으로 고를 수 없습니다
        // (SPEC-20261225-rest-db-node REQ-7, D-2).
        if (DB_META.equalsIgnoreCase(metaFilename)) {
            throw new InvalidNameException();
        }
        Path real = checkedMeta(userRoot, projectName, metaFilename);
        if (isDbMetaFile(real)) {
            throw new InvalidNameException();
        }
    }

    // DB X노드 자신의 호출: 프로젝트 이름과 DB 메타 경로가 앱 홈 안인지 봅니다.
    static void checkDbProject(String projectName) {
        checkedMeta(userRoot(), projectName, DB_META);
    }

    // 링크를 따라간 실제 파일 이름이 DB 메타인지 봅니다(대소문자를 가리지 않는 파일 시스템 포함).
    static boolean isDbMetaFile(Path real) {
        return real.getFileName() != null && real.getFileName().toString().equalsIgnoreCase(DB_META + ".meta");
    }

    private static Path checkedMeta(Path userRoot, String projectName, String metaFilename) {
        segment(projectName);
        try {
            Path root = userRoot.toAbsolutePath().normalize();
            Path realRoot = realOf(root);
            Path project = root.resolve(projectName);
            inside(realRoot, realOf(project));
            Path meta = realOf(project.resolve("meta").resolve(metaFilename + ".meta"));
            inside(realRoot, meta);
            return meta;
        } catch (IOException | InvalidPathException e) {
            throw new InvalidNameException();
        }
    }

    private static void segment(String name) {
        if (!isSegment(name)) {
            throw new InvalidNameException();
        }
    }

    // 한 경로 조각인지 봅니다. 파일 X노드의 FilePathPolicy도 같은 규칙을 씁니다(SPEC-20261224-rest-file-xnode REQ-2, REQ-4).
    static boolean isSegment(String name) {
        if (name == null || name.isEmpty() || name.equals(".") || name.equals("..")) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '/' || c == '\\' || c == ':' || c < 0x20 || c == 0x7f) {
                return false;
            }
        }
        return true;
    }

    private static void inside(Path realRoot, Path real) {
        if (!isInside(realRoot, real)) {
            throw new InvalidNameException();
        }
    }

    // 루트 자체가 아니고 루트 아래입니다.
    static boolean isInside(Path realRoot, Path real) {
        return real.startsWith(realRoot) && !real.equals(realRoot);
    }

    // 가장 깊은 기존 항목(링크는 따라가지 않고 링크 자체로 셈)의 실제 경로에 아직 없는 나머지 조각을 붙입니다.
    static Path realOf(Path path) throws IOException {
        Path existing = path;
        while (existing != null && !Files.exists(existing, LinkOption.NOFOLLOW_LINKS)) {
            existing = existing.getParent();
        }
        if (existing == null) {
            return path.normalize();
        }
        // 끊어진 링크는 여기서 NoSuchFileException입니다.
        Path real = existing.toRealPath();
        return real.resolve(existing.relativize(path)).normalize();
    }
}
