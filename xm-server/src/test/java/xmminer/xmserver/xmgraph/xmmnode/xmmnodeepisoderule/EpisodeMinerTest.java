package xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import xmminer.xmapi.EpisodeCodes;

// SPEC-20270102-episode-rule AC-1, AC-2 (REQ-4, REQ-6, REQ-7)
// 시간 창의 수를 세는 규칙과 결과 순서, 한도, 계산 중의 중지를 봅니다.
class EpisodeMinerTest {

    private record Row(long time, String event) {
    }

    private static Row at(long time, String event) {
        return new Row(time, event);
    }

    private static EpisodeMiner miner(List<Row> rows) throws EpisodeException {
        EpisodeMiner miner = new EpisodeMiner(() -> false);
        for (Row r : rows) {
            miner.add(r.time, r.event);
        }
        return miner;
    }

    private static List<String> text(List<EpisodeMiner.Rule> rules) {
        return rules.stream().map(r -> String.join(" | ", r.premise(), r.consequent(), Long.toString(r.count()),
                r.support(), r.confidence())).toList();
    }

    private static List<String> mine(long width, String frequency, String confidence, int length, Row... rows)
            throws EpisodeException {
        return text(miner(List.of(rows)).mine(width, new BigDecimal(frequency), new BigDecimal(confidence), length,
                p -> { }));
    }

    private static void assertResult(int result, Executable call) {
        assertEquals(result, assertThrows(EpisodeException.class, call).result);
    }

    private static final Row[] DOCS = {at(1, "A"), at(2, "B"), at(4, "A"), at(5, "C"), at(6, "B")};

    @Test
    void theExampleOfTheDocuments() throws EpisodeException {
        List<String> expected = List.of("C | B | 3 | 0.333333 | 0.750000", "A | B | 5 | 0.555556 | 0.714286",
                "A;C | B | 2 | 0.222222 | 0.666667");
        assertEquals(expected, mine(4, "20", "60", 5, DOCS));
        assertEquals(expected, mine(4, "20", "60", 5, DOCS[3], DOCS[0], DOCS[4], DOCS[2], DOCS[1]), "섞인 순서");
        assertEquals(expected.subList(0, 2), mine(4, "20", "60", 2, DOCS), "최대 길이 2");
    }

    // 기준은 반올림하지 않고 비교합니다. A;C는 창 9개 중 2개, A;C => B의 신뢰도는 2/3입니다.
    @Test
    void thresholdsAreComparedExactly() throws EpisodeException {
        assertEquals(3, mine(4, "22.222222", "66.666666", 3, DOCS).size());
        assertEquals(2, mine(4, "22.222223", "66.666666", 3, DOCS).size());
        assertEquals(2, mine(4, "22.222222", "66.666667", 3, DOCS).size());
        // 창 4개 가운데 A는 3개, A;B는 2개에 있습니다.
        assertEquals(List.of("A | B | 2 | 0.500000 | 0.666667"), mine(3, "50", "0", 2, at(1, "A"), at(2, "B")));
        assertEquals(List.of(), mine(3, "50.000001", "0", 2, at(1, "A"), at(2, "B")));
    }

    // 같은 시각끼리는 순서가 없습니다.
    @Test
    void eventsOfTheSameTimeHaveNoOrder() throws EpisodeException {
        assertEquals(List.of("A | B | 1 | 0.333333 | 0.500000", "B | B | 1 | 0.333333 | 0.333333"),
                mine(2, "0", "0", 2, at(1, "A"), at(1, "B"), at(2, "B")));
        assertEquals(List.of(), mine(5, "0", "0", 8, at(1, "A"), at(1, "B"), at(1, "A")));
    }

    @Test
    void anEventMayRepeat() throws EpisodeException {
        // 창은 시작 -1부터 4까지 6개입니다. (1,A)(3,A)는 시작 1, (3,A)(4,A)는 시작 2와 3입니다.
        assertEquals(List.of("A | A | 3 | 0.500000 | 0.500000"),
                mine(3, "0", "0", 2, at(1, "A"), at(3, "A"), at(4, "A")));
    }

