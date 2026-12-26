package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmlib.xmtable.CXMTableQuerier;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261225-sequence-time-order AC-1, AC-2, AC-3 (REQ-1~REQ-7)
// 거래 표는 각 고객 자신의 행을 시각 오름차순으로 묶은 것이고, 입력 메타는 바뀌지 않습니다.
class SequenceTransactionOrderTest {

    private static final Map<String, String> DATE = XmTestProject.types("date", "DATE");

    // 손계산: sequence.csv의 고객 5명. 같은 시각의 품목은 입력의 행 순서입니다.
    private static final List<String> SAMPLE_TRANSACTIONS = List.of(
            "Beer,Gin,Cider",
            "Beer;Soju",
            "Beer;Wine,Cider;Soju",
            "Juice,Coke;Beer;Wine,Water,Cider",
            "Soju");

    // 최소 지지도 2명의 최대 순차 <Beer,Soju> <Beer,Wine> <Beer,Cider> <Beer,(Cider,Wine)>.
    private static final List<String> SAMPLE_RULES = List.of(
            "Beer|Cider,Wine|2|0.400|0.500",
            "Beer|Cider|2|0.400|0.500",
            "Beer|Soju|2|0.400|0.500",
            "Beer|Wine|2|0.400|0.500");

    private static List<String> sample() {
        return TableDump.readLines(Path.of(System.getProperty("xm.samples.dir"), "sequence.csv"));
    }

    // AC-1: 원래 순서, 역순, 무작위 순서의 입력을 각각 두 번 실행합니다.
    @Test
    void eachCustomersOwnRowsAreGroupedInTimeOrder(@TempDir Path tmp) {
        List<String> lines = sample();
        String header = lines.get(0);
        List<String> rows = lines.subList(1, lines.size());
        List<List<String>> orders = new ArrayList<>();
        orders.add(new ArrayList<>(rows));
        List<String> reversed = new ArrayList<>(rows);
        Collections.reverse(reversed);
        orders.add(reversed);
        for (long seed : new long[] {1, 2, 3}) {
            List<String> shuffled = new ArrayList<>(rows);
            Collections.shuffle(shuffled, new Random(seed));
            orders.add(shuffled);
        }
        assertEquals(SAMPLE_TRANSACTIONS, expectedTransactions(orders.get(0)), "손계산과 테스트 도우미");

        for (int i = 0; i < orders.size(); i++) {
            List<String> input = new ArrayList<>(List.of(header));
            input.addAll(orders.get(i));
            try (XmTestProject p = new XmTestProject(tmp.resolve("o" + i), "prj")) {
                SequenceRuns.extract(p, input, DATE);
                for (int attempt = 1; attempt <= 2; attempt++) {
                    String what = "order " + i + " run " + attempt;
                    SequenceRuns.run(p, "date", 2, "0.3");
                    assertEquals(expectedTransactions(orders.get(i)), SequenceRuns.transactions(p), what);
                    assertTrue(SequenceRuns.complete(p), what);
                    assertEquals(SAMPLE_RULES, SequenceRuns.rules(p), what);
                }
            }
        }
    }

    private static List<String> expectedTransactions(List<String> rows) {
        DateTimeFormatter format = DateTimeFormatter.ofPattern("yyyy-MM-dd H:mm");
        Map<String, List<String[]>> customers = new LinkedHashMap<>();
        for (String row : rows) {
            String[] f = row.trim().split(",");
            customers.computeIfAbsent(f[1], k -> new ArrayList<>()).add(f);
        }
        List<String> result = new ArrayList<>();
        for (List<String[]> own : customers.values()) {
            own.sort(Comparator.comparing((String[] f) -> LocalDateTime.parse(f[0], format)));
            StringBuilder text = new StringBuilder();
            String time = null;
            for (String[] f : own) {
                if (time != null) {
                    text.append(time.equals(f[0]) ? ',' : ';');
                }
                text.append(f[2]);
                time = f[0];
            }
            result.add(text.toString());
        }
        return TableDump.sorted(result);
    }

    // REQ-3: INTEGER·REAL 시각은 수로(1과 1.0은 같은 시각), 그 밖은 문자열로 비교합니다.
    @Test
    void theColumnTypeDecidesHowTimesCompare(@TempDir Path tmp) {
        assertEquals(List.of("a;b;c"), transactionsOf(tmp.resolve("i"), "INTEGER", "100,c", "10,b", "9,a"));
        assertEquals(List.of("b;c;a"), transactionsOf(tmp.resolve("s"), "STRING", "9,a", "100,c", "10,b"));
        // 파일 X노드의 실수 형식 이름은 FLOAT이고 메타에는 REAL로 적힙니다.
        assertEquals(List.of("a,b;c"), transactionsOf(tmp.resolve("r"), "FLOAT", "10,c", "1.0,a", "1,b"));
        assertEquals(List.of("a;b"), transactionsOf(tmp.resolve("t"), "STRING", "1.0,b", "1,a"));
    }

