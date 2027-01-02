package xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.EpisodeCodes;
import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmlib.xmtable.CXMTableSaver;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute.XMBDNodeColumnCompute;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;
import xmminer.xmserver.xmlib.XMBCORBATable;

// SPEC-20270102-episode-rule AC-3, AC-4, AC-5 (REQ-2, REQ-4~REQ-9)
// 설정 저장, 결과 표와 메타, 실패·중지 때의 이전 결과, 거절, 다른 노드와 이어 쓰기를 봅니다.
class EpisodeRuleNodeTest {

    private static final String PRJ = "prj";

    // SPEC Docs의 예입니다.
    private static final String[] DOCS = {"t,e", "1,A", "2,B", "4,A", "5,C", "6,B"};
    private static final EpisodeSettingRequest SETTINGS = new EpisodeSettingRequest("t", "e", "4",
            EpisodeCodes.SECOND, "20", "60", 5);
    private static final List<String> DOCS_RULES = List.of("C|B|3|0.333333|0.750000", "A|B|5|0.555556|0.714286",
            "A;C|B|2|0.222222|0.666667");

    @TempDir
    Path tmp;

    private XmTestProject p;

    @BeforeEach
    void open() {
        p = new XmTestProject(tmp, PRJ);
    }

    @AfterEach
    void close() {
        p.close();
    }

    // ---- 입력과 노드 호출 ----

