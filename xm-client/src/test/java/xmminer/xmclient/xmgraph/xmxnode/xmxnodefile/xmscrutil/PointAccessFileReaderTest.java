package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.xmscrutil;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261223-file-data-encoding AC-4 (REQ-6)
// 클라이언트 미리보기 판독기(서버 판독기의 사본)가 다음·이전 줄을 원본 판별 결과(UTF-8 또는 CP949)로 푸는지 봅니다.
// 예전 사본은 RandomAccessFile.readLine()의 Latin-1 문자열을 그대로 돌려줬습니다.
class PointAccessFileReaderTest {

    private static final List<String> LINES = List.of("홍길동,30,서울", "김철수,25,똠방", "이영희,41,부산", "박민수,19,대구");

    @TempDir
    Path tmp;

    private void assertPages(Charset charset) throws IOException {
        Path file = tmp.resolve("src.csv");
        Files.write(file, (String.join("\n", LINES) + "\n").getBytes(charset));

        PointAccessFileReader first = new PointAccessFileReader(file.toString(), 2);
        List<String> page1 = Arrays.asList(first.readNextLines());
        FileIndex index = first.close();
        PointAccessFileReader second = new PointAccessFileReader(file.toString(), 2, index);
        List<String> page2 = Arrays.asList(second.readNextLines());
        index = second.close();
        PointAccessFileReader third = new PointAccessFileReader(file.toString(), 2, index);
        List<String> back = Arrays.asList(third.readPreviousLines());
        third.close();

        assertEquals(LINES.subList(0, 2), page1, "첫 페이지(next)");
        assertEquals(LINES.subList(2, 4), page2, "둘째 페이지(next)");
        assertEquals(LINES.subList(0, 2), back, "이전 페이지(previous)");
    }

    @Test
    void utf8PagesAreDecodedAsUtf8() throws IOException {
        assertPages(StandardCharsets.UTF_8);
    }

    @Test
    void cp949PagesAreDecodedAsCp949() throws IOException {
        assertPages(Charset.forName("MS949"));
    }
}
