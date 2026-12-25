package xmminer.xmserver.rest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Supplier;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// 파일 X노드의 프로젝트 이름·FilePath·업로드 이름 검증(SPEC-20261224-rest-file-xnode REQ-2, REQ-4, REQ-10, D-6, D-10).
// 레거시 XMBXNodeFile은 클라이언트가 보낸 값을 문자열로 이어 경로를 만듭니다(makeFilePath, setProjectInfo, fileUpload).
// 허용 루트는 <minerdir>/environment.properties의 DIR<i>이고(레거시처럼 Properties.load(InputStream), 곧 ISO-8859-1로
// 읽음), 조각 규칙은 C8a ProjectNamePolicy와 같으며, 링크를 따라간 실제 경로가 루트 안이어야 합니다. 아직 없는 경로는
// 가장 깊은 기존 조상의 실제 경로로 보고, 끊어진 링크는 거절합니다. 검사는 쓰는 때 하고 파일을 만들지 않으며,
// 거절할 때 값을 싣지 않습니다.
// @cc:careful 검사와 레거시 파일 접근 사이에 링크를 바꾸는 경우(TOCTOU)는 막지 않습니다(C8a와 같음, Risks).
final class FilePathPolicy {

    static final int MIN_COUNT = 1;
    // CXMDataFileReader.readRows가 행 수만큼 미리 할당합니다(D-10).
    static final int MAX_COUNT = 10000;

    // 레거시 setProjectInfo는 프로젝트 폴더를 DIR1 아래에 둡니다(XMBXNodeFile.java:60).
    static final String PROJECT_ROOT = "DIR1";
    static final String ENV_FILE = "environment.properties";

    // 레거시가 만드는 프로젝트 하위 폴더입니다. 업로드가 이 이름을 덮지 않게 합니다(REQ-10).
    private static final Set<String> RESERVED = Set.of("meta", "data", "index");

    private FilePathPolicy() {
    }

    // DIR<i> 이름과 절대 경로입니다. 읽지 못하거나 형식이 틀리면 fail의 예외입니다.
    private static Map<String, Path> roots(Supplier<RuntimeException> fail) {
        String minerdir = System.getProperty("minerdir");
        if (minerdir == null || minerdir.isEmpty()) {
            throw fail.get();
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(Paths.get(minerdir, ENV_FILE))) {
            p.load(in);
            int n = Integer.parseInt(p.getProperty("NUMBER_OF_DIRECTORIES", "").trim());
            Map<String, Path> roots = new HashMap<>();
            for (int i = 0; i < n; i++) {
                String value = p.getProperty("DIR" + i);
                if (value != null && !value.isEmpty()) {
                    roots.put("DIR" + i, Paths.get(value).toAbsolutePath().normalize());
                }
            }
            return roots;
        } catch (IOException | IllegalArgumentException e) {
            // NumberFormatException, 잘못된 \\u 이스케이프, InvalidPathException은 IllegalArgumentException입니다.
            throw fail.get();
        }
    }

    // 프로젝트 이름을 검사하고 <DIR1>/<project>를 돌려줍니다. 거절은 InvalidNameException(400 INVALID_PATH)입니다.
    static Path checkProject(String projectName) {
        if (!ProjectNamePolicy.isSegment(projectName)) {
            throw new InvalidNameException();
        }
        Path dir1 = roots(InvalidNameException::new).get(PROJECT_ROOT);
        if (dir1 == null) {
            throw new InvalidNameException();
        }
        Path project = dir1.resolve(projectName);
        try {
            if (!ProjectNamePolicy.isInside(ProjectNamePolicy.realOf(dir1), ProjectNamePolicy.realOf(project))) {
                throw new InvalidNameException();
            }
        } catch (IOException | InvalidPathException e) {
            throw new InvalidNameException();
        }
        return project;
    }

    // path[0]이 가리키는 루트 아래 실제 경로인지 보고 검사한 경로를 돌려줍니다. 거절은 InvalidFilePathException
    // (400 INVALID_FILE_PATH)입니다.
    static Path checkFile(FilePath file) {
        if (file == null || file.path == null || file.path.length == 0) {
            throw new InvalidFilePathException();
        }
        Path root = roots(InvalidFilePathException::new).get(file.path[0]);
        if (root == null) {
            throw new InvalidFilePathException();
        }
        Path p = root;
        for (int j = 1; j < file.path.length; j++) {
            p = p.resolve(segment(file.path[j]));
        }
        p = p.resolve(segment(file.filename));
        inside(root, p);
        // 줄 미리보기와 추출은 파일 내용을 돌려주므로 DB 접속 비밀번호를 담은 메타는 고를 수 없습니다
        // (SPEC-20261225-rest-db-node REQ-7).
        try {
            if (ProjectNamePolicy.isDbMetaFile(ProjectNamePolicy.realOf(p))) {
                throw new InvalidFilePathException();
            }
        } catch (IOException e) {
            throw new InvalidFilePathException();
        }
        return p;
    }

