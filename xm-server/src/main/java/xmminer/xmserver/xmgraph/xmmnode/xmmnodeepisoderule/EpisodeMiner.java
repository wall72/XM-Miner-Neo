package xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

import xmminer.xmapi.EpisodeCodes;

// Episode Rule의 계산기(SPEC-20270102-episode-rule D-1~D-11). 파일을 모르는 순수 계산입니다.
//
// 시간 창을 하나씩 세지 않습니다. 에피소드가 시각 te에 끝날 때 가장 늦게 시작한 시각이 ts이면, 그 에피소드가 든 창의
// 시작은 [te-w+1, ts]입니다. 빈도 f는 모든 te의 이 구간을 합친 크기입니다. te가 커지면 구간의 양 끝도 함께 커지므로
// 앞에서부터 한 번 훑어 셉니다.
//
// 길이 k의 후보는 빈발한 길이 k-1 에피소드 둘을 이어 만듭니다. 부분 에피소드의 f는 전체보다 작지 않으므로, 이벤트 하나를
// 뺀 것이 모두 빈발일 때만 셉니다. 한도와 중지는 EpisodeException으로 끝냅니다.
final class EpisodeMiner {

    static final int MAX_ROWS = 1_000_000;
    static final int MAX_EVENTS = 100_000;
    static final long MAX_WINDOWS = Integer.MAX_VALUE;
    // 길이 2 이상의 후보를 길이마다 더한 수입니다. 길이 1은 이벤트 종류의 한도로 셉니다.
    static final int MAX_CANDIDATES = 200_000;
    static final int MAX_RULES = 100_000;

    // 한 후보 안에서 중지를 보는 간격(걸음)입니다.
    private static final int STOP_MASK = (1 << 16) - 1;

    // support와 confidence는 소수 6자리로 반올림한 값입니다.
    record Rule(String premise, String consequent, long count, String support, String confidence) {
    }

    // 에피소드가 끝난 시각(오름차순)과 그때 가장 늦게 시작한 시각입니다. 길이 1은 두 배열이 같습니다.
    private static final class Occurrences {
        int[] ends;
        int[] starts;
        int from;
        int to;
    }

    private final BooleanSupplier stopped;
    private final Map<String, Integer> events = new HashMap<>();
    private final List<String> names = new ArrayList<>();
    private long[] times = new long[1024];
    private int[] kinds = new int[1024];
    private int rows;

    // 첫 시각을 0으로 한 시각을 이벤트마다 오름차순으로, 같은 시각은 하나만 둔 것입니다. 이벤트 e의 시각은
    // sorted[from[e]]부터 sorted[to[e]-1]까지입니다.
    private int[] sorted;
    private int[] from;
    private int[] to;
    private int width;
    // 서로 다른 시각의 목록(오름차순)과, sorted의 각 시각이 그 목록에서 몇 번째인지입니다.
    private int[] moments;
    private int[] ranks;
    // 훑는 방법의 한 걸음이 표를 쓰는 방법보다 몇 배 드는지입니다. 결과는 어느 쪽이나 같습니다. 테스트가 바꿉니다.
    long scanCost = 4;

    EpisodeMiner(BooleanSupplier stopped) {
        this.stopped = stopped;
    }

    // 행 하나를 더합니다. 시각 순서가 아니어도 됩니다.
    void add(long time, String event) throws EpisodeException {
        checkStop();
        if (rows == MAX_ROWS) {
            throw new EpisodeException(EpisodeCodes.RESULT_LIMIT_ROWS);
        }
        Integer kind = events.get(event);
        if (kind == null) {
            if (names.size() == MAX_EVENTS) {
                throw new EpisodeException(EpisodeCodes.RESULT_LIMIT_EVENTS);
            }
            kind = names.size();
            events.put(event, kind);
            names.add(event);
        }
        if (rows == times.length) {
            times = Arrays.copyOf(times, rows * 2);
            kinds = Arrays.copyOf(kinds, rows * 2);
        }
        times[rows] = time;
        kinds[rows++] = kind;
    }

