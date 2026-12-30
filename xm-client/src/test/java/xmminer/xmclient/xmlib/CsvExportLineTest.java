package xmminer.xmclient.xmlib;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.CsvLine;

// SPEC-20261230-file-extractor-fixes AC-3 (REQ-4)
// 표(XMDialogTable)와 통계(XMDialogVNodeStatistics)의 "Save Client"가 CSV 한 줄을 만드는 규칙입니다.
class CsvExportLineTest {

    @Test
    void plainCellsAreNotQuoted() {
        assertEquals("a,1,,b c", XMDialogTable.csvLine(new Object[] {"a", "1", "", "b c"}));
        assertEquals("", XMDialogTable.csvLine(new Object[0]));
        assertEquals("a,null", XMDialogTable.csvLine(new Object[] {"a", null}), "null은 전처럼 null로 적습니다");
    }

    @Test
    void cellsWithDelimiterQuoteOrNewlineAreQuotedAndReadBack() {
        String[] cells = {"x,y", "say \"hi\"", "plain"};
        String line = XMDialogTable.csvLine(cells);
        assertEquals("\"x,y\",\"say \"\"hi\"\"\",plain", line);
        assertArrayEquals(cells, CsvLine.split(line, ","));
        assertEquals("\"a\nb\"", XMDialogTable.csvLine(new Object[] {"a\nb"}));
    }
}
