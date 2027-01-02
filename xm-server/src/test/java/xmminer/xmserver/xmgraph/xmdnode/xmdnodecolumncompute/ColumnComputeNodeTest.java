package xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ComputeCheckValue;
import xmminer.xmapi.ComputeCodes;
import xmminer.xmlib.XMGEStatus;
import xmminer.xmlib.xmtable.CXMTableSaver;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.XMBDialogVNode;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetwork;
import xmminer.xmserver.xmgraph.xmmnode.xmmnoderegression.XMBMNodeRegression;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;
import xmminer.xmserver.xmlib.XMBCORBATable;

// SPEC-20270102-column-compute AC-2, AC-3, AC-4 (REQ-2, REQ-4~REQ-8)
// 설정 저장, 실행 결과와 메타, 계산할 수 없는 행, 실패·중지 때의 이전 결과, 다른 노드와 이어 쓰기를 봅니다.
class ColumnComputeNodeTest {

    private static final String PRJ = "prj";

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

    private long extract(String sample, int arc, String... types) {
        return p.extractCsv(sample, arc, XmTestProject.types(types), true, "yyyy-MM-dd");
    }

    private long extractLines(int arc, String[] types, String... lines) {
        try {
            Files.write(p.sourceDir().resolve("lines.csv"), List.of(lines), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return extract("lines.csv", arc, types);
    }

    private void cosmetic() {
        assertEquals(20, extract("cosmetic.csv", 1, "ID", "INTEGER", "age", "INTEGER"));
    }

    private static XMBDNodeColumnCompute edit(String in, String out) {
        XMBDNodeColumnCompute node = new XMBDNodeColumnCompute();
        assertEquals(XMBDNodeColumnCompute.OK, node.setFileStatus(PRJ, in, out, "edit"));
        return node;
    }

    private static void save(String in, String out, String name, String formula) {
        XMBDNodeColumnCompute node = edit(in, out);
        assertEquals(new ComputeCheckValue(ComputeCodes.OK, -1), node.check(name, formula), name + " = " + formula);
        assertEquals(XMBDNodeColumnCompute.OK, node.saveSettings(name, formula));
    }

    private static int run(XMBDNodeColumnCompute node, String in, String out) {
        int ready = node.setFileStatus(PRJ, in, out, "run");
        if (ready != XMBDNodeColumnCompute.OK) {
            return ready;
        }
        node.InitializeRunning();
        return node.Run();
    }

    private static int run(String in, String out) {
        return run(new XMBDNodeColumnCompute(), in, out);
    }

    private static void compute(String in, String out, String name, String formula) {
        save(in, out, name, formula);
        assertEquals(XMBDNodeColumnCompute.OK, run(in, out));
    }

    // ---- 결과 읽기 ----

    private static List<String> rows(String arc) {
        return TableDump.readRows(PRJ, arc);
    }

    private static List<String> lastCells(String arc) {
        return rows(arc).stream().map(r -> r.substring(r.lastIndexOf('|') + 1)).toList();
    }

    private String meta(String arc, String key) {
        return XmTestProject.readMetaValue(p.meta(arc), key);
    }

    /** 입력의 각 행 뒤에 계산 값이 붙은 행입니다. */
    private static List<String> extended(List<String> input, BiFunction<String[], Integer, String> cell) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            out.add(input.get(i) + "|" + cell.apply(input.get(i).split("\\|", -1), i));
        }
        return out;
    }

    private static String times(String cell, double factor) {
        return Double.toString(Double.parseDouble(cell) * factor);
    }

    /** 프로젝트 폴더의 모든 파일과 내용입니다. prefix가 있으면 그 이름으로 시작하는 파일만 봅니다. */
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

    private static final List<String> RESULT_FILES = List.of("data/arc2.data", "index/arc2.cidx", "index/arc2.nidx",
            "index/arc2.ridx", "meta/arc2.meta");

    private Map<String, String> result() {
        Map<String, String> files = files("arc2");
        assertEquals(RESULT_FILES, List.copyOf(files.keySet()), "결과 파일과 남은 임시 파일");
        return files;
    }

    // ---- AC-2: 결과와 메타, 재편집 ----

    @Test
    void theComputedColumnIsAddedToEveryRow() {
        cosmetic();
        compute("arc1", "arc2", "new_age", "(age*3)");
        List<String> input = rows("arc1");
        assertEquals(extended(input, (c, i) -> times(c[3], 3)), rows("arc2"));
        assertEquals("90.0", lastCells("arc2").get(0));
        result();
    }

    @Test
    void theOutputMetaDescribesAnOrdinaryTable() {
        cosmetic();
        compute("arc1", "arc2", "new_age", "(age*3)");
        String columns = meta("arc1", "COLUMN_LIST");
        assertEquals(columns + "^new_age", meta("arc2", "COLUMN_LIST"));
        assertEquals("1^2^3^4^5^6^7^8^9^10^11^12", meta("arc2", "COLUMN_INDEX"));
        assertEquals("12", meta("arc2", "NUMBER_OF_COLUMNS"));
        assertEquals("20", meta("arc2", "NUMBER_OF_ROWS"));
        assertEquals("arc2", meta("arc2", "DATA_FILE"));
        assertEquals("arc2", meta("arc2", "ROW_INDEX"));
        assertEquals("XMDNodeColumnCompute", meta("arc2", "PREVIOUS_NODE"));
        assertNull(meta("arc2", "NEXT_NODE"));
        assertEquals("XMDNodeColumnCompute", meta("arc1", "NEXT_NODE"));
        assertEquals("REAL^INFINITE^CONTINUOUS^CARDINAL^not_sorted^not_filtered^not_transformed^computed",
                meta("arc2", "new_age"));
        for (String column : columns.split("\\^")) {
            assertEquals(meta("arc1", column), meta("arc2", column), column);
        }
    }

    @Test
    void settingsAreShownAgainExactlyAsSaved() {
        extractLines(1, new String[] {"a", "INTEGER"}, "a,my col,a+b,나이,x[y", "1,2,3,4,5");
        String formula = " [my col]*2 + [a+b] - C0 / 나이 + max([x[y], 1e-3)  ";
        compute("arc1", "arc2", "새 컬럼=1", formula);
        XMBDNodeColumnCompute again = edit("arc1", "arc2");
        assertEquals("새 컬럼=1", again.getComputeName());
        assertEquals(formula, again.getComputeFormula());
        assertArrayEquals(new String[] {"a", "my col", "a+b", "나이", "x[y"}, again.getColumnList());
        assertArrayEquals(new String[] {"INTEGER", "STRING", "STRING", "STRING", "STRING"}, again.getColumnType());
        assertEquals(List.of(Double.toString(2 * 2 + 3 - 1.0 / 4 + 5)), lastCells("arc2"));
    }