    private static List<String> transactionsOf(Path dir, String type, String... timeAndItem) {
        List<String> lines = new ArrayList<>(List.of("t,pid,cid"));
        for (String row : timeAndItem) {
            lines.add(row + ",Kim");
        }
        try (XmTestProject p = new XmTestProject(dir, "prj")) {
            SequenceRuns.extract(p, lines, XmTestProject.types("t", type));
            SequenceRuns.run(p, "t", 1, "0.3");
            return SequenceRuns.transactions(p);
        }
    }

    // AC-2: 숫자형 시각이 비었거나 수가 아니면 성공으로 끝나지 않습니다. 파일 X노드는 형식에 맞지 않는 행을 버리므로,
    // 문자열로 뽑은 뒤 메타의 형식만 바꿉니다.
    @Test
    void aNumericTimeThatIsNotANumberFailsTheRun(@TempDir Path tmp) throws IOException {
        int i = 0;
        for (String type : new String[] {"INTEGER", "REAL"}) {
            for (String bad : new String[] {"", "x", "NaN"}) {
                try (XmTestProject p = new XmTestProject(tmp.resolve("b" + i++), "prj")) {
                    SequenceRuns.extract(p, List.of("t,cid,pid", "1,Kim,a", bad + ",Kim,b"), Map.of());
                    declare(p, "t", "STRING^", type + "^");
                    assertThrows(NumberFormatException.class, () -> SequenceRuns.run(p, "t", 1, "0.3"),
                            type + " '" + bad + "'");
                    assertFalse(SequenceRuns.complete(p), type + " '" + bad + "'");
                }
            }
        }
    }

    // 입력 메타에서 column의 속성 한 곳을 바꿔 씁니다.
    private static void declare(XmTestProject p, String column, String from, String to) throws IOException {
        Path meta = p.meta("arc1");
        List<String> lines = Files.readAllLines(meta, Charset.defaultCharset());
        String key = "[" + column + "]";
        boolean changed = false;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(key) && lines.get(i).contains(from)) {
                lines.set(i, lines.get(i).replaceFirst(java.util.regex.Pattern.quote(from), to));
                changed = true;
            }
        }
        assertTrue(changed, column + "의 속성에 " + from + "가 없습니다");
        Files.write(meta, lines, Charset.defaultCharset());
    }

    // AC-3 (REQ-6): 실행은 입력 arc의 메타를 바꾸지 않고 정렬 색인을 만들지 않습니다.
    @Test
    void aRunLeavesTheInputAlone(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            SequenceRuns.extract(p, sample(), DATE);
            List<String> meta = TableDump.sorted(TableDump.readLines(p.meta("arc1")));
            SequenceRuns.run(p, "date", 2, "0.3");
            assertEquals(meta, TableDump.sorted(TableDump.readLines(p.meta("arc1"))));
            try (var files = Files.list(p.index("arc1.nidx").getParent())) {
                assertEquals(List.of(), files.filter(f -> f.toString().endsWith(".sidx")).toList());
            }
        }
    }

    // AC-3 (REQ-7): 지난 실행이 남긴 sorted 표시와 .sidx가 있어도 원래 행 순서로 읽습니다.
    @Test
    void aLeftoverSortedMarkIsIgnored(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            SequenceRuns.extract(p, List.of("t,cid,pid", "3,Kim,a", "2,Kim,b", "1,Kim,c"),
                    XmTestProject.types("t", "INTEGER"));
            declare(p, "t", "not_sorted", "sorted");
            // 행 번호를 거꾸로 적은 색인입니다(항목당 1바이트).
            assertEquals(3, Files.size(p.index("arc1.nidx")));
            Files.write(p.index("arc1_1.sidx"), new byte[] {3, 2, 1});

            CXMTableQuerier q = new CXMTableQuerier();
            q.setFileStatus(p.name(), "arc1", "t", null);
            assertEquals(List.of("3", "2", "1"),
                    List.of(q.getStringInColumn(1), q.getStringInColumn(2), q.getStringInColumn(3)));
        }
    }
}
