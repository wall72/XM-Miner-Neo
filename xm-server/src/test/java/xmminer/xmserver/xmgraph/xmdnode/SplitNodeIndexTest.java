package xmminer.xmserver.xmgraph.xmdnode;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntSupplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// 샘플링과 분할의 실행이 만드는 행 색인입니다. 입력을 읽지 못하거나 출력을 쓰지 못하면 Run이 예외로 끝나고 이전 결과가
// 남습니다. 성공하면 메타의 NUMBER_OF_ROWS만큼만 씁니다.
class SplitNodeIndexTest {

    private static final String PRJ = "prj";
    private static final int RANDOM = 0;
    private static final int CLUSTER = 1;
    private static final int SYSTEMATIC = 2;

    // 입력 arc1, 출력 arc2(분할은 arc3도)입니다.
    enum Kind {
        SAMPLING, PARTITIONING
    }

    @TempDir
    Path outside;

    private XmTestProject p;
    // KeepRunning이 이만큼 true를 돌려준 뒤 중지됩니다.
    private int stopAfter = Integer.MAX_VALUE;
    private Object lastRun;

    @BeforeEach
    void open(@TempDir Path tmp) {
        p = new XmTestProject(tmp, PRJ);
    }

    @AfterEach
    void close() {
        p.close();
    }

    private void extract(int rows) throws IOException {
        List<String> lines = new ArrayList<>(List.of("id,twice"));
        IntStream.rangeClosed(1, rows).forEach(i -> lines.add(i + "," + i * 2));
        Files.write(p.sourceDir().resolve("rows.csv"), lines);
        assertEquals(rows, p.extractCsv("rows.csv", 1, XmTestProject.types("id", "INTEGER", "twice", "INTEGER"), true,
                "yyyy-MM-dd"));
    }

    private static void editSampling(String input, String output, int want, int method, int replacement,
            int clusters) {
        XMBDNodeSampling edit = new XMBDNodeSampling();
        assertEquals(0, edit.setFileStatus(PRJ, input, output, "edit"));
        edit.setSamplingNumber(want);
        edit.setSelectedIndex(method);
        edit.setCheckBoxValue(replacement);
        edit.setClusteringNumber(clusters);
        edit.close();
    }

    private static void editPartitioning(String input, int training, int validation) {
        XMBDNodePartitioning edit = new XMBDNodePartitioning();
        assertEquals(0, edit.setFileStatus(PRJ, input, "arc2", "arc3", "edit"));
        edit.setSelectedIndex(0);
        edit.setTrainingNumber(training);
        edit.setValidationNumber(validation);
        edit.close();
    }

    private static void editRanges(int training, String[][] trainingRanges, int validation,
            String[][] validationRanges) {
        XMBDNodePartitioning edit = new XMBDNodePartitioning();
        assertEquals(0, edit.setFileStatus(PRJ, "arc1", "arc2", "arc3", "edit"));
        edit.setSelectedIndex(1);
        edit.setTrainingValue(trainingRanges);
        edit.setValidationValue(validationRanges);
        edit.setTrainingNumber(training);
        edit.setValidationNumber(validation);
        edit.close();
    }

    private static void edit(Kind kind) {
        if (kind == Kind.SAMPLING) {
            editSampling("arc1", "arc2", 8, RANDOM, 0, 1);
        } else {
            editPartitioning("arc1", 12, 8);
        }
    }

