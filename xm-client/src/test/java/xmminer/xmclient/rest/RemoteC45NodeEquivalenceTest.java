package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;

// SPEC-20261224-rest-mnode-c45 AC-7 (REQ-1, REQ-12)
// 프록시의 반환 값, 트리 줄, 쓴 파일이 같은 프로세스 안 레거시 객체와 바이트까지 같습니다.
class RemoteC45NodeEquivalenceTest {

    private static final String PRJ = "prj";
    private static final String MODEL = "c45m";
    private static final Map<String, String> TYPES = Map.of("age", "INTEGER", "fnlwgt", "INTEGER",
            "education-num", "INTEGER", "capital-gain", "INTEGER", "capital-loss", "INTEGER", "hours-per-week",
            "INTEGER");

    private TestHome home;
    private FakeC45Server fake;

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
        assertTrue(home.extract(PRJ, "c45_data_adult.csv", TYPES) > 0);
    }

    @Test
    void theHandleIsOpenedByTheFirstCallOnly() throws IOException {
        fake = new FakeC45Server(FakeC45Server.Outcome.DONE);
        fake.start();
        RemoteMNodeC45 node = new RemoteMNodeC45();
        assertDoesNotThrow(() -> {
            node.Setm_sProjectName(PRJ);
            node.Setms_modelname(MODEL);
        });
        assertEquals(List.of(), fake.paths);
        assertDoesNotThrow(() -> {
            node.GetPBMin();
            node.GetPBMax();
        });
        assertEquals(1, fake.count(ApiPaths.C45S));
        assertEquals(3, fake.paths.size());
    }

    // 레거시와 프록시가 같은 이름·시그니처라 쓰는 순서를 한 번만 적습니다(속성 창과 같은 순서).
    private interface Node {
        void readOpen(String meta);

        String profile(String key);

        String[] profiles(String key);

        void readClose();

        void writeOpen(String meta);

        void set(String key, String value);

        void sets(String key, String... values);

        void writeClose();

        int run();

        int status();

        List<String> tree();
    }

    private static Node legacy(XMBMNodeC45 n) {
        return new Node() {
            public void readOpen(String meta) {
                n.Read_setFileStatus(PRJ, meta);
            }

            public String profile(String key) {
                return n.Read_getProfile(key);
            }

            public String[] profiles(String key) {
                return n.Read_getProfiles(key);
            }

            public void readClose() {
                n.Read_close();
            }

            public void writeOpen(String meta) {
                n.Write_setFileStatus(PRJ, meta);
            }

            public void set(String key, String value) {
                n.Write_setProfile(key, value);
            }

            public void sets(String key, String... values) {
                n.Write_setProfiles(key, values);
            }

            public void writeClose() {
                n.Write_close();
            }

            public int run() {
                n.Setm_sProjectName(PRJ);
                n.Setms_modelname(MODEL);
                n.GetPBMin();
                n.GetPBMax();
                return n.Run();
            }

            public int status() {
                return n.Getm_iMethodStatus(PRJ, MODEL);
            }

            public List<String> tree() {
                n.Setm_sProjectName(PRJ);
                n.Setms_modelname(MODEL);
                List<String> lines = new ArrayList<>();
                int size = n.GetTreeSize();
                for (int i = 0; i < size; i++) {
                    lines.add(n.GetIndentNum(i) + " [" + n.GetTreeString(i) + "]");
                }
                return lines;
            }
        };
    }

    private static Node remote(RemoteMNodeC45 n) {
        return new Node() {
            public void readOpen(String meta) {
                n.Read_setFileStatus(PRJ, meta);
            }

            public String profile(String key) {
                return n.Read_getProfile(key);
            }

            public String[] profiles(String key) {
                return n.Read_getProfiles(key);
            }

            public void readClose() {
                n.Read_close();
            }

            public void writeOpen(String meta) {
                n.Write_setFileStatus(PRJ, meta);
            }

            public void set(String key, String value) {
                n.Write_setProfile(key, value);
            }

            public void sets(String key, String... values) {
                n.Write_setProfiles(key, values);
            }

            public void writeClose() {
                n.Write_close();
            }

            public int run() {
                n.Setm_sProjectName(PRJ);
                n.Setms_modelname(MODEL);
                n.GetPBMin();
                n.GetPBMax();
                return n.Run();
            }

            public int status() {
                return n.Getm_iMethodStatus(PRJ, MODEL);
            }

            public List<String> tree() {
                n.Setm_sProjectName(PRJ);
                n.Setms_modelname(MODEL);
                List<String> lines = new ArrayList<>();
                int size = n.GetTreeSize();
                for (int i = 0; i < size; i++) {
                    lines.add(n.GetIndentNum(i) + " [" + n.GetTreeString(i) + "]");
                }
                return lines;
            }
        };
    }

    private void parameters(Node n, boolean treeGen, boolean learn, boolean test) {
        String[] columns = treeGen ? new String[] {"age", "workclass", "education", "sex", "hours-per-week", "class"}
                : new String[] {"workclass", "sex", "class"};
        String[] types = treeGen ? new String[] {"INTEGER", "STRING", "STRING", "STRING", "INTEGER", "STRING"}
                : new String[] {"STRING", "STRING", "STRING"};
        n.writeOpen(MODEL + "_par");
        n.set("PROJECT_PASS", home.userPath());
        n.set("TREEGEN", Boolean.toString(treeGen));
        n.set("METHODLEARN", Boolean.toString(learn));
        n.set("METHODTEST", Boolean.toString(test));
        n.set("LEARNDATA", "arc1");
        n.set("TESTDATA", "arc1");
        n.set("LEARNRESULT", "arc2");
        n.set("TESTRESULT", "arc3");
        if (learn) {
            n.set("METHODSTATUS", "0");
        }
        n.set("MINOBS", "2");
        n.set("CF", "0.25");
        n.set("SUBSET", "false");
        n.set("GAINRATIO", "false");
        n.set("REDUNDANCY", "1");
        n.set("SIGTHRESH", "0.05");
        n.set("SIGTEST", "false");
        n.sets("COLUMN_LIST", columns);
        n.sets("COLUMN_TYPE", types);
        n.writeClose();
        for (String arc : new String[] {"arc2", "arc3"}) {
            n.readOpen("arc1");
            n.writeOpen(arc);
            n.set("DATA_FILE", arc);
            n.set("NUMBER_OF_ROWS", n.profile("NUMBER_OF_ROWS"));
            n.set("NUMBER_OF_COLUMNS", Integer.toString(columns.length + 1));
            String[] list = java.util.Arrays.copyOf(columns, columns.length + 1);
            list[columns.length] = "Estimate_Value";
            n.sets("COLUMN_LIST", list);
            String[] index = new String[columns.length + 1];
            for (int i = 0; i < index.length; i++) {
                index[i] = Integer.toString(i + 1);
            }
            n.sets("COLUMN_INDEX", index);
            n.set("ROW_INDEX", arc);
            n.set("PREVIOUS_NODE", "XMMNODEC45");
            for (String column : columns) {
                n.set(column, n.profile(column));
            }
            n.set("Estimate_Value", n.profile("class"));
            n.writeClose();
            n.readClose();
        }
    }

    // 결과 값과 읽은 값을 모읍니다.
    private List<String> scenario(Node n, boolean treeGen, boolean learn, boolean test) {
        List<String> seen = new ArrayList<>();
        parameters(n, treeGen, learn, test);
        seen.add("run " + n.run());
        seen.add("status " + n.status());
        if (treeGen) {
            seen.addAll(n.tree());
        }
        n.readOpen(MODEL + "_par");
        seen.add(n.profile("METHODSTATUS"));
        seen.add(n.profile("NO_SUCH_KEY"));
        seen.add(String.valueOf(n.profiles("NO_SUCH_KEY") == null));
        seen.add(String.join("|", n.profiles("COLUMN_LIST")));
        n.readClose();
        return seen;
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

    // 같은 상태에서 레거시와 프록시를 차례로 돌려 비교하고, 그 결과 상태를 남깁니다.
    private void assertSame(boolean treeGen, boolean learn, boolean test) {
        Map<String, byte[]> start = NeuralNodeFields.snapshot(project());
        List<String> expected = scenario(legacy(new XMBMNodeC45()), treeGen, learn, test);
        Map<String, byte[]> expectedFiles = NeuralNodeFields.snapshot(project());
        restore(start);
        List<String> actual = new ArrayList<>();
        assertDoesNotThrow(() -> {
            actual.addAll(scenario(remote(new RemoteMNodeC45()), treeGen, learn, test));
        });
        assertEquals(expected, actual);
        Map<String, byte[]> actualFiles = NeuralNodeFields.snapshot(project());
        assertEquals(expectedFiles.keySet(), actualFiles.keySet());
        expectedFiles.forEach((name, bytes) -> assertArrayEquals(bytes, actualFiles.get(name), name));
        assertEquals("run 0", actual.get(0));
    }

    @Test
    void treeRunsMatch(@TempDir Path dir) {
        realServer(dir);
        assertSame(true, true, true);
        assertSame(true, true, false);
        assertSame(true, false, true);
        assertTrue(Files.exists(project().resolve("data/" + MODEL + ".tree")));
    }

    @Test
    void ruleRunsMatch(@TempDir Path dir) {
        realServer(dir);
        assertSame(false, true, true);
        assertSame(false, true, false);
        assertSame(false, false, true);
        assertTrue(Files.exists(project().resolve("data/" + MODEL + ".rule")));
    }
}
