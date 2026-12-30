package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.BufferedReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.CXMDataFileReader;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.SourceCharset;

// SPEC-20261224-rest-file-xnode AC-1 (REQ-4, D-10), 보안 리뷰 1·2
// parse 전 미리 세기는 레거시 CXMDataFileReader와 같은 열 수·줄 끝 규칙을 쓰고, 칸 예산과 줄 길이 상한을 지킵니다.
class ParsePrecountTest {

    @TempDir
    Path tmp;

    @Test
    void budgetsMatchTheValuesTheEndpointTestsUse() {
        assertEquals(1_000_000L, FilePathPolicy.CELL_BUDGET);
        assertEquals(1_048_576, FilePathPolicy.MAX_LINE_CHARS);
        assertDoesNotThrow(() -> FilePathPolicy.checkCells(100, 10000));
        assertDoesNotThrow(() -> FilePathPolicy.checkCells(FilePathPolicy.MAX_COUNT, -1));
        assertDoesNotThrow(() -> FilePathPolicy.checkCells(0, Integer.MAX_VALUE));
        for (long[] over : new long[][] {{101, 10000}, {1, 1_000_001}, {FilePathPolicy.MAX_COUNT, Integer.MAX_VALUE}}) {
            ResponseStatusException e = assertThrows(ResponseStatusException.class,
                    () -> FilePathPolicy.checkCells(over[0], (int) over[1]), over[0] + " x " + over[1]);
            assertEquals(400, e.getStatusCode().value());
        }
    }

    // 열 수는 레거시 calNumberOfColumns와 같습니다(여러 글자 구분자는 겹치지 않게 앞에서부터, 빈 칸도 셈, BOM 건너뜀).
    @Test
    void columnCountsMatchTheLegacyReader() throws Exception {
        String[][] cases = {{"a,b,c", ","}, {"", ","}, {",,", ","}, {"aaaa", "aa"}, {"aaa", "aa"}, {"x::y:::z", "::"},
            {"한글,값", ","}, {"﻿a,b", ","}, {"a\tb", "\t"}, {"no delimiter", ";"}};
        for (String[] c : cases) {
            Path file = tmp.resolve("case.csv");
            Files.writeString(file, c[0] + "\n", StandardCharsets.UTF_8);
            int legacy = new CXMDataFileReader(file.toString(), c[1]).calNumberOfColumns();
            String first;
            try (BufferedReader in = SourceCharset.open(file.toString())) {
                first = ParsePrecount.readLine(in);
            }
            assertEquals(legacy, ParsePrecount.columnCount(first, c[1]), c[0] + " / " + c[1]);
        }
    }

    // SPEC-20261230-file-extractor-fixes AC-2 (REQ-3): 따옴표 안의 구분 문자는 열을 늘리지 않습니다.
    @Test
    void delimitersInsideQuotesAreNotCounted() {
        assertEquals(2, ParsePrecount.columnCount("\"a,b\",c", ","));
        assertEquals(1, ParsePrecount.columnCount("\"a||b\"", "||"));
        assertEquals(3, ParsePrecount.columnCount("\"a,b,c", ","), "짝이 맞지 않으면 그대로 자릅니다");
    }

    // 줄 끝은 BufferedReader.readLine과 같습니다(\n, \r, \r\n, 마지막 줄 끝 없음).
    @Test
    void lineEndsMatchBufferedReader() throws Exception {
        String text = "a\nb\r\nc\rd\n\ne";
        List<String> expected = new ArrayList<>();
        List<String> actual = new ArrayList<>();
        try (BufferedReader legacy = new BufferedReader(new StringReader(text));
                BufferedReader ours = new BufferedReader(new StringReader(text))) {
            for (String l = legacy.readLine(); l != null; l = legacy.readLine()) {
                expected.add(l);
            }
            for (String l = ParsePrecount.readLine(ours); l != null; l = ParsePrecount.readLine(ours)) {
                actual.add(l);
            }
        }
        assertEquals(expected, actual);
    }

    @Test
    void linesUpToTheLimitAreReadAndLongerOnesAreRejected() throws Exception {
        String max = "x".repeat(FilePathPolicy.MAX_LINE_CHARS);
        try (BufferedReader in = new BufferedReader(new StringReader(max + "\r\n"))) {
            assertEquals(max, ParsePrecount.readLine(in));
        }
        try (BufferedReader in = new BufferedReader(new StringReader(max + "x"))) {
            assertThrows(ResponseStatusException.class, () -> ParsePrecount.readLine(in));
        }
    }
}
