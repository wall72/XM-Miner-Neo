package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;

// SPEC-20261224-rest-dnode-split AC-5 (REQ-1, REQ-11, REQ-12)
// 같은 샘플을 추출한 프로젝트 둘에서 같은 시나리오를 같은 프로세스 안 레거시 객체(prjA)와 REST 프록시(prjB)로 돌려
// 반환 값과 쓴 파일을 비교합니다. 순차 분할은 바이트가 같아야 하고, 난수를 쓰는 분할·추출은 크기·서로소·부분집합을 봅니다.
class RemoteSplitNodeEquivalenceTest {

    private static final Map<String, String> TYPES = Map.of("ID", "INTEGER", "age", "INTEGER");

    private FakeDNodeServer fake;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
    }

    private static void startEmbedded() {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    // 두 클래스는 메서드 이름과 시그니처가 같으므로 이름과 인자 수로 부릅니다(테스트 전용).
    private static Object call(Object target, String name, Object... args) {
        for (Method m : target.getClass().getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                try {
                    return m.invoke(target, args);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                } catch (InvocationTargetException e) {
                    throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
                }
            }
        }
        throw new IllegalArgumentException("no method " + name + "/" + args.length);
    }

    private static String show(Object value) {
        return value instanceof Object[] array ? Arrays.deepToString(array) : String.valueOf(value);
    }

    private static void add(List<String> dump, Object target, String name, Object... args) {
        dump.add(name + " " + show(call(target, name, args)));
    }

    private static void run(List<String> dump, Object target) {
        add(dump, target, "getColumnList");
        add(dump, target, "getTotalRows");
        add(dump, target, "GetPBMin");
        add(dump, target, "GetPBMax");
        add(dump, target, "Run");
        add(dump, target, "IsRunning");
        add(dump, target, "GetPBValue");
    }

    private static List<String> partitioning(Object t, String project, int tab) {
        List<String> d = new ArrayList<>();
        add(d, t, "setFileStatus", project, "arc1", "arc2", "arc3", "edit");
        add(d, t, "getTotalRows");
        add(d, t, "getColumnList");
        add(d, t, "calNumToPer", 7);
        add(d, t, "calPerToNum", 35);
        call(t, "setSelectedIndex", tab);
        if (tab == 1) {
            call(t, "setTrainingValue", (Object) new String[][] {{"3", "9"}});
            call(t, "setValidationValue", (Object) new String[][] {{"10", "14"}});
        }
        call(t, "setTrainingNumber", 7);
        call(t, "setValidationNumber", 5);
        call(t, "close");
        add(d, t, "setFileStatus", project, "arc1", "arc2", "arc3", "run");
        run(d, t);
        return d;
    }

    private static List<String> sampling(Object t, String project, int tab, int replacement) {
        List<String> d = new ArrayList<>();
        add(d, t, "setFileStatus", project, "arc1", "arc2", "edit");
        add(d, t, "getTotalRows");
        add(d, t, "getColumnList");
        add(d, t, "calNumToPer", 6);
        add(d, t, "calPerToNum", 35);
        add(d, t, "calKValue", 6);
        call(t, "setClusteringNumber", 3);
        call(t, "setSelectedIndex", tab);
        call(t, "setSamplingNumber", 6);
        call(t, "setCheckBoxValue", replacement);
        call(t, "close");
        add(d, t, "setFileStatus", project, "arc1", "arc2", "run");
        run(d, t);
        return d;
    }

    private static byte[] read(TestHome home, String project, String file) {
        try {
            return Files.readAllBytes(home.projectDir(project).resolve(file));
        } catch (IOException e) {
            throw new AssertionError("missing " + project + "/" + file, e);
        }
    }

    // nidx를 행마다의 바이트 조각으로 나눕니다. 조각 길이는 arc1.nidx 크기 / 전체 행 수입니다.
    private static List<String> records(TestHome home, String project, String arc, int width) {
        byte[] all = read(home, project, "index/" + arc + ".nidx");
        assertEquals(0, all.length % width, arc + " length");
        List<String> out = new ArrayList<>();
        for (int i = 0; i < all.length; i += width) {
            out.add(HexFormat.of().formatHex(all, i, i + width));
        }
        return out;
    }

    private static int width(TestHome home, String project, long rows) {
        return (int) (read(home, project, "index/arc1.nidx").length / rows);
    }

    private static long prepare(TestHome home) {
        long rows = home.extract("prjA", "cosmetic.csv", TYPES);
        assertEquals(rows, home.extract("prjB", "cosmetic.csv", TYPES));
        assertTrue(rows >= 20);
        return rows;
    }

    private static void assertSameFile(TestHome home, String file) {
        assertArrayEquals(read(home, "prjA", file), read(home, "prjB", file), file);
    }

    @Test
    void sequentialPartitioningWritesTheSameFiles(@TempDir Path dir) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            List<String> local = partitioning(new XMBDNodePartitioning(), "prjA", 1);
            List<String> remote = assertDoesNotThrow(() -> partitioning(new RemoteDNodePartitioning(), "prjB", 1));
            assertEquals(local, remote);
            for (String file : new String[] {"meta/arc1.meta", "meta/arc2.meta", "meta/arc3.meta", "index/arc2.nidx",
                    "index/arc3.nidx"}) {
                assertSameFile(home, file);
            }
        }
    }

    @Test
    void randomPartitioningWritesDisjointSubsetsOfTheSameSizes(@TempDir Path dir) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            long rows = prepare(home);
            List<String> local = partitioning(new XMBDNodePartitioning(), "prjA", 0);
            List<String> remote = assertDoesNotThrow(() -> partitioning(new RemoteDNodePartitioning(), "prjB", 0));
            assertEquals(local, remote);
            for (String file : new String[] {"meta/arc1.meta", "meta/arc2.meta", "meta/arc3.meta"}) {
                assertSameFile(home, file);
            }
            for (String project : new String[] {"prjA", "prjB"}) {
                int width = width(home, project, rows);
                Set<String> all = new HashSet<>(records(home, project, "arc1", width));
                List<String> training = records(home, project, "arc2", width);
                List<String> validation = records(home, project, "arc3", width);
                assertEquals(7, training.size());
                // 학습과 검증의 합이 전체보다 적어도 검증은 설정한 수만큼입니다.
                assertEquals(5, validation.size());
                Set<String> union = new HashSet<>(training);
                union.addAll(validation);
                assertEquals(12, union.size(), "training and validation are disjoint");
                assertTrue(all.containsAll(union), "both are subsets");
            }
        }
    }

    private void assertSampling(Path dir, int tab, int replacement) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            long rows = prepare(home);
            List<String> local = sampling(new XMBDNodeSampling(), "prjA", tab, replacement);
            List<String> remote = assertDoesNotThrow(
                    () -> sampling(new RemoteDNodeSampling(), "prjB", tab, replacement));
            assertEquals(local, remote);
            assertSameFile(home, "meta/arc1.meta");
            assertSameFile(home, "meta/arc2.meta");
            for (String project : new String[] {"prjA", "prjB"}) {
                int width = width(home, project, rows);
                Set<String> all = new HashSet<>(records(home, project, "arc1", width));
                List<String> sample = records(home, project, "arc2", width);
                assertEquals(6, sample.size());
                if (tab == 2) {
                    // 체계적 추출은 첫 번호(1~K)부터 K행마다 하나씩입니다.
                    List<String> source = records(home, project, "arc1", width);
                    int k = (int) rows / 6;
                    int first = source.indexOf(sample.get(0));
                    assertTrue(first < k, "first " + first);
                    for (int i = 0; i < 6; i++) {
                        assertEquals(source.get(first + i * k), sample.get(i), "systematic " + i);
                    }
                }
                assertTrue(all.containsAll(sample), "sample is a subset");
                if (replacement == 0) {
                    assertEquals(sample.size(), new HashSet<>(sample).size(), "no row twice");
                }
            }
        }
    }

    @Test
    void simpleSamplingWithoutReplacement(@TempDir Path dir) {
        assertSampling(dir, 0, 0);
    }

    @Test
    void simpleSamplingWithReplacement(@TempDir Path dir) {
        assertSampling(dir, 0, 1);
    }

    @Test
    void clusterSamplingWithoutReplacement(@TempDir Path dir) {
        assertSampling(dir, 1, 0);
    }

    @Test
    void systematicSampling(@TempDir Path dir) {
        assertSampling(dir, 2, 0);
    }

    @Test
    void zeroSampleNumberForKValueThrows(@TempDir Path dir) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            RemoteDNodeSampling remote = new RemoteDNodeSampling();
            assertEquals(0, remote.setFileStatus("prjB", "arc1", "arc2", "edit"));
            XmApiException e = assertThrows(XmApiException.class, () -> remote.calKValue(0));
            assertEquals(ErrorCodes.INTERNAL, e.code());
        }
    }

    @Test
    void noRequestBeforeTheFirstCallAndOneHandlePerInstance() throws IOException {
        fake = new FakeDNodeServer(1, 20, FakeDNodeServer.Outcome.DONE);
        fake.start();
        RemoteDNodePartitioning p = new RemoteDNodePartitioning();
        RemoteDNodeSampling s = new RemoteDNodeSampling();
        assertEquals(List.of(), fake.paths);
        assertEquals(20, p.getTotalRows());
        assertEquals(20, p.getTotalRows());
        assertEquals(20, s.getTotalRows());
        assertEquals(20, s.getTotalRows());
        assertEquals(1, fake.count(ApiPaths.PARTITIONINGS));
        assertEquals(1, fake.count(ApiPaths.SAMPLINGS));
        assertEquals(4, fake.count(ApiPaths.TOTAL_ROWS));
    }

    @Test
    void refusedCallsThrowInsteadOfMakingUpValues() throws IOException {
        fake = new FakeDNodeServer(1, 20, FakeDNodeServer.Outcome.BUSY);
        fake.start();
        RemoteDNodePartitioning p = new RemoteDNodePartitioning();
        RemoteDNodeSampling s = new RemoteDNodeSampling();
        XmApiException e = assertThrows(XmApiException.class, p::getTotalRows);
        assertEquals(ErrorCodes.BUSY, e.code());
        assertThrows(XmApiException.class, () -> p.setFileStatus("p", "a", "b", "c", "edit"));
        assertThrows(XmApiException.class, () -> p.setTrainingNumber(1));
        assertThrows(XmApiException.class, p::getColumnList);
        assertThrows(XmApiException.class, p::Run);
        assertThrows(XmApiException.class, s::getTotalRows);
        assertThrows(XmApiException.class, s::close);
        assertThrows(XmApiException.class, s::GetPBValue);
        assertThrows(XmApiException.class, s::Run);
    }
}
