package xmminer.xmserver.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmlib.XMGEStatus;
import xmminer.xmlib.xmtable.CXMMetaDataSaver;

// SPEC-20261223-oracle19c-only AC-5
// 추출이 값과 SQL을 출력하지 않고, NULL은 빈 칸으로 쓰며 모든 행을 남기고, NULL이 아닌 예외면 -1을 돌려주는지 봅니다.
// SPEC-20261225-db-server-sql AC-5, AC-6, AC-7 (REQ-7~REQ-11)
// 저장된 sql은 무시하고 colList·tabList로 다시 만들며, 실패·중지는 성공이 아니고 행 수를 arc 메타에 쓰는지 봅니다.
class DBExtractTest {

    static final String PROJECT = "dbextract";
    static final int ARC = 7;
    static final String STORED_SQL = "SELECT MARKER_STORED_SQL FROM DUAL";

    @TempDir
    Path home;

    private CXMDBConn.Connector previousConnector;
    private String previousMinerdir;
    private ExtractSchema schema;
    private FakeJdbc fake;

    @BeforeEach
    void setUp() throws Exception {
        previousConnector = CXMDBConn.connector;
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        for (String d : new String[] {"meta", "data", "index"}) {
            Files.createDirectories(projectDir().resolve(d));
        }
        configure("EMP.ENAME^EMP.JOB^EMP.SAL", "EMP");
        schema = new ExtractSchema();
        fake = schema.fake;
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

    private void configure(String colList, String tabList) {
        CXMMetaDataSaver saver = new CXMMetaDataSaver();
        saver.setFileStatus(PROJECT, "xnodedb");
        saver.setProfile("sql", STORED_SQL);
        saver.setProfile("colnum", "3");
        saver.setProfile("colList", colList);
        saver.setProfile("tabList", tabList);
        saver.close();
    }

    private Path projectDir() {
        return home.resolve("xmminer/user").resolve(PROJECT);
    }

    private static int start(XMBXNodeDB node, Path dir) {
        node.InitRunning();
        return node.Run(ARC, dir.toString(), PROJECT);
    }

    /** 접속하고 Run을 부릅니다. 그동안의 표준 출력·오류를 out[0]에 둡니다. */
    private int run(String[] out) throws Exception {
        try (FakeJdbc.StdCapture cap = new FakeJdbc.StdCapture()) {
            XMBXNodeDB node = schema.connect();
            int r = start(node, projectDir());
            out[0] = cap.text();
            return r;
        }
    }

    private int run() throws Exception {
        return run(new String[1]);
    }

    private void threeRows() {
        schema.rows = new FakeJdbc.Result("C1", "C2", "C3")
                .row("SENTINEL-VAL-A1", "SENTINEL-VAL-B1", "1")
                .row("SENTINEL-VAL-A2", null, "2")
                .row(null, "SENTINEL-VAL-B3", "3");
    }

    @Test
    void nullBecomesEmptyCellAndEveryRowIsExtracted() throws Exception {
        threeRows();
        String[] out = new String[1];
        int r = run(out);

        assertFalse(out[0].contains("SENTINEL"), "출력에 값이나 자격 증명이 있습니다: " + out[0]);
        assertFalse(out[0].toUpperCase(Locale.ROOT).contains("SELECT"), "출력에 SQL이 있습니다: " + out[0]);
        assertEquals(XMGEStatus.RUN_SUCCESS, r);
        assertEquals(List.of(
                List.of("SENTINEL-VAL-A1", "SENTINEL-VAL-B1", "1"),
                List.of("SENTINEL-VAL-A2", "", "2"),
                List.of("", "SENTINEL-VAL-B3", "3")), readRows(3));
    }

    @Test
    void theStoredSqlIsIgnoredAndRebuiltFromTheLists() throws Exception {
        threeRows();
        assertEquals(XMGEStatus.RUN_SUCCESS, run());
        assertEquals(List.of(), fake.touching("MARKER_STORED_SQL"), "저장된 SQL을 실행했습니다");
        assertEquals("SELECT \"EMP\".\"ENAME\" AS \"C1\", \"EMP\".\"JOB\" AS \"C2\", \"EMP\".\"SAL\" AS \"C3\" FROM \"EMP\"",
                fake.last("AS \"C1\"").sql);
    }

    private int runFailingAt(Predicate<String> fails) throws Exception {
        fake.responder = (sql, binds) -> {
            if (fails.test(sql)) {
                throw new SQLException("SENTINEL-DRIVER", "42000", 942);
            }
            return schema.respond(sql, binds);
        };
        String[] out = new String[1];
        int r = run(out);
        assertFalse(out[0].contains("SENTINEL"), "출력에 드라이버 메시지가 있습니다: " + out[0]);
        return r;
    }

    @Test
    void nonNullExceptionFailsTheRun() throws Exception {
        schema.rows = new FakeJdbc.Result("C1", "C2", "C3")
                .row("SENTINEL-VAL-A1", "SENTINEL-VAL-B1", "1")
                .row("SENTINEL-VAL-A2", new IllegalStateException("SENTINEL-VAL-ERR"), "2");
        String[] out = new String[1];
        assertEquals(XMGEStatus.RUN_ERROR, run(out));
        assertFalse(out[0].contains("SENTINEL"), "출력에 값이 있습니다: " + out[0]);
    }

    @Test
    void sqlExceptionFailsTheRun() throws Exception {
        schema.rows = new FakeJdbc.Result("C1", "C2", "C3")
                .row("SENTINEL-VAL-A1", new SQLException("ORA-01722: SENTINEL-VAL-ERR", "42000", 1722), "1");
        String[] out = new String[1];
        assertEquals(XMGEStatus.RUN_ERROR, run(out));
        assertFalse(out[0].contains("SENTINEL"), "출력에 값이 있습니다: " + out[0]);
    }

    @Test
    void rowCountFailureAndExtractionQueryFailureFailTheRun() throws Exception {
        threeRows();
        assertEquals(XMGEStatus.RUN_ERROR, runFailingAt(ExtractSchema::isCount));
        assertEquals(XMGEStatus.RUN_ERROR, runFailingAt(ExtractSchema::isData));
    }

    private void assertNotConfigured(String why) throws Exception {
        XMBXNodeDB node = schema.connect();
        assertEquals(XMGEStatus.RUN_ERROR, start(node, projectDir()), why);
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(node.GetRunError()), why + ": " + node.GetRunError());
        assertEquals(List.of(), schema.dataStatements(), why);
    }

