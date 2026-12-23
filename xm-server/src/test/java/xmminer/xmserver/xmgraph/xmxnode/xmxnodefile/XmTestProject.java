package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.Keeper;

/**
 * 특성화 테스트용 임시 프로젝트 픽스처(SPEC-20261222-server-characterization REQ-3, REQ-4).
 *
 * <p>노드 객체가 필드 초기화 때 {@code minerdir}를 읽으므로, 이 객체를 만든 뒤에 노드를 만들어야 합니다.
 * {@link #close()}가 원래 값을 되돌립니다. 파일 X노드의 package-private 필드를 쓰려고 이 패키지에 둡니다.
 * {@code setProjectInfo}는 부르지 않고 그 안의 단계({@code dir_init}, 필드 설정)를 직접 밟습니다. env 읽기는 XMBXNodeFileProjectInfoTest가 봅니다.
 */
public final class XmTestProject implements AutoCloseable {

    public static final String DIR_SOURCE = "DIR0";

    private final Path root;
    private final String project;
    private final String previousMinerdir;

    public XmTestProject(Path tempDir, String project) {
        this.root = tempDir.toAbsolutePath();
        this.project = project;
        Path samples = requiredDir("xm.samples.dir");
        Path libmeta = requiredDir("xm.libmeta.dir");
        try {
            Files.createDirectories(projectDir().resolve("meta"));
            Files.createDirectories(projectDir().resolve("data"));
            Files.createDirectories(projectDir().resolve("index"));
            Path libTarget = Files.createDirectories(root.resolve("xmminer/xmlib/xmlibmeta"));
            Files.copy(libmeta.resolve("datatype.meta"), libTarget.resolve("datatype.meta"));
            Files.copy(libmeta.resolve("function.meta"), libTarget.resolve("function.meta"));
            Path srcTarget = Files.createDirectories(sourceDir());
            try (var files = Files.list(samples)) {
                for (Path f : (Iterable<Path>) files::iterator) {
                    if (Files.isRegularFile(f)) {
                        Files.copy(f, srcTarget.resolve(f.getFileName()));
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("임시 프로젝트를 준비하지 못했습니다: " + root, e);
        }
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", root.toString());
    }

    private static Path requiredDir(String property) {
        String value = System.getProperty(property);
        if (value == null || value.isEmpty()) {
            throw new IllegalStateException("시스템 속성 " + property + "가 없습니다(빌드의 tasks.test 설정).");
        }
        Path dir = Paths.get(value);
        if (!Files.isDirectory(dir)) {
            throw new IllegalStateException(property + "=" + value + " 폴더가 없습니다.");
        }
        return dir;
    }

    public Path root() {
        return root;
    }

    public String name() {
        return project;
    }

    /** {@code minerdir/xmminer/user/}: 레거시 코드가 projectPath로 쓰는 값입니다. */
    public Path userDir() {
        return root.resolve("xmminer/user");
    }

    public Path projectDir() {
        return userDir().resolve(project);
    }

    public Path sourceDir() {
        return root.resolve("src");
    }

    public Path meta(String arc) {
        return projectDir().resolve("meta").resolve(arc + ".meta");
    }

    public Path data(String arc) {
        return projectDir().resolve("data").resolve(arc + ".data");
    }

    public Path index(String file) {
        return projectDir().resolve("index").resolve(file);
    }

    /**
     * 파일 X노드로 샘플 CSV를 {@code arc<arcId>}로 추출합니다.
     *
     * @param sample      {@code xmfiles/} 아래 파일 이름
     * @param types       열 이름(헤더가 없으면 {@code CName_i})별 형식, 없는 열은 STRING
     * @param header      첫 줄이 열 이름이면 true
     * @param datePattern DATE 열의 SimpleDateFormat 패턴
     * @return 추출한 행 수(0이면 실패)
     */
    public long extractCsv(String sample, int arcId, Map<String, String> types, boolean header, String datePattern) {
        writeEnvironment();
        XMBXNodeFile node = new XMBXNodeFile();
        node._workfilepath = projectDir().toString() + "/";
        node._projectname = project;
        node.dir_init(root.resolve("environment.properties").toString());

        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {DIR_SOURCE}, sample);
        info.hdrdata = new FilePath(new String[] {DIR_SOURCE}, "");
        info.nullvalue = "";
        info.datePattern = datePattern;
        info.ignoreLinePointer = header ? 0 : -1;
        info.columnNameLinePointer = header ? 0 : -1;
        node.setAllInfo(info);
        node.parcing(",", header ? 0 : -1, header ? 0 : -1);

        XMXNodeFileInfo parsed = node.getAllInfo();
        for (ColumnInfoType c : parsed.columnInfo) {
            String t = types.get(c.name);
            if (t != null) {
                c.type = t;
            }
        }
        parsed.enumList = new EnumerationType[0];
        node.keeper = new Keeper();
        node.createMetafile(arcId);
        node.extract(arcId);
        return Long.parseLong(readMetaValue(meta("arc" + arcId), "NUMBER_OF_ROWS"));
    }

    private void writeEnvironment() {
        Path env = root.resolve("environment.properties");
        try (Writer w = Files.newBufferedWriter(env, StandardCharsets.ISO_8859_1)) {
            w.write("DIRECTORY_DELIMITER=/\n");
            w.write("NUMBER_OF_DIRECTORIES=2\n");
            w.write("DIR0=" + sourceDir() + "\n");
            w.write("DIR1=" + userDir() + "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** {@code [KEY]value} 형식 메타 파일에서 값 하나를 읽습니다. 없으면 null입니다. */
    public static String readMetaValue(Path metaFile, String key) {
        try {
            for (String line : Files.readAllLines(metaFile, StandardCharsets.UTF_8)) {
                if (line.startsWith("[" + key + "]")) {
                    return line.substring(key.length() + 2);
                }
            }
            return null;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Map<String, String> types(String... nameTypePairs) {
        java.util.LinkedHashMap<String, String> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i + 1 < nameTypePairs.length; i += 2) {
            m.put(nameTypePairs[i], nameTypePairs[i + 1]);
        }
        return m;
    }

    @Override
    public void close() {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }
}