    // frequency와 confidence는 백분율, width는 시각의 단위로 센 창의 폭(1 이상), maxLength는 2 이상입니다.
    // progress는 0~100으로 늘어납니다. 한 번만 부릅니다.
    List<Rule> mine(long width, BigDecimal frequency, BigDecimal confidence, int maxLength, IntConsumer progress)
            throws EpisodeException {
        if (rows == 0) {
            progress.accept(100);
            return List.of();
        }
        long windows = prepare(width);
        long minimum = Math.max(1, frequency.multiply(BigDecimal.valueOf(windows)).movePointLeft(2)
                .setScale(0, RoundingMode.CEILING).longValueExact());

        // 에피소드는 빈발 이벤트의 번호를 글자로 늘어놓은 문자열입니다. 빈발 이벤트가 447종을 넘으면 길이 2의 후보가
        // 한도를 넘으므로 글자 하나에 들어갑니다.
        List<Integer> frequent = new ArrayList<>();
        List<Long> frequentCounts = new ArrayList<>();
        for (int kind = 0; kind < names.size(); kind++) {
            checkStop();
            long count = count(single(kind), null);
            if (count >= minimum) {
                frequent.add(kind);
                frequentCounts.add(count);
            }
        }
        int total = addCandidates(0, (long) frequent.size() * frequent.size());
        Map<String, Long> counts = new LinkedHashMap<>();
        List<String> level = new ArrayList<>();
        for (int i = 0; i < frequent.size(); i++) {
            level.add(String.valueOf((char) i));
            counts.put(level.get(i), frequentCounts.get(i));
        }
        for (int length = 2; length <= maxLength && !level.isEmpty(); length++) {
            List<String> candidates = length == 2 ? pairs(level) : join(level, counts, total);
            if (length > 2) {
                total += candidates.size();
            }
            level = evaluate(candidates, length, frequent, minimum, counts, progress, maxLength);
        }
        List<Rule> rules = rules(counts, confidence, windows, frequent);
        progress.accept(100);
        return rules;
    }

    private void checkStop() throws EpisodeException {
        if (stopped.getAsBoolean()) {
            throw new EpisodeException(EpisodeCodes.RESULT_STOPPED);
        }
    }

    // 창의 수를 확인하고 이벤트마다 시각을 정렬합니다. 창의 수를 돌려줍니다.
    private long prepare(long width) throws EpisodeException {
        long first = Long.MAX_VALUE;
        long last = Long.MIN_VALUE;
        for (int i = 0; i < rows; i++) {
            first = Math.min(first, times[i]);
            last = Math.max(last, times[i]);
        }
        long windows;
        try {
            windows = Math.addExact(Math.subtractExact(last, first), width);
        } catch (ArithmeticException e) {
            windows = Long.MAX_VALUE;
        }
        if (windows > MAX_WINDOWS) {
            throw new EpisodeException(EpisodeCodes.RESULT_LIMIT_WINDOWS);
        }
        this.width = (int) width;

        int count = names.size();
        from = new int[count];
        to = new int[count];
        for (int i = 0; i < rows; i++) {
            to[kinds[i]]++;
        }
        int at = 0;
        for (int kind = 0; kind < count; kind++) {
            from[kind] = at;
            at += to[kind];
            to[kind] = from[kind];
        }
        sorted = new int[rows];
        for (int i = 0; i < rows; i++) {
            sorted[to[kinds[i]]++] = (int) (times[i] - first);
        }
        times = null;
        kinds = null;
        for (int kind = 0; kind < count; kind++) {
            checkStop();
            Arrays.sort(sorted, from[kind], to[kind]);
            int end = from[kind];
            for (int i = from[kind]; i < to[kind]; i++) {
                if (end == from[kind] || sorted[end - 1] != sorted[i]) {
                    sorted[end++] = sorted[i];
                }
            }
            to[kind] = end;
        }
        rank();
        return windows;
    }