    @Test
    void openingTheSettingsWritesNothing() {
        cosmetic();
        Map<String, String> before = files("");
        XMBDNodeColumnCompute first = edit("arc1", "arc2");
        assertEquals("", first.getComputeName());
        assertEquals("", first.getComputeFormula());
        assertEquals("OK", first.check("n", "age").code());
        assertEquals("FORMULA_SYNTAX", first.check("n", "age age").code());
        assertEquals(before, files(""));
        compute("arc1", "arc2", "n", "age");
        before = files("");
        edit("arc1", "arc2");
        assertEquals(before, files(""));
    }

    // 다른 노드가 만든 출력에 남은 설정은 이 노드의 것이 아닙니다.
    @Test
    void settingsOfAnotherNodeAreNotShown() {
        cosmetic();
        compute("arc1", "arc2", "n", "age");
        select("arc2", "arc3", "ID", "n");
        assertEquals("n", meta("arc3", "compute_column_name"));
        XMBDNodeColumnCompute node = edit("arc1", "arc3");
        assertEquals("", node.getComputeName());
        assertEquals("", node.getComputeFormula());
        assertEquals(XMBDNodeColumnCompute.FAILED, run("arc1", "arc3"));
    }

    @Test
    void namesThatWouldBreakTheMetaAreRejected() {
        cosmetic();
        XMBDNodeColumnCompute node = edit("arc1", "arc2");
        Map<String, String> before = files("");
        Map<String, String> bad = new TreeMap<>();
        bad.put("", ComputeCodes.NAME_EMPTY);
        bad.put("  ", ComputeCodes.NAME_EMPTY);
        for (String name : new String[] {"a[b", "a]b", "a^b", "a\nb", "a\tb", "a\u007fb", " a", "a ", "\u3000a", "\ud800"}) {
            bad.put(name, ComputeCodes.NAME_INVALID);
        }
        bad.put("age", ComputeCodes.NAME_DUPLICATE);
        for (String name : new String[] {"PREVIOUS_NODE", "NEXT_NODE", "DATA_FILE", "ROW_INDEX", "COLUMN_LIST",
            "OLD_COLUMN_LIST", "COLUMN_INDEX", "NUMBER_OF_COLUMNS", "NUMBER_OF_ROWS", "FILTERING_FILE",
            "NEW_COLUMN_LIST", "NEW_COLUMN_INDEX", "NEW_DATA_FILE", "NEW_ROW_INDEX", "NUMBER_OF_NEW_COLUMNS",
            "COLUMN_DELIMITER", "NULL_VALUE", "sampling_index", "partition_index", "compute_column_name",
            "compute_formula"}) {
            bad.put(name, ComputeCodes.NAME_RESERVED);
        }
        bad.forEach((name, code) -> {
            assertEquals(new ComputeCheckValue(code, -1), node.check(name, "age"), "[" + name + "]");
            assertEquals(XMBDNodeColumnCompute.FAILED, node.saveSettings(name, "age"), "[" + name + "]");
        });
        assertEquals(new ComputeCheckValue(ComputeCodes.NAME_EMPTY, -1), node.check(null, "age"));
        assertEquals(before, files(""));
    }

    @Test
    void formulasThatWouldBreakTheMetaAreRejected() {
        cosmetic();
        XMBDNodeColumnCompute node = edit("arc1", "arc2");
        Map<String, String> before = files("");
        for (String formula : new String[] {"", "1+", "2^3", "age\n[NUMBER_OF_ROWS]9", "age\r[DATA_FILE]x", "[a^b]"}) {
            assertEquals(XMBDNodeColumnCompute.FAILED, node.saveSettings("n", formula), formula);
        }
        assertEquals(new ComputeCheckValue(ComputeCodes.FORMULA_INCOMPLETE, 2), node.check("n", "1+"));
        assertEquals(new ComputeCheckValue(ComputeCodes.FORMULA_CONTROL_CHARACTER, 3), node.check("n", "age\n+1"));
        assertEquals(before, files(""));
    }

    // 이 노드가 쓰는 키와 이름이 같은 입력 컬럼은 메타에서 구분할 수 없습니다.
    @Test
    void anInputColumnNamedLikeASettingKeyIsRefused() {
        extractLines(1, new String[0], "a,compute_formula", "1,2");
        assertEquals(XMBDNodeColumnCompute.FAILED, new XMBDNodeColumnCompute().setFileStatus(PRJ, "arc1", "arc2",
                "edit"));
    }

    // 저장하면서 쓰거나 지우는 키와 이름이 같은 입력 컬럼은 저장 뒤 늘 "컬럼이 바뀜"이 되므로 열 때 거절합니다.
    @Test
    void anInputColumnNamedLikeARewrittenKeyIsRefused() {
        List<String> opened = new ArrayList<>();
        for (String key : new String[] {"PREVIOUS_NODE", "NEXT_NODE", "DATA_FILE", "ROW_INDEX", "COLUMN_LIST",
            "COLUMN_INDEX", "NUMBER_OF_COLUMNS", "NEW_COLUMN_LIST", "NEW_COLUMN_INDEX", "NEW_DATA_FILE",
            "NEW_ROW_INDEX", "NUMBER_OF_NEW_COLUMNS", "compute_column_name", "compute_formula"}) {
            extractLines(1, new String[0], "a," + key, "1,2");
            Map<String, String> before = files("");
            if (new XMBDNodeColumnCompute().setFileStatus(PRJ, "arc1", "arc2", "edit")
                    != XMBDNodeColumnCompute.FAILED) {
                opened.add(key);
            }
            assertEquals(before, files(""), key);
        }
        assertEquals(List.of(), opened);
    }

    // 컬럼 목록과 번호의 개수가 다르면 어느 컬럼을 읽을지 알 수 없습니다. 실행 전, 설정을 열 때 이미 거절합니다.
    @Test
    void anInputWhoseColumnIndexDoesNotMatchIsRefused() throws IOException {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        XMBDNodeColumnCompute opened = edit("arc1", "arc2");
        setMeta("COLUMN_INDEX", "1^2");
        Map<String, String> before = files("");
        int saved = opened.saveSettings("m", "age");
        int again = new XMBDNodeColumnCompute().setFileStatus(PRJ, "arc1", "arc2", "edit");
        assertEquals(before, files(""));
        assertEquals(XMBDNodeColumnCompute.FAILED, saved);
        assertEquals(XMBDNodeColumnCompute.FAILED, again);
    }

    // 저장은 입력의 메타를 <입력>.tmp.meta에 쓴 뒤 바꿉니다. 입력의 데이터가 그 이름의 arc이면 그 메타를 잃습니다.
    @Test
    void anInputThatReadsItsOwnTemporaryNameIsRefused() throws IOException {
        cosmetic();
        copyInput("arc1.tmp");
        setMeta("DATA_FILE", "arc1.tmp");
        assertRefused("arc1", "arc2");
    }