    @Test
    void missingSettingsFailTheRun() throws Exception {
        configure("nonenull", "EMP");
        assertNotConfigured("열 목록 없음");
        configure("EMP.ENAME", "nonenull");
        assertNotConfigured("테이블 목록 없음");
        Files.delete(projectDir().resolve("meta/xnodedb.meta"));
        assertNotConfigured("설정 파일 없음");
    }

    @Test
    void runWithoutAConnectionFails() {
        XMBXNodeDB node = new XMBXNodeDB();
        assertEquals(XMGEStatus.RUN_ERROR, start(node, projectDir()));
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(node.GetRunError()), String.valueOf(node.GetRunError()));
    }

    @Test
    void temporaryFileFailureFailsTheRun() throws Exception {
        assertWriteFailureFailsTheRun("data/temp.txt");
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

    @Test
    void rowCountMetaWriteFailureFailsTheRun() throws Exception {
        assertWriteFailureFailsTheRun("meta/arc" + ARC + ".meta");
    }

    private void assertWriteFailureFailsTheRun(String blocked) throws Exception {
        schema.rows = new FakeJdbc.Result("C1", "C2", "C3").row("SENTINEL-VAL-A1", "SENTINEL-VAL-B1", "1");
        Files.createDirectories(projectDir().resolve(blocked));
        String[] out = new String[1];
        assertEquals(XMGEStatus.RUN_ERROR, run(out));
        assertFalse(out[0].contains("SENTINEL"), "출력에 값이 있습니다: " + out[0]);
    }

    private Path oldArc() throws Exception {
        Path data = projectDir().resolve("data/arc" + ARC + ".data");
        Files.writeString(data, "OLD");
        return data;
    }

    private static void assertNotRun(int result, Path arc) throws Exception {
        assertEquals(XMGEStatus.RUN_NORUN, result);
        assertEquals("OLD", Files.readString(arc), "arc 파일이 바뀌었습니다");
    }

    @Test
    void aStopPressedBeforeTheRunStartsIsRemembered() throws Exception {
        threeRows();
        Path arc = oldArc();
        XMBXNodeDB node = schema.connect();
        node.InitRunning();
        node.StopRunning();
        assertNotRun(node.Run(ARC, projectDir().toString(), PROJECT), arc);
        assertEquals(List.of(), schema.dataStatements());
    }

    @Test
    void aStopBetweenRowsIsNotRun() throws Exception {
        Path arc = oldArc();
        XMBXNodeDB node = schema.connect();
        Object stopWhenRead = new Object() {
            @Override
            public String toString() {
                node.StopRunning();
                return "v";
            }
        };
        schema.rows = new FakeJdbc.Result("C1", "C2", "C3").row(stopWhenRead, "a", "1").row("b", "c", "2");
        assertNotRun(start(node, projectDir()), arc);
    }

    @Test
    void aStopWhileTheLastRowIsReadIsNotRun() throws Exception {
        Path arc = oldArc();
        XMBXNodeDB node = schema.connect();
        Object stopWhenRead = new Object() {
            @Override
            public String toString() {
                node.StopRunning();
                return "v";
            }
        };
        schema.rows = new FakeJdbc.Result("C1", "C2", "C3").row("a", "b", stopWhenRead);
        assertNotRun(start(node, projectDir()), arc);
    }

    /** matches인 질의가 시작되면 Stop을 누릅니다. 가짜 질의는 cancel을 받을 때까지 기다렸다가 취소 오류를 냅니다. */
    private void assertStopCancels(Predicate<String> matches) throws Exception {
        threeRows();
        Path arc = oldArc();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch cancelled = new CountDownLatch(1);
        fake.onCancel = cancelled::countDown;
        fake.responder = (sql, binds) -> {
            if (matches.test(sql)) {
                started.countDown();
                try {
                    cancelled.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
                throw new SQLException("ORA-01013", "72000", 1013);
            }
            return schema.respond(sql, binds);
        };
        XMBXNodeDB node = schema.connect();
        node.InitRunning();
        int[] result = {Integer.MIN_VALUE};
        Thread worker = new Thread(() -> result[0] = node.Run(ARC, projectDir().toString(), PROJECT));
        worker.start();
        assertTrue(started.await(5, TimeUnit.SECONDS), "질의가 시작되지 않았습니다");
        assertTrue(node.StopRunning(), "중지를 받지 않았습니다");
        worker.join(10000);
        assertEquals(1, fake.cancels.get(), "Statement.cancel을 부르지 않았습니다");
        assertNotRun(result[0], arc);
    }

    @Test
    void aStopDuringTheExtractionQueryCancelsIt() throws Exception {
        assertStopCancels(ExtractSchema::isData);
    }

    @Test
    void aStopDuringTheRowCountQueryCancelsIt() throws Exception {
        assertStopCancels(ExtractSchema::isCount);
    }

    @Test
    void aStopAfterTheRunIsIgnored() throws Exception {
        threeRows();
        XMBXNodeDB node = schema.connect();
        assertEquals(XMGEStatus.RUN_SUCCESS, start(node, projectDir()));
        assertFalse(node.StopRunning(), "이미 파일을 바꾼 실행의 중지를 받았습니다");
    }

    @Test
    void theArcMetaGetsTheExtractedRowCount() throws Exception {
        threeRows();
        schema.count = 5; // 행 수 질의 뒤에 표가 바뀐 경우: 메타에는 실제로 추출한 행 수를 씁니다.
        Path meta = projectDir().resolve("meta/arc" + ARC + ".meta");
        Files.writeString(meta, "[PREVIOUS_NODE]XMXNodeDB\n[NUMBER_OF_ROWS]999\n");
        assertEquals(XMGEStatus.RUN_SUCCESS, run());
        assertEquals(List.of("[PREVIOUS_NODE]XMXNodeDB", "[NUMBER_OF_ROWS]3"),
                Files.readAllLines(meta, StandardCharsets.UTF_8));
    }

    private void assertValueRefused(String value) throws Exception {
        schema.rows = new FakeJdbc.Result("C1", "C2", "C3").row("a", "b", "1").row(value, "c", "2");
        Path arc = oldArc();
        String[] out = new String[1];
        assertEquals(XMGEStatus.RUN_ERROR, run(out), "값: " + value.replace("\n", "\\n").replace("\r", "\\r"));
        assertEquals("OLD", Files.readString(arc), "arc 파일이 바뀌었습니다");
        assertFalse(out[0].contains("SENTINEL"), out[0]);
    }

    @Test
    void valuesWithTheDelimiterOrALineBreakFailTheRun() throws Exception {
        assertValueRefused("SENTINEL;x");
        assertValueRefused("SENTINEL\nx");
        assertValueRefused("SENTINEL\rx");
    }

    // 값 검사와 따로, 만든 파일의 행 수가 읽은 행 수와 다르면 실패입니다(REQ-11).
    @Test
    void aFileWithADifferentRowCountFails() throws Exception {
        CXMDataDBModule module = schema.connect()._CDDM;
        module.ora_sqlExeStart(PROJECT);
        module.FOS.write("a;b\n".getBytes(StandardCharsets.UTF_8));
        JavaException e = assertThrows(JavaException.class, () -> module.ora_sqlExeEnd(2, PROJECT, ARC, 2));
        assertTrue(FakeJdbc.isEnglishWithoutSentinel(e.getMessage()), e.getMessage());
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
