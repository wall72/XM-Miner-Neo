package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import xmminer.xmlib.xmtable.CXMTableReader;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodesequencerule.XMBMNodeSequenceRule;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// 순차 규칙 테스트가 함께 쓰는 실행 도우미(SPEC-20261225-sequence-time-order). 입력 arc는 arc1입니다.
final class SequenceRuns {

    static final String MODEL = "m";

    private SequenceRuns() {
    }

    /** header와 lines로 CSV를 만들어 arc1로 추출합니다. */
    static void extract(XmTestProject p, List<String> lines, Map<String, String> types) {
        try {
            Files.write(p.sourceDir().resolve("seq.csv"), lines, StandardCharsets.US_ASCII);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertEquals(lines.size() - 1,
                p.extractCsv("seq.csv", 1, types, true, "yyyy-MM-dd HH:mm"));
    }

    static void run(XmTestProject p, String timeField, int minSup, String minConf) {
        XMBMNodeSequenceRule node = new XMBMNodeSequenceRule();
        String par = MODEL + "_seq_par";
        String[][] values = {{"PROJECT_NAME", p.name()}, {"PROJECT_PATH", "replaced"}, {"METAFILE_NAME", "arc1"},
                {"MODEL_NAME", MODEL}, {"MIN_SUP_TYPE", "0"}, {"MIN_SUP", "" + minSup}, {"NUMBER_OF_TRANS", "1"},
                {"MIN_CONF", minConf}, {"TRANSID_FLD", "cid"}, {"TARGET_FLD", "pid"}, {"TIME_FLD", timeField}};
        for (String[] v : values) {
            node.setProfile(p.name(), par, v[0], v[1]);
        }
        node.setSchema(p.name(), MODEL + "_seq_rule");
        node.setParameterFileName(par);
        node.setProjectName(p.name(), MODEL + "_seq_rule");
        assertEquals(0, node.Run());
    }

    static boolean complete(XmTestProject p) {
        return "true".equals(XmTestProject.readMetaValue(p.meta(MODEL + "_seq_par"), "RULE"));
    }

    /** 고객 거래 표의 행(정렬). 고객의 행 순서는 정해져 있지 않습니다. */
    static List<String> transactions(XmTestProject p) {
        // 거래 표의 메타에는 ROW_INDEX가 없어 TableDump.readRows로는 읽지 못합니다.
        String name = MODEL + "_seq_trans";
        int n = Integer.parseInt(XmTestProject.readMetaValue(p.meta(name), "NUMBER_OF_ROWS"));
        CXMTableReader reader = new CXMTableReader();
        reader.setFileStatus(p.name(), name);
        List<String> rows = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            rows.add(reader.getString(i));
        }
        reader.close();
        return TableDump.sorted(rows);
    }

    static List<String> rules(XmTestProject p) {
        String rows = XmTestProject.readMetaValue(p.meta(MODEL + "_seq_rule"), "NUMBER_OF_ROWS");
        if ("0".equals(rows)) {
            return List.of();
        }
        return TableDump.sorted(TableDump.readRows(p.name(), MODEL + "_seq_rule"));
    }
}