    // 옛 결과를 다 치우지 못하면 이미 치운 파일을 되돌리고, 앞뒤 메타도 그대로 둡니다.
    @Test
    void aFailedSaveKeepsTheResultAndTheSettings() throws IOException {
        cosmetic();
        Path blocked = p.projectDir().resolve("index/arc2.cidx");
        Path inside = blocked.resolve("keep");
        Files.createDirectories(blocked);
        Files.createFile(inside);
        Map<String, String> before = files("");
        assertEquals(XMBDNodeColumnCompute.FAILED, edit("arc1", "arc2").saveSettings("n", "age*2"));
        assertEquals(before, files(""), "첫 저장");
        Files.delete(inside);
        Files.delete(blocked);

        compute("arc1", "arc2", "n", "age*2");
        byte[] index = Files.readAllBytes(blocked);
        Files.delete(blocked);
        Files.createDirectories(blocked);
        Files.createFile(inside);
        before = files("");
        int saved = edit("arc1", "arc2").saveSettings("m", "age*3");
        assertEquals(before, files(""), "다시 저장");
        assertEquals(XMBDNodeColumnCompute.FAILED, saved);
        assertEquals("n", edit("arc1", "arc2").getComputeName());
        Files.delete(inside);
        Files.delete(blocked);
        Files.write(blocked, index);

        // 치우던 중의 실패입니다. 앞의 .data와 .ridx는 이미 옮긴 뒤입니다.
        before = result();
        Path backup = Files.createDirectories(blocked.resolveSibling("arc2.cidx.bak"));
        Files.createFile(backup.resolve("keep"));
        assertEquals(XMBDNodeColumnCompute.FAILED, edit("arc1", "arc2").saveSettings("m", "age*3"));
        assertEquals(before, result());
        Files.delete(backup.resolve("keep"));
        Files.delete(backup);

        save("arc1", "arc2", "m", "age*3");
        assertEquals(List.of("meta/arc2.meta"), List.copyOf(files("arc2").keySet()));
    }

    @Test
    void savingAgainWithoutAChangeKeepsTheResult() {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        Map<String, String> before = result();
        save("arc1", "arc2", "n", "age*2");
        assertEquals(before, result());
    }

    // 설정을 바꿔 저장하면 메타가 새 설정을 나타내므로, 맞지 않는 옛 데이터 파일은 남지 않습니다(아직 실행하지 않은 상태).
    @Test
    void savingAChangeDropsTheResultThatNoLongerMatches() {
        cosmetic();
        for (String[] change : new String[][] {{"n", "age*3"}, {"m", "age*2"}}) {
            compute("arc1", "arc2", "n", "age*2");
            save("arc1", "arc2", change[0], change[1]);
            assertEquals(List.of("meta/arc2.meta"), List.copyOf(files("arc2").keySet()));
            assertEquals(meta("arc1", "COLUMN_LIST") + "^" + change[0], meta("arc2", "COLUMN_LIST"));
            assertEquals(XMBDNodeColumnCompute.OK, run("arc1", "arc2"));
        }
        assertEquals(extended(rows("arc1"), (c, i) -> times(c[3], 2)), rows("arc2"));
    }

    @Test
    void savingAfterTheInputColumnsChangedDropsTheResult() {
        extractLines(1, new String[] {"a", "INTEGER"}, "a,b", "1,2", "3,4");
        compute("arc1", "arc2", "n", "a*2");
        extractLines(1, new String[] {"a", "INTEGER"}, "a,b,c", "1,2,5");
        save("arc1", "arc2", "n", "a*2");
        assertEquals(List.of("meta/arc2.meta"), List.copyOf(files("arc2").keySet()));
        assertEquals(XMBDNodeColumnCompute.OK, run("arc1", "arc2"));
        assertEquals(List.of("1|2|5|2.0"), rows("arc2"));
    }

    // ---- AC-3: 계산할 수 없는 행과 실패 ----

    @Test
    void rowsThatCannotBeComputedGetAnEmptyCell() {
        extractLines(1, new String[0], "a,b", "6,2", ",2", "x,2", "6,0", "0,0", "1,000", "7,2", "1e308,1e-300");
        compute("arc1", "arc2", "q", "a/b");
        assertEquals(List.of("6|2|3.0", "|2|", "x|2|", "6|0|", "0|0|", "1|000|", "7|2|3.5", "1e308|1e-300|"),
                rows("arc2"));
    }

    @Test
    void anInputWithoutRowsGivesAResultWithoutRows() {
        extractLines(1, new String[] {"a", "INTEGER"}, "a,b");
        assertEquals("0", meta("arc1", "NUMBER_OF_ROWS"));
        compute("arc1", "arc2", "n", "a*2");
        assertEquals("0", meta("arc2", "NUMBER_OF_ROWS"));
        assertEquals("a^b^n", meta("arc2", "COLUMN_LIST"));
        assertEquals(List.of(), rows("arc2"));
        result();
    }

    @Test
    void aChangedRowCountIsComputedAgain() {
        extractLines(1, new String[] {"a", "INTEGER"}, "a,b", "1,2", "3,4");
        compute("arc1", "arc2", "n", "a*2");
        List<String> lines = new ArrayList<>(List.of("a,b"));
        for (int i = 1; i <= 200; i++) {
            lines.add(i + ",x");
        }
        extractLines(1, new String[] {"a", "INTEGER"}, lines.toArray(new String[0]));
        assertEquals(XMBDNodeColumnCompute.OK, run("arc1", "arc2"));
        assertEquals("200", meta("arc2", "NUMBER_OF_ROWS"));
        assertEquals(extended(rows("arc1"), (c, i) -> times(c[0], 2)), rows("arc2"));
    }

    @Test
    void changedInputColumnsFailAndKeepTheResult() {
        extractLines(1, new String[] {"a", "INTEGER"}, "a,b", "1,2", "3,4");
        compute("arc1", "arc2", "n", "a*2");
        Map<String, String> before = result();
        // 이름, 개수, 순서, 타입이 바뀐 입력입니다.
        extractLines(1, new String[] {"a", "INTEGER"}, "a,c", "1,2");
        assertEquals(XMBDNodeColumnCompute.CHANGED, run("arc1", "arc2"));
        extractLines(1, new String[] {"a", "INTEGER"}, "a,b,c", "1,2,3");
        assertEquals(XMBDNodeColumnCompute.CHANGED, run("arc1", "arc2"));
        extractLines(1, new String[] {"a", "INTEGER"}, "b,a", "1,2");
        assertEquals(XMBDNodeColumnCompute.CHANGED, run("arc1", "arc2"));
        extractLines(1, new String[] {"a", "FLOAT"}, "a,b", "1,2");
        assertEquals(XMBDNodeColumnCompute.CHANGED, run("arc1", "arc2"));
        assertEquals(before, result());
    }

