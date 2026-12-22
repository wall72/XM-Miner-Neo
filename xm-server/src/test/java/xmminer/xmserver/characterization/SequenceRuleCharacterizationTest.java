package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodesequencerule.XMBMNodeSequenceRule;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3, AC-10 (REQ-5, REQ-12)
// 순차 규칙 M노드(XMBMNodeSequenceRule)를 sequence.csv로 실행합니다.
// sequence.csv의 고객 5명 중 최소 지지도 2명이면 <Beer, Soju>(Min, Ahn)와 <Beer, (Wine, Cider)>(Kim, Min)가
// 항목 2개 이상인 순차 패턴이므로, 2단계(_nctrans.txt 읽기)가 동작하면 규칙이 1개 이상 나와야 합니다.
class SequenceRuleCharacterizationTest {

    private static final String MODEL = "sqm";

    @Test
    void findsMultiItemSequencesWithSlashPaths(@TempDir Path tmp) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            assertTrue(p.extractCsv("sequence.csv", 1, XmTestProject.types("date", "DATE"), true,
                    "yyyy-MM-dd HH:mm") > 0);
            XMBMNodeSequenceRule node = new XMBMNodeSequenceRule();
            String par = MODEL + "_seq_par";
            String rule = MODEL + "_seq_rule";
            node.setProfile(p.name(), par, "PROJECT_NAME", p.name());
            node.setProfile(p.name(), par, "PROJECT_PATH", "client-value-is-replaced");
            node.setProfile(p.name(), par, "METAFILE_NAME", "arc1");
            node.setProfile(p.name(), par, "MODEL_NAME", MODEL);
            node.setProfile(p.name(), par, "MIN_SUP_TYPE", "0");
            node.setProfile(p.name(), par, "MIN_SUP", "2");
            node.setProfile(p.name(), par, "NUMBER_OF_TRANS", "16");
            node.setProfile(p.name(), par, "MIN_CONF", "0.3");
            node.setProfile(p.name(), par, "TRANSID_FLD", "cid");
            node.setProfile(p.name(), par, "TARGET_FLD", "pid");
            node.setProfile(p.name(), par, "TIME_FLD", "date");
            node.setSchema(p.name(), rule);
            node.setParameterFileName(par);
            node.setProjectName(p.name(), rule);
            node.GetPBMin();
            node.GetPBMax();
            assertEquals(0, node.Run());
            assertEquals(5, node.getTransNumber());

            List<Path> backslashNames;
            try (var s = Files.walk(p.root())) {
                backslashNames = s.filter(f -> f.getFileName().toString().contains("\\")).toList();
            }
            assertEquals(List.of(), backslashNames, "이름에 \\가 들어간 파일이 생겼습니다");

            assertTrue(Files.isRegularFile(p.projectDir().resolve(MODEL + "_nctrans.txt")),
                    "_nctrans.txt가 읽는 쪽 경로(<project>/<model>_nctrans.txt)에 없습니다");
            String rows = XmTestProject.readMetaValue(p.meta(rule), "NUMBER_OF_ROWS");
            assertNotNull(rows, "규칙 arc 메타에 NUMBER_OF_ROWS가 없습니다: 2단계 이후가 예외로 끝났습니다");
            assertTrue(Integer.parseInt(rows) >= 1, "항목 2개 이상인 순차 패턴의 규칙이 없습니다");

            TableDump d = new TableDump();
            d.rows(p.name(), rule, true);
            d.tree(p.userDir(), Set.of(rule + ".data", rule + ".cidx", rule + ".ridx", MODEL + "_seq_trans.data",
                    MODEL + "_seq_trans.cidx", MODEL + "_seq_trans.ridx"));
            Golden.assertMatches("sequence/sequence.txt", d.toString());
        }
    }
}