    // 실행이 던진 예외이고, 정상으로 끝나면 null입니다. 끝나지 않는 실행은 중지하고 테스트를 실패로 합니다.
    private Throwable run(Kind kind, String input, Random random) throws Exception {
        IntSupplier run;
        Runnable stop;
        if (kind == Kind.SAMPLING) {
            XMBDNodeSampling node = new XMBDNodeSampling() {
                private int asked;

                @Override
                public boolean KeepRunning() {
                    return super.KeepRunning() && asked++ < stopAfter;
                }
            };
            assertEquals(0, node.setFileStatus(PRJ, input, "arc2", "run"));
            setRandom(node, XMBDNodeSampling.class, random);
            node.GetPBMin();
            node.GetPBMax();
            run = node::Run;
            stop = node::StopRunning;
            lastRun = node;
        } else {
            XMBDNodePartitioning node = new XMBDNodePartitioning() {
                private int asked;

                @Override
                public boolean KeepRunning() {
                    return super.KeepRunning() && asked++ < stopAfter;
                }
            };
            assertEquals(0, node.setFileStatus(PRJ, input, "arc2", "arc3", "run"));
            setRandom(node, XMBDNodePartitioning.class, random);
            node.GetPBMin();
            node.GetPBMax();
            run = node::Run;
            stop = node::StopRunning;
            lastRun = node;
        }
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicReference<Integer> result = new AtomicReference<>();
        Thread thread = new Thread(() -> {
            try {
                result.set(run.getAsInt());
            } catch (Throwable e) {
                failure.set(e);
            }
        });
        thread.setDaemon(true);
        thread.start();
        thread.join(10_000);
        if (thread.isAlive()) {
            stop.run();
            thread.join(10_000);
            fail("the run did not end");
        }
        if (failure.get() == null) {
            assertEquals(0, result.get());
        }
        return failure.get();
    }

    private static void setRandom(Object node, Class<?> owner, Random random) throws ReflectiveOperationException {
        if (random != null) {
            Field rand = owner.getDeclaredField("rand");
            rand.setAccessible(true);
            rand.set(node, random);
        }
    }

    private void assertRuns(Kind kind, String input) throws Exception {
        assertNull(run(kind, input, null));
    }