    // setFileStatus 뒤 Run이 시작되기 전에 입력이 바뀌어도 잡습니다.
    @Test
    void theInputIsReadAgainWhenTheRunStarts() {
        extractLines(1, new String[] {"a", "INTEGER"}, "a,b", "1,2");
        compute("arc1", "arc2", "n", "a*2");
        Map<String, String> before = result();
        XMBDNodeColumnCompute node = new XMBDNodeColumnCompute();
        assertEquals(XMBDNodeColumnCompute.OK, node.setFileStatus(PRJ, "arc1", "arc2", "run"));
        extractLines(1, new String[] {"a", "INTEGER"}, "a,c", "1,2");
        node.InitializeRunning();
        assertEquals(XMBDNodeColumnCompute.CHANGED, node.Run());
        assertEquals(before, result());
    }

    // 저장 형식은 한 행에 16,383바이트까지입니다. 새 값 "1.0"이 3바이트입니다.
    @Test
    void aRowOverTheStorageLimitFailsAndKeepsTheResult() {
        int limit = XMBDNodeColumnCompute.MAX_ROW_BYTES;
        assertEquals(128 * 128 - 1, limit);
        String longest = "가" + "x".repeat(limit - 3 - 1 - 3);
        extractLines(1, new String[0], "a,b", "1," + longest);
        compute("arc1", "arc2", "n", "a");
        assertEquals(List.of("1|" + longest + "|1.0"), rows("arc2"));
        Map<String, String> before = result();
        extractLines(1, new String[0], "a,b", "1,y", "1," + longest + "x");
        assertEquals(XMBDNodeColumnCompute.FAILED, run("arc1", "arc2"));
        assertEquals(before, result());
    }

    // CXMTableSaver는 쓰기 오류를 출력만 하고 넘어갑니다. 파일 크기로 잡아야 합니다.
    @Test
    void aWriteTheSaverDidNotReportFailsAndKeepsTheResult() {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        Map<String, String> before = result();
        for (int skipped : new int[] {1, 20}) {
            XMBDNodeColumnCompute node = new XMBDNodeColumnCompute() {
                @Override
                CXMTableSaver newSaver() {
                    return new CXMTableSaver() {
                        private int row;

                        @Override
                        public void createRowData(byte[] data, int[] sizes) {
                            if (++row != skipped) {
                                super.createRowData(data, sizes);
                            }
                        }
                    };
                }
            };
            assertEquals(XMBDNodeColumnCompute.FAILED, run(node, "arc1", "arc2"));
            assertEquals(before, result());
        }
    }

    // 다섯 파일 가운데 뒤쪽을 바꾸지 못하면 앞서 바꾼 파일도 되돌립니다.
    @Test
    void aFailedReplacementPutsTheResultBack() throws IOException {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        Map<String, String> before = result();
        extractLines(1, new String[] {"ID", "INTEGER", "age", "INTEGER"},
                Files.readAllLines(p.sourceDir().resolve("cosmetic.csv")).subList(0, 6).toArray(new String[0]));
        for (String blocked : new String[] {"data/arc2.data.bak", "index/arc2.nidx.bak", "meta/arc2.meta.bak"}) {
            Path dir = Files.createDirectories(p.projectDir().resolve(blocked));
            Path inside = Files.createFile(dir.resolve("keep"));
            assertEquals(XMBDNodeColumnCompute.FAILED, run("arc1", "arc2"), blocked);
            assertEquals(before, result(), blocked);
            Files.delete(inside);
            Files.delete(dir);
        }
        assertEquals(XMBDNodeColumnCompute.OK, run("arc1", "arc2"));
        assertEquals(5, rows("arc2").size());
        result();
    }

    // 앞 노드를 실행하지 않아 데이터가 없거나 메타와 맞지 않으면 빈 값을 쓰지 않고 실패합니다.
    @Test
    void anInputWithoutMatchingDataFails() throws IOException {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        Map<String, String> before = result();
        for (String file : new String[] {"data/arc1.data", "index/arc1.nidx", "index/arc1.ridx", "index/arc1.cidx"}) {
            Path path = p.projectDir().resolve(file);
            byte[] bytes = Files.readAllBytes(path);
            Files.write(path, java.util.Arrays.copyOf(bytes, bytes.length - 1));
            assertEquals(XMBDNodeColumnCompute.FAILED, run("arc1", "arc2"), file + " 잘림");
            Files.delete(path);
            assertEquals(XMBDNodeColumnCompute.FAILED, run("arc1", "arc2"), file + " 없음");
            Files.write(path, bytes);
        }
        assertEquals(before, result());
        assertEquals(XMBDNodeColumnCompute.OK, run("arc1", "arc2"));
    }

    private void setMeta(String key, String value) throws IOException {
        Files.write(p.meta("arc1"), Files.readAllLines(p.meta("arc1")).stream()
                .map(l -> l.startsWith("[" + key + "]") ? "[" + key + "]" + value : l).toList());
    }

    private static final Map<String, String> FOLDERS = Map.of(".data", "data", ".ridx", "index", ".cidx", "index",
            ".nidx", "index", ".meta", "meta");