    @Test
    void theWidthIsTheNumberOfTimesInAWindow() throws EpisodeException {
        Row[] rows = {at(10, "A"), at(13, "B")};
        assertEquals(List.of(), mine(3, "0", "0", 2, rows));
        assertEquals(List.of("A | B | 1 | 0.142857 | 0.250000"), mine(4, "0", "0", 2, rows));
        assertEquals(List.of(), mine(1, "0", "0", 2, at(1, "A"), at(2, "B")));
    }

    @Test
    void noRowsOrOneRowGiveNoRules() throws EpisodeException {
        assertEquals(List.of(), mine(10, "0", "0", 8));
        assertEquals(List.of(), mine(10, "0", "0", 8, at(5, "A")));
    }

    // 신뢰도, 창 수, 전체 길이, 전제, 결론의 순서입니다.
    @Test
    void rulesAreOrdered() throws EpisodeException {
        List<String> rules = mine(3, "0", "0", 3, at(1, "B"), at(2, "A"), at(3, "C"));
        assertEquals(List.of(
                "A | C | 2 | 0.400000 | 0.666667", "B | A | 2 | 0.400000 | 0.666667",
                "B;A | C | 1 | 0.200000 | 0.500000",
                "B | C | 1 | 0.200000 | 0.333333", "B | A;C | 1 | 0.200000 | 0.333333"), rules);
    }

    @Test
    void namesWithASeparatorAreQuoted() throws EpisodeException {
        assertEquals(List.of("\"a;b\" | \"c\"\"d\" | 1 | 0.333333 | 0.500000"),
                mine(2, "0", "0", 2, at(1, "a;b"), at(2, "c\"d")));
        assertEquals(" x , y ", miner(List.of(at(1, " x , y "), at(2, "z")))
                .mine(2, BigDecimal.ZERO, BigDecimal.ZERO, 2, p -> { }).get(0).premise());
    }

    @Test
    void timesMayBeAnyLong() throws EpisodeException {
        List<String> expected = List.of("A | B | 1 | 0.333333 | 0.500000");
        assertEquals(expected, mine(2, "0", "0", 2, at(Long.MIN_VALUE, "A"), at(Long.MIN_VALUE + 1, "B")));
        assertEquals(expected, mine(2, "0", "0", 2, at(Long.MAX_VALUE, "B"), at(Long.MAX_VALUE - 1, "A")));
    }

    // ---- 창을 하나씩 세는 계산과 비교 ----

    private static void episodes(List<Row> window, int from, long after, List<String> prefix, int length,
            Set<List<String>> out) {
        for (int i = from; i < window.size(); i++) {
            Row r = window.get(i);
            if (r.time > after) {
                List<String> episode = new ArrayList<>(prefix);
                episode.add(r.event);
                out.add(episode);
                if (episode.size() < length) {
                    episodes(window, i + 1, r.time, episode, length, out);
                }
            }
        }
    }

    private static List<String> bruteForce(List<Row> input, int width, BigDecimal frequency, BigDecimal confidence,
            int length) {
        List<Row> rows = new ArrayList<>(input);
        rows.sort(Comparator.comparingLong(Row::time));
        long first = rows.get(0).time;
        long last = rows.get(rows.size() - 1).time;
        Map<List<String>, Integer> counts = new HashMap<>();
        int windows = 0;
        for (long s = first - width + 1; s <= last; s++) {
            long start = s;
            windows++;
            Set<List<String>> found = new HashSet<>();
            episodes(rows.stream().filter(r -> r.time >= start && r.time < start + width).toList(), 0,
                    Long.MIN_VALUE, List.of(), length, found);
            found.forEach(e -> counts.merge(e, 1, Integer::sum));
        }
        record Found(String premise, String consequent, int count, int whole, int size) {
        }
        List<Found> rules = new ArrayList<>();
        BigDecimal minimum = frequency.multiply(BigDecimal.valueOf(windows));
        for (Map.Entry<List<String>, Integer> e : counts.entrySet()) {
            List<String> episode = e.getKey();
            BigDecimal count = BigDecimal.valueOf(100L * e.getValue());
            for (int i = 1; i < episode.size() && count.compareTo(minimum) >= 0; i++) {
                int premise = counts.get(episode.subList(0, i));
                if (count.compareTo(confidence.multiply(BigDecimal.valueOf(premise))) >= 0) {
                    rules.add(new Found(String.join(";", episode.subList(0, i)),
                            String.join(";", episode.subList(i, episode.size())), e.getValue(), premise,
                            episode.size()));
                }
            }
        }
        rules.sort((a, b) -> {
            int c = Integer.compare(b.count * a.whole, a.count * b.whole);
            c = c != 0 ? c : Integer.compare(b.count, a.count);
            c = c != 0 ? c : Integer.compare(a.size, b.size);
            c = c != 0 ? c : a.premise.compareTo(b.premise);
            return c != 0 ? c : a.consequent.compareTo(b.consequent);
        });
        int total = windows;
        return rules.stream().map(r -> String.join(" | ", r.premise, r.consequent, Integer.toString(r.count),
                ratio(r.count, total), ratio(r.count, r.whole))).toList();
    }