    // meta, data, index 폴더의 모든 파일과 내용입니다.
    private Map<String, String> files() throws IOException {
        Map<String, String> files = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(p.projectDir())) {
            for (Path f : (Iterable<Path>) walk::iterator) {
                files.put(p.projectDir().relativize(f).toString(),
                        Files.isRegularFile(f) ? Arrays.toString(Files.readAllBytes(f)) : "");
            }
        }
        return files;
    }

    // 실행이 실패하고, 실행 전의 파일이 하나도 바뀌거나 늘지 않습니다.
    private void assertFailsAndKeepsEverything(Kind kind, String input) throws Exception {
        Map<String, String> before = files();

        assertNotNull(run(kind, input, null), "the run reported success");

        assertEquals(before.keySet(), files().keySet());
        assertEquals(before, files());
        assertFalse(lastRun instanceof XMBDNodeSampling s ? s.IsRunning() : ((XMBDNodePartitioning) lastRun).IsRunning(),
                "still running");
    }

    private void runOnce(Kind kind) throws Exception {
        extract(20);
        edit(kind);
        assertRuns(kind, "arc1");
    }

    private void setMeta(String arc, String key, String value) throws IOException {
        List<String> lines = new ArrayList<>(Files.readAllLines(p.meta(arc)));
        lines.replaceAll(l -> l.startsWith("[" + key + "]") ? "[" + key + "]" + value : l);
        Files.write(p.meta(arc), lines);
    }

    private static byte[] index(int width, int... rows) {
        byte[] bytes = new byte[rows.length * width];
        for (int i = 0; i < rows.length; i++) {
            for (int j = 0, rest = rows[i]; j < width; j++, rest >>= 7) {
                bytes[i * width + j] = (byte) (rest & 127);
            }
        }
        return bytes;
    }

    // 결과 행의 id입니다.
    private List<Integer> ids(String arc) {
        return TableDump.readRows(PRJ, arc).stream().map(r -> Integer.parseInt(r.substring(0, r.indexOf('|'))))
                .toList();
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void aMissingInputIndexFailsTheRun(Kind kind) throws Exception {
        runOnce(kind);
        Files.delete(p.index("arc1.nidx"));

        assertFailsAndKeepsEverything(kind, "arc1");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void aMissingInputIndexFailsTheFirstRun(Kind kind) throws Exception {
        extract(20);
        edit(kind);
        Files.delete(p.index("arc1.nidx"));

        assertFailsAndKeepsEverything(kind, "arc1");
    }

    @ParameterizedTest
    @CsvSource({"SAMPLING,0", "SAMPLING,10", "SAMPLING,19", "PARTITIONING,0", "PARTITIONING,10", "PARTITIONING,19"})
    void aCutInputIndexFailsTheRun(Kind kind, int bytes) throws Exception {
        runOnce(kind);
        Files.write(p.index("arc1.nidx"), Arrays.copyOf(Files.readAllBytes(p.index("arc1.nidx")), bytes));

        assertFailsAndKeepsEverything(kind, "arc1");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void anInputIndexBeyondTheDataFailsTheRun(Kind kind) throws Exception {
        runOnce(kind);
        Files.write(p.index("arc1.nidx"), index(1, IntStream.rangeClosed(2, 21).toArray()));

        assertFailsAndKeepsEverything(kind, "arc1");
    }

    // 분할은 두 출력 가운데 하나만 놓을 수 없어도 둘 다 이전 결과가 남습니다.
    @ParameterizedTest
    @CsvSource({"SAMPLING,arc2", "PARTITIONING,arc2", "PARTITIONING,arc3"})
    void anOutputIndexThatCannotBeWrittenFailsTheRun(Kind kind, String blocked) throws Exception {
        runOnce(kind);
        Files.delete(p.index(blocked + ".nidx"));
        Files.createDirectories(p.index(blocked + ".nidx").resolve("keep"));

        assertFailsAndKeepsEverything(kind, "arc1");
    }

    // 예전에는 이미 고른 행을 이 파일로 확인했습니다. 쓰지 못하면 같은 행을 다시 고르고도 성공이었습니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void aBlockedCheckFileDoesNotRepeatRows(Kind kind) throws Exception {
        extract(20);
        if (kind == Kind.SAMPLING) {
            editSampling("arc1", "arc2", 20, RANDOM, 0, 1);
        } else {
            editPartitioning("arc1", 12, 8);
        }
        Files.createDirectories(p.index("rcheck.indx").resolve("keep"));

        assertRuns(kind, "arc1");

        List<Integer> ids = new ArrayList<>(ids("arc2"));
        if (kind == Kind.PARTITIONING) {
            ids.addAll(ids("arc3"));
        }
        assertEquals(IntStream.rangeClosed(1, 20).boxed().toList(), ids.stream().sorted().toList());
    }

    @ParameterizedTest
    @CsvSource({"SAMPLING,../index/arc1", "PARTITIONING,../index/arc1", "SAMPLING,missing", "PARTITIONING,missing"})
    void anUnsafeOrMissingIndexNameFailsTheRun(Kind kind, String name) throws Exception {
        runOnce(kind);
        setMeta("arc1", "ROW_INDEX", name);

        assertFailsAndKeepsEverything(kind, "arc1");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void anInputIndexOutsideTheProjectFailsTheRun(Kind kind) throws Exception {
        runOnce(kind);
        Path elsewhere = outside.resolve("arc1.nidx");
        Files.move(p.index("arc1.nidx"), elsewhere);
        Files.createSymbolicLink(p.index("arc1.nidx"), elsewhere);

        assertFailsAndKeepsEverything(kind, "arc1");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void aLinkInTheOutputPlaceIsReplacedAndNotFollowed(Kind kind) throws Exception {
        runOnce(kind);
        Path elsewhere = Files.writeString(outside.resolve("other"), "keep");
        Files.delete(p.index("arc2.nidx"));
        Files.createSymbolicLink(p.index("arc2.nidx"), elsewhere);

        assertRuns(kind, "arc1");

        assertEquals("keep", Files.readString(elsewhere));
        assertTrue(Files.isRegularFile(p.index("arc2.nidx"), LinkOption.NOFOLLOW_LINKS));
    }

    // 실행하지 않은 Data Query의 출력처럼, 입력 메타의 ROW_INDEX가 다른 arc의 색인을 가리킵니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void theIndexNamedByTheInputIsRead(Kind kind) throws Exception {
        extract(20);
        Files.copy(p.meta("arc1"), p.meta("arc4"));
        Files.write(p.index("arc4.nidx"), index(1, IntStream.range(0, 20).map(i -> 1).toArray()));
        if (kind == Kind.SAMPLING) {
            editSampling("arc4", "arc2", 20, RANDOM, 0, 1);
        } else {
            editPartitioning("arc4", 20, 0);
        }

        assertRuns(kind, "arc4");

        assertEquals(20, Set.copyOf(ids("arc2")).size());
    }

    // 행 수보다 번호가 많이 남은 색인입니다. 크기를 행 수로 나누면 폭이 3이 되어 다른 행을 고릅니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void aSurplusInputIndexIsReadWithItsOwnWidth(Kind kind) throws Exception {
        extract(199);
        Files.copy(p.meta("arc1"), p.meta("arc4"));
        setMeta("arc4", "ROW_INDEX", "arc4");
        setMeta("arc4", "NUMBER_OF_ROWS", "100");
        Files.write(p.index("arc4.nidx"), index(2, IntStream.rangeClosed(1, 199).toArray()));
        if (kind == Kind.SAMPLING) {
            editSampling("arc4", "arc2", 100, RANDOM, 0, 1);
        } else {
            editPartitioning("arc4", 60, 40);
        }

        assertRuns(kind, "arc4");

        List<Integer> ids = new ArrayList<>(ids("arc2"));
        if (kind == Kind.PARTITIONING) {
            ids.addAll(ids("arc3"));
        }
        assertEquals(IntStream.rangeClosed(1, 100).boxed().toList(), ids.stream().sorted().toList());
    }

    @ParameterizedTest
    @CsvSource({
        // 개수 0, 행 수보다 큰 개수
        "0,0,0,1", "0,0,1,1", "0,1,0,2", "0,2,0,1", "0,2,1,1", "21,0,0,1", "21,1,0,2", "21,2,0,1", "21,2,1,1",
        // 군집 수 0, 행 수보다 큰 군집 수, 군집의 행보다 큰 몫
        "5,1,0,0", "5,1,1,0", "5,1,0,21", "5,1,1,21", "20,1,0,3",
        // 없는 방식
        "5,3,0,1"})
    void aSamplingThatCannotBeTakenFailsTheRun(int want, int method, int replacement, int clusters) throws Exception {
        runOnce(Kind.SAMPLING);
        editSampling("arc1", "arc2", want, method, replacement, clusters);

        assertFailsAndKeepsEverything(Kind.SAMPLING, "arc1");
    }

    @ParameterizedTest
    @CsvSource({"12,9", "21,0", "0,21", "-1,5", "5,-1"})
    void aPartitionLargerThanTheInputFailsTheRun(int training, int validation) throws Exception {
        runOnce(Kind.PARTITIONING);
        editPartitioning("arc1", training, validation);

        assertFailsAndKeepsEverything(Kind.PARTITIONING, "arc1");
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void anInputWithoutRowsFailsTheRun(Kind kind) throws Exception {
        runOnce(kind);
        setMeta("arc1", "NUMBER_OF_ROWS", "0");
        Files.write(p.index("arc1.nidx"), new byte[0]);
        if (kind == Kind.PARTITIONING) {
            editPartitioning("arc1", 0, 0);
        }

        assertFailsAndKeepsEverything(kind, "arc1");
    }

    // 순차 분할의 구간이 입력을 벗어나거나 메타의 행 수와 다릅니다.
    @ParameterizedTest
    @CsvSource({"15,21,7", "0,6,7", "1,7,8", "1,7,6"})
    void aRangeThatDoesNotFitFailsTheRun(String from, String to, int training) throws Exception {
        runOnce(Kind.PARTITIONING);
        editRanges(training, new String[][] {{from, to}}, 5, new String[][] {{"10", "14"}});

        assertFailsAndKeepsEverything(Kind.PARTITIONING, "arc1");
    }

    @Test
    void rangesAreWrittenInOrder() throws Exception {
        extract(20);
        editRanges(5, new String[][] {{"3", "5"}, {"9", "10"}}, 3, new String[][] {{"18", "20"}});

        assertRuns(Kind.PARTITIONING, "arc1");

        assertEquals(List.of(3, 4, 5, 9, 10), ids("arc2"));
        assertEquals(List.of(18, 19, 20), ids("arc3"));
    }

    // 중지한 실행은 이전 결과를 바꾸지 않습니다. 마지막 행을 고른 바로 뒤에 중지한 경우도 같습니다.
    @ParameterizedTest
    @CsvSource({"SAMPLING,0", "SAMPLING,5", "SAMPLING,8", "PARTITIONING,0", "PARTITIONING,5", "PARTITIONING,15"})
    void aStoppedRunKeepsThePreviousResult(Kind kind, int after) throws Exception {
        runOnce(kind);
        Map<String, String> before = files();
        stopAfter = after;

        assertNull(run(kind, "arc1", null));

        assertEquals(before, files());
    }

    // 같은 첫 번호에서 앞의 want개가 예전과 같고, 그 뒤에 더 쓰지 않습니다.
    @ParameterizedTest
    @CsvSource({"300,40,0,2", "300,40,6,2", "300,1,299,2", "199,100,0,2", "100,30,2,1", "20,20,0,1", "20,7,1,1"})
    void systematicSamplingWritesTheRequestedRows(int total, int want, int start, int width) throws Exception {
        extract(total);
        editSampling("arc1", "arc2", want, SYSTEMATIC, 0, 1);

        assertNull(run(Kind.SAMPLING, "arc1", new Random() {
            @Override
            public int nextInt(int bound) {
                assertEquals(total / want, bound);
                return start;
            }
        }));

        assertEquals((long) want * width, Files.size(p.index("arc2.nidx")));
        int step = total / want;
        assertEquals(IntStream.range(0, want).mapToObj(i -> start + 1 + i * step).toList(), ids("arc2"));
    }

    // 고치기 전의 실행에서 얻은 값입니다. 같은 난수에서 고르는 행과 순서가 그대로여야 합니다.
    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {"0;0;1;[17, 5, 6, 1, 15, 9, 10, 11]", "0;1;1;[17, 5, 6, 5, 1, 15, 9, 10]",
        "1;0;3;[5, 3, 4, 11, 7, 8, 16, 19]", "1;1;3;[5, 3, 4, 11, 7, 7, 13, 1]"})
    void theSameRandomNumbersSelectTheSameRows(int method, int replacement, int clusters, String expected)
            throws Exception {
        extract(20);
        editSampling("arc1", "arc2", 8, method, replacement, clusters);

        assertNull(run(Kind.SAMPLING, "arc1", new Random(7)));

        assertEquals(8, Files.size(p.index("arc2.nidx")));
        assertEquals(expected, ids("arc2").toString());
    }

    // 무작위 분할은 난수의 순서대로, 아직 고르지 않은 행을 훈련에 먼저 채우고 이어서 검증에 채웁니다.
    @ParameterizedTest
    @CsvSource({"20,12,8", "20,12,6", "20,12,0", "20,0,5", "300,200,50", "300,200,1"})
    void aPartitionWritesTheRequestedRows(int total, int training, int validation) throws Exception {
        extract(total);
        editPartitioning("arc1", training, validation);

        assertNull(run(Kind.PARTITIONING, "arc1", new Random(7)));

        int width = total < 128 ? 1 : 2;
        assertEquals((long) training * width, Files.size(p.index("arc2.nidx")));
        assertEquals((long) validation * width, Files.size(p.index("arc3.nidx")));
        Random random = new Random(7);
        Set<Integer> drawn = new LinkedHashSet<>();
        while (drawn.size() < training + validation) {
            drawn.add(random.nextInt(total) + 1);
        }
        List<Integer> both = new ArrayList<>(ids("arc2"));
        both.addAll(ids("arc3"));
        assertEquals(List.copyOf(drawn), both);
    }

    // 프로젝트를 다시 연 뒤에는 설정 창을 거치지 않은 핸들로 실행하고, 클라이언트는 실행 뒤 늘 close를 부릅니다.
    @Test
    void closingAHandleThatOnlyRanKeepsTheSettings() throws Exception {
        extract(20);
        edit(Kind.SAMPLING);
        assertRuns(Kind.SAMPLING, "arc1");
        Map<String, String> before = files();

        assertDoesNotThrow(() -> ((XMBDNodeSampling) lastRun).close());

        assertEquals(before, files());
    }

    // 데이터의 행 수를 알 수 없으면 번호가 맞는지 확인할 수 없습니다.
    @ParameterizedTest
    @EnumSource(Kind.class)
    void missingDataFailsTheRun(Kind kind) throws Exception {
        runOnce(kind);
        Files.delete(p.index("arc1.cidx"));

        assertFailsAndKeepsEverything(kind, "arc1");
    }

    @Test
    void readFailuresCarryNoValueFromTheMeta() throws Exception {
        runOnce(Kind.SAMPLING);
        setMeta("arc1", "ROW_INDEX", "../SENTINEL");

        Throwable failure = run(Kind.SAMPLING, "arc1", null);

        assertTrue(failure instanceof UncheckedIOException, String.valueOf(failure));
        assertFalse(failure.toString().contains("SENTINEL"), failure.toString());
    }
}
