package xmminer.xmserver.characterization;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.Golden;
import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261222-server-characterization AC-3, AC-6 (REQ-3, REQ-5)
// 파일 X노드(XMBXNodeFile)가 CSV를 추출한 arc의 메타, 행, 원시 파일 해시를 고정합니다.
class FileXNodeCharacterizationTest {

    private static String extractAndDump(Path tmp, String sample, Map<String, String> types, boolean header,
            String datePattern) {
        try (XmTestProject p = new XmTestProject(tmp, "prj")) {
            long rows = p.extractCsv(sample, 1, types, header, datePattern);
            assertTrue(rows > 0, sample + " 추출 행 수가 0입니다");
            TableDump d = new TableDump();
            d.line("extracted " + rows);
            d.meta(p.meta("arc1"));
            d.rows(p.name(), "arc1", false);
            d.section("raw");
            d.sha256(p.data("arc1"));
            d.sha256(p.index("arc1.cidx"));
            d.sha256(p.index("arc1.ridx"));
            d.sha256(p.index("arc1.nidx"));
            d.sha256(p.index("arc1.err"));
            return d.toString();
        }
    }

    @Test
    void integerColumns(@TempDir Path tmp) {
        Golden.assertMatches("filex/regresssion.txt",
                extractAndDump(tmp, "regresssion.csv", XmTestProject.types("x", "INTEGER", "y", "INTEGER"), true,
                        "yyyy-MM-dd"));
    }

    @Test
    void dateColumnUsesSeoulTimeZone(@TempDir Path tmp) {
        Golden.assertMatches("filex/log.txt",
                extractAndDump(tmp, "log.csv", XmTestProject.types("data", "DATE"), true, "yyyy-MM-dd HH:mm"));
    }

    @Test
    void mixedTypesWithEnumeration(@TempDir Path tmp) {
        Golden.assertMatches("filex/cosmetic.txt",
                extractAndDump(tmp, "cosmetic.csv", XmTestProject.types("\"ID\"", "INTEGER", "\"age\"", "INTEGER",
                        "\"visit\"", "FLOAT", "\"rank\"", "ENUMERATION"), true, "yyyy-MM-dd"));
    }

    @Test
    void fileWithoutHeader(@TempDir Path tmp) {
        Golden.assertMatches("filex/nn_data_adult.txt",
                extractAndDump(tmp, "nn_data_adult.csv", XmTestProject.types("CName_0", "INTEGER", "CName_2",
                        "INTEGER"), false, "yyyy-MM-dd"));
    }
}
