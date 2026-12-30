package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261230-file-extractor-fixes AC-5 (REQ-7, REQ-8)
// 헤더 파일 읽기는 성공했을 때만 노드 설정에 반영하고, 읽기만 하는 호출은 노드를 바꾸지 않습니다.
class FileNodeHeaderFileTest {

    private static final String HEADER = "[NUMBER_OF_COLUMNS]2\n[COLUMN_LIST]id^kind\n"
            + "[id]INTEGER^INFINITE^DISCRETE^CARDINAL^not_sorted^not_filtered\n"
            + "[kind]STRING^FINITE^DISCRETE^NOMINAL^not_sorted^filtered\n"
            + "[kind_FILTERING_VALUE]x^y\n";

    @TempDir
    Path tmp;

    private XmTestProject project;
    private XMBXNodeFile node;

    @BeforeEach
    void open() throws IOException {
        project = new XmTestProject(tmp, "prj");
        Files.writeString(project.sourceDir().resolve("t.csv"), "a,b,c\n1,2,3\n", StandardCharsets.UTF_8);
        Path env = tmp.resolve("environment.properties");
        Files.writeString(env, "DIRECTORY_DELIMITER=/\nNUMBER_OF_DIRECTORIES=2\nDIR0=" + project.sourceDir()
                + "\nDIR1=" + project.userDir() + "\n");
        node = new XMBXNodeFile();
        node.dir_init(env.toString());
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = file("t.csv");
        info.hdrdata = file("");
        info.nullvalue = "?";
        info.datePattern = "yyyy-MM-dd";
        node.setAllInfo(info);
        node.parcing(",", 0, 0);
    }

    @AfterEach
    void close() {
        project.close();
    }

    private static FilePath file(String name) {
        return new FilePath(new String[] {XmTestProject.DIR_SOURCE}, name);
    }

    private FilePath header(String name, String body) throws IOException {
        Files.writeString(project.sourceDir().resolve(name), body, StandardCharsets.UTF_8);
        return file(name);
    }

    private static String[] names(XMXNodeFileInfo info) {
        return Stream.of(info.columnInfo).map(c -> c.name).toArray(String[]::new);
    }

    private void assertNodeUnchanged() {
        XMXNodeFileInfo info = node.getAllInfo();
        assertArrayEquals(new String[] {"a", "b", "c"}, names(info));
        assertEquals(3, info.numberOfColumns);
        assertEquals(",", info.delimiter);
        assertEquals("", info.hdrdata.filename);
        assertEquals(0, info.columnNameLinePointer);
        assertEquals(0, info.ignoreLinePointer);
    }

    @Test
    void readReturnsTheHeaderAndLeavesTheNodeAlone() throws IOException {
        XMXNodeFileInfo read = node.readHeaderFile(header("t.hdr", HEADER + "[COLUMN_DELIMITER];\n"));

        assertNotNull(read);
        assertArrayEquals(new String[] {"id", "kind"}, names(read));
        assertEquals("ENUMERATION", read.columnInfo[1].type);
        assertArrayEquals(new String[] {"x", "y"}, read.enumList[0].values);
        assertEquals(";", read.delimiter);
        assertNodeUnchanged();
    }

    @Test
    void readOfABadHeaderIsNull() throws IOException {
        assertNull(node.readHeaderFile(file("none.hdr")));
        assertNull(node.readHeaderFile(header("text.hdr", "just text\n")));
        assertNull(node.readHeaderFile(header("short.hdr", "[NUMBER_OF_COLUMNS]3\n[COLUMN_LIST]id^kind\n")));
        assertNull(node.readHeaderFile(new FilePath(new String[] {"DIR9"}, "t.hdr")));
        assertNodeUnchanged();
    }

    // 컬럼 columns개가 모두 적힌 헤더 파일입니다.
    private FilePath wideHeader(String name, int columns) throws IOException {
        StringBuilder list = new StringBuilder("c0");
        StringBuilder types = new StringBuilder("[c0]INTEGER\n");
        for (int i = 1; i < columns; i++) {
            list.append("^c").append(i);
            types.append("[c").append(i).append("]INTEGER\n");
        }
        return header(name, "[NUMBER_OF_COLUMNS]" + columns + "\n[COLUMN_LIST]" + list + "\n" + types);
    }

    // 컬럼 수는 배열을 만들기 전에 COLUMN_LIST 길이와 상한(10000)에 맞춥니다.
    @Test
    void theColumnCountIsBoundedBeforeAllocation() throws IOException {
        assertNull(node.readHeaderFile(header("negative.hdr", "[NUMBER_OF_COLUMNS]-1\n[COLUMN_LIST]a\n")));
        assertNull(node.readHeaderFile(wideHeader("over.hdr", 10001)));
        assertEquals(10000, node.readHeaderFile(wideHeader("edge.hdr", 10000)).numberOfColumns);
        assertNull(node.readHeaderFile(header("huge.hdr", "NUMBER_OF_COLUMNS]2000000000\n")));
    }

    @Test
    void parcingAGoodHeaderClearsTheNameLineAndKeepsTheCommentLine() throws IOException {
        node.parcingHeaderFile(header("t.hdr", HEADER + "[COLUMN_DELIMITER];\n"));

        XMXNodeFileInfo info = node.getAllInfo();
        assertArrayEquals(new String[] {"id", "kind"}, names(info));
        assertEquals(";", info.delimiter);
        assertEquals("t.hdr", info.hdrdata.filename);
        assertEquals(-1, info.columnNameLinePointer);
        assertEquals(0, info.ignoreLinePointer);
        assertEquals("?", info.nullvalue);
    }

    @Test
    void parcingABadHeaderKeepsThePreviousSettings() throws IOException {
        node.parcingHeaderFile(file("none.hdr"));
        assertNodeUnchanged();
        node.parcingHeaderFile(header("nodelimiter.hdr", HEADER));
        assertNodeUnchanged();
    }
}
