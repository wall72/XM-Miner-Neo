package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeassociationrule.XMBMNodeAssociationRule;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodesequencerule.XMBMNodeSequenceRule;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261223-file-data-encoding AC-3 (REQ-5, D-6)
// 파일 X노드가 추출한 arc에 한글 항목을 넣고 연관·순차 규칙을 학습하면, 규칙 결과의 항목이 원래 한글이어야 합니다.
// 기댓값은 같은 노드를 영문 샘플(asso.csv, sequence.csv)로 돌린 결과입니다. 영문 항목을 한글로 바꾼 원본을 넣고,
// 결과 행도 같은 표로 바꿔 비교합니다. 한글 낱말은 영문 항목과 정렬 순서가 같도록 골라 항목 집합의 순서가 바뀌지 않게 합니다.
class MultilingualDownstreamTest {

    /** 영문 항목 → 한글 항목. 왼쪽 순서(영문 정렬)와 오른쪽 순서(한글 정렬)가 같습니다. */
    private static Map<String, String> pairs(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(kv[i], kv[i + 1]);
        }
        return m;
    }

    private static final Map<String, String> ASSO_ITEMS = pairs(
            "01B", "가방", "01C", "가지", "01I", "감자", "01K", "고구마", "01X", "국수",
            "02B", "김치", "02C", "나물", "02E", "냉면", "02H", "다시마", "02J", "두부",
            "06K", "라면", "06S", "마늘", "06Y", "만두", "07K", "바나나", "07L", "배추",
            "07Q", "사과", "09C", "수박");

    private static final Map<String, String> SEQ_ITEMS = pairs(
            "Beer", "맥주", "Cider", "사이다", "Coke", "생수", "Gin", "소주", "Juice", "식혜",
            "Soju", "약주", "Water", "우유", "Wine", "포도주");

    private static final Map<String, String> SEQ_CUSTOMERS = pairs(
            "Ahn", "강", "Jin", "김", "Kim", "박", "Min", "이", "Moon", "최");

    private static String translate(String text, Map<String, String> table) {
        String out = text;
        for (Map.Entry<String, String> e : table.entrySet()) {
            out = out.replace(e.getKey(), e.getValue());
        }
        return out;
    }

    private static List<String> translateAll(List<String> rows, Map<String, String> table) {
        List<String> out = new ArrayList<>();
        for (String r : rows) {
            out.add(translate(r, table));
        }
        return TableDump.sorted(out);
    }

    /** 샘플을 표대로 바꿔 UTF-8로 쓴 원본 이름을 돌려줍니다. */
    private static String writeTranslated(XmTestProject p, String sample, Map<String, String> table)
            throws IOException {
        String text = Files.readString(p.sourceDir().resolve(sample), StandardCharsets.UTF_8);
        String name = "ko-" + sample;
        Files.write(p.sourceDir().resolve(name), translate(text, table).getBytes(StandardCharsets.UTF_8));
        return name;
    }

    private static List<String> associationRules(Path tmp, boolean korean) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            String source = korean ? writeTranslated(p, "asso.csv", ASSO_ITEMS) : "asso.csv";
            assertTrue(p.extractCsv(source, 1, XmTestProject.types("TID", "INTEGER"), true, "yyyy-MM-dd") > 0);
            XMBMNodeAssociationRule node = new XMBMNodeAssociationRule();
            String par = "asm_asso_par";
            String rule = "asm_asso_rule";
            node.setProfile(p.name(), par, "PROJECT_NAME", p.name());
            node.setProfile(p.name(), par, "PROJECT_PATH", "client-value-is-replaced");
            node.setProfile(p.name(), par, "METAFILE_NAME", "arc1");
            node.setProfile(p.name(), par, "MODEL_NAME", "asm");
            node.setProfile(p.name(), par, "MIN_SUP_TYPE", "0");
            node.setProfile(p.name(), par, "MIN_SUP", "2");
            node.setProfile(p.name(), par, "NUMBER_OF_TRANS", "27");
            node.setProfile(p.name(), par, "MIN_CONF", "0.5");
            node.setProfile(p.name(), par, "DB_TYPE", "2");
            node.setProfile(p.name(), par, "TRANSID_FLD", "TID");
            node.setProfile(p.name(), par, "TARGET_FLD", "Items");
            node.setSchema(p.name(), rule);
            node.setParameterFileName(par);
            node.setProjectName(p.name(), rule);
            node.GetPBMin();
            node.GetPBMax();
            assertEquals(0, node.Run());
            return TableDump.sorted(TableDump.readRows(p.name(), rule));
        }
    }

    private static List<String> sequenceRules(Path tmp, boolean korean) throws IOException {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            Map<String, String> table = new LinkedHashMap<>(SEQ_ITEMS);
            table.putAll(SEQ_CUSTOMERS);
            String source = korean ? writeTranslated(p, "sequence.csv", table) : "sequence.csv";
            assertTrue(p.extractCsv(source, 1, XmTestProject.types("date", "DATE"), true, "yyyy-MM-dd HH:mm") > 0);
            XMBMNodeSequenceRule node = new XMBMNodeSequenceRule();
            String par = "sqm_seq_par";
            String rule = "sqm_seq_rule";
            node.setProfile(p.name(), par, "PROJECT_NAME", p.name());
            node.setProfile(p.name(), par, "PROJECT_PATH", "client-value-is-replaced");
            node.setProfile(p.name(), par, "METAFILE_NAME", "arc1");
            node.setProfile(p.name(), par, "MODEL_NAME", "sqm");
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
            return TableDump.sorted(TableDump.readRows(p.name(), rule));
        }
    }

    @Test
    void associationRulesKeepKoreanItems(@TempDir Path tmp) throws IOException {
        List<String> english = associationRules(Files.createDirectory(tmp.resolve("en")), false);
        List<String> korean = associationRules(Files.createDirectory(tmp.resolve("ko")), true);

        assertFalse(english.isEmpty(), "영문 기준 규칙이 없습니다");
        assertEquals(translateAll(english, ASSO_ITEMS), korean);
    }

    @Test
    void sequenceRulesKeepKoreanItems(@TempDir Path tmp) throws IOException {
        List<String> english = sequenceRules(Files.createDirectory(tmp.resolve("en")), false);
        List<String> korean = sequenceRules(Files.createDirectory(tmp.resolve("ko")), true);

        assertFalse(english.isEmpty(), "영문 기준 규칙이 없습니다");
        Map<String, String> table = new LinkedHashMap<>(SEQ_ITEMS);
        table.putAll(SEQ_CUSTOMERS);
        assertEquals(translateAll(english, table), korean);
    }
}
