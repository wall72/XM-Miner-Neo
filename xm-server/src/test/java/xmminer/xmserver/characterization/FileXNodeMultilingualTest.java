package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmlib.xmtable.CXMMetaDataReader;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261223-file-data-encoding AC-1 (REQ-1, REQ-2, REQ-3), AC-3 (REQ-5)
// 파일 X노드가 UTF-8·CP949 원본을 판별해 풀고, UTF-8 BOM을 버리고, arc의 .data를 UTF-8로 쓰는지 봅니다.
// 한글 원본은 테스트 안에서 getBytes(UTF_8)·getBytes(MS949)로 만들어 임시 프로젝트의 원본 폴더에 씁니다.
class FileXNodeMultilingualTest {

    private static final Charset CP949 = Charset.forName("MS949");
    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private static final String HEADER = "이름,나이,도시\n";
    private static final String ROWS = "홍길동,30,서울\n김철수,25,똠방\n";
    private static final List<String> HEADER_NAMES = List.of("이름", "나이", "도시");
    private static final List<String> ROW_VALUES = List.of("홍길동|30|서울", "김철수|25|똠방");

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : parts) {
            out.writeBytes(p);
        }
        return out.toByteArray();
    }

    /** 원본을 쓰고 arc1로 추출한 뒤 arc1의 행을 돌려줍니다. */
    private static List<String> extract(XmTestProject p, String name, byte[] content, Map<String, String> types,
            boolean header) throws IOException {
        Files.write(p.sourceDir().resolve(name), content);
        long rows = assertDoesNotThrow(() -> p.extractCsv(name, 1, types, header, "yyyy-MM-dd"),
                name + " 추출이 예외로 끝났습니다");
        assertTrue(rows > 0, name + " 추출 행 수가 0입니다");
        return TableDump.readRows(p.name(), "arc1");
    }

    private static List<String> columns(XmTestProject p) {
        CXMMetaDataReader reader = new CXMMetaDataReader();
        reader.setFileStatus(p.name(), "arc1");
        String[] names = reader.getProfiles("COLUMN_LIST");
        reader.close();
        return Arrays.asList(names);
    }

    /** arc의 .data는 사용하는 열 값을 구분자 없이 이어 쓴 바이트입니다. 그 바이트가 원래 값의 UTF-8 인코딩과 같아야 합니다. */
    private static void assertDataIsUtf8(XmTestProject p, List<String> rows) throws IOException {
        StringBuilder values = new StringBuilder();
        for (String r : rows) {
            values.append(r.replace("|", ""));
        }
        assertArrayEquals(values.toString().getBytes(StandardCharsets.UTF_8), Files.readAllBytes(p.data("arc1")),
                ".data 바이트가 원래 값의 UTF-8 인코딩과 다릅니다");
    }

    // 고치기 전에도 그린인 특성화: UTF-8 한글 데이터(헤더 없음)는 지금도 그대로 나옵니다.
    @Test
    void utf8WithoutHeaderKeepsKorean(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            List<String> rows = extract(p, "ko-utf8.csv", ROWS.getBytes(StandardCharsets.UTF_8),
                    XmTestProject.types("CName_1", "INTEGER"), false);

            assertEquals(ROW_VALUES, rows);
            assertDataIsUtf8(p, ROW_VALUES);
        }
    }

    @Test
    void utf8KoreanHeaderNamesTheColumns(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            List<String> rows = extract(p, "ko-utf8-header.csv", (HEADER + ROWS).getBytes(StandardCharsets.UTF_8),
                    XmTestProject.types("나이", "INTEGER"), true);

            assertEquals(HEADER_NAMES, columns(p));
            assertEquals(ROW_VALUES, rows);
        }
    }

    @Test
    void cp949DataIsDecodedAndWrittenAsUtf8(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            List<String> rows = extract(p, "ko-cp949.csv", ROWS.getBytes(CP949),
                    XmTestProject.types("CName_1", "INTEGER"), false);

            assertEquals(ROW_VALUES, rows);
            assertDataIsUtf8(p, ROW_VALUES);
        }
    }

    @Test
    void cp949KoreanHeaderNamesTheColumns(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            List<String> rows = extract(p, "ko-cp949-header.csv", (HEADER + ROWS).getBytes(CP949),
                    XmTestProject.types("나이", "INTEGER"), true);

            assertEquals(HEADER_NAMES, columns(p));
            assertEquals(ROW_VALUES, rows);
            assertDataIsUtf8(p, ROW_VALUES);
        }
    }

    @Test
    void bomBeforeKoreanHeaderIsNotPartOfTheFirstColumnName(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            List<String> rows = extract(p, "ko-bom-header.csv",
                    concat(BOM, (HEADER + ROWS).getBytes(StandardCharsets.UTF_8)),
                    XmTestProject.types("나이", "INTEGER"), true);

            assertEquals(HEADER_NAMES, columns(p));
            assertEquals(ROW_VALUES, rows);
        }
    }

    @Test
    void bomBeforeIntegerFirstColumnIsNotAnErrorRow(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            List<String> rows = extract(p, "ko-bom-int.csv",
                    concat(BOM, "1,홍길동\n2,김철수\n".getBytes(StandardCharsets.UTF_8)),
                    XmTestProject.types("CName_0", "INTEGER"), false);

            assertEquals(0, Files.size(p.index("arc1.err")), "BOM이 붙은 첫 줄이 오류 행으로 갔습니다");
            assertEquals(List.of("1|홍길동", "2|김철수"), rows);
        }
    }

    // D-4: 판별은 파일 전체를 봅니다. 64KB 넘는 ASCII 뒤에 CP949 한 줄이 있어도 CP949로 풉니다.
    @Test
    void cp949LineAfterMoreThan64KbOfAsciiIsDetected(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            StringBuilder ascii = new StringBuilder();
            List<String> expected = new ArrayList<>();
            for (int i = 0; ascii.length() <= 64 * 1024; i++) {
                ascii.append("row").append(i).append(',').append(i).append('\n');
                expected.add("row" + i + "|" + i);
            }
            expected.add("홍길동|7");
            List<String> rows = extract(p, "ko-late-cp949.csv",
                    concat(ascii.toString().getBytes(StandardCharsets.US_ASCII), "홍길동,7\n".getBytes(CP949)),
                    XmTestProject.types("CName_1", "INTEGER"), false);

            assertEquals(expected, rows);
        }
    }

    // REQ-2: UTF-8로도 CP949로도 풀리지 않는 바이트는 U+FFFD가 되고, stderr에 원본 경로와 경고가 남습니다.
    @Test
    void undecodableBytesBecomeReplacementCharsWithAWarning(@TempDir Path tmp) throws IOException {
        PrintStream previousErr = System.err;
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            byte[] broken = concat("홍길동".getBytes(CP949), new byte[] {(byte) 0xFF}, ",1\n".getBytes(CP949));
            List<String> rows;
            System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
            try {
                rows = extract(p, "ko-broken.csv", broken, XmTestProject.types("CName_1", "INTEGER"), false);
            } finally {
                System.setErr(previousErr);
            }

            assertEquals(List.of("홍길동�|1"), rows);
            String source = p.sourceDir().resolve("ko-broken.csv").toString();
            String warnings = err.toString(StandardCharsets.UTF_8);
            assertTrue(warnings.lines().anyMatch(l -> l.contains(source)),
                    "stderr에 원본 경로를 담은 경고 줄이 없습니다:\n" + warnings);
        }
    }
}