    // 줄·행 수는 1~10000입니다. 거절은 400 BAD_REQUEST입니다(ResponseStatusException은 ApiErrorHandler가 상태로 고름).
    static void checkCount(int count) {
        if (count < MIN_COUNT || count > MAX_COUNT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    // 머리 줄·건너뛸 줄 포인터는 -1(없음, 클라이언트 XMXNodeFile.init의 기본값)부터 MAX_COUNT줄 미리보기의 마지막 줄
    // 번호까지입니다. 클라이언트 HeaderSelectPanel은 미리보기에서 고른 줄 번호만 넣습니다(감사 N1, D-10).
    static final int MIN_LINE_POINTER = -1;
    static final int MAX_LINE_POINTER = MAX_COUNT - 1;

    // 레거시 parcing은 readRows(포인터 + 1)로 선할당하고, CXMDataFileReader·ExtractRunner는 for (i <= 포인터)로 줄을
    // 건너뜁니다(Integer.MAX_VALUE면 끝나지 않음). 거절은 400 BAD_REQUEST입니다.
    static void checkLinePointer(int pointer) {
        if (pointer < MIN_LINE_POINTER || pointer > MAX_LINE_POINTER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    // 보안 리뷰 1: 레거시 readRows가 선할당하는 new String[행][열]의 칸 수 상한입니다. 행·열을 따로 10000으로 묶어도 곱은
    // 1억 칸이 되므로 곱을 묶습니다. 클라이언트 HeaderSelectPanel·HeaderSetPanel은 getRows(줄 수 + 10)만 불러
    // (미리보기 10줄이면 20행 안팎, adult.csv 15열이면 300칸) 예산보다 훨씬 작습니다.
    static final long CELL_BUDGET = 1_000_000;

    // 보안 리뷰 2: 서버가 미리 세며 읽는 한 줄의 최대 문자 수(1 MiB)입니다. 레거시 추출의 cidx는 줄당 16383바이트까지
    // 열 위치를 적으므로(ExtractRunner.makeOutputColumnIndex, SPEC-20261223-file-data-encoding Risks) 그보다 64배 긴 줄은
    // 정상 데이터가 아닙니다.
    static final int MAX_LINE_CHARS = 1 << 20;

    // 행 수 × 열 수가 칸 예산 안인지 봅니다. 1보다 작은 열 수는 레거시가 배열을 만들기 전에 409로 답하거나
    // NegativeArraySizeException으로 끝나므로 막지 않습니다. 거절은 400 BAD_REQUEST입니다.
    static void checkCells(long rows, int columns) {
        if (rows * columns > CELL_BUDGET) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }

    // 레거시로 가는 info의 수 값을 묶습니다(감사 N1, D-10). 열 수는 readRows의 new String[행][열]과 ExtractRunner의
    // new int[열][2]가 선할당하므로 MAX_COUNT까지입니다. 1보다 작은 열 수(-1은 "아직 고르지 않음")는 레거시 getRows가
    // 409 COLUMNS_NOT_SET으로 답하므로(REQ-5) 여기서 막지 않습니다. null은 레거시에 그대로 넘깁니다.
    static void checkInfo(XMXNodeFileInfo info) {
        if (info == null) {
            return;
        }
        if (info.numberOfColumns > MAX_COUNT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        checkLinePointer(info.columnNameLinePointer);
        checkLinePointer(info.ignoreLinePointer);
    }

    // 업로드 대상 <DIR1>/<project>/<name>입니다. 이름은 한 조각이고 meta·data·index가 아니며, 실제 경로가 프로젝트
    // 폴더 안이고 폴더가 아니어야 합니다. 이름 거절은 InvalidFilePathException, 프로젝트 거절은 InvalidNameException입니다.
    static Path uploadTarget(String projectName, String name) {
        Path project = checkProject(projectName);
        String n = segment(name);
        if (RESERVED.contains(n.toLowerCase(Locale.ROOT))) {
            throw new InvalidFilePathException();
        }
        Path target = project.resolve(n);
        inside(project, target);
        if (Files.isDirectory(target)) {
            throw new InvalidFilePathException();
        }
        return target;
    }

    private static String segment(String name) {
        if (!ProjectNamePolicy.isSegment(name)) {
            throw new InvalidFilePathException();
        }
        return name;
    }

    private static void inside(Path root, Path path) {
        try {
            if (!ProjectNamePolicy.isInside(ProjectNamePolicy.realOf(root), ProjectNamePolicy.realOf(path))) {
                throw new InvalidFilePathException();
            }
        } catch (IOException | InvalidPathException e) {
            throw new InvalidFilePathException();
        }
    }
}
