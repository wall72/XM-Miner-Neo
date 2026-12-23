package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261223-file-data-encoding AC-5 (REQ-7, D-5, D-8)
// 구분자나 헤더 파일을 고르기 전(열 수 -1)에 열 정보 설정을 누르면 getRows가 new String[n][-1]로 죽었습니다.
// 열 수가 1보다 작으면 배열을 만들지 않고, getMessage()로도 읽히는 영문 메시지의 FaultDataException을 던져야 합니다.
class XMBXNodeFileGetRowsTest {

    // 열 나누기(AC-2)와 섞이지 않도록 ASCII 원본을 씁니다.
    private static final String SOURCE = "rows.csv";

    private static XMBXNodeFile node(XmTestProject p, String delimiter, int numberOfColumns) throws IOException {
        Files.write(p.sourceDir().resolve(SOURCE), "a,30\nb,25\n".getBytes(StandardCharsets.US_ASCII));
        Path env = p.root().resolve("environment.properties");
        Files.writeString(env, "DIRECTORY_DELIMITER=/\nNUMBER_OF_DIRECTORIES=2\nDIR0=" + p.sourceDir() + "\nDIR1="
                + p.userDir() + "\n", StandardCharsets.ISO_8859_1);
        XMBXNodeFile node = new XMBXNodeFile();
        node.dir_init(env.toString());
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = source();
        info.hdrdata = new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "");
        info.delimiter = delimiter;
        info.nullvalue = "";
        info.numberOfColumns = numberOfColumns;
        node.setAllInfo(info);
        return node;
    }

    private static FilePath source() {
        return new FilePath(new String[] {XmTestProject.DIR_SOURCE}, SOURCE);
    }

    private static void assertEnglishFault(XMBXNodeFile node) {
        FaultDataException e = assertThrows(FaultDataException.class, () -> node.getRows(source(), 10));
        assertNotNull(e.getMessage(), "getMessage()가 null입니다");
        assertTrue(e.getMessage().matches("[\\x20-\\x7E]+"), "메시지가 영문(ASCII)이 아닙니다: " + e.getMessage());
        assertEquals(e.getMessage(), e.message, "message 필드와 getMessage()가 다릅니다");
    }

    @Test
    void noColumnCountBeforeADelimiterIsChosen(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertEnglishFault(node(p, "", -1));
        }
    }

    @Test
    void negativeColumnCountWithADelimiter(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertEnglishFault(node(p, ",", -1));
        }
    }

    // 경계: 열 수 0은 거부하고 1은 읽습니다.
    @Test
    void zeroColumnsIsRejected(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertEnglishFault(node(p, ",", 0));
        }
    }

    @Test
    void oneColumnIsRead(@TempDir Path tmp) throws Exception {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            String[][] rows = node(p, ";", 1).getRows(source(), 2);

            assertArrayEquals(new String[][] {{"a,30"}, {"b,25"}}, rows);
        }
    }
}