    private void extract(int arc, String[] types, String... lines) {
        try {
            Files.write(p.sourceDir().resolve("lines.csv"), List.of(lines), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertEquals(lines.length - 1, p.extractCsv("lines.csv", arc, XmTestProject.types(types), true, "yyyy-MM-dd"));
    }

    private void docs() {
        extract(1, new String[] {"t", "INTEGER"}, DOCS);
    }

    /** 시각 컬럼을 STRING으로 추출한 뒤 타입만 INTEGER로 바꿉니다. 추출이 걸러 낼 값을 넣을 수 있습니다. */
    private void raw(String... lines) throws IOException {
        extract(1, new String[0], lines);
        setMeta("t", meta("arc1", "t").replaceFirst("STRING", "INTEGER"));
    }

    private static EpisodeSettingRequest with(String time, String event, String window, String unit, String frequency,
            String confidence, int length) {
        return new EpisodeSettingRequest(time, event, window, unit, frequency, confidence, length);
    }

    private static XMBMNodeEpisodeRule edit(String in, String out) {
        XMBMNodeEpisodeRule node = new XMBMNodeEpisodeRule();
        assertEquals(EpisodeCodes.RESULT_OK, node.setFileStatus(PRJ, in, out, "edit"));
        return node;
    }

    private static void save(String in, String out, EpisodeSettingRequest settings) {
        XMBMNodeEpisodeRule node = edit(in, out);
        assertEquals(EpisodeCodes.OK, node.check(settings).code(), settings.toString());
        assertEquals(EpisodeCodes.RESULT_OK, node.saveSettings(settings));
    }

    private static int run(XMBMNodeEpisodeRule node, String in, String out) {
        int ready = node.setFileStatus(PRJ, in, out, "run");
        if (ready != EpisodeCodes.RESULT_OK) {
            return ready;
        }
        node.InitializeRunning();
        return node.Run();
    }

    private static int run(String in, String out) {
        return run(new XMBMNodeEpisodeRule(), in, out);
    }

    private static void mine(String in, String out, EpisodeSettingRequest settings) {
        save(in, out, settings);
        assertEquals(EpisodeCodes.RESULT_OK, run(in, out));
    }

    private static void select(String in, String out, String... columns) {
        XMBDNodeColumnSelect node = new XMBDNodeColumnSelect();
        assertEquals(0, node.setFileStatus(PRJ, in, out));
        node.setNewColumnList(columns);
        node.close();
    }

    private static void sample(String in, String out, int number) {
        XMBDNodeSampling edit = new XMBDNodeSampling();
        assertEquals(0, edit.setFileStatus(PRJ, in, out, "edit"));
        edit.setSamplingNumber(number);
        edit.setSelectedIndex(0);
        edit.setCheckBoxValue(0);
        edit.close();
        XMBDNodeSampling run = new XMBDNodeSampling();
        assertEquals(0, run.setFileStatus(PRJ, in, out, "run"));
        run.GetPBMin();
        run.GetPBMax();
        assertEquals(0, run.Run());
    }

    // ---- 결과 읽기 ----

    private static List<String> rows(String arc) {
        return TableDump.readRows(PRJ, arc);
    }

    private String meta(String arc, String key) {
        return XmTestProject.readMetaValue(p.meta(arc), key);
    }

    private void setMeta(String key, String value) throws IOException {
        Files.write(p.meta("arc1"), Files.readAllLines(p.meta("arc1")).stream()
                .map(l -> l.startsWith("[" + key + "]") ? "[" + key + "]" + value : l).toList());
    }

    private Map<String, String> files(String prefix) {
        Map<String, String> out = new TreeMap<>();
        try (var s = Files.walk(p.projectDir())) {
            for (Path f : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                if (f.getFileName().toString().startsWith(prefix)) {
                    out.put(p.projectDir().relativize(f).toString(), TableDump.sha256Hex(f));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    private Map<String, String> result() {
        Map<String, String> files = files("arc2");
        assertEquals(List.of("data/arc2.data", "index/arc2.cidx", "index/arc2.nidx", "index/arc2.ridx",
                "meta/arc2.meta"), List.copyOf(files.keySet()), "결과 파일과 남은 임시 파일");
        return files;
    }

    private static String[][] table(String arc) {
        XMBCORBATable t = new XMBCORBATable();
        assertEquals(0, t.Initialize(System.getProperty("minerdir") + "/xmminer/user/", PRJ, arc, 0));
        t.SetQueryColumns(t.GetColumnNames());
        String[][] rows = t.GetRows(0, t.GetNumberOfRows());
        t.Finalize();
        return rows;
    }

    // ---- AC-3: 결과, 메타, 설정 ----

    @Test
    void theRulesAreAnOrdinaryTable() {
        docs();
        mine("arc1", "arc2", SETTINGS);
        assertEquals(DOCS_RULES, rows("arc2"));
        result();
        assertEquals("premise^consequent^support_num^support_per^confidence", meta("arc2", "COLUMN_LIST"));
        assertEquals("1^2^3^4^5", meta("arc2", "COLUMN_INDEX"));
        assertEquals("5", meta("arc2", "NUMBER_OF_COLUMNS"));
        assertEquals("3", meta("arc2", "NUMBER_OF_ROWS"));
        assertEquals("arc2", meta("arc2", "DATA_FILE"));
        assertEquals("arc2", meta("arc2", "ROW_INDEX"));
        assertEquals("XMMNodeEpisodeRule", meta("arc2", "PREVIOUS_NODE"));
        for (String[] column : new String[][] {{"premise", "STRING"}, {"consequent", "STRING"},
            {"support_num", "INTEGER"}, {"support_per", "REAL"}, {"confidence", "REAL"}}) {
            String[] property = meta("arc2", column[0]).split("\\^");
            assertEquals(column[1], property[0]);
            assertEquals(8, property.length);
        }
        // 출력은 새 표이므로 입력의 메타를 물려받지 않습니다.
        assertNull(meta("arc2", "t"));
        assertNull(meta("arc2", "NEXT_NODE"));
        assertNull(meta("arc2", "FILTERING_FILE"));
    }

    @Test
    void onlyTheNextNodeOfTheInputChanges() throws IOException {
        docs();
        Map<String, String> before = files("arc1");
        List<String> meta = new ArrayList<>(Files.readAllLines(p.meta("arc1")));
        mine("arc1", "arc2", SETTINGS);
        Map<String, String> after = files("arc1");
        before.remove("meta/arc1.meta");
        after.remove("meta/arc1.meta");
        assertEquals(before, after);
        meta.removeIf(l -> l.startsWith("[NEXT_NODE]"));
        meta.add("[NEXT_NODE]XMMNodeEpisodeRule");
        assertEquals(TableDump.sorted(meta), TableDump.sorted(Files.readAllLines(p.meta("arc1"))));
    }

    @Test
    void theOrderOfTheInputRowsDoesNotMatter() {
        extract(1, new String[] {"t", "INTEGER"}, "x,e,t", "q,C,5", "q,B,2", "q,B,6", "q,A,1", "q,A,4");
        mine("arc1", "arc2", SETTINGS);
        assertEquals(DOCS_RULES, rows("arc2"));
        assertEquals("q|C|5", rows("arc1").get(0));
    }

    @Test
    void settingsAreShownAgainExactlyAsSaved() {
        extract(1, new String[] {"my time", "DATE"}, "my time,a+b,이벤트", "2026-11-16,1,x", "2026-11-17,2,y");
        XMBMNodeEpisodeRule first = edit("arc1", "arc2");
        assertEquals(with("", "", "10", "MINUTE", "1", "60", 5), first.getSettings(), "기본값(D-7)");
        assertArrayEquals(new String[] {"my time", "a+b", "이벤트"}, first.getColumnList());
        // 파일 노드는 DATE 컬럼을 초로 바꾸고 타입도 INTEGER로 적습니다.
        assertArrayEquals(new String[] {"INTEGER", "STRING", "STRING"}, first.getColumnType());
        EpisodeSettingRequest settings = with("my time", "이벤트", "02", "DAY", "0.500000", "099.9", 8);
        mine("arc1", "arc2", settings);
        assertEquals(settings, edit("arc1", "arc2").getSettings());
    }

    @Test
    void openingAndCheckingWriteNothing() {
        docs();
        Map<String, String> before = files("");
        edit("arc1", "arc2").check(SETTINGS);
        assertEquals(before, files(""));
        mine("arc1", "arc2", SETTINGS);
        before = files("");
        edit("arc1", "arc2");
        assertEquals(before, files(""));
    }

    @Test
    void settingsOutsideTheRulesAreRejected() {
        extract(1, new String[] {"t", "INTEGER", "r", "FLOAT"}, "t,e,r", "1,A,1.5", "2,B,2.5");
        XMBMNodeEpisodeRule node = edit("arc1", "arc2");
        Map<String, String> before = files("");
        Map<EpisodeSettingRequest, String> bad = new java.util.LinkedHashMap<>();
        bad.put(with("", "e", "4", "SECOND", "1", "1", 2), EpisodeCodes.TIME_EMPTY);
        bad.put(with(null, "e", "4", "SECOND", "1", "1", 2), EpisodeCodes.TIME_EMPTY);
        bad.put(with("T", "e", "4", "SECOND", "1", "1", 2), EpisodeCodes.TIME_UNKNOWN);
        bad.put(with("t\n[DATA_FILE]x", "e", "4", "SECOND", "1", "1", 2), EpisodeCodes.TIME_UNKNOWN);
        bad.put(with("e", "e", "4", "SECOND", "1", "1", 2), EpisodeCodes.TIME_TYPE);
        bad.put(with("r", "e", "4", "SECOND", "1", "1", 2), EpisodeCodes.TIME_TYPE);
        bad.put(with("t", "", "4", "SECOND", "1", "1", 2), EpisodeCodes.EVENT_EMPTY);
        bad.put(with("t", "E", "4", "SECOND", "1", "1", 2), EpisodeCodes.EVENT_UNKNOWN);
        for (String window : new String[] {null, "", "0", "-1", "1.5", "1e3", " 4", "x", "4\n"}) {
            bad.put(with("t", "e", window, "SECOND", "1", "1", 2), EpisodeCodes.WINDOW_INVALID);
        }
        for (String[] window : new String[][] {{"2147483648", "SECOND"}, {"24856", "DAY"}, {"35791395", "MINUTE"},
            {"596524", "HOUR"}, {"99999999999999999999999", "SECOND"}, {"999999999999999999", "DAY"}}) {
            bad.put(with("t", "e", window[0], window[1], "1", "1", 2), EpisodeCodes.WINDOW_TOO_LARGE);
        }
        bad.put(with("t", "e", "4", "WEEK", "1", "1", 2), EpisodeCodes.UNIT_INVALID);
        bad.put(with("t", "e", "4", null, "1", "1", 2), EpisodeCodes.UNIT_INVALID);
        for (String percent : new String[] {null, "", "-1", "100.000001", "101", "1e1", "1,5", "x", "0.0000001", " 1",
            "1\n", "1%"}) {
            bad.put(with("t", "e", "4", "SECOND", percent, "1", 2), EpisodeCodes.FREQUENCY_INVALID);
            bad.put(with("t", "e", "4", "SECOND", "1", percent, 2), EpisodeCodes.CONFIDENCE_INVALID);
        }
        for (int length : new int[] {-1, 0, 1, 9}) {
            bad.put(with("t", "e", "4", "SECOND", "1", "1", length), EpisodeCodes.LENGTH_INVALID);
        }
        bad.forEach((settings, code) -> {
            assertEquals(code, node.check(settings).code(), settings.toString());
            assertEquals(EpisodeCodes.RESULT_FAILED, node.saveSettings(settings), settings.toString());
        });
        assertEquals(before, files(""));
        for (EpisodeSettingRequest good : List.of(with("t", "e", "2147483647", "SECOND", "0", "0", 2),
                with("t", "e", "24855", "DAY", "100", "100.000000", 8), with("t", "r", "1", "HOUR", "0.000001", "1", 2))) {
            assertEquals(EpisodeCodes.OK, node.check(good).code(), good.toString());
        }
    }

    @Test
    void savingAgainKeepsTheResultOnlyWithoutAChange() {
        docs();
        mine("arc1", "arc2", SETTINGS);
        Map<String, String> before = result();
        save("arc1", "arc2", SETTINGS);
        assertEquals(before, result());
        for (EpisodeSettingRequest changed : List.of(with("t", "t", "4", "SECOND", "20", "60", 5),
                with("t", "e", "5", "SECOND", "20", "60", 5), with("t", "e", "4", "MINUTE", "20", "60", 5),
                with("t", "e", "4", "SECOND", "21", "60", 5), with("t", "e", "4", "SECOND", "20", "61", 5),
                with("t", "e", "4", "SECOND", "20", "60", 4))) {
            save("arc1", "arc2", changed);
            assertEquals(List.of("meta/arc2.meta"), List.copyOf(files("arc2").keySet()), changed.toString());
            assertEquals(changed, edit("arc1", "arc2").getSettings());
            mine("arc1", "arc2", SETTINGS);
        }
        assertEquals(before, result());
    }

    // 컬럼 선택은 출력에 이 노드의 설정 키를 물려받지만, 그 설정은 선택 노드의 것이 아닙니다.
    @Test
    void settingsOfAnotherNodeAreNotShown() {
        docs();
        mine("arc1", "arc2", SETTINGS);
        select("arc2", "arc3", "premise", "confidence");
        assertEquals("", edit("arc1", "arc3").getSettings().timeField());
        assertEquals(EpisodeCodes.RESULT_FAILED, run("arc1", "arc3"));
    }

    // ---- AC-4: 실패와 중지 ----

    @Test
    void badTimesAndEmptyEventsStopTheRun() throws IOException {
        docs();
        mine("arc1", "arc2", SETTINGS);
        Map<String, String> before = result();
        for (String time : new String[] {"", " ", "1.5", "x", "1e3", "9223372036854775808", "1 2", "١"}) {
            raw("t,e", "1,A", time + ",B");
            assertEquals(EpisodeCodes.RESULT_BAD_TIME, run("arc1", "arc2"), time);
        }
        for (String event : new String[] {"", " "}) {
            raw("t,e", "1," + event, "2,B");
            assertEquals(EpisodeCodes.RESULT_EMPTY_EVENT, run("arc1", "arc2"), event);
        }
        assertEquals(before, result());
        raw("t,e", "-9000000000,A", "-8999999999,B");
        assertEquals(EpisodeCodes.RESULT_OK, run("arc1", "arc2"), "음수와 int를 넘는 시각");
        assertEquals("A|B|3|0.600000|0.750000", rows("arc2").get(0));
    }

    @Test
    void everyLimitHasItsOwnResult() throws IOException {
        docs();
        EpisodeSettingRequest all = with("t", "e", "1000", "SECOND", "0", "0", 3);
        mine("arc1", "arc2", all);
        Map<String, String> before = result();
        raw("t,e", "1,A", "3000000000,B");
        assertEquals(EpisodeCodes.RESULT_LIMIT_WINDOWS, run("arc1", "arc2"));
        Map<Integer, Integer> limits = Map.of(448, EpisodeCodes.RESULT_LIMIT_CANDIDATES, 105,
                EpisodeCodes.RESULT_LIMIT_RULES, 100_001, EpisodeCodes.RESULT_LIMIT_EVENTS);
        for (var limit : limits.entrySet()) {
            List<String> lines = new ArrayList<>(List.of("t,e"));
            for (int i = 0; i < limit.getKey(); i++) {
                lines.add(i + ",e" + i);
            }
            extract(1, new String[] {"t", "INTEGER"}, lines.toArray(new String[0]));
            assertEquals(limit.getValue(), run("arc1", "arc2"), limit.toString());
        }
        setMeta("NUMBER_OF_ROWS", "1000001");
        assertEquals(EpisodeCodes.RESULT_LIMIT_ROWS, run("arc1", "arc2"));
        assertEquals(before, result());
    }

    @Test
    void aRowOverTheStorageLimitFailsAndKeepsTheResult() {
        docs();
        mine("arc1", "arc2", with("t", "e", "4", "SECOND", "0", "0", 2));
        Map<String, String> before = result();
        // A|B 행의 나머지 셀은 "1"(또는 창 수)과 소수 두 개입니다.
        extract(1, new String[] {"t", "INTEGER"}, "t,e", "1," + "x".repeat(8200), "2," + "y".repeat(8200));
        assertEquals(EpisodeCodes.RESULT_FAILED, run("arc1", "arc2"));
        assertEquals(before, result());
    }

    @Test
    void aFailedWriteKeepsTheResult() throws IOException {
        docs();
        mine("arc1", "arc2", SETTINGS);
        Map<String, String> before = result();
        XMBMNodeEpisodeRule node = new XMBMNodeEpisodeRule() {
            @Override
            CXMTableSaver newSaver() {
                return new CXMTableSaver() {
                    private int row;

                    @Override
                    public void createRowData(byte[] data, int[] sizes) {
                        if (++row != 2) {
                            super.createRowData(data, sizes);
                        }
                    }
                };
            }
        };
        assertEquals(EpisodeCodes.RESULT_FAILED, run(node, "arc1", "arc2"));
        assertEquals(before, result());

        Path dir = Files.createDirectories(p.projectDir().resolve("index/arc2.nidx.bak"));
        Path inside = Files.createFile(dir.resolve("keep"));
        assertEquals(EpisodeCodes.RESULT_FAILED, run("arc1", "arc2"));
        assertEquals(EpisodeCodes.RESULT_FAILED, edit("arc1", "arc2").saveSettings(with("t", "e", "9", "SECOND", "1",
                "1", 2)));
        assertEquals(before, result());
        assertEquals(SETTINGS, edit("arc1", "arc2").getSettings());
        Files.delete(inside);
        Files.delete(dir);
    }

    @Test
    void anInputWithoutMatchingDataFails() throws IOException {
        docs();
        mine("arc1", "arc2", SETTINGS);
        Map<String, String> before = result();
        setMeta("NUMBER_OF_ROWS", "6");
        assertEquals(EpisodeCodes.RESULT_FAILED, run("arc1", "arc2"));
        setMeta("NUMBER_OF_ROWS", "-1");
        assertEquals(EpisodeCodes.RESULT_FAILED, run("arc1", "arc2"));
        docs();
        Files.delete(p.projectDir().resolve("data/arc1.data"));
        assertEquals(EpisodeCodes.RESULT_FAILED, run("arc1", "arc2"));
        assertEquals(before, result());
    }

    @Test
    void stoppingWhileWritingKeepsTheResult() {
        docs();
        mine("arc1", "arc2", SETTINGS);
        Map<String, String> before = result();
        for (int stopAt : new int[] {1, 3}) {
            XMBMNodeEpisodeRule node = new XMBMNodeEpisodeRule() {
                @Override
                CXMTableSaver newSaver() {
                    return new CXMTableSaver() {
                        private int row;

                        @Override
                        public void createRowData(byte[] data, int[] sizes) {
                            super.createRowData(data, sizes);
                            assertTrue(IsRunning());
                            if (++row == stopAt) {
                                StopRunning();
                            }
                        }
                    };
                }
            };
            assertEquals(EpisodeCodes.RESULT_STOPPED, run(node, "arc1", "arc2"));
            assertFalse(node.IsRunning());
            assertEquals(before, result());
        }
    }

    // 계산이 수 초 걸리는 입력을 다른 스레드에서 멈춥니다.
    @Test
    void stoppingWhileComputingKeepsTheResult() throws Exception {
        List<String> lines = new ArrayList<>(List.of("t,e"));
        java.util.Random random = new java.util.Random(1);
        for (int i = 0; i < 60_000; i++) {
            lines.add(i + ",e" + random.nextInt(7));
        }
        extract(1, new String[] {"t", "INTEGER"}, lines.toArray(new String[0]));
        save("arc1", "arc2", with("t", "e", "1000", "SECOND", "0", "100", 6));
        XMBMNodeEpisodeRule node = new XMBMNodeEpisodeRule();
        List<Integer> ended = new ArrayList<>();
        Thread thread = new Thread(() -> ended.add(run(node, "arc1", "arc2")));
        thread.start();
        long limit = System.nanoTime() + 60_000_000_000L;
        while (node.GetPBValue() <= 20 && System.nanoTime() < limit) {
            Thread.sleep(1);
        }
        int value = node.GetPBValue();
        node.StopRunning();
        thread.join(60_000);
        assertTrue(value > 20 && value < 90, "계산 중의 진행 값 " + value);
        assertEquals(List.of(EpisodeCodes.RESULT_STOPPED), ended);
        assertEquals(List.of("meta/arc2.meta"), List.copyOf(files("arc2").keySet()));
    }

    @Test
    void aStopBeforeTheRunStartsIsKept() {
        docs();
        save("arc1", "arc2", SETTINGS);
        XMBMNodeEpisodeRule node = new XMBMNodeEpisodeRule();
        assertEquals(EpisodeCodes.RESULT_OK, node.setFileStatus(PRJ, "arc1", "arc2", "run"));
        node.InitializeRunning();
        node.StopRunning();
        assertEquals(EpisodeCodes.RESULT_STOPPED, node.Run());
        assertEquals(List.of("meta/arc2.meta"), List.copyOf(files("arc2").keySet()));
        node.InitializeRunning();
        assertEquals(List.of(0, 100, 0), List.of(node.GetPBMin(), node.GetPBMax(), node.GetPBValue()));
        assertEquals(EpisodeCodes.RESULT_OK, node.Run());
        assertEquals(100, node.GetPBValue());
    }

    @Test
    void runningNeedsSavedSettings() {
        docs();
        assertEquals(EpisodeCodes.RESULT_FAILED, run("arc1", "arc2"));
        assertEquals(EpisodeCodes.RESULT_FAILED, new XMBMNodeEpisodeRule().Run());
        assertEquals(EpisodeCodes.RESULT_FAILED, new XMBMNodeEpisodeRule().saveSettings(SETTINGS));
        assertEquals(EpisodeCodes.RESULT_FAILED, new XMBMNodeEpisodeRule().setFileStatus(PRJ, "arc9", "arc2", "edit"));
        assertEquals(Map.of(), files("arc2"));
    }

    @Test
    void anOutputThatHoldsTheInputDataIsRefused() {
        docs();
        select("arc1", "arc2", "t", "e");
        sample("arc1", "arc3", 3);
        mine("arc1", "arc4", SETTINGS);
        select("arc4", "arc5", "support_num", "premise");
        for (String[] arcs : new String[][] {{"arc2", "arc1"}, {"arc3", "arc1"}, {"arc1", "arc1"}, {"arc5", "arc4"}}) {
            Map<String, String> before = files("");
            XMBMNodeEpisodeRule node = new XMBMNodeEpisodeRule();
            List<Integer> results = List.of(node.setFileStatus(PRJ, arcs[0], arcs[1], "edit"),
                    node.saveSettings(SETTINGS), run(arcs[0], arcs[1]));
            assertEquals(before, files(""), String.join(" -> ", arcs));
            assertEquals(List.of(EpisodeCodes.RESULT_FAILED, EpisodeCodes.RESULT_FAILED, EpisodeCodes.RESULT_FAILED),
                    results, String.join(" -> ", arcs));
        }
    }

    // ---- AC-5: 앞뒤의 다른 노드 ----

    /** 표의 행을 바로 계산기에 넣은 결과입니다. */
    private static List<String> expected(List<String> rows, int time, int event, long width) throws Exception {
        EpisodeMiner miner = new EpisodeMiner(() -> false);
        for (String row : rows) {
            String[] cells = row.split("\\|", -1);
            miner.add(Long.parseLong(cells[time]), cells[event]);
        }
        return miner.mine(width, BigDecimal.ZERO, BigDecimal.ZERO, 3, v -> { }).stream().map(r -> String.join("|",
                r.premise(), r.consequent(), String.valueOf(r.count()), r.support(), r.confidence())).toList();
    }

    @Test
    void dateColumnsAreReadInSeconds() {
        extract(1, new String[] {"d", "DATE"}, "d,e", "2026-11-17,B", "2026-11-16,가;나");
        mine("arc1", "arc2", with("d", "e", "1", "DAY", "0", "0", 2));
        assertEquals(List.of(), rows("arc2"), "하루 떨어진 시각은 폭 하루의 창에 함께 들지 않습니다");
        mine("arc1", "arc2", with("d", "e", "86401", "SECOND", "0", "0", 2));
        assertEquals(List.of("\"가;나\"|B|1|0.000006|0.000012"), rows("arc2"));
        mine("arc1", "arc2", with("d", "e", "48", "HOUR", "0", "0", 2));
        assertEquals(List.of("\"가;나\"|B|86400|0.333333|0.500000"), rows("arc2"));
        mine("arc1", "arc2", with("d", "e", "2880", "MINUTE", "0", "0", 2));
        assertEquals(List.of("\"가;나\"|B|86400|0.333333|0.500000"), rows("arc2"));
    }

    @Test
    void selectedColumnsAndSampledRowsAreReadByTheirIndex() throws Exception {
        extract(1, new String[] {"x", "INTEGER", "t", "INTEGER"}, "x,e,t", "9,A,1", "9,B,2", "9,A,4", "9,C,5", "9,B,6",
                "9,D,8", "9,A,9", "9,C,9");
        EpisodeSettingRequest settings = with("t", "e", "4", "SECOND", "0", "0", 3);
        select("arc1", "arc2", "e", "t");
        mine("arc2", "arc3", settings);
        List<String> all = expected(rows("arc1"), 2, 1, 4);
        assertFalse(all.isEmpty());
        assertEquals(all, rows("arc3"));
        sample("arc1", "arc4", 5);
        assertEquals(5, rows("arc4").size());
        mine("arc4", "arc5", settings);
        assertEquals(expected(rows("arc4"), 2, 1, 4), rows("arc5"));
    }

    @Test
    void noRulesIsATableWithoutRows() {
        docs();
        mine("arc1", "arc2", with("t", "e", "4", "SECOND", "0", "100", 2));
        result();
        assertEquals("0", meta("arc2", "NUMBER_OF_ROWS"));
        assertEquals(List.of(), rows("arc2"));
        // 표의 행이 없으면 XMBCORBATable은 null을 돌려줍니다(다른 노드의 빈 표와 같음).
        assertNull(table("arc2"));
        select("arc2", "arc3", "premise");
        assertEquals(List.of(), rows("arc3"));
        extract(1, new String[] {"t", "INTEGER"}, "t,e");
        assertEquals(EpisodeCodes.RESULT_OK, run("arc1", "arc2"), "행이 없는 입력");
        assertEquals(List.of(), rows("arc2"));
    }

    @Test
    void otherNodesReadTheResult() {
        docs();
        mine("arc1", "arc2", SETTINGS);
        String[][] table = table("arc2");
        assertEquals(DOCS_RULES, java.util.Arrays.stream(table).map(r -> String.join("|", r)).toList());

        select("arc2", "arc3", "confidence", "premise");
        assertEquals(List.of("C|0.750000", "A|0.714286", "A;C|0.666667"), rows("arc3"));

        XMBDNodeDataQuery q = new XMBDNodeDataQuery();
        assertEquals(0, q.setFileStatus(PRJ, "arc2", "arc4"));
        q.setQueryArray(new String[] {"3C>0.7"}, new int[] {4}, new String[] {" "}, new String[] {"1"});
        q.setReadStatus(0, 2);
        q.getData();
        q.setTransStatus(1);
        q.GetPBMin();
        q.GetPBMax();
        assertEquals(0, q.Run());
        q.newRowSet(true);
        q.saveMetaData();
        assertEquals(DOCS_RULES.subList(0, 2), rows("arc4"));

        XMBDNodeColumnCompute compute = new XMBDNodeColumnCompute();
        assertEquals(0, compute.setFileStatus(PRJ, "arc2", "arc5", "edit"));
        assertEquals(0, compute.saveSettings("twice", "support_num*2"));
        assertEquals(0, compute.setFileStatus(PRJ, "arc2", "arc5", "run"));
        compute.InitializeRunning();
        assertEquals(0, compute.Run());
        assertEquals(DOCS_RULES.get(0) + "|6.0", rows("arc5").get(0));
    }

    @Test
    void changedInputColumnsFail() {
        docs();
        mine("arc1", "arc2", SETTINGS);
        Map<String, String> before = result();
        for (String[] lines : new String[][] {{"t,f", "1,A"}, {"t,e,x", "1,A,z"}, {"e,t", "A,1"}}) {
            extract(1, new String[] {"t", "INTEGER"}, lines);
            assertEquals(EpisodeCodes.RESULT_CHANGED, run("arc1", "arc2"), lines[0]);
        }
        extract(1, new String[] {"t", "INTEGER", "e", "INTEGER"}, "t,e", "1,2");
        assertEquals(EpisodeCodes.RESULT_CHANGED, run("arc1", "arc2"));
        assertEquals(before, result());
    }
}