    private void rank() throws EpisodeException {
        int[] all = sorted.clone();
        Arrays.sort(all);
        int distinct = 0;
        for (int i = 0; i < all.length; i++) {
            if (i == 0 || all[i] != all[i - 1]) {
                all[distinct++] = all[i];
            }
        }
        moments = Arrays.copyOf(all, distinct);
        ranks = new int[sorted.length];
        for (int i = 0; i < sorted.length; i++) {
            if ((i & STOP_MASK) == 0) {
                checkStop();
            }
            ranks[i] = Arrays.binarySearch(moments, sorted[i]);
        }
    }

    private static int addCandidates(int total, long more) throws EpisodeException {
        if (more > MAX_CANDIDATES - total) {
            throw new EpisodeException(EpisodeCodes.RESULT_LIMIT_CANDIDATES);
        }
        return total + (int) more;
    }

    private static List<String> pairs(List<String> level) {
        List<String> out = new ArrayList<>(level.size() * level.size());
        for (String a : level) {
            for (String b : level) {
                out.add(a + b);
            }
        }
        return out;
    }

    // a의 뒤쪽과 b의 앞쪽이 같으면 a에 b의 마지막 이벤트를 붙입니다. level이 사전 순서이므로 결과도 사전 순서입니다.
    private List<String> join(List<String> level, Map<String, Long> counts, int total) throws EpisodeException {
        Map<String, List<String>> byPrefix = new HashMap<>();
        for (String b : level) {
            int last = b.length() - 1;
            byPrefix.computeIfAbsent(b.substring(0, last), k -> new ArrayList<>()).add(b.substring(last));
        }
        List<String> out = new ArrayList<>();
        int steps = 0;
        for (String a : level) {
            for (String last : byPrefix.getOrDefault(a.substring(1), List.of())) {
                if ((++steps & STOP_MASK) == 0) {
                    checkStop();
                }
                String candidate = a + last;
                if (subEpisodesAreFrequent(candidate, counts)) {
                    addCandidates(total, out.size() + 1L);
                    out.add(candidate);
                }
            }
        }
        return out;
    }

    // 처음이나 마지막을 뺀 것은 이어 붙인 두 에피소드이므로 가운데만 봅니다.
    private static boolean subEpisodesAreFrequent(String candidate, Map<String, Long> counts) {
        for (int i = 1; i < candidate.length() - 1; i++) {
            if (!counts.containsKey(candidate.substring(0, i) + candidate.substring(i + 1))) {
                return false;
            }
        }
        return true;
    }

    // 후보의 빈도를 세어 빈발한 것을 counts에 넣고 돌려줍니다. 후보가 사전 순서이므로 앞 후보와 같은 앞부분의 결과를
    // 다시 씁니다. 길이마다 하나씩만 두어 메모리는 후보 수와 관계없습니다.
    private List<String> evaluate(List<String> candidates, int length, List<Integer> frequent, long minimum,
            Map<String, Long> counts, IntConsumer progress, int maxLength) throws EpisodeException {
        Occurrences[] prefixes = new Occurrences[length];
        List<String> out = new ArrayList<>();
        String previous = "";
        int percent = -1;
        int[][] tables = useTables(candidates, length, frequent) ? new int[length - 1][] : null;
        for (int n = 0; n < candidates.size(); n++) {
            checkStop();
            String candidate = candidates.get(n);
            int same = 0;
            while (same < previous.length() && previous.charAt(same) == candidate.charAt(same)) {
                same++;
            }
            for (int depth = same; depth < length - 1; depth++) {
                int kind = frequent.get(candidate.charAt(depth));
                Occurrences event = single(kind);
                if (tables != null) {
                    tables[depth] = tables[depth] == null ? new int[moments.length] : tables[depth];
                    fill(depth == 0 ? null : tables[depth - 1], kind, tables[depth]);
                } else if (depth == 0) {
                    prefixes[0] = event;
                } else {
                    prefixes[depth] = room(prefixes[depth], event.to - event.from);
                    extend(prefixes[depth - 1], event, prefixes[depth]);
                }
            }
            previous = candidate;
            int last = frequent.get(candidate.charAt(length - 1));
            long count = tables != null ? lookup(tables[length - 2], last)
                    : extend(prefixes[length - 2], single(last), null);
            if (count >= minimum) {
                counts.put(candidate, count);
                out.add(candidate);
            }
            int now = (int) (100L * ((length - 2L) * candidates.size() + n) / ((maxLength - 1L) * candidates.size()));
            if (now != percent) {
                percent = now;
                progress.accept(now);
            }
        }
        return out;
    }

