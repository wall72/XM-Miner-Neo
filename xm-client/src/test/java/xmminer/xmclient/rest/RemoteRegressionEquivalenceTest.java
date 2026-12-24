package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmserver.xmgraph.xmmnode.xmmnoderegression.XMBMNodeRegression;

// SPEC-20261224-rest-mnode-regression AC-5 (REQ-1, REQ-12)
// REST 경로의 계수·제곱합·반환값·쓴 파일이 같은 프로세스 안 레거시 객체와 같습니다. 첫 호출 전에는 HTTP가 없습니다.
class RemoteRegressionEquivalenceTest {

    private static final String PRJ = "prj";
    private static final String[] X = {"x", "w"};

    private TestHome home;
    private FakeRegressionServer fake;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
        if (home != null) {
            home.close();
        }
    }

    private void realServer(Path dir, String csv) {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(dir);
        RegressionNodeFields.extract(home, dir, csv, RegressionNodeFields.TYPES);
    }

    @Test
    void nothingIsSentBeforeTheFirstServerCall() throws IOException {
        fake = new FakeRegressionServer(FakeRegressionServer.Outcome.DONE);
        fake.start();
        RemoteMNodeRegression node = new RemoteMNodeRegression();
        node.Initialize(PRJ, "arc1");
        node.InitializeRunning();
        node.FinalizeRunning();
        node.Finalize();
        assertEquals(List.of(), fake.paths);
        assertEquals(0, node.SetSchema("arc2", "y", new String[] {"x"}, true));
        assertEquals(1, fake.count(ApiPaths.REGRESSIONS));
        assertEquals(2, fake.paths.size());
    }

    private Path project() {
        return home.projectDir(PRJ);
    }

    private void restore(Map<String, byte[]> files) {
        try (Stream<Path> s = Files.walk(project())) {
            for (Path f : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                if (!files.containsKey(project().relativize(f).toString())) {
                    Files.delete(f);
                }
            }
            for (Map.Entry<String, byte[]> e : files.entrySet()) {
                Files.write(project().resolve(e.getKey()), e.getValue());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void assertSameFiles(Map<String, byte[]> expected, Map<String, byte[]> actual) {
        assertEquals(expected.keySet(), actual.keySet());
        expected.forEach((name, bytes) -> assertArrayEquals(bytes, actual.get(name), name));
    }

    private record Outcome(int ret, double[] b, double[] ss, Map<String, byte[]> files) {
    }

    private Outcome inProcess(String[] x, boolean intercept) {
        XMBMNodeRegression local = new XMBMNodeRegression();
        local.Initialize(PRJ, "arc1");
        local.InitializeRunning();
        int ret = local.Run("arc2", "y", x, intercept);
        local.Finalize();
        return new Outcome(ret, local.GetResultB(), local.GetResultSS(), NeuralNodeFields.snapshot(project()));
    }

    private Outcome remote(String[] x, boolean intercept) {
        RemoteMNodeRegression node = new RemoteMNodeRegression();
        Outcome[] result = new Outcome[1];
        assertDoesNotThrow(() -> {
            node.Initialize(PRJ, "arc1");
            node.InitializeRunning();
            int ret = node.Run("arc2", "y", x, intercept);
            double[] b = node.GetResultB();
            double[] ss = node.GetResultSS();
            node.FinalizeRunning();
            node.Finalize();
            result[0] = new Outcome(ret, b, ss, NeuralNodeFields.snapshot(project()));
        });
        return result[0];
    }

    private Outcome assertSameRun(String[] x, boolean intercept) {
        Map<String, byte[]> start = NeuralNodeFields.snapshot(project());
        Outcome local = inProcess(x, intercept);
        restore(start);
        Outcome rest = remote(x, intercept);
        String what = Arrays.toString(x) + " intercept " + intercept;
        assertEquals(local.ret(), rest.ret(), what);
        assertEquals(0, local.ret(), what);
        assertArrayEquals(local.b(), rest.b(), what);
        assertArrayEquals(local.ss(), rest.ss(), what);
        assertTrue(local.files().containsKey("data/arc2.data"), what);
        assertSameFiles(local.files(), rest.files());
        restore(start);
        return rest;
    }

    @Test
    void schemaIsByteIdentical(@TempDir Path dir) {
        realServer(dir, "x,w,y,s\n1,2,3,a\n2,1,5,b\n3,4,6,c\n4,3,9,d\n");
        Map<String, byte[]> start = NeuralNodeFields.snapshot(project());
        XMBMNodeRegression local = new XMBMNodeRegression();
        local.Initialize(PRJ, "arc1");
        int expectedReturn = local.SetSchema("arc2", "y", X, true);
        local.Finalize();
        Map<String, byte[]> expected = NeuralNodeFields.snapshot(project());
        assertTrue(expected.containsKey("meta/arc2.meta"));
        restore(start);

        RemoteMNodeRegression node = new RemoteMNodeRegression();
        assertDoesNotThrow(() -> {
            node.Initialize(PRJ, "arc1");
            assertEquals(expectedReturn, node.SetSchema("arc2", "y", X, true));
            node.Finalize();
        });
        assertSameFiles(expected, NeuralNodeFields.snapshot(project()));
    }

    @Test
    void runsWithAndWithoutInterceptAreTheSame(@TempDir Path dir) {
        realServer(dir, "x,w,y,s\n1,2,3,a\n2,1,5,b\n3,4,6,c\n4,3,9,d\n");
        assertEquals(3, assertSameRun(X, true).b().length);
        assertEquals(2, assertSameRun(X, false).b().length);
    }

    // 아주 큰 값은 레거시 계산에서 Infinity와 NaN이 됩니다. 그대로 왕복해야 합니다.
    @Test
    void nanAndInfinitySurviveTheRoundTrip(@TempDir Path dir) {
        realServer(dir, "x,w,y,s\n1,2,1.7E308,a\n2,1,1.7E308,b\n3,4,1.7E308,c\n4,3,1.7E308,d\n");
        Outcome r = assertSameRun(new String[] {"x"}, true);
        double[] all = DoubleStream.concat(Arrays.stream(r.b()), Arrays.stream(r.ss())).toArray();
        assertTrue(Arrays.stream(all).anyMatch(Double::isNaN), Arrays.toString(all));
        assertTrue(Arrays.stream(all).anyMatch(Double::isInfinite), Arrays.toString(all));
    }
}
