package xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// 예전 판의 체계적 표본추출과 분할은 메타의 NUMBER_OF_ROWS보다 많은 행 번호를 .nidx에 남겼습니다. 그때 만든 프로젝트의
// 색인을 Data Query는 앞의 NUMBER_OF_ROWS개만 읽습니다. 모자란 색인은 읽기 실패입니다. 지금 판은 남는 번호를 쓰지
// 않으므로, 실행한 뒤 예전 판이 쓰던 번호를 뒤에 붙입니다.
class DataQuerySurplusIndexTest {

    private static final String PRJ = "prj";

    private XmTestProject p;

    @BeforeEach
    void open(@TempDir Path tmp) {
        p = new XmTestProject(tmp, PRJ);
    }

    @AfterEach
    void close() {
        p.close();
    }

    // 행마다 값이 다른 표입니다.
    private void extract(int rows) throws IOException {
        List<String> lines = new ArrayList<>(List.of("id,twice"));
        IntStream.rangeClosed(1, rows).forEach(i -> lines.add(i + "," + i * 2));
        Files.write(p.sourceDir().resolve("rows.csv"), lines);
        assertEquals(rows, p.extractCsv("rows.csv", 1, XmTestProject.types("id", "INTEGER", "twice", "INTEGER"), true,
                "yyyy-MM-dd"));
    }

    // 첫 행의 위치(0부터)를 정해 체계적 표본추출을 실행합니다.
    private void systematicSampling(int want, int start) throws Exception {
        XMBDNodeSampling edit = new XMBDNodeSampling();
        assertEquals(0, edit.setFileStatus(PRJ, "arc1", "arc2", "edit"));
        edit.setSamplingNumber(want);
        edit.setSelectedIndex(2);
        edit.setCheckBoxValue(0);
        edit.close();
        XMBDNodeSampling run = new XMBDNodeSampling();
        assertEquals(0, run.setFileStatus(PRJ, "arc1", "arc2", "run"));
        Field rand = XMBDNodeSampling.class.getDeclaredField("rand");
        rand.setAccessible(true);
        rand.set(run, new Random() {
            @Override
            public int nextInt(int bound) {
                return start;
            }
        });
        run.GetPBMin();
        run.GetPBMax();
        assertEquals(0, run.Run());
        // 예전 판은 입력의 끝까지 K행마다 하나씩 모두 적었습니다.
        int total = run.getTotalRows();
        addSurplus("arc2", total, IntStream.iterate(start + 1, i -> i <= total, i -> i + total / want).boxed()
                .toList());
    }

    // arc에 아직 없는 번호를 순서대로 뒤에 붙입니다.
    private void addSurplus(String arc, int total, List<Integer> numbers, String... others) throws IOException {
        int width = total < 128 ? 1 : 2;
        List<Integer> written = new ArrayList<>(numbers(arc, width));
        List<Integer> skipped = new ArrayList<>(written);
        for (String other : others) {
            skipped.addAll(numbers(other, width));
        }
        numbers.stream().filter(i -> !skipped.contains(i)).forEach(written::add);
        byte[] index = new byte[written.size() * width];
        for (int i = 0; i < written.size(); i++) {
            for (int j = 0, rest = written.get(i); j < width; j++, rest >>= 7) {
                index[i * width + j] = (byte) (rest & 127);
            }
        }
        Files.write(p.index(arc + ".nidx"), index);
    }

    private List<Integer> numbers(String arc, int width) throws IOException {
        byte[] index = Files.readAllBytes(p.index(arc + ".nidx"));
        return IntStream.range(0, index.length / width)
                .mapToObj(i -> index[i * width] + (width == 1 ? 0 : 128 * index[i * width + 1])).toList();
    }

    // arc2가 훈련, arc3이 검증입니다.
    private void partitioning(int training, int validation) throws IOException {
        XMBDNodePartitioning edit = new XMBDNodePartitioning();
        assertEquals(0, edit.setFileStatus(PRJ, "arc1", "arc2", "arc3", "edit"));
        edit.setSelectedIndex(0);
        edit.setTrainingNumber(training);
        edit.setValidationNumber(validation);
        edit.close();
        XMBDNodePartitioning run = new XMBDNodePartitioning();
        assertEquals(0, run.setFileStatus(PRJ, "arc1", "arc2", "arc3", "run"));
        run.GetPBMin();
        run.GetPBMax();
        assertEquals(0, run.Run());
        // 예전 판은 훈련에 들지 않은 행을 모두 검증에 적었습니다.
        int total = run.getTotalRows();
        addSurplus("arc3", total, IntStream.rangeClosed(1, total).boxed().toList(), "arc2");
    }

    // 조건 없는 삭제는 입력의 모든 행을 남깁니다.
    private List<String> query(String input) {
        XMBDNodeDataQuery q = new XMBDNodeDataQuery();
        assertEquals(0, q.setFileStatus(PRJ, input, "arc4"));
        q.setQueryArray(new String[0], new int[0], new String[0], new String[0]);
        q.setTransStatus(0);
        q.GetPBMin();
        q.GetPBMax();
        assertEquals(0, q.Run());
        q.saveRunMetaData();
        return TableDump.readRows(PRJ, "arc4");
    }