    // 이벤트가 몇 종뿐이면 앞부분 하나에 시각마다의 값을 적은 표(fill)를 두고 찾는 쪽이 몇 배 빠릅니다. 종류가 많고
    // 드물면 표를 적는 비용이 더 크므로 나온 곳만 훑습니다(extend). 길이마다 어림한 걸음 수로 고릅니다.
    private boolean useTables(List<String> candidates, int length, List<Integer> frequent) {
        long scan = 0;
        long table = 0;
        String prefix = null;
        for (String candidate : candidates) {
            int kind = frequent.get(candidate.charAt(length - 1));
            int before = frequent.get(candidate.charAt(length - 2));
            scan += to[kind] - from[kind] + to[before] - from[before];
            table += to[kind] - from[kind];
            if (prefix == null || !candidate.startsWith(prefix)) {
                prefix = candidate.substring(0, length - 1);
                table += moments.length;
            }
        }
        return table < scan * scanCost;
    }

    private Occurrences single(int kind) {
        Occurrences o = new Occurrences();
        o.ends = sorted;
        o.starts = sorted;
        o.from = from[kind];
        o.to = to[kind];
        return o;
    }

    private static Occurrences room(Occurrences old, int size) {
        if (old != null && old.ends.length >= size) {
            return old;
        }
        Occurrences o = new Occurrences();
        o.ends = new int[size];
        o.starts = new int[size];
        return o;
    }

    private long count(Occurrences event, Occurrences out) throws EpisodeException {
        return extend(null, event, out);
    }

    // prefix 뒤에 event를 붙인 에피소드의 빈도입니다. out이 있으면 나온 곳을 적습니다. prefix가 null이면 event 하나입니다.
    // 앞 이벤트의 시각은 뒤보다 작아야 하므로, 끝난 시각이 t보다 작은 것 가운데 마지막을 씁니다. 그 시작이 가장 늦습니다.
    // 폭을 넘는 것은 어느 창에도 들지 않고, 더 붙여도 그대로이므로 버립니다.
    private long extend(Occurrences prefix, Occurrences event, Occurrences out) throws EpisodeException {
        long count = 0;
        long covered = Long.MIN_VALUE;
        int last = prefix == null ? 0 : prefix.from - 1;
        int size = 0;
        int steps = 0;
        for (int i = event.from; i < event.to; i++) {
            if ((++steps & STOP_MASK) == 0) {
                checkStop();
            }
            int end = event.ends[i];
            int start = end;
            if (prefix != null) {
                while (last + 1 < prefix.to && prefix.ends[last + 1] < end) {
                    last++;
                    if ((++steps & STOP_MASK) == 0) {
                        checkStop();
                    }
                }
                if (last < prefix.from) {
                    continue;
                }
                start = prefix.starts[last];
                if (end - start >= width) {
                    continue;
                }
            }
            count += start - Math.max((long) end - width, covered);
            covered = start;
            if (out != null) {
                out.ends[size] = end;
                out.starts[size++] = start;
            }
        }
        if (out != null) {
            out.from = 0;
            out.to = size;
        }
        return count;
    }

