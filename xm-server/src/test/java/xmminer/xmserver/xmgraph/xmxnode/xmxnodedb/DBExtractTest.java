package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.LEGACY_ORACLE_DRIVER;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_ID;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_PW;
import static xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeJdbc.SENTINEL_URL;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmlib.xmtable.CXMMetaDataSaver;

// SPEC-20261223-oracle19c-only AC-5
// 추출이 값과 SQL을 출력하지 않고, NULL은 빈 칸으로 쓰며 모든 행을 남기고, NULL이 아닌 예외면 -1을 돌려주는지 봅니다.
class DBExtractTest {

    static final String PROJECT = "dbextract";
    static final int ARC = 7;
    static final String SQL = "SELECT EMP.ENAME,EMP.JOB,EMP.SAL FROM EMP";

    @TempDir
    Path home;

    private CXMDBConn.Connector previousConnector;
    private String previousMinerdir;
    private FakeJdbc fake;
    private FakeJdbc.Result rows;

    @BeforeEach
    void setUp() throws Exception {
        previousConnector = CXMDBConn.connector;
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        for (String d : new String[] {"meta", "data", "index"}) {
            Files.createDirectories(projectDir().resolve(d));
        }
        CXMMetaDataSaver saver = new CXMMetaDataSaver();
        saver.setFileStatus(PROJECT, "xnodedb");
        saver.setProfile("sql", SQL);
        saver.setProfile("colnum", "3");
        saver.close();

        fake = new FakeJdbc();
        fake.responder = (sql, binds) -> {
            String upper = sql.toUpperCase(Locale.ROOT);
            if (upper.contains("COUNT(*)")) {
                return new FakeJdbc.Result("C").row(rows.rows.size());
            }
            if (upper.contains("PROPS$")) {
                return new FakeJdbc.Result("VALUE$").row("AL32UTF8");
            }
            if (sql.trim().equals(SQL)) {
                return rows;
            }
            return new FakeJdbc.Result("X");
        };
        CXMDBConn.connector = fake.connector();
    }

    @AfterEach
    void restore() {
        CXMDBConn.connector = previousConnector;
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private Path projectDir() {
        return home.resolve("xmminer/user").resolve(PROJECT);
    }

    /** 접속하고 진행 막대 최대값을 읽은 뒤 Run을 부릅니다. 그동안의 표준 출력·오류를 out[0]에 둡니다. */
    private int run(String[] out) throws Exception {
        XMBXNodeDB node = new XMBXNodeDB();
        try (FakeJdbc.StdCapture cap = new FakeJdbc.StdCapture()) {
            node.dbConnect(LEGACY_ORACLE_DRIVER, SENTINEL_URL, SENTINEL_ID, SENTINEL_PW);
            node.GetPBMax(ARC, PROJECT);
            int r = node.Run(ARC, projectDir().toString(), PROJECT);
            out[0] = cap.text();
            return r;
        }
    }

    @Test
    void nullBecomesEmptyCellAndEveryRowIsExtracted() throws Exception {
        rows = new FakeJdbc.Result("ENAME", "JOB", "SAL")
                .row("SENTINEL-VAL-A1", "SENTINEL-VAL-B1", "1")
                .row("SENTINEL-VAL-A2", null, "2")
                .row(null, "SENTINEL-VAL-B3", "3");
        String[] out = new String[1];
        int r = run(out);

        assertFalse(out[0].contains("SENTINEL"), "출력에 값이나 자격 증명이 있습니다: " + out[0]);
        assertFalse(out[0].toUpperCase(Locale.ROOT).contains("SELECT"), "출력에 SQL이 있습니다: " + out[0]);
        assertEquals(0, r);
        assertEquals(List.of(
                List.of("SENTINEL-VAL-A1", "SENTINEL-VAL-B1", "1"),
                List.of("SENTINEL-VAL-A2", "", "2"),
                List.of("", "SENTINEL-VAL-B3", "3")), readRows(3));
    }

    @Test
    void nonNullExceptionFailsTheRun() throws Exception {
        rows = new FakeJdbc.Result("ENAME", "JOB", "SAL")
                .row("SENTINEL-VAL-A1", "SENTINEL-VAL-B1", "1")
                .row("SENTINEL-VAL-A2", new IllegalStateException("SENTINEL-VAL-ERR"), "2");
        String[] out = new String[1];
        assertEquals(-1, run(out));
        assertFalse(out[0].contains("SENTINEL"), "출력에 값이 있습니다: " + out[0]);
    }

    @Test
    void sqlExceptionFailsTheRun() throws Exception {
        rows = new FakeJdbc.Result("ENAME", "JOB", "SAL")
                .row("SENTINEL-VAL-A1", new SQLException("ORA-01722: SENTINEL-VAL-ERR", "42000", 1722), "1");
        String[] out = new String[1];
        assertEquals(-1, run(out));
        assertFalse(out[0].contains("SENTINEL"), "출력에 값이 있습니다: " + out[0]);
    }

    // 개정 2판 REQ-11: CXMDBExtractRunner가 .data나 인덱스 파일을 쓰지 못하면 Run은 -1입니다.
    // 쓸 파일 자리에 폴더를 두어 FileOutputStream이 실패하게 합니다(권한을 바꾸지 않으므로 root에서도 같습니다).
    @Test
    void dataWriteFailureFailsTheRun() throws Exception {
        assertWriteFailureFailsTheRun("data/arc" + ARC + ".data");
    }

    @Test
    void indexWriteFailureFailsTheRun() throws Exception {
        assertWriteFailureFailsTheRun("index/arc" + ARC + ".cidx");
    }

    private void assertWriteFailureFailsTheRun(String blocked) throws Exception {
        rows = new FakeJdbc.Result("ENAME", "JOB", "SAL").row("SENTINEL-VAL-A1", "SENTINEL-VAL-B1", "1");
        Files.createDirectories(projectDir().resolve(blocked));
        String[] out = new String[1];
        assertEquals(-1, run(out));
        assertFalse(out[0].contains("SENTINEL"), "출력에 값이 있습니다: " + out[0]);
    }

    /** arc.data와 arc.cidx(열마다 행 안 누적 끝 위치 2바이트, 7비트씩)로 행을 나눕니다. */
    private List<List<String>> readRows(int columns) throws Exception {
        byte[] data = Files.readAllBytes(projectDir().resolve("data/arc" + ARC + ".data"));
        byte[] cidx = Files.readAllBytes(projectDir().resolve("index/arc" + ARC + ".cidx"));
        List<List<String>> result = new ArrayList<>();
        int rowStart = 0;
        for (int row = 0; row * columns * 2 < cidx.length; row++) {
            List<String> cells = new ArrayList<>();
            int begin = 0;
            for (int c = 0; c < columns; c++) {
                int at = (row * columns + c) * 2;
                int end = (cidx[at] & 127) | ((cidx[at + 1] & 0xFF) << 7);
                cells.add(new String(data, rowStart + begin, end - begin, StandardCharsets.UTF_8));
                begin = end;
            }
            rowStart += begin;
            result.add(cells);
        }
        assertEquals(data.length, rowStart, "data 바이트가 cidx와 맞지 않습니다");
        return result;
    }
}
