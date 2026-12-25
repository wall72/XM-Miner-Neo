package xmminer.xmclient.rest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

import xmminer.xmclient.XMAppHome;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.Keeper;

// 테스트 전용 임시 앱 홈(SPEC-20261223-rest-table-vnode AC-5). 실제 앱 홈(~/.xmminer)을 쓰지 않습니다.
// 저장소의 lib 메타와 샘플 CSV(xm.libmeta.dir, xm.samples.dir)를 넣고 minerdir를 이 폴더로 바꾼 뒤, close가 되돌립니다.
// 추출은 C3 특성화 테스트(XmTestProject)처럼 파일 X노드를 같은 프로세스에서 부릅니다.
final class TestHome implements AutoCloseable {

    private final Path home;
    private final String previousMinerdir;

    TestHome(Path dir) {
        this.home = dir.toAbsolutePath();
        Path samples = requiredDir("xm.samples.dir");
        Path libmeta = requiredDir("xm.libmeta.dir");
        try {
            Path libTarget = Files.createDirectories(home.resolve(XMAppHome.LIBMETA_DIR));
            for (String name : XMAppHome.LIBMETA_FILES) {
                Files.copy(libmeta.resolve(name), libTarget.resolve(name));
            }
            XMAppHome.prepare(home);
            try (var files = Files.list(samples)) {
                for (Path f : (Iterable<Path>) files::iterator) {
                    if (Files.isRegularFile(f)) {
                        Files.copy(f, home.resolve(XMAppHome.FILES_DIR).resolve(f.getFileName()));
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        previousMinerdir = System.getProperty(XMAppHome.PROPERTY);
        System.setProperty(XMAppHome.PROPERTY, home.toString());
    }

    private static Path requiredDir(String property) {
        String value = System.getProperty(property);
        if (value == null || value.isEmpty() || !Files.isDirectory(Paths.get(value))) {
            throw new IllegalStateException("system property " + property + " must name a folder (tasks.test)");
        }
        return Paths.get(value);
    }

    // 레거시 코드가 projectPath로 쓰는 <minerdir>/xmminer/user/입니다.
    String userPath() {
        return home + "/" + XMAppHome.USER_DIR + "/";
    }

    Path projectDir(String project) {
        return home.resolve(XMAppHome.USER_DIR).resolve(project);
    }

    // 샘플 CSV(헤더 있음)를 project의 arc1로 추출하고 행 수를 돌려줍니다. 없는 열 형식은 STRING입니다.
    long extract(String project, String sample, Map<String, String> types) {
        return extract(project, sample, types, "yyyy-MM-dd");
    }

    // 날짜 열 형식이 다른 샘플(sequence.csv 등)은 datePattern을 줍니다.
    long extract(String project, String sample, Map<String, String> types, String datePattern) {
        XMBXNodeFile node = new XMBXNodeFile();
        node.setProjectInfo(new FilePath(new String[] {"DIR1"}, project));
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {"DIR0"}, sample);
        info.hdrdata = new FilePath(new String[] {"DIR0"}, "");
        info.nullvalue = "";
        info.datePattern = datePattern;
        info.ignoreLinePointer = 0;
        info.columnNameLinePointer = 0;
        node.setAllInfo(info);
        node.parcing(",", 0, 0);
        XMXNodeFileInfo parsed = node.getAllInfo();
        for (ColumnInfoType c : parsed.columnInfo) {
            String t = types.get(c.name);
            if (t != null) {
                c.type = t;
            }
        }
        parsed.enumList = new EnumerationType[0];
        node.keeper = new Keeper();
        node.createMetafile(1);
        node.extract(1);
        try {
            for (String line : Files.readAllLines(projectDir(project).resolve("meta/arc1.meta"),
                    StandardCharsets.UTF_8)) {
                if (line.startsWith("[NUMBER_OF_ROWS]")) {
                    return Long.parseLong(line.substring("[NUMBER_OF_ROWS]".length()));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return 0;
    }

    @Override
    public void close() {
        if (previousMinerdir == null) {
            System.clearProperty(XMAppHome.PROPERTY);
        } else {
            System.setProperty(XMAppHome.PROPERTY, previousMinerdir);
        }
    }
}
