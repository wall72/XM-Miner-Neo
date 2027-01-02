package xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

// Episode Rule의 계산기(SPEC-20270102-episode-rule D-1~D-11). 아직 구현이 없는 틀입니다.
final class EpisodeMiner {

    static final int MAX_ROWS = 1_000_000;
    static final int MAX_EVENTS = 100_000;
    static final long MAX_WINDOWS = Integer.MAX_VALUE;
    static final int MAX_CANDIDATES = 200_000;
    static final int MAX_RULES = 100_000;

    record Rule(String premise, String consequent, long count, String support, String confidence) {
    }

    EpisodeMiner(BooleanSupplier stopped) {
    }

    void add(long time, String event) throws EpisodeException {
    }

    List<Rule> mine(long width, BigDecimal frequency, BigDecimal confidence, int maxLength, IntConsumer progress)
            throws EpisodeException {
        return List.of();
    }
}
