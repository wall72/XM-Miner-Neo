package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261225-rest-mnode-rules AC-2, AC-3 (REQ-5~REQ-9)
// 저장은 RULE=false와 규칙 스키마를 함께 쓰고, 실행은 202입니다. 저장 값이 맞지 않으면 Run을 부르지 않으며,
// RULE이 true가 아니거나 거래 표가 모자라거나 중지를 받았으면 성공이 아닙니다.
@ExtendWith(OutputCaptureExtension.class)
class RuleNodeRunEndpointTest extends RuleNodeTestBase {

    // 테스트 전용 센티널 예외 메시지(실제 값이 아님).
    private static final String SENTINEL = "XM_SENTINEL_RULE_EXCEPTION_51";

    private final List<CountDownLatch> latches = new ArrayList<>();

    @AfterEach
    void releaseRuns() {
        latches.forEach(CountDownLatch::countDown);
    }

    private static final class Gate {
        final CountDownLatch entered = new CountDownLatch(1);
        final CountDownLatch release = new CountDownLatch(1);

        void pass() {
            entered.countDown();
            try {
                release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private Gate gate() {
        Gate g = new Gate();
        latches.add(g.release);
        return g;
    }

    private static void assertDone(int result, RunStatus s, String what) {
        assertEquals(RunStates.DONE, s.state(), what);
        assertEquals(result, s.result(), what);
    }

    private static void assertFailed(RunStatus s, String what) {
        assertEquals(RunStates.FAILED, s.state(), what);
    }

    private void markComplete(Kind kind, String model) {
        Path file = metaDir().resolve(kind.par(model) + ".meta");
        try {
            String text = Files.readString(file);
            Files.writeString(file, text.replace("[RULE]false", "[RULE]true"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void writeTransIndex(String name, int rows) {
        try {
            Files.createDirectories(projectDir().resolve("index"));
            Files.write(projectDir().resolve("index").resolve(name + ".ridx"), new byte[rows * 5]);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void savingWritesRuleFalseAndSchemaAndARunCompletesIt() throws Exception {
        extractAssociation();
        String h = open(Kind.ASSOCIATION.path);
        assertEquals(204, save(Kind.ASSOCIATION, h, "m", associationValues("m")).status());
        assertEquals("false", stored(Kind.ASSOCIATION, "m", "RULE"));
        assertEquals(home.toString() + "/xmminer/user/", stored(Kind.ASSOCIATION, "m", "PROJECT_PATH"));
        assertEquals("5", XmTestProject.readMetaValue(metaDir().resolve("m_asso_rule.meta"), "NUMBER_OF_COLUMNS"));

        assertDone(0, run(Kind.ASSOCIATION, h, "m"), "run");
        assertEquals("true", stored(Kind.ASSOCIATION, "m", "RULE"));
        assertTrue(ruleStatus(Kind.ASSOCIATION, h, "m"));
        assertEquals("6", "" + value(post(rules(Kind.ASSOCIATION, h, ApiPaths.TRANS_NUMBER), null)));

        assertEquals(204, save(Kind.ASSOCIATION, h, "m", associationValues("m")).status());
        assertEquals("false", stored(Kind.ASSOCIATION, "m", "RULE"));
        assertFalse(ruleStatus(Kind.ASSOCIATION, h, "m"));
    }

    @Test
    void defaultsAndRatiosRunAndZeroRulesAreSuccess() throws Exception {
        extractAssociation();
        String h = open(Kind.ASSOCIATION.path);
        // 노드의 기본값: 20건, 60%. 거래 수(6)보다 큰 건수는 규칙 0개의 성공입니다(D-5).
        Map<String, String> defaults = with(with(associationValues("m"), "MIN_SUP", "20"), "MIN_CONF", "0.6");
        assertEquals(204, save(Kind.ASSOCIATION, h, "m", defaults).status());
        assertDone(0, run(Kind.ASSOCIATION, h, "m"), "defaults");
        assertTrue(ruleStatus(Kind.ASSOCIATION, h, "m"));

        Map<String, String> ratio = with(with(associationValues("r"), "MIN_SUP_TYPE", "1"), "MIN_SUP", "0.5");
        assertEquals(204, save(Kind.ASSOCIATION, h, "r", ratio).status());
        assertDone(0, run(Kind.ASSOCIATION, h, "r"), "ratio");

        Map<String, String> columns = with(with(with(with(associationValues("c"), "DB_TYPE", "1"),
                "TRANSID_FLD", null), "TARGET_FLD", null), "SELECTED_ATTRIBUTES", "TID^Items");
        assertEquals(204, save(Kind.ASSOCIATION, h, "c", columns).status());
        assertDone(0, run(Kind.ASSOCIATION, h, "c"), "columns");
    }

    @Test
    void sequenceRunsOnTheSample() throws Exception {
        extractSequence();
        String h = open(Kind.SEQUENCE.path);
        assertEquals(204, save(Kind.SEQUENCE, h, "m", sequenceValues("m")).status());
        assertDone(0, run(Kind.SEQUENCE, h, "m"), "run");
        assertTrue(ruleStatus(Kind.SEQUENCE, h, "m"));
        assertEquals(5, value(post(rules(Kind.SEQUENCE, h, ApiPaths.TRANS_NUMBER), null)));
    }

    // 레거시는 _nctrans.txt와 _maxLS.txt를 자르지 않고 덮어써, 지난 실행의 나머지가 남습니다.
    @Test
    void aSequenceRerunMatchesAFreshModel() throws Exception {
        extractSequence();
        String h = open(Kind.SEQUENCE.path);
        assertEquals(204, save(Kind.SEQUENCE, h, "m", with(sequenceValues("m"), "MIN_SUP", "1")).status());
        assertDone(0, run(Kind.SEQUENCE, h, "m"), "support 1");
        for (String model : new String[] {"m", "f"}) {
            assertEquals(204, save(Kind.SEQUENCE, h, model, sequenceValues(model)).status());
            assertDone(0, run(Kind.SEQUENCE, h, model), model);
        }

        assertEquals(ruleRows("f"), ruleRows("m"));
        for (String file : new String[] {"data/%s_seq_rule.data", "%s_nctrans.txt", "%s_maxLS.txt"}) {
            assertArrayEquals(Files.readAllBytes(projectDir().resolve(file.formatted("f"))),
                    Files.readAllBytes(projectDir().resolve(file.formatted("m"))), file);
        }
    }

    private String ruleRows(String model) {
        return XmTestProject.readMetaValue(metaDir().resolve(Kind.SEQUENCE.rule(model) + ".meta"),
                "NUMBER_OF_ROWS");
    }

    @Test
    void aLeftoverThatCannotBeDeletedFailsWithoutRun() throws Exception {
        CountingSequence seq = countingSequence();
        extractSequence();
        String h = open(Kind.SEQUENCE.path);
        for (String suffix : new String[] {"_nctrans.txt", "_maxLS.txt"}) {
            String model = "m" + suffix.substring(1, 3);
            assertEquals(204, save(Kind.SEQUENCE, h, model, sequenceValues(model)).status());
            // 비어 있지 않은 폴더는 지워지지 않습니다.
            Files.createDirectories(projectDir().resolve(model + suffix).resolve("kept"));
            assertFailed(run(Kind.SEQUENCE, h, model), suffix);
            assertEquals("false", stored(Kind.SEQUENCE, model, "RULE"), suffix);
        }
        assertEquals(0, seq.runs.get());
    }

    @Test
    void aProjectLinkedOutOfTheAppHomeIsNotCleaned(@TempDir Path outside) throws Exception {
        CountingSequence seq = countingSequence();
        extractSequence();
        String h = open(Kind.SEQUENCE.path);
        assertEquals(204, save(Kind.SEQUENCE, h, "m", sequenceValues("m")).status());
        Path project = projectDir();
        Path moved = outside.resolve("moved");
        Files.writeString(project.resolve("m_nctrans.txt"), "kept");
        // 요청의 이름 검사를 지난 뒤에 프로젝트 폴더가 앱 홈 밖을 가리키게 됩니다.
        seq.beforePrepare = () -> {
            try {
                Files.move(project, moved);
                Files.createSymbolicLink(project, moved);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        };
        assertFailed(run(Kind.SEQUENCE, h, "m"), "linked out");
        assertEquals(0, seq.runs.get());
        assertEquals("kept", Files.readString(moved.resolve("m_nctrans.txt")));
    }

    @Test
    void sequenceThatPassesTheLengthLimitIsNotSuccess() throws Exception {
        extractLongSequence();
        String h = open(Kind.SEQUENCE.path);
        assertEquals(204, save(Kind.SEQUENCE, h, "m", with(sequenceValues("m"), "MIN_SUP", "1")).status());
        assertDone(-1, run(Kind.SEQUENCE, h, "m"), "length limit");
        assertFalse(ruleStatus(Kind.SEQUENCE, h, "m"));
    }

    // SPEC-20261225-sequence-time-order AC-2 (REQ-5): 길이 6까지는 성공이고, 같은 품목의 반복이라도 7이면 성공이 아닙니다.
    @Test
    void sixRepeatsSucceed() throws Exception {
        assertRepeats(6, 0);
    }

    @Test
    void sevenRepeatsAreNotSuccess() throws Exception {
        assertRepeats(7, -1);
    }

    private void assertRepeats(int length, int result) throws Exception {
        extractRepeats(length);
        String h = open(Kind.SEQUENCE.path);
        assertEquals(204, save(Kind.SEQUENCE, h, "m", with(sequenceValues("m"), "MIN_SUP", "1")).status());
        assertDone(result, run(Kind.SEQUENCE, h, "m"), "length " + length);
        assertEquals(result == 0, ruleStatus(Kind.SEQUENCE, h, "m"), "length " + length);
    }

    // SPEC-20261225-sequence-time-order AC-2 (REQ-5): 숫자형 시각이 수가 아니면 실행이 실패합니다.
    @Test
    void aNumericTimeThatIsNotANumberFailsTheSequenceRun() throws Exception {
        extractSequence();
        String h = open(Kind.SEQUENCE.path);
        assertEquals(204, save(Kind.SEQUENCE, h, "m", sequenceValues("m")).status());
        Path input = metaDir().resolve("arc1.meta");
        String text = Files.readString(input);
        // 품목 열을 시각으로 고르면, 형식만 INTEGER로 바꿔도 값이 수가 아닙니다.
        String changed = text.replaceFirst("\\[pid\\]STRING\\^", "[pid]INTEGER^");
        assertFalse(changed.equals(text), "pid의 형식을 바꾸지 못했습니다");
        Files.writeString(input, changed);
        writeStored(Kind.SEQUENCE, "m", with(with(sequenceValues("m"), "TIME_FLD", "pid"), "RULE", "false"));

        assertFailed(run(Kind.SEQUENCE, h, "m"), "not a number");
        assertFalse(ruleStatus(Kind.SEQUENCE, h, "m"));
    }

    @Test
    void storedValuesOutOfRangeFailWithoutRun() throws Exception {
        CountingAssociation asso = countingAssociation();
        extractAssociation();
        String h = open(Kind.ASSOCIATION.path);
        Map<String, String> ratio = with(associationValues("m"), "MIN_SUP_TYPE", "1");
        List<Map<String, String>> bad = List.of(
                with(associationValues("m"), "MIN_SUP", "0"),
                with(associationValues("m"), "MIN_SUP", null),
                with(associationValues("m"), "MIN_SUP_TYPE", "2"),
                with(associationValues("m"), "MIN_CONF", "0.0"),
                with(associationValues("m"), "DB_TYPE", "3"),
                with(associationValues("m"), "TARGET_FLD", "none"),
                with(associationValues("m"), "METAFILE_NAME", "arc9"),
                // 6건의 10%는 0건입니다.
                with(ratio, "MIN_SUP", "0.1"),
                with(ratio, "MIN_SUP", "1.5"));
        for (Map<String, String> values : bad) {
            writeStored(Kind.ASSOCIATION, "m", with(values, "RULE", "true"));
            assertFailed(run(Kind.ASSOCIATION, h, "m"), values.toString());
            assertEquals("false", stored(Kind.ASSOCIATION, "m", "RULE"), values.toString());
        }
        assertEquals(0, asso.runs.get());

        writeStored(Kind.ASSOCIATION, "m", with(ratio, "MIN_SUP", "0.2"));
        assertDone(0, run(Kind.ASSOCIATION, h, "m"), "1 of 6");
        assertEquals(1, asso.runs.get());

        assertFailed(run(Kind.ASSOCIATION, h, "never"), "no parameter file");
        assertFalse(Files.exists(metaDir().resolve("never_asso_par.meta")));
    }

    @Test
    void runAnswersAtOnce() throws Exception {
        CountingAssociation asso = countingAssociation();
        Gate g = gate();
        asso.body = g::pass;
        extractAssociation();
        String h = open(Kind.ASSOCIATION.path);
        save(Kind.ASSOCIATION, h, "m", associationValues("m"));
        long start = System.nanoTime();
        RawHttp.Response r = post(rules(Kind.ASSOCIATION, h, ApiPaths.RUN), model("m"));
        long millis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertEquals(202, r.status(), r.body());
        assertTrue(millis < 1000, "run took " + millis + " ms");
        assertTrue(g.entered.await(10, TimeUnit.SECONDS));
        assertEquals(RunStates.RUNNING, runStatus(Kind.ASSOCIATION.path, h).state());
        g.release.countDown();
        awaitEnd(Kind.ASSOCIATION, h);
    }

    @Test
    void aRunThatLeavesNoRuleOrAShortTransactionTableIsNotSuccess() throws Exception {
        CountingAssociation asso = countingAssociation();
        extractAssociation();
        String h = open(Kind.ASSOCIATION.path);
        save(Kind.ASSOCIATION, h, "m", associationValues("m"));

        // 레거시가 예외를 삼키고 돌아온 경우입니다.
        asso.body = () -> { };
        assertDone(-1, run(Kind.ASSOCIATION, h, "m"), "no rule");

        asso.body = () -> markComplete(Kind.ASSOCIATION, "m");
        assertDone(-1, run(Kind.ASSOCIATION, h, "m"), "no transaction table");
        assertEquals("false", stored(Kind.ASSOCIATION, "m", "RULE"));

        asso.body = () -> {
            writeTransIndex("m_asso_trans", 5);
            markComplete(Kind.ASSOCIATION, "m");
        };
        assertDone(-1, run(Kind.ASSOCIATION, h, "m"), "short transaction table");
        assertEquals("false", stored(Kind.ASSOCIATION, "m", "RULE"));

        asso.body = () -> {
            writeTransIndex("m_asso_trans", 6);
            markComplete(Kind.ASSOCIATION, "m");
        };
        assertDone(0, run(Kind.ASSOCIATION, h, "m"), "complete");
    }

    @Test
    void anExceptionFailsTheRunWithoutLeakingItsText(CapturedOutput output) throws Exception {
        CountingAssociation asso = countingAssociation();
        extractAssociation();
        String h = open(Kind.ASSOCIATION.path);
        save(Kind.ASSOCIATION, h, "m", associationValues("m"));
        asso.body = () -> {
            markComplete(Kind.ASSOCIATION, "m");
            throw new IllegalStateException(SENTINEL);
        };
        assertFailed(run(Kind.ASSOCIATION, h, "m"), "throws");
        assertEquals("false", stored(Kind.ASSOCIATION, "m", "RULE"));
        assertEquals(1, asso.runs.get());
        assertFalse(bodies.toString().contains(SENTINEL));
        assertFalse(output.getAll().contains(SENTINEL));
    }

    @Test
    void stopBeforeTheWorkerReachesRunSkipsRun() throws Exception {
        CountingSequence seq = countingSequence();
        extractSequence();
        for (boolean afterDone : new boolean[] {false}) {
            String h = open(Kind.SEQUENCE.path);
            save(Kind.SEQUENCE, h, "m", sequenceValues("m"));
            Gate g = gate();
            seq.beforePrepare = g::pass;
            assertEquals(202, post(rules(Kind.SEQUENCE, h, ApiPaths.RUN), model("m")).status());
            assertTrue(g.entered.await(10, TimeUnit.SECONDS));
            assertEquals(204, post(rules(Kind.SEQUENCE, h, ApiPaths.STOP_RUNNING), null).status());
            g.release.countDown();
            assertDone(1, awaitEnd(Kind.SEQUENCE, h), "early stop");
            assertEquals(0, seq.runs.get());
            assertEquals("false", stored(Kind.SEQUENCE, "m", "RULE"));

            // 다음 실행은 지난 중지 표시를 물려받지 않습니다.
            seq.beforePrepare = null;
            assertDone(0, run(Kind.SEQUENCE, h, "m"), "next run");
        }
    }

    @Test
    void stopDuringARunOrAfterItDiscardsTheRule() throws Exception {
        CountingSequence seq = countingSequence();
        extractSequence();
        String h = open(Kind.SEQUENCE.path);
        save(Kind.SEQUENCE, h, "m", sequenceValues("m"));
        Gate g = gate();
        seq.body = () -> {
            g.pass();
            writeTransIndex("m_seq_trans", 5);
            markComplete(Kind.SEQUENCE, "m");
        };
        assertEquals(202, post(rules(Kind.SEQUENCE, h, ApiPaths.RUN), model("m")).status());
        assertTrue(g.entered.await(10, TimeUnit.SECONDS));
        assertEquals(204, post(rules(Kind.SEQUENCE, h, ApiPaths.STOP_RUNNING), null).status());
        g.release.countDown();
        assertDone(1, awaitEnd(Kind.SEQUENCE, h), "stop during run");
        assertEquals("false", stored(Kind.SEQUENCE, "m", "RULE"));

        seq.body = null;
        assertDone(0, run(Kind.SEQUENCE, h, "m"), "run");
        assertEquals("true", stored(Kind.SEQUENCE, "m", "RULE"));
        assertEquals(204, post(rules(Kind.SEQUENCE, h, ApiPaths.STOP_RUNNING), null).status());
        assertEquals("false", stored(Kind.SEQUENCE, "m", "RULE"));
    }
}