    /** arc1의 파일을 메타 값 name이 가리키는 자리에 복사합니다. 검사가 없으면 실행이 그 파일을 읽고 성공합니다. */
    private void copyInput(String name) throws IOException {
        for (Map.Entry<String, String> e : FOLDERS.entrySet()) {
            Path folder = p.projectDir().resolve(e.getValue());
            Path target = folder.resolve(name + e.getKey()).normalize();
            Files.createDirectories(target.getParent());
            Files.copy(folder.resolve("arc1" + e.getKey()), target,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // 메타는 다른 사람이 준 프로젝트의 것일 수 있습니다. 파일 이름 하나가 아닌 값으로는 아무 파일도 열지 않습니다.
    @Test
    void metaValuesThatAreNotAFileNameAreRefused() throws IOException {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        Map<String, String> before = result();
        for (String name : new String[] {"../../other/all/x", "../meta/x", tmp.resolve("outside/x").toString(), "sub/x",
            "a\\b", "a:b", "a\tb", "a\u007fb", ".", "..", ""}) {
            copyInput(name);
            for (String key : new String[] {"DATA_FILE", "ROW_INDEX"}) {
                setMeta(key, name);
                for (String job : new String[] {"edit", "run"}) {
                    assertEquals(XMBDNodeColumnCompute.FAILED, new XMBDNodeColumnCompute().setFileStatus(PRJ, "arc1",
                            "arc2", job), key + "=" + name + " " + job);
                }
                assertEquals(before, result(), key + "=" + name);
                setMeta(key, "arc1");
            }
        }
        // 설정 창을 연 뒤, 또는 실행 준비 뒤에 바뀐 값도 다시 봅니다.
        XMBDNodeColumnCompute opened = edit("arc1", "arc2");
        XMBDNodeColumnCompute ready = new XMBDNodeColumnCompute();
        assertEquals(XMBDNodeColumnCompute.OK, ready.setFileStatus(PRJ, "arc1", "arc2", "run"));
        setMeta("DATA_FILE", "../../other/all/x");
        assertEquals(XMBDNodeColumnCompute.FAILED, opened.saveSettings("m", "age"));
        ready.InitializeRunning();
        assertEquals(XMBDNodeColumnCompute.FAILED, ready.Run());
        assertEquals(before, result());
    }

    // 이름은 맞아도 링크가 폴더 밖을 가리키면 읽지 않습니다.
    @Test
    void linksOutOfTheProjectFoldersAreNotRead() throws IOException {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        Map<String, String> before = result();
        copyInput(tmp.resolve("outside/x").toString());
        copyInput("linked");
        setMeta("DATA_FILE", "linked");
        setMeta("ROW_INDEX", "linked");
        assertEquals(XMBDNodeColumnCompute.OK, run("arc1", "arc2"), "링크가 없으면 읽습니다");
        assertEquals(before.get("data/arc2.data"), result().get("data/arc2.data"));
        before = result();
        for (Map.Entry<String, String> e : FOLDERS.entrySet()) {
            Path file = p.projectDir().resolve(e.getValue()).resolve("linked" + e.getKey());
            byte[] bytes = Files.readAllBytes(file);
            Files.delete(file);
            Files.createSymbolicLink(file, tmp.resolve("outside/x" + e.getKey()));
            assertEquals(XMBDNodeColumnCompute.FAILED, run("arc1", "arc2"), e.getKey());
            assertEquals(before, result(), e.getKey());
            Files.delete(file);
            Files.write(file, bytes);
        }
    }

    @Test
    void stoppingKeepsTheResult() {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        Map<String, String> before = result();
        List<Integer> progress = new ArrayList<>();
        for (int stopAt : new int[] {1, 7, 20}) {
            XMBDNodeColumnCompute node = new XMBDNodeColumnCompute() {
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
            assertEquals(XMBDNodeColumnCompute.STOPPED, run(node, "arc1", "arc2"));
            assertFalse(node.IsRunning());
            progress.add(node.GetPBValue());
            assertEquals(before, result());
        }
        assertEquals(List.of(1, 7, 20), progress);
    }

    // 실행 요청 뒤 Run이 시작되기 전에 온 중지도 지켜지고, 다음 실행은 막지 않습니다.
    @Test
    void aStopBeforeTheRunStartsIsKept() {
        cosmetic();
        save("arc1", "arc2", "n", "age*2");
        XMBDNodeColumnCompute node = new XMBDNodeColumnCompute();
        assertEquals(XMBDNodeColumnCompute.OK, node.setFileStatus(PRJ, "arc1", "arc2", "run"));
        node.InitializeRunning();
        node.StopRunning();
        assertEquals(XMBDNodeColumnCompute.STOPPED, node.Run());
        assertEquals(List.of("meta/arc2.meta"), List.copyOf(files("arc2").keySet()));
        node.InitializeRunning();
        assertEquals(0, node.GetPBMin());
        assertEquals(20, node.GetPBMax());
        assertEquals(0, node.GetPBValue());
        assertEquals(XMBDNodeColumnCompute.OK, node.Run());
        assertEquals(20, node.GetPBValue());
    }

    @Test
    void runningNeedsSavedSettings() {
        cosmetic();
        assertEquals(XMBDNodeColumnCompute.FAILED, run("arc1", "arc2"));
        assertEquals(XMBDNodeColumnCompute.FAILED, new XMBDNodeColumnCompute().setFileStatus(PRJ, "nope", "arc2",
                "edit"));
        assertEquals(XMBDNodeColumnCompute.FAILED, new XMBDNodeColumnCompute().setFileStatus(PRJ, "arc1", "arc1",
                "edit"));
        assertEquals(Map.of(), files("arc2"));
        assertEquals(Map.of(), files("nope"));
    }

    // ---- 입력이 다른 노드의 출력일 때 ----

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

    // 컬럼 선택의 출력은 입력의 데이터 파일을 띄엄띄엄한 COLUMN_INDEX로 가리킵니다.
    @Test
    void selectedColumnsAreReadByTheirIndex() {
        cosmetic();
        select("arc1", "arc2", "ID", "age", "rank");
        assertEquals("1^4^11", meta("arc2", "COLUMN_INDEX"));
        compute("arc2", "arc3", "n", "age*2+C0");
        assertEquals("1^2^3^4", meta("arc3", "COLUMN_INDEX"));
        List<String> source = rows("arc1");
        List<String> expected = new ArrayList<>();
        for (String r : source) {
            String[] c = r.split("\\|", -1);
            expected.add(c[0] + "|" + c[3] + "|" + c[10] + "|"
                    + (Double.parseDouble(c[3]) * 2 + Double.parseDouble(c[0])));
        }
        assertEquals(expected, rows("arc3"));
    }

    // 샘플링의 출력은 입력의 데이터 파일을 일부 행의 ROW_INDEX로 가리킵니다.
    @Test
    void sampledRowsAreReadByTheirIndex() {
        long total = extract("c45_data_adult.csv", 1, "age", "INTEGER");
        assertTrue(total > 128);
        sample("arc1", "arc2", 9);
        compute("arc2", "arc3", "n", "age*2");
        assertEquals("9", meta("arc3", "NUMBER_OF_ROWS"));
        assertEquals(extended(rows("arc2"), (c, i) -> times(c[0], 2)), rows("arc3"));
    }

    // 쓰지 않는 레거시 NEW_* 컬럼은 결과 표로 옮기지 않습니다(D-1).
    @Test
    void legacyNewColumnsAreNotCarriedOver() throws IOException {
        extractLines(1, new String[] {"a", "INTEGER"}, "a,b", "1,2");
        List<String> lines = new ArrayList<>(Files.readAllLines(p.meta("arc1")));
        lines.addAll(List.of("[NEW_COLUMN_LIST]old", "[old]REAL^INFINITE^CONTINUOUS^CARDINAL^not_sorted",
                "[NEW_DATA_FILE]new_arc1", "[NEW_ROW_INDEX]new_arc1", "[NEW_COLUMN_INDEX]1",
                "[NUMBER_OF_NEW_COLUMNS]1"));
        Files.write(p.meta("arc1"), lines);
        assertArrayEquals(new String[] {"a", "b"}, edit("arc1", "arc2").getColumnList());
        compute("arc1", "arc2", "n", "a+1");
        assertEquals(List.of("1|2|2.0"), rows("arc2"));
        for (String key : new String[] {"NEW_COLUMN_LIST", "old", "NEW_DATA_FILE", "NEW_ROW_INDEX",
            "NEW_COLUMN_INDEX", "NUMBER_OF_NEW_COLUMNS"}) {
            assertNull(meta("arc2", key), key);
        }
    }

    // ---- 출력이 입력의 데이터를 가진 arc일 때 ----

    /** 열기, 저장, 실행을 모두 해 보고, 거절되었으며 프로젝트의 모든 파일과 입력의 행이 그대로인지 봅니다. */
    private void assertRefused(String in, String out) {
        Map<String, String> before = files("");
        List<String> input = rows(in);
        assertFalse(input.isEmpty());
        XMBDNodeColumnCompute node = new XMBDNodeColumnCompute();
        int opened = node.setFileStatus(PRJ, in, out, "edit");
        int saved = node.saveSettings("refused", "1");
        int ran = run(in, out);
        String what = in + " -> " + out;
        assertEquals(before, files(""), what);
        assertEquals(input, rows(in), what);
        assertEquals(List.of(XMBDNodeColumnCompute.FAILED, XMBDNodeColumnCompute.FAILED, XMBDNodeColumnCompute.FAILED),
                List.of(opened, saved, ran), what);
    }

    @Test
    void anOutputThatHoldsTheDataOfASelectedInputIsRefused() {
        cosmetic();
        select("arc1", "arc2", "ID", "age");
        assertEquals("arc1", meta("arc2", "DATA_FILE"));
        assertRefused("arc2", "arc1");
        compute("arc2", "arc3", "n", "age*2");
        assertEquals(extended(rows("arc2"), (c, i) -> times(c[1], 2)), rows("arc3"));
    }

    @Test
    void anOutputThatHoldsTheDataOfASampledInputIsRefused() {
        cosmetic();
        sample("arc1", "arc2", 5);
        assertEquals("arc1", meta("arc2", "DATA_FILE"));
        assertRefused("arc2", "arc1");
        compute("arc2", "arc3", "n", "age*2");
        assertEquals(extended(rows("arc2"), (c, i) -> times(c[3], 2)), rows("arc3"));
    }

    @Test
    void anOutputFurtherUpTheChainIsRefused() {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        select("arc2", "arc3", "ID", "age", "n");
        sample("arc3", "arc4", 5);
        select("arc4", "arc5", "ID", "n");
        assertEquals("arc2", meta("arc5", "DATA_FILE"));
        assertRefused("arc5", "arc2");
        // arc1의 데이터는 arc5가 읽지 않으므로 보통의 출력입니다.
        compute("arc5", "arc1", "m", "n/2");
        assertEquals(extended(rows("arc5"), (c, i) -> times(c[1], 0.5)), rows("arc1"));
    }

    @Test
    void theInputItselfIsRefusedAsTheOutput() {
        cosmetic();
        assertRefused("arc1", "arc1");
    }

    // 이름이 달라도 같은 파일(링크, 대소문자를 가리지 않는 파일 시스템)이거나, 행 색인만 쓰거나, 쓰는 도중의 임시 이름과
    // 같아도 거절합니다.
    @Test
    void anOutputThatIsTheInputUnderAnotherNameIsRefused() throws IOException {
        cosmetic();
        copyInput("arc8");
        for (Map.Entry<String, String> e : FOLDERS.entrySet()) {
            Files.createSymbolicLink(p.projectDir().resolve(e.getValue()).resolve("linked" + e.getKey()),
                    Path.of("arc8" + e.getKey()));
        }
        setMeta("DATA_FILE", "linked");
        assertRefused("arc1", "arc8");
        setMeta("DATA_FILE", "arc1");
        setMeta("ROW_INDEX", "linked");
        assertRefused("arc1", "arc8");
        setMeta("ROW_INDEX", "arc8");
        assertRefused("arc1", "arc8");
        setMeta("ROW_INDEX", "arc1");
        copyInput("arc2.tmp");
        setMeta("DATA_FILE", "arc2.tmp");
        assertRefused("arc1", "arc2");
    }

    // 설정 창을 연 뒤, 또는 실행 준비 뒤에 입력이 출력을 가리키게 되어도 쓰기 전에 다시 봅니다.
    @Test
    void theOutputIsCheckedAgainBeforeWriting() throws IOException {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        XMBDNodeColumnCompute opened = edit("arc1", "arc2");
        XMBDNodeColumnCompute ready = new XMBDNodeColumnCompute();
        assertEquals(XMBDNodeColumnCompute.OK, ready.setFileStatus(PRJ, "arc1", "arc2", "run"));
        setMeta("DATA_FILE", "arc2");
        Map<String, String> before = files("");
        int saved = opened.saveSettings("m", "age");
        ready.InitializeRunning();
        int ran = ready.Run();
        assertEquals(before, files(""));
        assertEquals(XMBDNodeColumnCompute.FAILED, saved);
        assertEquals(XMBDNodeColumnCompute.FAILED, ran);
    }

    // DATE 컬럼은 저장된 초로 계산합니다(D-9).
    @Test
    void dateColumnsAreComputedInSeconds() {
        extractLines(1, new String[] {"d", "DATE"}, "d,b", "2026-11-16,1", "2026-11-17,2");
        compute("arc1", "arc2", "day", "(d - C0) + d/86400");
        List<String> seconds = rows("arc1").stream().map(r -> r.substring(0, r.indexOf('|'))).toList();
        assertEquals(86400, Long.parseLong(seconds.get(1)) - Long.parseLong(seconds.get(0)));
        assertEquals(seconds.stream().map(s -> Double.toString(Long.parseLong(s) / 86400.0)).toList(),
                lastCells("arc2"));
    }

    // ---- AC-4: 뒤에 이어진 노드 ----

    private static String[][] table(String arc, String... columns) {
        XMBCORBATable t = new XMBCORBATable();
        assertEquals(0, t.Initialize(System.getProperty("minerdir") + "/xmminer/user/", PRJ, arc, 0));
        t.SetQueryColumns(columns);
        String[][] rows = t.GetRows(0, t.GetNumberOfRows());
        t.Finalize();
        return rows;
    }

    @Test
    void theDataNodeTableAndStatisticsReadTheResult() {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        String[][] input = table("arc1", "ID", "age");
        String[][] output = table("arc2", "ID", "n");
        assertEquals(20, output.length);
        double sum = 0;
        for (int i = 0; i < 20; i++) {
            assertEquals(input[i][0], output[i][0]);
            assertEquals(times(input[i][1], 2), output[i][1]);
            sum += Double.parseDouble(output[i][1]);
        }
        XMBDialogVNode v = new XMBDialogVNode();
        assertEquals(0, v.Initialize(PRJ, "arc2"));
        v.InitializeRunning();
        assertEquals(XMGEStatus.RUN_SUCCESS, v.Run());
        String[] statistics = null;
        for (String[] r : v.GetResult()) {
            if (r[0].equals("n")) {
                statistics = r;
            }
        }
        v.Finalize();
        assertTrue(statistics != null, "새 컬럼의 통계");
        assertTrue(List.of(statistics).stream().skip(1).anyMatch(near(sum / 20)), List.of(statistics).toString());
    }

    private static java.util.function.Predicate<String> near(double expected) {
        return s -> {
            try {
                return Math.abs(Double.parseDouble(s) - expected) < 1e-3;
            } catch (NumberFormatException e) {
                return false;
            }
        };
    }

    @Test
    void samplingReadsTheResult() {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        sample("arc2", "arc3", 5);
        List<String> sampled = rows("arc3");
        assertEquals(5, new HashSet<>(sampled).size());
        assertTrue(rows("arc2").containsAll(sampled));
    }

    @Test
    void partitioningReadsTheResult() {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        XMBDNodePartitioning edit = new XMBDNodePartitioning();
        assertEquals(0, edit.setFileStatus(PRJ, "arc2", "arc3", "arc4", "edit"));
        edit.setSelectedIndex(0);
        edit.setTrainingNumber(12);
        edit.setValidationNumber(8);
        edit.close();
        XMBDNodePartitioning run = new XMBDNodePartitioning();
        assertEquals(0, run.setFileStatus(PRJ, "arc2", "arc3", "arc4", "run"));
        run.GetPBMin();
        run.GetPBMax();
        assertEquals(0, run.Run());
        List<String> both = new ArrayList<>(rows("arc3"));
        assertEquals(12, both.size());
        both.addAll(rows("arc4"));
        assertEquals(TableDump.sorted(rows("arc2")), TableDump.sorted(both));
    }

    @Test
    void columnSelectReadsTheResult() {
        cosmetic();
        compute("arc1", "arc2", "n", "age*2");
        select("arc2", "arc3", "rank", "n");
        List<String> expected = new ArrayList<>();
        for (String r : rows("arc2")) {
            String[] c = r.split("\\|", -1);
            expected.add(c[10] + "|" + c[11]);
        }
        assertEquals(expected, rows("arc3"));
    }

    @Test
    void dataQueryReadsTheResult() {
        assertEquals(10, extract("regresssion.csv", 1, "x", "INTEGER", "y", "INTEGER"));
        compute("arc1", "arc2", "z", "x*10");
        XMBDNodeDataQuery q = new XMBDNodeDataQuery();
        assertEquals(0, q.setFileStatus(PRJ, "arc2", "arc3"));
        q.setQueryArray(new String[] {"3C>50"}, new int[] {2}, new String[] {" "}, new String[] {"1"});
        q.setReadStatus(0, 2);
        q.getData();
        q.setTransStatus(1);
        q.GetPBMin();
        q.GetPBMax();
        assertEquals(0, q.Run());
        q.newRowSet(true);
        q.saveMetaData();
        List<String> expected = rows("arc2").stream()
                .filter(r -> Double.parseDouble(r.substring(r.lastIndexOf('|') + 1)) > 50).toList();
        assertEquals(5, expected.size());
        assertEquals(expected, rows("arc3"));
    }

    @Test
    void regressionReadsTheResult() {
        assertEquals(10, extract("regresssion.csv", 1, "x", "INTEGER", "y", "INTEGER"));
        compute("arc1", "arc2", "z", "y*2+1");
        XMBMNodeRegression r = new XMBMNodeRegression();
        assertEquals(0, r.Initialize(PRJ, "arc2"));
        r.InitializeRunning();
        assertEquals(XMGEStatus.RUN_SUCCESS, r.Run("arc3", "z", new String[] {"y"}, true));
        double[] b = r.GetResultB();
        r.Finalize();
        assertEquals(1, b[0], 1e-9);
        assertEquals(2, b[1], 1e-9);
        String[][] input = table("arc2", "z", "y");
        String[][] output = table("arc3", "z", "y", "z_estimated");
        assertEquals(10, output.length);
        for (int i = 0; i < 10; i++) {
            assertEquals(Double.parseDouble(input[i][0]), Double.parseDouble(output[i][0]));
            assertEquals(Double.parseDouble(input[i][1]), Double.parseDouble(output[i][1]));
            assertEquals(Double.parseDouble(input[i][0]), Double.parseDouble(output[i][2]), 1e-9);
        }
    }

    private static int runC45(String arc, String[] inputs, String[] types, long rows) {
        String model = "c45m";
        XMBMNodeC45 node = new XMBMNodeC45();
        node.Write_setFileStatus(PRJ, model + "_par");
        String[][] settings = {{"PROJECT_PASS", "x"}, {"TREEGEN", "true"}, {"METHODLEARN", "true"},
            {"METHODTEST", "false"}, {"LEARNDATA", arc}, {"TESTDATA", arc}, {"LEARNRESULT", "arc8"},
            {"TESTRESULT", "arc9"}, {"METHODSTATUS", "0"}, {"MINOBS", "2"}, {"CF", "0.25"}, {"SUBSET", "false"},
            {"GAINRATIO", "false"}, {"REDUNDANCY", "1"}, {"SIGTHRESH", "0.05"}, {"SIGTEST", "false"}};
        for (String[] s : settings) {
            node.Write_setProfile(s[0], s[1]);
        }
        node.Write_setProfiles("COLUMN_LIST", inputs);
        node.Write_setProfiles("COLUMN_TYPE", types);
        node.Write_close();
        node.Read_setFileStatus(PRJ, arc);
        node.Write_setFileStatus(PRJ, "arc8");
        node.Write_setProfile("DATA_FILE", "arc8");
        node.Write_setProfile("ROW_INDEX", "arc8");
        node.Write_setProfile("NUMBER_OF_ROWS", Long.toString(rows));
        node.Write_setProfile("NUMBER_OF_COLUMNS", Integer.toString(inputs.length + 1));
        String[] list = java.util.Arrays.copyOf(inputs, inputs.length + 1);
        String[] index = new String[list.length];
        list[inputs.length] = "Estimate_Value";
        for (int i = 0; i < list.length; i++) {
            index[i] = Integer.toString(i + 1);
            node.Write_setProfile(list[i], node.Read_getProfile(inputs[Math.min(i, inputs.length - 1)]));
        }
        node.Write_setProfiles("COLUMN_LIST", list);
        node.Write_setProfiles("COLUMN_INDEX", index);
        node.Write_close();
        node.Read_close();
        node.Setm_sProjectName(PRJ);
        node.Setms_modelname(model);
        node.GetPBMin();
        node.GetPBMax();
        return node.Run();
    }

    private static void assertC45Rows(String arc, String... columns) {
        String[][] input = table(arc, columns);
        String[][] output = table("arc8", columns);
        assertEquals(input.length, output.length);
        for (int i = 0; i < input.length; i++) {
            assertEquals(Double.parseDouble(input[i][0]), Double.parseDouble(output[i][0]), "행 " + (i + 1));
            for (int c = 1; c < columns.length; c++) {
                assertEquals(input[i][c], output[i][c], "행 " + (i + 1) + " " + columns[c]);
            }
        }
    }

    @Test
    void c45ReadsTheResult() {
        long total = extract("c45_data_adult.csv", 1, "age", "INTEGER");
        compute("arc1", "arc2", "half", "age/2");
        String[] columns = {"half", "workclass", "class"};
        assertEquals(0, runC45("arc2", columns, new String[] {"REAL", "STRING", "STRING"}, total));
        assertC45Rows("arc2", columns);
    }

    // 통계를 낸 입력의 STRING 컬럼은 filtered로 표시되는데, C4.5는 그 표시가 있으면 없는 파일을 찾습니다. 결과 표의
    // 컬럼은 새 데이터 파일을 가리키므로 정렬·필터 표시를 물려받지 않습니다. 통계 값(FILTERING_FILE)은 물려받습니다.
    @Test
    void sortedAndFilteredMarksAreNotCarriedOver() throws IOException {
        long total = extract("c45_data_adult.csv", 1, "age", "INTEGER");
        XMBDNodeCalculate calculate = new XMBDNodeCalculate();
        calculate.setFileStatus(PRJ, "arc1");
        calculate.setCalColumnList(new String[] {"workclass"});
        calculate.setCalColumnType(new String[] {"STRING"});
        calculate.setCalOptionList("workclass", new int[] {0, 0, 0, 1, 1});
        calculate.GetPBMin();
        calculate.GetPBMax();
        assertEquals(0, calculate.Run());
        calculate.close();
        assertEquals("filtered", meta("arc1", "workclass").split("\\^")[5]);
        Files.write(p.meta("arc1"), Files.readAllLines(p.meta("arc1")).stream()
                .map(l -> l.startsWith("[age]") ? l.replace("not_sorted", "sorted") : l).toList());

        compute("arc1", "arc2", "half", "age/2");

        assertEquals("STRING^FINITE^DISCRETE^NOMINAL^not_sorted^not_filtered^not_transformed^not_computed",
                meta("arc2", "workclass"));
        assertEquals("INTEGER^INFINITE^DISCRETE^CARDINAL^not_sorted^not_filtered^not_transformed^not_computed",
                meta("arc2", "age"));
        assertEquals("arc1_filtering", meta("arc2", "FILTERING_FILE"));
        XMBDNodeColumnSelect select = new XMBDNodeColumnSelect();
        assertEquals(0, select.setFileStatus(PRJ, "arc2", "arc3"));
        int column = List.of(select.getColumnList()).indexOf("workclass");
        assertEquals("Private", select.getMaxFreqValue()[column]);
        assertEquals(" ", select.getMaxFreqValue()[select.getColumnList().length - 1]);
        String[] columns = {"half", "workclass", "class"};
        assertEquals(0, runC45("arc2", columns, new String[] {"REAL", "STRING", "STRING"}, total));
        assertC45Rows("arc2", columns);
    }

    @Test
    void neuralNetworkReadsTheResult() {
        long rows = extract("xor.csv", 1, "x1", "INTEGER", "x2", "INTEGER", "x3", "INTEGER");
        compute("arc1", "arc2", "sum", "x1+x2");
        XMBMNodeNeuralNetwork node = new XMBMNodeNeuralNetwork();
        String par = "nnm_par";
        String[][] settings = {{"PROJECT_NAME", PRJ}, {"PROJECT_PATH", p.userDir() + "/"}, {"NETWORK_NAME", "nnm"},
            {"METHODLEARN", "true"}, {"METHODTEST", "true"}, {"LEARNDATA", "arc2"}, {"TESTDATA", "arc2"},
            {"LEARNRESULT", "arc3"}, {"TESTRESULT", "arc4"}, {"ERRORCRITERIA", "0.1"}, {"ENDINGEPOCH", "5"},
            {"LEARNINGRATE", "0.5"}, {"MOMENTUMRATE", "0.9"}, {"HIDDENLAYERNUM", "1"},
            {"NUMBER_OF_LEARN_DATA_SET", Long.toString(rows)}, {"NUMBER_OF_TEST_DATA_SET", Long.toString(rows)}};
        for (String[] s : settings) {
            node.setProfile(PRJ, par, s[0], s[1]);
        }
        node.setProfiles(PRJ, par, "HIDDENNODE", new String[] {"3"});
        node.setProfiles(PRJ, par, "INPUT_COLUMN_LIST", new String[] {"x1", "sum"});
        node.setProfiles(PRJ, par, "OUTPUT_COLUMN_LIST", new String[] {"x3"});
        node.setProfiles(PRJ, par, "INPUT_COLUMN_TYPE", new String[] {"INTEGER", "REAL"});
        node.setProfiles(PRJ, par, "OUTPUT_COLUMN_TYPE", new String[] {"INTEGER"});
        node.setProfiles(PRJ, par, "INPUT_TRANS_METHOD", new String[] {"Normalize", "Normalize"});
        node.setProfiles(PRJ, par, "OUTPUT_TRANS_METHOD", new String[] {"Normalize"});
        node.setSchema(PRJ, par);
        node.setParameterFileName(par);
        node.setProjectName(PRJ, "arc4");
        node.GetPBMin();
        node.GetPBMax();
        assertEquals(0, node.Run());
        String[][] input = table("arc2", "x1", "sum");
        String[][] output = table("arc4", "x1", "sum");
        assertEquals(rows, output.length);
        for (int i = 0; i < rows; i++) {
            assertEquals(Double.parseDouble(input[i][0]), Double.parseDouble(output[i][0]));
            assertEquals(Double.parseDouble(input[i][1]), Double.parseDouble(output[i][1]));
        }
        assertEquals("x1^sum^x3", meta("arc4", "COLUMN_LIST"));
    }

    @Test
    void twoComputeNodesInARow() {
        cosmetic();
        compute("arc1", "arc2", "double_age", "age*2");
        compute("arc2", "arc3", "sum", "double_age + C3 + [double_age]");
        List<String> input = rows("arc1");
        assertEquals(extended(extended(input, (c, i) -> times(c[3], 2)), (c, i) -> times(c[3], 5)), rows("arc3"));
        assertEquals("double_age", edit("arc1", "arc2").getComputeName());
        XMBDNodeColumnCompute second = edit("arc2", "arc3");
        assertEquals("sum", second.getComputeName());
        assertEquals("double_age + C3 + [double_age]", second.getComputeFormula());
        assertEquals(12, second.getColumnList().length);
        // 아직 설정하지 않은 셋째 노드는 앞 노드의 설정을 자기 것으로 보이지 않습니다.
        assertEquals("", edit("arc3", "arc4").getComputeName());
    }
}
