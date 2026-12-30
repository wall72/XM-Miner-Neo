package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

// SPEC-20261230-file-extractor-fixes AC-1 (REQ-1, REQ-2, REQ-3)
class CsvLineTest {

    private static void assertSplit(String line, String delimiter, String... expected) {
        assertArrayEquals(expected, CsvLine.split(line, delimiter), line + " / " + delimiter);
    }

    @Test
    void plainFieldsKeepEmptyOnes() {
        assertSplit("a,b,c", ",", "a", "b", "c");
        assertSplit("", ",", "");
        assertSplit("a,", ",", "a", "");
        assertSplit(",,", ",", "", "", "");
        assertSplit("a||b", "||", "a", "b");
    }

    @Test
    void quotesAroundAWholeFieldAreRemoved() {
        assertSplit("\"ID\",\"job\"", ",", "ID", "job");
        assertSplit("1,\"medical\",\"\"", ",", "1", "medical", "");
        assertSplit("\"홍 길동\"\t\"서울\"", "\t", "홍 길동", "서울");
    }

    @Test
    void delimitersInsideQuotesDoNotSplit() {
        assertSplit("\"a,b\",c", ",", "a,b", "c");
        assertSplit("c,\"a,b\"", ",", "c", "a,b");
        assertSplit("\"a||b\"||c", "||", "a||b", "c");
    }

    @Test
    void doubledQuotesAreOneQuote() {
        assertSplit("\"say \"\"hi\"\"\",x", ",", "say \"hi\"", "x");
        assertSplit("\"\"\"\",x", ",", "\"", "x");
        assertSplit("\"a\"\",b\",c", ",", "a\",b", "c");
    }

    // REQ-2: 짝이 맞지 않거나 필드 일부만 감싸면 글자를 그대로 둡니다.
    @Test
    void unpairedAndPartialQuotesStayAsTheyAre() {
        assertSplit("\"a,b", ",", "\"a", "b");
        assertSplit("a\"b,c", ",", "a\"b", "c");
        assertSplit("\"a\"b,c", ",", "\"a\"b", "c");
        assertSplit(" \"a\",c", ",", " \"a\"", "c");
        assertSplit("a\",b", ",", "a\"", "b");
        assertSplit("\"", ",", "\"");
        assertSplit("\"\"\"", ",", "\"\"\"");
        // 앞 필드의 짝이 맞지 않아도 뒤 필드는 규칙대로 읽습니다.
        assertSplit("\"a\"b,\"c,d\"", ",", "\"a\"b", "c,d");
    }

    // 구분자에 "가 있으면 따옴표를 처리하지 않습니다.
    @Test
    void quoteAsDelimiterIsJustADelimiter() {
        assertSplit("\"x\"", "\"", "", "x", "");
        assertSplit("\"a\"\"b", "\"\"", "\"a", "b");
    }

    @Test
    void emptyDelimiterIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> CsvLine.split("a", ""));
        assertEquals("Column delimiter is empty.", e.getMessage());
    }

    @Test
    void unquoteWorksOnOneWholeField() {
        assertEquals("a,b", CsvLine.unquote("\"a,b\""));
        assertEquals("a\"b", CsvLine.unquote("\"a\"\"b\""));
        assertEquals("", CsvLine.unquote("\"\""));
        assertEquals("", CsvLine.unquote(""));
        assertEquals("\"", CsvLine.unquote("\""));
        assertEquals("\"a\"b\"", CsvLine.unquote("\"a\"b\""));
        assertEquals("\"a", CsvLine.unquote("\"a"));
    }

    // REQ-4: 구분 문자, ", 개행이 든 값만 감쌉니다.
    @Test
    void onlyFieldsThatNeedItAreQuoted() {
        assertEquals("abc", CsvLine.quote("abc", ","));
        assertEquals("", CsvLine.quote("", ","));
        assertEquals("a b;c", CsvLine.quote("a b;c", ","));
        assertEquals("\"a,b\"", CsvLine.quote("a,b", ","));
        assertEquals("\"a\"\"b\"", CsvLine.quote("a\"b", ","));
        assertEquals("\"a\nb\"", CsvLine.quote("a\nb", ","));
        assertEquals("\"a\rb\"", CsvLine.quote("a\rb", ","));
        assertEquals("a,b", CsvLine.quote("a,b", "||"));
        assertEquals("\"a||b\"", CsvLine.quote("a||b", "||"));
    }

    @Test
    void quotedFieldsReadBackAsTheSameValues() {
        String[] values = {"a,b", "\"", "\"quoted\"", "", "x", "끝,\"값\""};
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            line.append(i == 0 ? "" : ",").append(CsvLine.quote(values[i], ","));
        }
        assertArrayEquals(values, CsvLine.split(line.toString(), ","), line.toString());
    }
}
