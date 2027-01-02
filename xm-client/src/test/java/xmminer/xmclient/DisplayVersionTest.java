package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

// 창 제목, 인쇄 제목, 프로그램 정보 창이 같은 버전을 보입니다. 화면 없이는 창을 만들 수 없어 소스로 확인합니다.
class DisplayVersionTest {

    private static final Pattern VERSION_LITERAL = Pattern.compile("\"(XM-Miner )?V\\d+\\.\\d+\"");

    private static final Path SOURCES = Path.of(System.getProperty("xm.client.src.dir"));

    private static String source(String relative) throws IOException {
        return Files.readString(SOURCES.resolve("xmminer/xmclient").resolve(relative));
    }

    private static int count(String text, String part) {
        return text.split(Pattern.quote(part), -1).length - 1;
    }

    @Test
    void titleShowsTheVersion() {
        assertEquals("V2.0", XMMiner.VERSION);
        assertEquals("XM-Miner V2.0", XMMiner.TITLE);
    }

    @Test
    void onlyXMMinerWritesTheVersion() throws IOException {
        try (Stream<Path> files = Files.walk(SOURCES)) {
            List<String> found = files.filter(f -> f.toString().endsWith(".java")).filter(f -> {
                try {
                    return VERSION_LITERAL.matcher(Files.readString(f)).find();
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }).map(f -> f.getFileName().toString()).toList();
            assertEquals(List.of("XMMiner.java"), found);
        }
    }

    @Test
    void windowPrintJobsAndAboutBoxUseIt() throws IOException {
        String frame = source("XMMinerFrame.java");
        assertEquals(1, count(frame, "this.setTitle(XMMiner.TITLE);"));
        assertEquals(1, count(frame, "getPrintJob(m_frame, XMMiner.TITLE, null)"));
        assertEquals(1, count(source("xmgraph/XMDialogVNodeStatistics.java"),
                "getPrintJob(m_frame, xmminer.xmclient.XMMiner.TITLE, null)"));
        assertEquals(1, count(source("XMMinerFrame_AboutBox.java"), "String version = XMMiner.VERSION;"));
    }
}
