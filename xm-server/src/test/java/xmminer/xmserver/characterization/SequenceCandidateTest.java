package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261225-sequence-time-order AC-4 (REQ-4, REQ-8, REQ-9, REQ-10)
// 순차 규칙 노드의 규칙 집합을 완전 탐색 정답과 비교합니다. 최대성과 포함은 품목 묶음이 같은지로 봅니다.
class SequenceCandidateTest {

    // 고객 하나는 시각 순서의 거래 목록, 거래 하나는 정렬한 품목 목록입니다.
    private record Case(String name, List<List<List<String>>> customers, int minSup, String minConf) {
    }

    // "A B|C"는 A를 산 뒤 B와 C를 함께 산 고객입니다.
    private static Case of(String name, int minSup, String... customers) {
        List<List<List<String>>> all = new ArrayList<>();
        for (String customer : customers) {
            List<List<String>> own = new ArrayList<>();
            for (String transaction : customer.split(" ")) {
                own.add(List.of(transaction.split("\\|")));
            }
            all.add(own);
        }
        return new Case(name, all, minSup, "0.3");
    }

    private static List<String> permutations(String items) {
        if (items.isEmpty()) {
            return List.of("");
        }
        List<String> result = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            for (String rest : permutations(items.substring(0, i) + items.substring(i + 1))) {
                result.add((items.charAt(i) + " " + rest).trim());
            }
        }
        return result;
    }

    // REQ-8: 품목 번호의 순서와 관계없이 찾습니다(모든 순열).
    @Test
    void everyOrderOfThreeAndFourItemsIsFound(@TempDir Path tmp) {
        List<Case> cases = new ArrayList<>();
        for (String items : new String[] {"ABC", "ABCD"}) {
            for (String p : permutations(items)) {
                cases.add(of(p, 2, p, p));
            }
        }
        assertEquals(30, cases.size());
        assertMatchesOracle(tmp, cases, false);
    }

    // REQ-8: 같은 품목 묶음의 반복.
    @Test
    void repeatedItemsetsAreFound(@TempDir Path tmp) {
        assertEquals(Set.of("A|A|2|1.000|1.000"), oracle(of("aa", 2, "A A", "A A")));
        assertMatchesOracle(tmp, List.of(
                of("aa", 2, "A A", "A A"),
                of("aaa", 2, "A A A", "A A A"),
                of("aba", 2, "A B A", "A B A"),
                of("abab", 2, "A B A B", "A B A B", "B A"),
                of("pairs", 2, "A|B A|B", "A|B A|B")), false);
    }

    // REQ-9: 긴 순차가 있어도 거기에 포함되지 않는 짧은 최대 순차는 남습니다.
    @Test
    void aShortMaximalSequenceSurvivesALongerOne(@TempDir Path tmp) {
        Case c = of("short", 2, "A B C", "A B C", "D E", "D E");
        assertTrue(oracle(c).contains("D|E|2|0.500|1.000"), oracle(c).toString());
        assertMatchesOracle(tmp, List.of(c, of("skip", 2, "A B C", "A B C", "C A", "C A")), false);
    }

    // AC-4: 고정 시드의 무작위 표. 입력 행 순서도 섞습니다(REQ-4).
    @Test
    void randomTablesMatchAnExhaustiveSearch(@TempDir Path tmp) {
        Random random = new Random(20261225);
        List<Case> cases = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            List<List<List<String>>> customers = new ArrayList<>();
            int count = 3 + random.nextInt(4);
            for (int c = 0; c < count; c++) {
                List<List<String>> own = new ArrayList<>();
                int length = 1 + random.nextInt(5);
                for (int t = 0; t < length; t++) {
                    TreeSet<String> items = new TreeSet<>();
                    int size = random.nextInt(3) == 0 ? 2 : 1;
                    while (items.size() < size) {
                        items.add("" + "ABCDE".charAt(random.nextInt(5)));
                    }
                    own.add(List.copyOf(items));
                }
                customers.add(own);
            }
            cases.add(new Case("r" + i, customers, 2 + random.nextInt(2), random.nextBoolean() ? "0.3" : "0.6"));
        }
        assertMatchesOracle(tmp, cases, true);
    }

    private static void assertMatchesOracle(Path tmp, List<Case> cases, boolean shuffle) {
        Random random = new Random(7);
        List<String> wrong = new ArrayList<>();
        int expectedRules = 0;
        for (int n = 0; n < cases.size(); n++) {
            Case c = cases.get(n);
            List<String> rows = new ArrayList<>();
            for (int customer = 0; customer < c.customers().size(); customer++) {
                List<List<String>> own = c.customers().get(customer);
                for (int t = 0; t < own.size(); t++) {
                    for (String item : own.get(t)) {
                        rows.add("2000-01-0" + (t + 1) + " 10:00,u" + customer + "," + item);
                    }
                }
            }
            if (shuffle) {
                Collections.shuffle(rows, random);
            }
            List<String> lines = new ArrayList<>(List.of("date,cid,pid"));
            lines.addAll(rows);
            try (XmTestProject p = new XmTestProject(tmp.resolve("c" + n), "prj")) {
                SequenceRuns.extract(p, lines, XmTestProject.types("date", "DATE"));
                SequenceRuns.run(p, "date", c.minSup(), c.minConf());
                assertTrue(SequenceRuns.complete(p), c.name());
                Set<String> expected = oracle(c);
                expectedRules += expected.size();
                List<String> actual = SequenceRuns.rules(p);
                if (!actual.equals(TableDump.sorted(List.copyOf(expected)))) {
                    wrong.add(c.name() + " " + c.customers() + "\n  expected " + expected + "\n  actual   " + actual);
                }
            }
        }
        assertTrue(expectedRules > 0, "정답에 규칙이 없습니다");
        assertEquals(0, wrong.size(), () -> wrong.size() + "/" + cases.size() + " 다릅니다\n"
                + String.join("\n", wrong.subList(0, Math.min(5, wrong.size()))));
    }

    // 완전 탐색: 지지도를 채우는 모든 순차를 만들고, 더 긴 것에 포함되지 않는 순차를 전제와 결론으로 나눕니다.
    private static Set<String> oracle(Case c) {
        Set<List<String>> itemsets = new java.util.LinkedHashSet<>();
        for (List<List<String>> own : c.customers()) {
            for (List<String> transaction : own) {
                for (int mask = 1; mask < 1 << transaction.size(); mask++) {
                    List<String> subset = new ArrayList<>();
                    for (int i = 0; i < transaction.size(); i++) {
                        if ((mask & 1 << i) != 0) {
                            subset.add(transaction.get(i));
                        }
                    }
                    itemsets.add(subset);
                }
            }
        }
        Map<List<List<String>>, Integer> large = new LinkedHashMap<>();
        List<List<List<String>>> level = List.of(List.of());
        while (!level.isEmpty()) {
            List<List<List<String>>> next = new ArrayList<>();
            for (List<List<String>> prefix : level) {
                for (List<String> itemset : itemsets) {
                    List<List<String>> sequence = new ArrayList<>(prefix);
                    sequence.add(itemset);
                    int support = (int) c.customers().stream().filter(own -> contains(own, sequence)).count();
                    if (support >= c.minSup()) {
                        large.put(sequence, support);
                        next.add(sequence);
                    }
                }
            }
            level = next;
        }
        DecimalFormat format = new DecimalFormat("0.000");
        Set<String> rules = new java.util.LinkedHashSet<>();
        large.forEach((sequence, support) -> {
            if (sequence.size() < 2 || large.keySet().stream()
                    .anyMatch(o -> o.size() > sequence.size() && isSubsequence(sequence, o))) {
                return;
            }
            for (int split = 1; split < sequence.size(); split++) {
                float confidence = support / (float) large.get(sequence.subList(0, split));
                if (confidence >= Float.parseFloat(c.minConf())) {
                    rules.add(text(sequence.subList(0, split)) + "|" + text(sequence.subList(split, sequence.size()))
                            + "|" + support + "|" + format.format((float) support / c.customers().size())
                            + "|" + format.format(confidence));
                }
            }
        });
        return rules;
    }

    /** 순차의 품목 묶음들이 고객의 서로 다른 거래에 차례로 들어 있는지 봅니다. */
    private static boolean contains(List<List<String>> customer, List<List<String>> sequence) {
        int matched = 0;
        for (List<String> transaction : customer) {
            if (matched < sequence.size() && transaction.containsAll(sequence.get(matched))) {
                matched++;
            }
        }
        return matched == sequence.size();
    }

    private static boolean isSubsequence(List<List<String>> shorter, List<List<String>> longer) {
        int matched = 0;
        for (List<String> itemset : longer) {
            if (matched < shorter.size() && itemset.equals(shorter.get(matched))) {
                matched++;
            }
        }
        return matched == shorter.size();
    }

    private static String text(List<List<String>> sequence) {
        return String.join(";", sequence.stream().map(itemset -> String.join(",", itemset)).toList());
    }
}
