package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.ParseException;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.ExtractRunner;

// SPEC-20261230-column-info-chart-fixes AC-2 (REQ-4)
// DATE 컬럼의 색인 길이는 .data에 쓴 바이트(초) 수와 같아야 합니다.
class FileNodeDateIndexTest {

    // 10자 패턴은 초 값과 길이가 같아 결함이 가려지므로 16자 패턴을 씁니다.
    private static final String PATTERN = "yyyy-MM-dd HH:mm";

    private static String seconds(String date) throws ParseException {
        return Long.toString(ExtractRunner.dateFormatter(PATTERN).parse(date).getTime() / 1000);
    }

    @Test
    void everyDateColumnKeepsItsIndexLength(@TempDir Path tmp) throws IOException, ParseException {
        String start = "2020-01-02 03:04";
        String end = "2021-05-06 07:08";
        String body = "start,end,memo\n"
                + start + "," + end + ",first\n"
                + "," + end + ",second\n"
                + start + ",,third\n"
                + ",,fourth\n"
                + end + "," + start + ",fifth\n";
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            Files.writeString(p.sourceDir().resolve("t.csv"), body, StandardCharsets.UTF_8);

            long rows = p.extractCsv("t.csv", 1, XmTestProject.types("start", "DATE", "end", "DATE"), true,
                    PATTERN);

            assertEquals(5, rows);
            assertEquals(List.of(
                    seconds(start) + "|" + seconds(end) + "|first",
                    "|" + seconds(end) + "|second",
                    seconds(start) + "||third",
                    "||fourth",
                    seconds(end) + "|" + seconds(start) + "|fifth"), TableDump.readRows(p.name(), "arc1"));
        }
    }
}
