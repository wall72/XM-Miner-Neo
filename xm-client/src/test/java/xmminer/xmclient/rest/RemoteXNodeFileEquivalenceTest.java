package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMText;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.DirectoryType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FaultDataException;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.Keeper;

// SPEC-20261224-rest-file-xnode AC-5 (REQ-5, REQ-11, REQ-12)
// 파일 X노드 C3 시나리오(FileXNodeCharacterizationTest의 샘플 4개)를 같은 프로세스 안 레거시 객체(prjA)와 REST 프록시
// (prjB)로 각각 돌려 반환 값·미리보기 줄·FaultDataException 덤프와 쓴 파일(meta/arc1.meta, data/arc1.data,
// index/arc1.*)을 비교합니다. 프록시는 setAllInfo로 받은 객체를 서버와 공유하는 것처럼 다룹니다(D-1).
class RemoteXNodeFileEquivalenceTest {

    @BeforeAll
    static void start() {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    @AfterAll
    static void stop() {
        XmRemote.shutdown();
    }

    // 두 클래스는 메서드 이름과 시그니처가 같으므로 이름과 인자 수로 부릅니다(테스트 전용).
    private static Object call(Object target, String name, Object... args) throws FaultDataException {
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                try {
                    return m.invoke(target, args);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                } catch (InvocationTargetException e) {
                    if (e.getCause() instanceof FaultDataException f) {
                        throw f;
                    }
                    throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
                }
            }
        }
        throw new IllegalArgumentException("no method " + name + "/" + args.length);
    }

    private interface Call {
        Object run() throws FaultDataException;
    }

    // FaultDataException의 getMessage()와 message를 함께 적습니다.
    private static String fault(Call c) {
        try {
            return "no exception " + show(c.run());
        } catch (FaultDataException e) {
            return "FaultDataException getMessage=" + e.getMessage() + " message=" + e.message;
        }
    }

    private static String show(Object value) {
        return value instanceof Object[] array ? Arrays.deepToString(array) : String.valueOf(value);
    }

    // 클라이언트 XMXNodeFile.init과 같은 기본값에 원본 파일만 정한 info입니다.
    static XMXNodeFileInfo newInfo(String sample) {
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        String[] s = {""};
        info.srcdata = new FilePath(new String[] {"DIR0"}, sample);
        info.ignoreLinePointer = -1;
        info.columnNameLinePointer = -1;
        info.hdrdata = new FilePath(s, "");
        info.delimiter = ",";
        info.nullvalue = "";
        info.datePattern = "yyyy-MM-dd";
        info.numberOfColumns = -1;
        info.columnInfo = new ColumnInfoType[] {new ColumnInfoType("", "STRING", false)};
        info.enumList = new EnumerationType[] {new EnumerationType("", s)};
        return info;
    }

    // 추출: 같은 프로세스 안에서는 서버 작업 스레드와 같은 단계(새 Keeper, extract, setState(false))를 밟고,
    // 프록시는 PerformRunning(202) 뒤 진행률이 100이 될 때까지 기다립니다(실행 중에는 94까지만 나옴, D-4).
    private static String extract(Object node) throws Exception {
        if (node instanceof XMBXNodeFile local) {
            local.keeper = new Keeper();
            local.extract(1);
            local.keeper.setState(false);
            return "rate " + local.getProcessedRate();
        }
        RemoteXNodeFile remote = (RemoteXNodeFile) node;
        remote.PerformRunning(1);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        int rate = remote.getProcessedRate();
        while (rate < 100 && System.nanoTime() < deadline) {
            assertTrue(rate <= 94, "rate while running: " + rate);
            Thread.sleep(20);
            rate = remote.getProcessedRate();
        }
        return "rate " + rate;
    }

    private static List<String> scenario(Object node, String userPath, String project, String sample, boolean header,
            Map<String, String> types, String datePattern) throws Exception {
        List<String> d = new ArrayList<>();
        call(node, "setProjectInfo", new FilePath(new String[] {userPath}, project));
        d.add("info before setAllInfo " + call(node, "getAllInfo"));
        XMXNodeFileInfo info = newInfo(sample);
        call(node, "setAllInfo", info);
        d.add("rows before columns " + fault(() -> call(node, "getRows", info.srcdata, 5)));
        d.add("next before lines " + fault(() -> call(node, "getDefaultNextLines")));
        d.add("previous before lines " + fault(() -> call(node, "getDefaultPreviousLines")));
        d.add("lines " + show(call(node, "getLines", info.srcdata, 10)));
        d.add("next " + show(call(node, "getDefaultNextLines")));
        d.add("next " + show(call(node, "getDefaultNextLines")));
        d.add("previous " + show(call(node, "getDefaultPreviousLines")));
        d.add("patterns " + show(call(node, "getAvailablePatterns")));

        int line = header ? 0 : -1;
        call(node, "parcing", ",", line, line);
        XMXNodeFileInfo parsed = (XMXNodeFileInfo) call(node, "getAllInfo");
        assertNotNull(parsed, project + " getAllInfo after parcing");
        d.add("getAllInfo is the setAllInfo object " + (parsed == info));
        d.add("parsed " + parsed);
        // 대화상자처럼 받은 객체를 직접 고칩니다. setAllInfo를 다시 부르지 않아도 서버가 그 값을 씁니다(D-1).
        for (ColumnInfoType c : parsed.columnInfo) {
            String t = types.get(c.name);
            if (t != null) {
                c.type = t;
            }
        }
        parsed.datePattern = datePattern;
        parsed.enumList = new EnumerationType[0];
        d.add("rows " + show(call(node, "getRows", parsed.srcdata, 15)));
        call(node, "createMetafile", 1);
        d.add(extract(node));
        XMXNodeFileInfo after = (XMXNodeFileInfo) call(node, "getAllInfo");
        d.add("after extract same object " + (after == info) + " " + after);
        return d;
    }

    private static void assertSameFiles(Path a, Path b) throws IOException {
        List<String> names = List.of("meta/arc1.meta", "data/arc1.data", "index/arc1.cidx", "index/arc1.ridx",
                "index/arc1.nidx", "index/arc1.err");
        for (String name : names) {
            Path fa = a.resolve(name);
            Path fb = b.resolve(name);
            assertTrue(Files.isRegularFile(fa), "in-process " + name);
            assertTrue(Files.isRegularFile(fb), "REST " + name);
            assertEquals(-1L, Files.mismatch(fa, fb), name + " bytes (cmp)");
        }
    }

    private static void sample(Path dir, String sample, boolean header, Map<String, String> types, String pattern)
            throws Exception {
        try (TestHome home = new TestHome(dir)) {
            List<String> local = scenario(new XMBXNodeFile(), home.userPath(), "prjA", sample, header, types, pattern);
            List<String> remote = scenario(new RemoteXNodeFile(), home.userPath(), "prjB", sample, header, types,
                    pattern);
            assertTrue(local.contains("getAllInfo is the setAllInfo object true"), local.toString());
            // 미리보기 순서 안내만 레거시의 한글 대신 선택 언어(여기서는 영문)입니다(SPEC-20261231-ui-language-server D-4).
            List<String> expected = local.stream()
                    .map(l -> l.replace("작동 순서를 제대로 따라 주세요.", XMText.get("file.previewNotStarted")))
                    .toList();
            assertEquals(expected, remote);
            assertSameFiles(home.projectDir("prjA"), home.projectDir("prjB"));
        }
    }

    @Test
    void integerColumns(@TempDir Path dir) throws Exception {
        sample(dir, "regresssion.csv", true, Map.of("x", "INTEGER", "y", "INTEGER"), "yyyy-MM-dd");
    }

    @Test
    void dateColumn(@TempDir Path dir) throws Exception {
        sample(dir, "log.csv", true, Map.of("data", "DATE"), "yyyy-MM-dd HH:mm");
    }

    @Test
    void mixedTypesWithEnumeration(@TempDir Path dir) throws Exception {
        sample(dir, "cosmetic.csv", true, Map.of("ID", "INTEGER", "age", "INTEGER", "visit", "FLOAT",
                "rank", "ENUMERATION"), "yyyy-MM-dd");
    }

    @Test
    void fileWithoutHeader(@TempDir Path dir) throws Exception {
        sample(dir, "nn_data_adult.csv", false, Map.of("CName_0", "INTEGER", "CName_2", "INTEGER"), "yyyy-MM-dd");
    }

    // REQ-5: 프록시의 FaultDataException은 같은 프로세스 안 예외와 getMessage()·message가 같습니다.
    @Test
    void faultDataExceptionsMatchTheLegacyConstructors(@TempDir Path dir) throws Exception {
        try (TestHome home = new TestHome(dir)) {
            RemoteXNodeFile remote = new RemoteXNodeFile();
            remote.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prjB"));
            remote.setAllInfo(newInfo("cosmetic.csv"));
            FaultDataException rows = expectFault(() -> remote.getRows(newInfo("cosmetic.csv").srcdata, 5));
            assertEquals("Select a delimiter or a header file first.", rows.getMessage());
            assertEquals("Select a delimiter or a header file first.", rows.message);
            FaultDataException next = expectFault(remote::getDefaultNextLines);
            assertNull(next.getMessage());
            assertEquals("Follow the steps in order.", next.message);
            FaultDataException previous = expectFault(remote::getDefaultPreviousLines);
            assertNull(previous.getMessage());
            assertEquals("Follow the steps in order.", previous.message);
            // SPEC-20261231-ui-language-server AC-3 (REQ-6): 한글 모드의 문구는 레거시 문구입니다.
            XMText.setLanguage(1);
            try {
                assertEquals("작동 순서를 제대로 따라 주세요.", expectFault(remote::getDefaultNextLines).message);
                assertEquals("작동 순서를 제대로 따라 주세요.", expectFault(remote::getDefaultPreviousLines).message);
            } finally {
                XMText.setLanguage(0);
            }
        }
    }

    private static FaultDataException expectFault(Call c) {
        try {
            c.run();
        } catch (FaultDataException e) {
            return e;
        }
        throw new AssertionError("FaultDataException expected");
    }

    // D-1: getAllInfo는 setAllInfo로 준 객체를 돌려주고, 대화상자가 직접 고친 값(nullvalue)은 서버 값에 덮이지 않으며
    // 다음에 info를 읽는 호출(createMetafile)이 그 값을 씁니다.
    @Test
    void directlyEditedInfoStaysAndReachesTheServer(@TempDir Path dir) throws Exception {
        try (TestHome home = new TestHome(dir)) {
            List<String> dumps = new ArrayList<>();
            for (Object node : new Object[] {new XMBXNodeFile(), new RemoteXNodeFile()}) {
                String project = node instanceof XMBXNodeFile ? "prjA" : "prjB";
                call(node, "setProjectInfo", new FilePath(new String[] {home.userPath()}, project));
                XMXNodeFileInfo info = newInfo("cosmetic.csv");
                call(node, "setAllInfo", info);
                call(node, "parcing", ",", 0, 0);
                info.nullvalue = "?";
                XMXNodeFileInfo got = (XMXNodeFileInfo) call(node, "getAllInfo");
                assertSame(info, got, "getAllInfo object");
                assertEquals("?", got.nullvalue, "directly edited nullvalue");
                call(node, "createMetafile", 1);
                dumps.add(Files.readString(home.projectDir(project).resolve("meta/arc1.meta")));
            }
            assertTrue(dumps.get(0).contains("[NULL_VALUE]?"), dumps.get(0));
            assertEquals(dumps.get(0), dumps.get(1));
        }
    }

    // 서버 폴더 트리와 날짜 형식 목록도 같은 프로세스 안 값과 같습니다(날짜 칸은 분 단위라 비교에서 뺍니다).
    @Test
    void directoryInfoMatchesInProcess(@TempDir Path dir) throws Exception {
        try (TestHome home = new TestHome(dir)) {
            XMBXNodeFile local = new XMBXNodeFile();
            local.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prjA"));
            RemoteXNodeFile remote = new RemoteXNodeFile();
            remote.setProjectInfo(new FilePath(new String[] {home.userPath()}, "prjB"));
            assertEquals(dump(local.getDirectoryInfo()), dump(remote.getDirectoryInfo()));
            assertEquals(Arrays.asList(local.getAvailablePatterns()), Arrays.asList(remote.getAvailablePatterns()));
        }
    }

    private static List<String> dump(DirectoryType[] ds) {
        assertNotNull(ds, "directory info");
        List<String> out = new ArrayList<>();
        for (DirectoryType d : ds) {
            out.add(d.nodeName + "|" + d.nodeType + "|" + d.nodeSize + "|"
                    + (d.childnodeNames == null ? "null" : String.join(",", d.childnodeNames)));
        }
        assertTrue(out.size() > 3, out.toString());
        return out;
    }
}
