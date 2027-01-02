package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import xmminer.xmserver.testsupport.TableDump;

// 형식이 맞지 않는 줄이 어디에 있어도 .ridx에는 추출한 행의 위치만 있어야 합니다. 행 위치는 1000줄마다 모아서 쓰므로
// 첫 줄과 1000의 배수 앞뒤가 경계입니다.
class ExtractRowOffsetTest {

    private static final String TOO_FEW = "broken";
    private static final String TOO_MANY = "1,2,3,4";
    private static final String BAD_FIRST = "x,2";
    private static final String BAD_LAST = "1,x";

    private XmTestProject p;

    @BeforeEach
    void open(@TempDir Path tmp) {
        p = new XmTestProject(tmp, "prj");
    }

    @AfterEach
    void close() {
        p.close();
    }

    // 좋은 행 total개를 두고, 좋은 행을 before개 쓴 뒤마다 형식이 맞지 않는 줄들을 넣습니다.
    private void assertExtracts(int total, Set<Integer> before, String... broken) throws IOException {
        List<String> lines = new ArrayList<>(List.of("id,twice"));
        List<String> rows = new ArrayList<>();
        for (int i = 0; i <= total; i++) {
            if (before.contains(i)) {
                lines.addAll(List.of(broken));
            }
            if (i < total) {
                lines.add(i + 1 + "," + (i + 1) * 2);
                rows.add(i + 1 + "|" + (i + 1) * 2);
            }
        }
        Files.write(p.sourceDir().resolve("rows.csv"), lines);

        assertEquals(total, p.extractCsv("rows.csv", 1, XmTestProject.types("id", "INTEGER", "twice", "INTEGER"), true,
                "yyyy-MM-dd"));

        ByteArrayOutputStream data = new ByteArrayOutputStream();
        ByteArrayOutputStream offsets = new ByteArrayOutputStream();
        ByteArrayOutputStream lengths = new ByteArrayOutputStream();
        for (int i = 1; i <= total; i++) {
            write(offsets, data.size(), 5);
            String id = Integer.toString(i);
            String twice = Integer.toString(i * 2);
            write(lengths, id.length(), 2);
            write(lengths, id.length() + twice.length(), 2);
            data.writeBytes((id + twice).getBytes(StandardCharsets.UTF_8));
        }
        assertArrayEquals(data.toByteArray(), Files.readAllBytes(p.data("arc1")), ".data");
        assertArrayEquals(lengths.toByteArray(), Files.readAllBytes(p.index("arc1.cidx")), ".cidx");
        assertArrayEquals(offsets.toByteArray(), Files.readAllBytes(p.index("arc1.ridx")), ".ridx");
        assertEquals(rows, TableDump.readRows(p.name(), "arc1"));
    }

    private static void write(ByteArrayOutputStream out, int value, int bytes) {
        for (int i = 0; i < bytes; i++) {
            out.write(value & 127);
            value >>= 7;
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {TOO_FEW, TOO_MANY, BAD_FIRST, BAD_LAST})
    void aMalformedFirstLineDoesNotShiftTheRows(String broken) throws IOException {
        assertExtracts(3, Set.of(0), broken);
    }

    @Test
    void severalMalformedLinesAtTheStartDoNotShiftTheRows() throws IOException {
        assertExtracts(3, Set.of(0), TOO_FEW, BAD_LAST, TOO_MANY, BAD_FIRST, TOO_FEW);
    }

    // 좋은 행을 999·1000·1001·2000개 쓴 바로 뒤입니다.
    @ParameterizedTest
    @ValueSource(ints = {999, 1000, 1001, 2000})
    void malformedLinesAroundAThousandRowsDoNotShiftTheRows(int before) throws IOException {
        assertExtracts(2003, Set.of(before), TOO_FEW);
        assertExtracts(2003, Set.of(before), BAD_LAST);
        assertExtracts(2003, Set.of(before), TOO_MANY, BAD_FIRST, BAD_LAST);
    }

    // 1000줄을 세는 값에는 마지막 컬럼의 형식이 틀린 줄도 들어갑니다. 행 위치를 비우는 때가 1000의 배수가 아닙니다.
    @Test
    void malformedLinesEverywhereDoNotShiftTheRows() throws IOException {
        Set<Integer> everySeventh = new TreeSet<>(IntStream.rangeClosed(0, 2500).filter(i -> i % 7 == 0).boxed()
                .toList());
        assertExtracts(2500, everySeventh, BAD_LAST, TOO_FEW);
    }

    @Test
    void aFileOfMalformedLinesHasNoRows() throws IOException {
        assertExtracts(0, Set.of(0), TOO_FEW, BAD_LAST, TOO_MANY);
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 1000})
    void aMalformedLastLineDoesNotAddARow(int total) throws IOException {
        assertExtracts(total, Set.of(total), TOO_FEW);
        assertExtracts(total, Set.of(total), BAD_LAST);
    }

    // 고치기 전에도 통과합니다. 깨끗한 파일의 결과는 바이트까지 그대로여야 합니다.
    @ParameterizedTest
    @ValueSource(ints = {1, 3, 999, 1000, 1001, 2000, 2001})
    void aCleanFileIsWrittenAsBefore(int total) throws IOException {
        assertExtracts(total, Set.of());
    }
}
