package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-7, AC-8 (REQ-9)
// 분할 D노드(XMBDNodePartitioning)는 난수를 쓰므로 골든 대신 불변식을 검사합니다.
// 학습/검증 행 수는 설정한 값과 같고, 두 arc의 원본 행 번호는 겹치지 않으며, 둘 다 원본의 부분집합이고, 스키마는 원본과 같습니다.
// 서로소 검사가 행 내용으로 성립하도록 모든 행이 다른 cosmetic.csv("ID" 열이 1..20)를 씁니다.
class PartitioningInvariantTest {

    private static final int TRAINING = 12;
    private static final int VALIDATION = 6;

    @Test
    void partitionsAreDisjointSubsetsWithRequestedSizes(@TempDir Path tmp) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            long total = p.extractCsv("cosmetic.csv", 1, XmTestProject.types("\"ID\"", "INTEGER", "\"age\"",
                    "INTEGER"), true, "yyyy-MM-dd");
            assertEquals(20, total);

            XMBDNodePartitioning edit = new XMBDNodePartitioning();
            assertEquals(0, edit.setFileStatus(p.name(), "arc1", "arc2", "arc3", "edit"));
            assertEquals(total, edit.getTotalRows());
            edit.setSelectedIndex(0);
            edit.setTrainingNumber(TRAINING);
            edit.setValidationNumber(VALIDATION);
            edit.close();

            XMBDNodePartitioning run = new XMBDNodePartitioning();
            assertEquals(0, run.setFileStatus(p.name(), "arc1", "arc2", "arc3", "run"));
            run.GetPBMin();
            run.GetPBMax();
            assertEquals(0, run.Run());

            assertEquals(Integer.toString(TRAINING), XmTestProject.readMetaValue(p.meta("arc2"), "NUMBER_OF_ROWS"));
            assertEquals(Integer.toString(VALIDATION), XmTestProject.readMetaValue(p.meta("arc3"), "NUMBER_OF_ROWS"));
            String columns = XmTestProject.readMetaValue(p.meta("arc1"), "COLUMN_LIST");
            for (String arc : new String[] {"arc2", "arc3"}) {
                assertEquals(columns, XmTestProject.readMetaValue(p.meta(arc), "COLUMN_LIST"), arc + " COLUMN_LIST");
                for (String column : columns.split("\\^")) {
                    assertEquals(XmTestProject.readMetaValue(p.meta("arc1"), column),
                            XmTestProject.readMetaValue(p.meta(arc), column), arc + " 열 속성 " + column);
                }
            }

            List<String> source = TableDump.readRows(p.name(), "arc1");
            assertEquals(source.size(), Set.copyOf(source).size(), "원본 행은 ID 열 때문에 모두 달라야 합니다");
            List<String> training = TableDump.readRows(p.name(), "arc2");
            List<String> validation = TableDump.readRows(p.name(), "arc3");
            assertEquals(TRAINING, training.size());
            assertEquals(VALIDATION, validation.size());
            assertEquals(TRAINING, Set.copyOf(training).size(), "학습 arc에 같은 원본 행이 두 번 있습니다");
            assertEquals(VALIDATION, Set.copyOf(validation).size(), "검증 arc에 같은 원본 행이 두 번 있습니다");
            Set<String> sourceSet = new HashSet<>(source);
            assertTrue(sourceSet.containsAll(training), "학습 행이 원본에 없습니다");
            assertTrue(sourceSet.containsAll(validation), "검증 행이 원본에 없습니다");
            List<String> both = new ArrayList<>(training);
            both.retainAll(validation);
            assertEquals(Collections.emptyList(), both, "학습과 검증이 겹칩니다");
        }
    }
}
