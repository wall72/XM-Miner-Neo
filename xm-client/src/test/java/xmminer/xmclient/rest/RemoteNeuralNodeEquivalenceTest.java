package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetwork;

// SPEC-20261224-rest-mnode-neural AC-6 (REQ-1, REQ-12)
// 프록시의 반환 값과 쓴 파일이 같은 프로세스 안 레거시 객체와 같습니다. 학습은 난수라 결과의 행·열 수를 보고,
// 같은 가중치로 테스트만 하는 실행은 결과가 바이트까지 같아야 합니다.
class RemoteNeuralNodeEquivalenceTest {

    private static final String PRJ = "prj";
    private static final String PAR = "net_par";
    private static final Map<String, String> TYPES = Map.of("x1", "INTEGER", "x2", "INTEGER", "x3", "INTEGER");

    private TestHome home;
    private FakeNeuralServer fake;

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

    private void realServer(Path dir) {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(dir);
        assertEquals(4, home.extract(PRJ, "xor.csv", TYPES));
    }

    @Test
    void theHandleIsOpenedByTheFirstCallOnly() throws IOException {
        fake = new FakeNeuralServer(FakeNeuralServer.Outcome.DONE);
        fake.start();
        RemoteMNodeNeuralNetwork node = new RemoteMNodeNeuralNetwork();
        assertEquals(List.of(), fake.paths);
        assertDoesNotThrow(() -> node.setParameterFileName(PAR));
        assertDoesNotThrow(() -> node.setProjectName(PRJ, "arc3"));
        assertEquals(1, fake.count(ApiPaths.NEURALNETWORKS));
        assertEquals(3, fake.paths.size());
    }

    // 레거시와 프록시가 같은 이름·시그니처라 쓰는 순서를 한 번만 적습니다.
    private interface Settings {
        void set(String key, String value);

        void sets(String key, String... values);
    }

    private void write(Settings s, String method, boolean learn, boolean test) {
        s.set("PROJECT_NAME", PRJ);
        s.set("PROJECT_PATH", "replaced by the server");
        s.set("NETWORK_NAME", "net");
        s.set("METHODLEARN", Boolean.toString(learn));
        s.set("METHODTEST", Boolean.toString(test));
        s.set("LEARNDATA", "arc1");
        s.set("TESTDATA", "arc1");
        s.set("LEARNRESULT", "arc2");
        s.set("TESTRESULT", "arc3");
        s.set("ERRORCRITERIA", "0.1");
        s.set("ENDINGEPOCH", "20");
        s.set("LEARNINGRATE", "0.5");
        s.set("MOMENTUMRATE", "0.9");
        s.set("HIDDENLAYERNUM", "1");
        s.sets("HIDDENNODE", "3", "2", "2");
        s.set("NUMBER_OF_LEARN_DATA_SET", "4");
        s.set("NUMBER_OF_TEST_DATA_SET", "4");
        s.sets("INPUT_COLUMN_LIST", "x1", "x2");
        s.sets("OUTPUT_COLUMN_LIST", "x3");
        s.sets("INPUT_COLUMN_TYPE", "INTEGER", "INTEGER");
        s.sets("OUTPUT_COLUMN_TYPE", "INTEGER");
        s.sets("INPUT_TRANS_METHOD", method, method);
        s.sets("OUTPUT_TRANS_METHOD", method);
    }

    private static Settings legacy(XMBMNodeNeuralNetwork node) {
        return new Settings() {
            public void set(String key, String value) {
                node.setProfile(PRJ, PAR, key, value);
            }

            public void sets(String key, String... values) {
                node.setProfiles(PRJ, PAR, key, values);
            }
        };
    }

    private static Settings remote(RemoteMNodeNeuralNetwork node) {
        return new Settings() {
            public void set(String key, String value) {
                node.setProfile(PRJ, PAR, key, value);
            }

            public void sets(String key, String... values) {
                node.setProfiles(PRJ, PAR, key, values);
            }
        };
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

    @Test
    void settingsAndSchemaAreByteIdentical(@TempDir Path dir) {
        realServer(dir);
        Map<String, byte[]> start = NeuralNodeFields.snapshot(project());

        XMBMNodeNeuralNetwork local = new XMBMNodeNeuralNetwork();
        write(legacy(local), "Normalize", true, true);
        local.setSchema(PRJ, PAR);
        String localRows = local.getProfile(PRJ, "arc1", "NUMBER_OF_ROWS");
        String localMissing = local.getProfile(PRJ, "arc1", "NEW_COLUMN_LIST");
        Map<String, byte[]> expected = NeuralNodeFields.snapshot(project());
        restore(start);

        RemoteMNodeNeuralNetwork node = new RemoteMNodeNeuralNetwork();
        assertDoesNotThrow(() -> {
            write(remote(node), "Normalize", true, true);
            node.setSchema(PRJ, PAR);
            assertEquals(localRows, node.getProfile(PRJ, "arc1", "NUMBER_OF_ROWS"));
            assertEquals(localMissing, node.getProfile(PRJ, "arc1", "NEW_COLUMN_LIST"));
        });
        assertSameFiles(expected, NeuralNodeFields.snapshot(project()));
    }

    private int remoteRun(RemoteMNodeNeuralNetwork node) {
        int[] result = new int[1];
        assertDoesNotThrow(() -> {
            node.setParameterFileName(PAR);
            node.setProjectName(PRJ, "arc3");
            result[0] = node.Run();
        });
        return result[0];
    }

    private String meta(String arc, String key) {
        try {
            for (String line : Files.readAllLines(project().resolve("meta/" + arc + ".meta"),
                    Charset.defaultCharset())) {
                if (line.startsWith("[" + key + "]")) {
                    return line.substring(key.length() + 2);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return null;
    }

    @Test
    void learningAndTestOnlyRunsMatch(@TempDir Path dir) {
        realServer(dir);
        RemoteMNodeNeuralNetwork node = new RemoteMNodeNeuralNetwork();
        assertDoesNotThrow(() -> {
            write(remote(node), "Normalize", true, false);
            node.setSchema(PRJ, PAR);
        });
        assertEquals(0, remoteRun(node));
        assertEquals("4", meta("arc2", "NUMBER_OF_ROWS"));
        assertEquals("x1^x2^x3", meta("arc2", "COLUMN_LIST"));
        assertTrue(Files.exists(project().resolve("data/net_nn.wqt")));

        assertDoesNotThrow(() -> {
            write(remote(node), "Normalize", false, true);
            node.setSchema(PRJ, PAR);
        });
        Map<String, byte[]> trained = NeuralNodeFields.snapshot(project());
        XMBMNodeNeuralNetwork local = new XMBMNodeNeuralNetwork();
        local.setParameterFileName(PAR);
        local.setProjectName(PRJ, "arc3");
        local.GetPBMin();
        local.GetPBMax();
        assertEquals(0, local.Run());
        Map<String, byte[]> expected = NeuralNodeFields.snapshot(project());
        assertTrue(expected.size() > trained.size(), "the test run wrote a result");
        restore(trained);
        assertEquals(0, remoteRun(node));
        assertSameFiles(expected, NeuralNodeFields.snapshot(project()));
    }
}
