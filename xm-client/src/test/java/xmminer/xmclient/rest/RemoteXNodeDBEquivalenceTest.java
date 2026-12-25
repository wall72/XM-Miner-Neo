package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XMBXNodeDB;

// SPEC-20261225-rest-db-node AC-8 (REQ-1, REQ-10)
// 내장 서버와 가짜 JDBC에서 REST 프록시(prjB)의 반환 값, 추출 파일, arc 메타가 레거시 직접 호출(prjA)과 같은지 봅니다.
class RemoteXNodeDBEquivalenceTest {

    private static final String URL = "jdbc:oracle:thin:@//SENTINEL-HOST-TEST:1521/SENTINELSVC";
    private static final String[] COLUMNS = {"EMP.EMPNO", "EMP.ENAME", "EMP.SAL"};
    private static final String[] TYPES = {"STRING", "STRING", "INTEGER"};
    private static final String[] TABLES = {"EMP"};
    private static final int ARC = 3;

    @BeforeAll
    static void start() {
        FakeDbServer.startEmbedded();
    }

    @AfterAll
    static void stop() {
        FakeDbServer.stopEmbedded();
    }

    private static byte[] read(TestHome home, String project, String file) throws IOException {
        return Files.readAllBytes(home.projectDir(project).resolve(file));
    }

    // Login_info는 따로 비교합니다. REST 저장은 비밀번호를 암호문으로 쓰고 레거시 직접 저장은 평문입니다.
    private static java.util.List<String> sortedSettings(TestHome home, String project) throws IOException {
        return Files.readAllLines(home.projectDir(project).resolve("meta/xnodedb.meta"), StandardCharsets.UTF_8)
                .stream().filter(l -> !l.startsWith("[Login_info]")).sorted().toList();
    }

    private static String[] loginFields(TestHome home, String project) throws IOException {
        return Files.readAllLines(home.projectDir(project).resolve("meta/xnodedb.meta"), StandardCharsets.UTF_8)
                .stream().filter(l -> l.startsWith("[Login_info]")).findFirst().orElseThrow()
                .substring("[Login_info]".length()).split("\\^", -1);
    }

    @Test
    void theProxyMatchesTheDirectLegacyCalls(@TempDir Path dir) throws Exception {
        try (TestHome home = new TestHome(dir); FakeClientJdbc jdbc = new FakeClientJdbc()) {
            for (String project : new String[] {"prjA", "prjB"}) {
                Files.createDirectories(home.projectDir(project).resolve("meta"));
            }
            XMBXNodeDB legacy = new XMBXNodeDB();
            RemoteXNodeDB proxy = new RemoteXNodeDB();
            String[] login = {"oracle.jdbc.OracleDriver", URL, "id", "pw"};

            legacy.dbConnect(login[0], login[1], login[2], login[3]);
            legacy.setProfile("DB_info", login[0], "prjA");
            legacy.setProfiles("Login_info", login, "prjA");
            proxy.connect("prjB", URL, "id", "pw", false);
            assertArrayEquals(new String[] {URL, "id"}, proxy.loginInfo("prjB"));

            assertArrayEquals(legacy.getTableNames(), proxy.getTableNames());
            legacy.classInit();
            assertArrayEquals(legacy.getColumnAll("EMP"), proxy.getColumnAll("EMP"));
            assertArrayEquals(legacy.getColumnList("EMP"), proxy.getColumnList("EMP"));
            assertArrayEquals(legacy.getFKTable("EMP"), proxy.getFKTable("EMP"));
            assertArrayEquals(legacy.sqlQuery("EMP"), proxy.sqlQuery("EMP"));
            assertArrayEquals(legacy.sqlGenView(null, "EMP", 1), proxy.sqlGenView("EMP", 1));
            assertEquals(legacy.getSql(COLUMNS, TABLES), proxy.getSql(COLUMNS, TABLES));
            assertArrayEquals(legacy.sqlGenPreview(COLUMNS, TABLES, 1), proxy.sqlGenPreview(COLUMNS, TABLES, 1));

            legacy.MetaDataCreate(COLUMNS, TABLES, TYPES, ARC, "prjA");
            legacy.setProfiles("colList", COLUMNS, "prjA");
            legacy.setProfile("colnum", "3", "prjA");
            legacy.setProfiles("colType", TYPES, "prjA");
            legacy.setProfiles("tabList", TABLES, "prjA");
            legacy.setProfile("treeNode", "2", "prjA");
            proxy.saveSettings("prjB", COLUMNS, TYPES, TABLES, ARC, 2);
            assertEquals(sortedSettings(home, "prjA"), sortedSettings(home, "prjB"));
            assertArrayEquals(login, loginFields(home, "prjA"));
            String[] sealed = loginFields(home, "prjB");
            assertEquals(5, sealed.length);
            assertEquals("aesgcm1", sealed[0]);
            assertArrayEquals(java.util.Arrays.copyOf(login, 3), java.util.Arrays.copyOfRange(sealed, 1, 4));
            assertArrayEquals(COLUMNS, proxy.settings("prjB").columns());
            assertArrayEquals(read(home, "prjA", "meta/arc3.meta"), read(home, "prjB", "meta/arc3.meta"));

            legacy.InitRunning();
            int expected = legacy.Run(ARC, home.userPath() + "prjA/", "prjA");
            proxy.connectSaved("prjB");
            proxy.InitRunning();
            assertEquals(expected, proxy.Run("prjB", ARC));
            assertEquals(legacy.GetPBMin(), proxy.GetPBMin());
            assertEquals(legacy.GetPBMax(), proxy.GetPBMax());
            assertEquals(legacy.GetPBValue(), proxy.GetPBValue());
            for (String file : new String[] {"meta/arc3.meta", "data/arc3.data", "index/arc3.cidx",
                "index/arc3.ridx", "index/arc3.nidx"}) {
                assertArrayEquals(read(home, "prjA", file), read(home, "prjB", file), file);
            }
            assertEquals(0, expected);
        }
    }
}
