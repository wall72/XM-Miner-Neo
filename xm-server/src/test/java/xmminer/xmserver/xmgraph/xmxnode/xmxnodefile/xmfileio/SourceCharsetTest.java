package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

// SPEC-20261223-file-data-encoding AC-1, AC-3 (REQ-1, REQ-2, REQ-3)
// SourceCharset 판별의 경계 동작을 고정합니다: 읽기 버퍼 경계에 걸친 UTF-8 문자, 파일 끝에서 잘린 UTF-8,
// 빈 파일과 BOM만 있는 파일, 마지막 줄 바꿈이 없는 파일.
class SourceCharsetTest {

    // SourceCharset.decodesStrictly가 한 번에 읽는 크기와 같습니다(InputStreamReader의 바이트 버퍼도 8192).
    private static final int BUFFER = 8192;

    @TempDir
    Path tmp;

    private Path write(String name, byte[] bytes) throws IOException {
        Path file = tmp.resolve(name);
        Files.write(file, bytes);
        return file;
    }

    // 3바이트 문자 '가'가 8192바이트 경계 앞, 걸침(8190, 8191), 뒤에 오도록 앞을 ASCII로 채웁니다.
    // 덩어리마다 따로 풀면 경계에 걸린 문자가 잘려 CP949로 잘못 판별됩니다.
    @Test
    void utf8CharacterAcrossReadBufferBoundaryIsUtf8() throws IOException {
        for (int pad = BUFFER - 12; pad < BUFFER + 8; pad++) {
            String line = "a".repeat(pad) + "가";
            Path file = write("pad" + pad + ".csv", (line + "\n").getBytes(StandardCharsets.UTF_8));

            assertEquals(StandardCharsets.UTF_8, SourceCharset.detect(file.toString()), "pad " + pad);
            try (BufferedReader in = SourceCharset.open(file.toString())) {
                assertEquals(line, in.readLine(), "pad " + pad);
            }
        }
    }

    // 파일 끝에서 잘린 UTF-8 시작 바이트('가'의 앞 2바이트)는 올바른 UTF-8이 아니므로 CP949입니다.
    @Test
    void utf8SequenceTruncatedAtEndOfFileIsNotUtf8() throws IOException {
        byte[] ga = "가".getBytes(StandardCharsets.UTF_8);
        Path file = write("truncated.csv", new byte[] {'a', 'b', 'c', ga[0], ga[1]});

        assertEquals(SourceCharset.CP949, SourceCharset.detect(file.toString()));
    }

    @Test
    void emptyFileIsUtf8AndHasNoLines() throws IOException {
        Path file = write("empty.csv", new byte[0]);

        assertEquals(StandardCharsets.UTF_8, SourceCharset.detect(file.toString()));
        try (BufferedReader in = SourceCharset.open(file.toString())) {
            assertNull(in.readLine());
        }
    }

    @Test
    void bomOnlyFileIsUtf8AndHasNoLines() throws IOException {
        Path file = write("bom.csv", new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        assertEquals(StandardCharsets.UTF_8, SourceCharset.detect(file.toString()));
        try (BufferedReader in = SourceCharset.open(file.toString())) {
            assertNull(in.readLine());
        }
    }

    @Test
    void lastLineWithoutNewlineIsRead() throws IOException {
        Path file = write("nonl.csv", "이름,도시\n홍길동,서울".getBytes(StandardCharsets.UTF_8));

        assertEquals(StandardCharsets.UTF_8, SourceCharset.detect(file.toString()));
        try (BufferedReader in = SourceCharset.open(file.toString())) {
            assertEquals("이름,도시", in.readLine());
            assertEquals("홍길동,서울", in.readLine());
            assertNull(in.readLine());
        }
    }
}