    // 표는 moments의 시각마다, 그 전에 끝난 에피소드의 가장 늦은 시작입니다. 없으면 -1입니다. prefix의 표로 그 뒤에 이벤트
    // kind를 붙인 것의 표를 만듭니다. prefix가 null이면 kind 하나의 표입니다. 시작은 줄어들지 않으므로 마지막 것이 가장
    // 늦습니다. 폭은 lookup이 봅니다.
    private void fill(int[] prefix, int kind, int[] table) throws EpisodeException {
        int at = 0;
        int start = -1;
        for (int i = from[kind]; i < to[kind]; i++) {
            if ((i & STOP_MASK) == 0) {
                checkStop();
            }
            int rank = ranks[i];
            while (at <= rank) {
                table[at++] = start;
            }
            start = prefix == null ? sorted[i] : prefix[rank];
        }
        Arrays.fill(table, at, table.length, start);
    }

    // latest가 표인 앞부분 뒤에 이벤트 kind를 붙인 에피소드의 빈도입니다. extend(prefix, single(kind), null)와 같습니다.
    // 첫 시각이 0이고 창의 수가 2³¹보다 작아 중간 값은 모두 int에 들어갑니다.
    private long lookup(int[] latest, int kind) throws EpisodeException {
        long count = 0;
        int covered = Integer.MIN_VALUE;
        int end = to[kind];
        for (int block = from[kind]; block < end; block += STOP_MASK + 1) {
            checkStop();
            int until = (int) Math.min(end, block + STOP_MASK + 1L);
            for (int i = block; i < until; i++) {
                int start = latest[ranks[i]];
                int before = sorted[i] - width;
                if (start >= 0 && start > before) {
                    count += start - Math.max(before, covered);
                    covered = start;
                }
            }
        }
        return count;
    }

    private record Found(String premise, String consequent, long count, long premiseCount, int length) {
    }

    private List<Rule> rules(Map<String, Long> counts, BigDecimal confidence, long windows, List<Integer> frequent)
            throws EpisodeException {
        List<Found> found = new ArrayList<>();
        for (Map.Entry<String, Long> e : counts.entrySet()) {
            String episode = e.getKey();
            if (episode.length() < 2) {
                continue;
            }
            checkStop();
            long count = e.getValue();
            BigDecimal whole = BigDecimal.valueOf(count).movePointRight(2);
            for (int i = 1; i < episode.length(); i++) {
                long premiseCount = counts.get(episode.substring(0, i));
                if (whole.compareTo(confidence.multiply(BigDecimal.valueOf(premiseCount))) >= 0) {
                    if (found.size() == MAX_RULES) {
                        throw new EpisodeException(EpisodeCodes.RESULT_LIMIT_RULES);
                    }
                    found.add(new Found(text(episode.substring(0, i), frequent), text(episode.substring(i), frequent),
                            count, premiseCount, episode.length()));
                }
            }
        }
        // 빈도는 2³¹보다 작으므로 곱이 long에 들어갑니다.
        found.sort(((Comparator<Found>) (a, b) -> Long.compare(b.count * a.premiseCount, a.count * b.premiseCount))
                .thenComparing(Comparator.comparingLong(Found::count).reversed())
                .thenComparingInt(Found::length).thenComparing(Found::premise).thenComparing(Found::consequent));
        List<Rule> rules = new ArrayList<>(found.size());
        for (Found f : found) {
            rules.add(new Rule(f.premise, f.consequent, f.count, ratio(f.count, windows),
                    ratio(f.count, f.premiseCount)));
        }
        return rules;
    }

    private String text(String episode, List<Integer> frequent) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < episode.length(); i++) {
            String name = names.get(frequent.get(episode.charAt(i)));
            out.append(i == 0 ? "" : ";").append(name.indexOf(';') < 0 && name.indexOf('"') < 0 ? name
                    : "\"" + name.replace("\"", "\"\"") + "\"");
        }
        return out.toString();
    }

    private static String ratio(long a, long b) {
        return BigDecimal.valueOf(a).divide(BigDecimal.valueOf(b), 6, RoundingMode.HALF_UP).toPlainString();
    }
}