    private static String ratio(int a, int b) {
        return BigDecimal.valueOf(a).divide(BigDecimal.valueOf(b), 6, RoundingMode.HALF_UP).toPlainString();
    }

    @Test
    void randomInputsGiveTheSameRulesAsCountingEveryWindow() throws EpisodeException {
        Random random = new Random(20270102);
        long rules = 0;
        for (int n = 0; n < 20_000; n++) {
            List<Row> rows = new ArrayList<>();
            int size = 1 + random.nextInt(8);
            int kinds = 1 + random.nextInt(3);
            int span = 1 + random.nextInt(12);
            for (int i = 0; i < size; i++) {
                rows.add(at(random.nextInt(span) - 5, String.valueOf((char) ('A' + random.nextInt(kinds)))));
            }
            int width = 1 + random.nextInt(8);
            BigDecimal frequency = BigDecimal.valueOf(random.nextInt(5) * 1000L + random.nextInt(1000), 2);
            BigDecimal confidence = BigDecimal.valueOf(random.nextInt(101));
            int length = 2 + random.nextInt(4);
            List<String> expected = bruteForce(rows, width, frequency, confidence, length);
            // 세는 방법 두 가지(훑기, 표)를 모두 봅니다.
            for (long scanCost : new long[] {0, 1_000_000}) {
                EpisodeMiner miner = miner(rows);
                miner.scanCost = scanCost;
                assertEquals(expected, text(miner.mine(width, frequency, confidence, length, p -> { })), rows + " w="
                        + width + " f=" + frequency + " c=" + confidence + " l=" + length + " " + scanCost);
            }
            rules += expected.size();
        }
        assertTrue(rules > 20_000, "비교한 규칙 " + rules);
    }

    // ---- 한도(D-11) ----

    private static EpisodeMiner sequence(int kinds, int times) throws EpisodeException {
        EpisodeMiner miner = new EpisodeMiner(() -> false);
        for (int i = 0; i < kinds * times; i++) {
            miner.add(i, "e" + i % kinds);
        }
        return miner;
    }

    private static int count(EpisodeMiner miner, int length) throws EpisodeException {
        return miner.mine(1_000_000, BigDecimal.ZERO, BigDecimal.ZERO, length, p -> { }).size();
    }

    @Test
    void rowsAreLimited() throws EpisodeException {
        EpisodeMiner miner = new EpisodeMiner(() -> false);
        for (int i = 0; i < 1_000_000; i++) {
            miner.add(i, "A");
        }
        assertResult(EpisodeCodes.RESULT_LIMIT_ROWS, () -> miner.add(1, "A"));
    }

    @Test
    void eventKindsAreLimited() throws EpisodeException {
        EpisodeMiner miner = new EpisodeMiner(() -> false);
        for (int i = 0; i < 100_000; i++) {
            miner.add(i, "e" + i);
        }
        miner.add(1, "e7");
        assertResult(EpisodeCodes.RESULT_LIMIT_EVENTS, () -> miner.add(1, "new"));
    }

