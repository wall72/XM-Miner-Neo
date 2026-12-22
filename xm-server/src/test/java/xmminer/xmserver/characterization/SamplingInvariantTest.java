package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-7, AC-8, AC-9 (REQ-9, REQ-10)
// 표본 추출 D노드(XMBDNodeSampling)는 난수를 쓰므로 골든 대신 불변식을 검사합니다.
// 다음 arc의 행 수는 요청한 n과 같고, 행은 원본의 부분집합이고, 스키마는 원본과 같습니다(무작위 0, 체계적 2, 비복원).
// -PinvariantSelftest=true이면 n+1행을 기대해 이 검사가 실제로 실패할 수 있음을 보입니다(AC-9).
class SamplingInvariantTest {

    private static final int N = 50;

    private static int expectedRows() {
        return Boolean.getBoolean("xm.invariant.selftest") ? N + 1 : N;
    }

    @ParameterizedTest(name = "selectedIndex={0}")
    @ValueSource(ints = {0, 2})
    void sampleIsSubsetWithRequestedSize(int selectedIndex, @TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            long total = p.extractCsv("nn_data_adult.csv", 1, XmTestProject.types("CName_0", "INTEGER", "CName_2",
                    "INTEGER"), false, "yyyy-MM-dd");
            assertTrue(total > N);

            XMBDNodeSampling edit = new XMBDNodeSampling();
            assertEquals(0, edit.setFileStatus(p.name(), "arc1", "arc2", "edit"));
            assertEquals(total, edit.getTotalRows());
            edit.setSamplingNumber(N);
            edit.setSelectedIndex(selectedIndex);
            edit.setCheckBoxValue(0);
            edit.close();

            XMBDNodeSampling run = new XMBDNodeSampling();
            assertEquals(0, run.setFileStatus(p.name(), "arc1", "arc2", "run"));
            run.GetPBMin();
            run.GetPBMax();
            assertEquals(0, run.Run());

            assertEquals(Integer.toString(expectedRows()),
                    XmTestProject.readMetaValue(p.meta("arc2"), "NUMBER_OF_ROWS"), "arc2 NUMBER_OF_ROWS");
            assertEquals(XmTestProject.readMetaValue(p.meta("arc1"), "COLUMN_LIST"),
                    XmTestProject.readMetaValue(p.meta("arc2"), "COLUMN_LIST"), "스키마(COLUMN_LIST)");
            for (String column : XmTestProject.readMetaValue(p.meta("arc1"), "COLUMN_LIST").split("\\^")) {
                assertEquals(XmTestProject.readMetaValue(p.meta("arc1"), column),
                        XmTestProject.readMetaValue(p.meta("arc2"), column), "열 속성 " + column);
            }

            List<String> source = TableDump.readRows(p.name(), "arc1");
            List<String> sample = TableDump.readRows(p.name(), "arc2");
            assertEquals(expectedRows(), sample.size(), "읽은 표본 행 수");
            assertTrue(new HashSet<>(source).containsAll(sample), "표본 행이 원본에 없습니다");
        }
    }
}
