package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.Keeper;

// SPEC-20261225-file-node-row-count AC-1, AC-2 (REQ-1, REQ-2, REQ-3)
// createMetafile이 적는 임시 행 수는 같은 설정으로 끝까지 추출한 행 수와 같습니다.
class FileNodeTempRowCountTest {

    @TempDir
    Path tmp;

    private XmTestProject project;

    @BeforeEach
    void open() {
        project = new XmTestProject(tmp, "prj");
    }

    @AfterEach
    void close() {
        project.close();
    }

    private XMBXNodeFile node(String body, boolean header, int ignore, Map<String, String> types) throws IOException {
        Files.writeString(project.sourceDir().resolve("t.csv"), body, StandardCharsets.UTF_8);
        Path env = tmp.resolve("environment.properties");
        Files.writeString(env, "DIRECTORY_DELIMITER=/\nNUMBER_OF_DIRECTORIES=2\nDIR0=" + project.sourceDir()
                + "\nDIR1=" + project.userDir() + "\n");
        XMBXNodeFile n = new XMBXNodeFile();
        n._workfilepath = project.projectDir() + "/";
        n._projectname = project.name();
        n.dir_init(env.toString());
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "t.csv");
        info.hdrdata = new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "");
        info.nullvalue = "";
        info.datePattern = "yyyy-MM-dd";
        info.ignoreLinePointer = ignore;
        info.columnNameLinePointer = header ? ignore : -1;
        n.setAllInfo(info);
        n.parcing(",", info.columnNameLinePointer, ignore);
        for (ColumnInfoType c : n.getAllInfo().columnInfo) {
            String t = types.get(c.name);
            if (t != null) {
                c.type = t;
            }
        }
        n.getAllInfo().enumList = new EnumerationType[0];
        n.keeper = new Keeper();
        return n;
    }

    private long rows() {
        return Long.parseLong(XmTestProject.readMetaValue(project.meta("arc1"), "NUMBER_OF_ROWS"));
    }

    // 임시 값과 추출 행 수가 모두 expected여야 합니다.
    private void assertSameAsExtraction(long expected, XMBXNodeFile n) throws IOException {
        Files.deleteIfExists(project.meta("arc1"));
        n.createMetafile(1);
        long temporary = rows();
        n.extract(1);
        assertEquals(expected, rows(), "extracted rows");
        assertEquals(rows(), temporary, "temporary rows");
    }

    private static final Map<String, String> INTS = Map.of("a", "INTEGER", "b", "INTEGER");

    @Test
    void headerLineIsNotCounted() throws IOException {
        assertSameAsExtraction(3, node("a,b\n1,2\n3,4\n5,6\n", true, 0, Map.of()));
        assertSameAsExtraction(3, node("a,b\n1,2\n3,4\n5,6", true, 0, Map.of()));
    }

    @Test
    void lastLineWithoutNewlineIsCounted() throws IOException {
        assertSameAsExtraction(3, node("1,2\n3,4\n5,6\n", false, -1, Map.of()));
        assertSameAsExtraction(3, node("1,2\n3,4\n5,6", false, -1, Map.of()));
    }

    @Test
    void skippedLinesAreNotCounted() throws IOException {
        // 설명 줄의 열 수가 다르면 열 수 계산이 달라지므로(SPEC Non-goals) 같은 열 수를 둡니다.
        assertSameAsExtraction(2, node("title,x\nmemo,x\na,b\n1,2\n3,4\n", true, 2, Map.of()));
    }

    @Test
    void errorAndBlankLinesAreNotCounted() throws IOException {
        // 열 부족, 열 초과, 앞 열 형식 오류, 끝 열 형식 오류, 빈 줄입니다.
        assertSameAsExtraction(2,
                node("a,b\n1,2\nbroken\n1,2,3\nx,2\n1,y\n\n3,4\n", true, 0, INTS));
        assertSameAsExtraction(0, node("a,b\n", true, 0, INTS));
    }

    @Test
    void dateColumnIsCheckedWithTheNodePattern() throws IOException {
        assertSameAsExtraction(2,
                node("a,b\n1,2020-01-02\n2,nope\n3,2020-03-04\n", true, 0, Map.of("b", "DATE")));
    }

    @Test
    void filteredEnumerationRejectsTheSameLines() throws IOException {
        XMBXNodeFile n = node("a,b\n1,x\n2,y\n3,x\n", true, 0, Map.of("b", "ENUMERATION"));
        EnumerationType only = new EnumerationType();
        only.key = "b";
        only.values = new String[] {"x"};
        n.getAllInfo().enumList = new EnumerationType[] {only};
        assertSameAsExtraction(2, n);
    }

    // SPEC-20261225-file-node-row-count AC-1 (REQ-2)
    @Test
    void unreadableSourceIsZero() throws IOException {
        XMBXNodeFile missing = node("a,b\n1,2\n", true, 0, Map.of());
        missing.getAllInfo().srcdata = new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "none.csv");
        missing.createMetafile(1);
        assertEquals(0, rows());

        Files.createDirectory(project.sourceDir().resolve("folder.csv"));
        XMBXNodeFile folder = node("a,b\n1,2\n", true, 0, Map.of());
        folder.getAllInfo().srcdata = new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "folder.csv");
        folder.createMetafile(1);
        assertEquals(0, rows());
    }

    // 아래 세 테스트: SPEC-20261230-file-extractor-fixes AC-2 (REQ-1, REQ-2, REQ-3)
    private static String[] names(XMBXNodeFile n) {
        return Stream.of(n.getAllInfo().columnInfo).map(c -> c.name).toArray(String[]::new);
    }

    private String data() throws IOException {
        return Files.readString(project.data("arc1"), StandardCharsets.UTF_8);
    }

    private String errors() throws IOException {
        return Files.readString(project.index("arc1.err"), StandardCharsets.UTF_8);
    }

    @Test
    void quotedFieldsAreNamedCountedAndExtractedWithoutQuotes() throws IOException {
        XMBXNodeFile n = node("\"name\",\"n,m\",\"\"\n\"a,b\",\"1\",\"\"\n\"c \"\"d\"\"\",2,x\n\"e,f\",z,y\n", true,
                0, Map.of("n,m", "INTEGER"));
        assertArrayEquals(new String[] {"name", "n,m", "CName_2"}, names(n));
        assertSameAsExtraction(2, n);
        assertEquals("a,b1c \"d\"2x", data());
        // 행마다 열 끝 위치를 2바이트씩 적습니다: (3, 4, 4), (5, 6, 7)
        assertArrayEquals(new byte[] {3, 0, 4, 0, 4, 0, 5, 0, 6, 0, 7, 0},
                Files.readAllBytes(project.index("arc1.cidx")));
        assertTrue(errors().contains("\"e,f\",z,y"), "오류 줄은 원본 그대로: " + errors());
    }

    @Test
    void quotedNullSignIsNull() throws IOException {
        XMBXNodeFile n = node("a,b\n\"?\",\"??\"\n", true, 0, Map.of("a", "INTEGER"));
        n.getAllInfo().nullvalue = "?";
        assertSameAsExtraction(1, n);
        assertEquals("??", data());
    }

    // 여러 글자 구분자의 앞부분으로 끝나는 줄도 다른 줄의 추출을 막지 않습니다.
    @Test
    void partOfAMultiCharacterDelimiterIsPartOfTheValue() throws IOException {
        XMBXNodeFile n = node("a,b\n1||2\n3||4|\n", true, 0, Map.of());
        n.parcing("||", -1, 0);
        assertSameAsExtraction(2, n);
        assertEquals("1234|", data());
    }

    // 헤더 파일의 감싼 "도 벗깁니다(컬럼명, Enumeration 값).
    @Test
    void headerFileNamesAndEnumerationValuesAreUnquoted() throws IOException {
        XMBXNodeFile n = node("\"a\",\"b\"\n1,\"x\"\n2,\"q\"\n", true, 0, Map.of());
        Files.writeString(project.sourceDir().resolve("t.hdr"), "[NUMBER_OF_COLUMNS]2\n[COLUMN_LIST]\"a\"^\"b\"\n"
                + "[\"a\"]INTEGER^INFINITE^DISCRETE^CARDINAL^not_sorted^not_filtered\n"
                + "[\"b\"]STRING^FINITE^DISCRETE^NOMINAL^not_sorted^filtered\n"
                + "[\"b\"_FILTERING_VALUE]\"x\"^\"y\"\n[COLUMN_DELIMITER],\n", StandardCharsets.UTF_8);
        n.parcingHeaderFile(new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "t.hdr"));
        n.getAllInfo().ignoreLinePointer = 0;
        assertArrayEquals(new String[] {"a", "b"}, names(n));
        assertEquals("b", n.getAllInfo().enumList[0].key);
        assertArrayEquals(new String[] {"x", "y"}, n.getAllInfo().enumList[0].values);
        assertSameAsExtraction(1, n);
        assertEquals("1x", data());
    }

    private Map<String, String> artifacts() throws IOException {
        Map<String, String> all = new LinkedHashMap<>();
        for (String dir : List.of("data", "index")) {
            try (Stream<Path> files = Files.list(project.projectDir().resolve(dir))) {
                for (Path f : files.sorted().toList()) {
                    all.put(dir + "/" + f.getFileName(), java.util.HexFormat.of().formatHex(Files.readAllBytes(f)));
                }
            }
        }
        return all;
    }

    // SPEC-20261225-file-node-row-count AC-2 (REQ-3)
    @Test
    void countingLeavesTheArtifactsAlone() throws IOException {
        String body = "a,b\n1,x\nbroken\n3,y\n";
        Map<String, String> types = Map.of("a", "INTEGER", "b", "ENUMERATION");
        // 세지 않고 추출한 결과가 기준입니다.
        node(body, true, 0, types).extract(1);
        Map<String, String> without = artifacts();
        List<String> meta = TableDump.sorted(TableDump.readLines(project.meta("arc1")));
        Files.delete(project.meta("arc1"));

        XMBXNodeFile n = node(body, true, 0, types);
        n.createMetafile(1);
        assertEquals(without, artifacts(), "counting must not write data/ or index/");
        n.extract(1);
        assertEquals(without, artifacts(), "extraction after counting");
        assertEquals(meta, TableDump.sorted(TableDump.readLines(project.meta("arc1"))));
    }
}