    @Test
    void windowsAreLimited() throws EpisodeException {
        assertEquals(List.of(), mine(1, "0", "0", 2, at(0, "A"), at(2_147_483_646L, "B")));
        assertEquals(List.of("A | B | 1 | 0.000000 | 0.000000"),
                mine(1_073_741_824L, "0", "0", 2, at(0, "A"), at(1_073_741_823L, "B")));
        assertResult(EpisodeCodes.RESULT_LIMIT_WINDOWS,
                () -> mine(1, "0", "0", 2, at(0, "A"), at(2_147_483_647L, "B")));
        assertResult(EpisodeCodes.RESULT_LIMIT_WINDOWS,
                () -> mine(2_147_483_647L, "0", "0", 2, at(0, "A"), at(1, "B")));
        assertResult(EpisodeCodes.RESULT_LIMIT_WINDOWS,
                () -> mine(1, "0", "0", 2, at(Long.MIN_VALUE, "A"), at(Long.MAX_VALUE, "B")));
        assertResult(EpisodeCodes.RESULT_LIMIT_WINDOWS,
                () -> mine(Long.MAX_VALUE, "0", "0", 2, at(0, "A"), at(1, "B")));
    }

    // 길이 2의 후보는 빈발 이벤트 수의 제곱입니다. 447²=199,809, 448²=200,704. 길이마다의 후보를 더해 셉니다.
    @Test
    void candidatesAreLimited() throws EpisodeException {
        assertEquals(447 * 446 / 2, count(sequence(447, 1), 2));
        assertResult(EpisodeCodes.RESULT_LIMIT_CANDIDATES, () -> count(sequence(448, 1), 2));
        assertResult(EpisodeCodes.RESULT_LIMIT_CANDIDATES, () -> count(sequence(100_000, 1), 2));
        // 105종은 길이 2의 11,025개와 길이 3의 187,460개로 한도 안이고(대신 결과가 넘침), 106종은 11,236+192,920개입니다.
        assertResult(EpisodeCodes.RESULT_LIMIT_RULES, () -> count(sequence(105, 1), 3));
        assertResult(EpisodeCodes.RESULT_LIMIT_CANDIDATES, () -> count(sequence(106, 1), 3));
    }

    @Test
    void rulesAreLimited() throws EpisodeException {
        assertEquals(316 * 316, count(sequence(316, 2), 2));
        assertResult(EpisodeCodes.RESULT_LIMIT_RULES, () -> count(sequence(317, 2), 2));
    }

    // ---- 중지와 진행 ----

    @Test
    void stoppingIsSeenWhileReadingAndWhileComputing() throws EpisodeException {
        assertResult(EpisodeCodes.RESULT_STOPPED, () -> new EpisodeMiner(() -> true).add(1, "A"));

        int rows = 200_000;
        int total = stopAt(rows, Integer.MAX_VALUE);
        // 후보는 A;A 하나입니다. 그 안에서 65,536걸음마다 보므로 세 번이 넘습니다.
        assertTrue(total > 3, "중지 확인 " + total);
        for (int at = 1; at <= total; at++) {
            assertEquals(-1, stopAt(rows, at), "확인 " + at);
        }
    }

    /** 계산을 시작한 뒤 at번째 확인에서 중지합니다. 중지했으면 -1, 끝까지 갔으면 확인한 횟수입니다. */
    private static int stopAt(int rows, int at) throws EpisodeException {
        AtomicInteger checks = new AtomicInteger(Integer.MIN_VALUE);
        EpisodeMiner miner = new EpisodeMiner(() -> checks.incrementAndGet() >= at);
        for (int i = 0; i < rows; i++) {
            miner.add(i, "A");
        }
        checks.set(0);
        try {
            miner.mine(10, BigDecimal.ZERO, BigDecimal.ZERO, 2, p -> { });
            return checks.get();
        } catch (EpisodeException e) {
            assertEquals(EpisodeCodes.RESULT_STOPPED, e.result);
            return -1;
        }
    }

    @Test
    void progressGrowsToOneHundred() throws EpisodeException {
        List<Integer> progress = new ArrayList<>();
        sequence(20, 2).mine(10, BigDecimal.ZERO, BigDecimal.ZERO, 3, progress::add);
        assertEquals(progress.stream().sorted().toList(), progress);
        assertEquals(100, progress.get(progress.size() - 1));
        assertTrue(new HashSet<>(progress).size() > 10, progress.toString());
    }
}
