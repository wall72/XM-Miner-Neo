package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261223-file-data-encoding AC-2 (REQ-4)
// CXMDataFileReader가 구분자를 문자 단위로 찾아 열 값을 원본 문자 그대로 돌려주는지 봅니다.
// 바이트 인덱스로 문자열을 자르면 한글 열에서 StringIndexOutOfBoundsException이 납니다.
class CXMDataFileReaderTest {

    @TempDir
    Path tmp;

    private List<List<String>> read(String text, String delimiter, int numOfRows, int expectedColumns)
            throws IOException {
        Path file = tmp.resolve("src.csv");
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        CXMDataFileReader reader = new CXMDataFileReader(file.toString(), delimiter);
        assertEquals(expectedColumns, reader.calNumberOfColumns(), "열 수");
        String[][] rows = reader.readRows(numOfRows);
        reader.close();
        List<List<String>> out = new ArrayList<>();
        for (String[] r : rows) {
            out.add(Arrays.asList(r));
        }
        return out;
    }

    @Test
    void koreanValuesInFirstMiddleAndLastColumns() throws IOException {
        assertEquals(List.of(List.of("이름", "나이", "도시"), List.of("홍길동", "30", "서울")),
                read("이름,나이,도시\n홍길동,30,서울\n", ",", 2, 3));
    }

    @Test
    void emptyValuesAreEmptyStrings() throws IOException {
        assertEquals(List.of(List.of("가", "", "다"), List.of("", "나", "")),
                read("가,,다\n,나,\n", ",", 2, 3));
    }

    @Test
    void multiCharacterDelimiterSplitsWholeDelimiters() throws IOException {
        assertEquals(List.of(List.of("a", "b", "c"), List.of("홍길동", "30", "서울")),
                read("a||b||c\n홍길동||30||서울\n", "||", 2, 3));
    }

    // 파일 줄보다 많은 행을 읽으면 남는 행은 빈 값으로 채웁니다(레거시 동작).
    @Test
    void missingRowsAreFilledWithEmptyValues() throws IOException {
        assertEquals(List.of(List.of("홍길동", "서울"), List.of("", "")),
                read("홍길동,서울\n", ",", 2, 2));
    }

    // 마지막 줄 바꿈이 없어도 마지막 줄의 마지막 열까지 나눕니다.
    @Test
    void lastLineWithoutNewlineIsSplit() throws IOException {
        assertEquals(List.of(List.of("이름", "도시"), List.of("홍길동", "서울")),
                read("이름,도시\n홍길동,서울", ",", 2, 2));
    }

    // SPEC-20261230-file-extractor-fixes AC-2 (REQ-3): 미리보기도 감싼 "를 벗기고 그 안의 구분 문자에서 자르지 않습니다.
    @Test
    void quotedFieldsAreOneColumnWithoutQuotes() throws IOException {
        assertEquals(List.of(List.of("이름", "주소"), List.of("홍,길동", "say \"hi\"")),
                read("\"이름\",\"주소\"\n\"홍,길동\",\"say \"\"hi\"\"\"\n", ",", 2, 2));
    }

    // 빈 구분자는 열을 셀 수 없으므로 영문 메시지의 IllegalArgumentException으로 끝납니다(레거시는 AIOOBE).
    @Test
    void emptyDelimiterIsRejected() throws IOException {
        Path file = tmp.resolve("src.csv");
        Files.write(file, "가,나\n".getBytes(StandardCharsets.UTF_8));

        CXMDataFileReader counting = new CXMDataFileReader(file.toString(), "");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, counting::calNumberOfColumns);
        assertEquals("Column delimiter is empty.", e.getMessage());

        CXMDataFileReader reading = new CXMDataFileReader(file.toString(), "");
        reading.setNumberOfColumns(2);
        e = assertThrows(IllegalArgumentException.class, () -> reading.readRows(1));
        assertEquals("Column delimiter is empty.", e.getMessage());
        reading.close();
    }
}