    // 파일에서 행 번호의 폭이 width일 때 앞의 rows개가 가리키는 arc1의 행입니다.
    private List<String> expected(String arc, int rows, int width) throws IOException {
        List<String> source = TableDump.readRows(PRJ, "arc1");
        byte[] index = Files.readAllBytes(p.index(arc + ".nidx"));
        List<String> out = new ArrayList<>();
        for (int i = 0; i < rows; i++) {
            int number = 0;
            for (int j = width - 1; j >= 0; j--) {
                number = number * 128 + index[i * width + j];
            }
            out.add(source.get(number - 1));
        }
        return out;
    }

    private int legacyWidth(String arc, int rows) throws IOException {
        return (int) Files.size(p.index(arc + ".nidx")) / rows;
    }

    private void assertReadsTheFirstRows(String arc, int rows, int width) throws IOException {
        List<String> expected = expected(arc, rows, width);
        // 예전 읽기가 폭을 맞게 잡은 입력에서는 결과가 예전 읽기와도 같습니다.
        if (legacyWidth(arc, rows) == width) {
            assertEquals(expected, TableDump.readRows(PRJ, arc));
        }

        assertEquals(expected, query(arc));
    }

    // 마지막 값은 행 번호의 폭입니다. 199/100과 599/300은 남는 번호가 많아 파일 크기를 행 수로 나누면 폭이 3이 됩니다.
    @ParameterizedTest
    @CsvSource({"300,40,0,2", "300,40,6,2", "200,60,0,2", "200,60,2,2", "100,30,0,1", "100,30,2,1", "300,1,0,2",
        "300,1,299,2", "300,3,99,2", "10,1,9,1", "5,2,0,1", "5,2,1,1", "3,2,0,1", "20,7,1,1", "199,100,0,2",
        "599,300,0,2"})
    void systematicSamplingOutputIsReadUpToItsRowCount(int total, int want, int start, int width) throws Exception {
        extract(total);
        systematicSampling(want, start);
        int step = total / want;
        List<String> source = TableDump.readRows(PRJ, "arc1");
        assertEquals(IntStream.range(0, want).mapToObj(i -> source.get(start + i * step)).toList(),
                expected("arc2", want, width));

        assertReadsTheFirstRows("arc2", want, width);
    }

    // 300행의 200/50과 200/1, 100행의 50/25는 남는 번호가 행마다 번호 하나를 넘깁니다.
    @ParameterizedTest
    @CsvSource({"20,12,6,1", "20,12,8,1", "300,200,50,2", "300,200,1,2", "100,50,25,1", "100,50,1,1"})
    void partitioningValidationIsReadUpToItsRowCount(int total, int training, int validation, int width)
            throws Exception {
        extract(total);
        partitioning(training, validation);

        assertReadsTheFirstRows("arc2", training, width);
        assertReadsTheFirstRows("arc3", validation, width);
    }

    @Test
    void aValidationWithoutRowsGivesNoRows() throws Exception {
        extract(20);
        partitioning(12, 0);
        assertEquals(8, Files.size(p.index("arc3.nidx")));

        assertEquals(List.of(), query("arc3"));
    }

    // 앞 노드를 다시 실행하지 않으면 색인의 폭은 예전 데이터의 것입니다.
    @Test
    void anIndexFromBeforeTheDataGrewKeepsItsWidth() throws Exception {
        extract(20);
        systematicSampling(6, 1);
        extract(300);

        assertEquals(7, Files.size(p.index("arc2.nidx")));
        assertReadsTheFirstRows("arc2", 6, 1);
    }

    @Test
    void aLargeSurplusFromBeforeTheDataGrewKeepsItsWidth() throws Exception {
        extract(20);
        partitioning(10, 4);
        extract(300);

        assertEquals(10, Files.size(p.index("arc3.nidx")));
        assertReadsTheFirstRows("arc3", 4, 1);
    }

    @Test
    void anIndexFromBeforeTheDataShrankKeepsItsWidth() throws Exception {
        extract(300);
        systematicSampling(40, 0);
        setRows("arc2", 10);
        cutTo(20);
        extract(100);

        assertReadsTheFirstRows("arc2", 10, 2);
    }

    // 폭 2로 적힌 번호가 지금 데이터의 행 수를 넘습니다. 폭 1로 읽어 다른 행을 고르지 않고 실패합니다.
    @Test
    void anIndexBeyondTheShrunkDataIsAnError() throws Exception {
        extract(300);
        systematicSampling(3, 99);
        setRows("arc2", 3);
        Files.write(p.index("arc2.nidx"), new byte[] {72, 1, 73, 1, 74, 1});
        extract(100);

        assertThrows(UncheckedIOException.class, () -> query("arc2"));
    }

    private void setRows(String arc, int rows) throws IOException {
        List<String> lines = new ArrayList<>(Files.readAllLines(p.meta(arc)));
        lines.replaceAll(l -> l.startsWith("[NUMBER_OF_ROWS]") ? "[NUMBER_OF_ROWS]" + rows : l);
        Files.write(p.meta(arc), lines);
    }

    private void cutTo(int bytes) throws IOException {
        Path index = p.index("arc2.nidx");
        Files.write(index, Arrays.copyOf(Files.readAllBytes(index), bytes));
    }

    // 300행에서 40행은 80바이트가 있어야 합니다. 85는 남는 번호 하나가 반만 적힌 파일입니다.
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 39, 40, 60, 78, 79, 85})
    void aCutIndexIsAnError(int bytes) throws Exception {
        extract(300);
        systematicSampling(40, 0);
        assertEquals(86, Files.size(p.index("arc2.nidx")));
        cutTo(bytes);

        assertThrows(UncheckedIOException.class, () -> query("arc2"));
    }
}
