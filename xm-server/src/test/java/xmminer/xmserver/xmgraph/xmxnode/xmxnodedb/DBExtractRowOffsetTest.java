package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

// DB 추출도 .ridx에 추출한 행의 위치만 씁니다. 행 위치를 500행마다 모아서 씁니다.
class DBExtractRowOffsetTest {

    @TempDir
    Path project;

    // 좋은 행 total개 가운데 before개 뒤에 컬럼이 모자란 줄을 broken개 넣습니다.
    private void assertExtracts(int total, int before, int broken) throws IOException {
        List<String> lines = new ArrayList<>();
        ByteArrayOutputStream offsets = new ByteArrayOutputStream();
        int offset = 0;
        for (int i = 1; i <= total; i++) {
            lines.add(i + "," + i * 2);
            for (int rest = offset, j = 0; j < 5; j++, rest >>= 7) {
                offsets.write(rest & 127);
            }
            offset += (i + "" + i * 2).length();
        }
        String data = String.join("", lines).replace(",", "");
        lines.addAll(before, Collections.nCopies(broken, "broken"));
        Files.createDirectories(project.resolve("data"));
        Files.write(project.resolve("data/temp.txt"), lines);

        assertEquals(total, new CXMDBExtractRunner().extract("temp.txt", "arc1", 2, ",".getBytes(), project + "/"));

        assertEquals(data, Files.readString(project.resolve("data/arc1.data"), StandardCharsets.UTF_8));
        assertEquals(total * 4L, Files.size(project.resolve("index/arc1.cidx")));
        assertArrayEquals(offsets.toByteArray(), Files.readAllBytes(project.resolve("index/arc1.ridx")));
    }

    @ParameterizedTest
    @CsvSource({"3,0,1", "3,0,4", "3,3,1", "0,0,2", "1003,499,2", "1003,500,1", "1003,500,3", "1003,501,1",
        "1003,1000,2", "500,500,1"})
    void malformedLinesDoNotShiftTheRows(int total, int before, int broken) throws IOException {
        assertExtracts(total, before, broken);
    }

    // 고치기 전에도 통과합니다.
    @ParameterizedTest
    @ValueSource(ints = {1, 499, 500, 501, 1000})
    void cleanRowsAreWrittenAsBefore(int total) throws IOException {
        assertExtracts(total, 0, 0);
    }
}
