package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import javax.swing.JFrame;
import javax.swing.table.TableModel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMText;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute.XMDNodeColumnCompute;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumnselect.XMDNodeColumnSelect;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDNodeDataQuery;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodepartitioning.XMDNodePartitioning;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodesampling.XMDNodeSampling;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodetablemodel.XMDNodeCalculateTableModel;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodetablemodel.XMDNodeColumnComputeTableModel;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodetablemodel.XMDNodeColumnSelectTableModel;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodetablemodel.XMDNodeFilterValueQueryTableModel;

// SPEC-20261230-ui-language-data-nodes AC-2 (REQ-1)
// D 노드의 연결 안내와 표 머리글이 선택한 언어인지 봅니다. 설정·진행 창(JDialog)은 headless에서 만들 수 없어
// 소스의 문구 리터럴을 봅니다.
class DNodeLanguageTest {

    @TempDir
    Path tmp;

    private String previousMinerdir;
    private BiConsumer<JFrame, String> sampling;
    private BiConsumer<JFrame, String> partitioning;
    private BiConsumer<JFrame, String> columnCompute;
    private BiConsumer<JFrame, String> columnSelect;
    private BiConsumer<JFrame, String> dataQuery;

    @BeforeEach
    void setUp() {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", tmp.toString());
        sampling = XMDNodeSampling.connectionNotice;
        partitioning = XMDNodePartitioning.connectionNotice;
        columnCompute = XMDNodeColumnCompute.connectionNotice;
        columnSelect = XMDNodeColumnSelect.connectionNotice;
        dataQuery = XMDNodeDataQuery.connectionNotice;
    }

    @AfterEach
    void restore() {
        XMText.setLanguage(0);
        XMDNodeSampling.connectionNotice = sampling;
        XMDNodePartitioning.connectionNotice = partitioning;
        XMDNodeColumnCompute.connectionNotice = columnCompute;
        XMDNodeColumnSelect.connectionNotice = columnSelect;
        XMDNodeDataQuery.connectionNotice = dataQuery;
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    // 입력이 없는 그래프와 출력이 없는 그래프에서 D 노드 5종이 띄우는 안내입니다. C&C(Calculate)는 안내가 없습니다.
    private List<String> notices() {
        List<String> shown = new ArrayList<>();
        BiConsumer<JFrame, String> recorder = (owner, message) -> shown.add(message);
        XMDNodeColumnCompute.connectionNotice = recorder;
        XMDNodeSampling.connectionNotice = recorder;
        XMDNodePartitioning.connectionNotice = recorder;
        XMDNodeColumnSelect.connectionNotice = recorder;
        XMDNodeDataQuery.connectionNotice = recorder;
        for (XMNode node : List.of(new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING),
                new XMDNodePartitioning(XMGraphElement.XMGESTAT_DNODE_PARTITIONING),
                new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE),
                new XMDNodeColumnSelect(XMGraphElement.XMGESTAT_DNODE_COLUMNSELECT),
                new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY))) {
            XMGraph alone = graph();
            alone.AddNode(node);
            assertDoesNotThrow(() -> node.Edit(null, alone));
        }
        for (XMNode node : List.of(new XMDNodeSampling(XMGraphElement.XMGESTAT_DNODE_SAMPLING),
                new XMDNodePartitioning(XMGraphElement.XMGESTAT_DNODE_PARTITIONING),
                new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE),
                new XMDNodeColumnSelect(XMGraphElement.XMGESTAT_DNODE_COLUMNSELECT),
                new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY))) {
            XMGraph g = graph();
            XMVNode input = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
            g.AddNode(input);
            g.AddNode(node);
            GraphFixtures.connect(g, input, node);
            assertDoesNotThrow(() -> node.Edit(null, g));
        }
        return shown;
    }

    private XMGraph graph() {
        XMGraph g = new XMGraph();
        g.m_file = tmp.resolve("p.xmf").toFile();
        return g;
    }

    @Test
    void connectionNoticesFollowTheLanguage() {
        XMText.setLanguage(0);
        List<String> english = notices();
        assertEquals(10, english.size());
        assertEquals("No input node is connected.", english.get(0));
        assertEquals("No output node is connected.", english.get(5));

        XMText.setLanguage(1);
        List<String> korean = notices();
        assertEquals(10, korean.size());
        assertEquals(List.of(), korean.stream()
                .filter(t -> !hasHangul(t) || t.matches("(?s).*[A-Za-z].*")).toList());
    }

    private static List<String> headers(TableModel model) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < model.getColumnCount(); i++) {
            names.add(model.getColumnName(i));
        }
        return names;
    }

    private static List<List<String>> tableHeaders() {
        String[] none = new String[0];
        XMDNodeCalculateTableModel selected = new XMDNodeCalculateTableModel();
        selected.setColumnList(none);
        selected.setSelectedModelValue();
        XMDNodeCalculateTableModel notSelected = new XMDNodeCalculateTableModel();
        notSelected.setColumnList(none);
        notSelected.setNotSelectedModelValue();
        XMDNodeColumnSelectTableModel select = new XMDNodeColumnSelectTableModel();
        select.setColumnList(none);
        select.setModelValue();
        XMDNodeColumnComputeTableModel compute = new XMDNodeColumnComputeTableModel();
        compute.setColumnList(none);
        compute.setModelValue();
        XMDNodeFilterValueQueryTableModel filter = new XMDNodeFilterValueQueryTableModel();
        filter.setFilteringValue(none);
        filter.setModelValue();
        return List.of(headers(selected), headers(notSelected), headers(select), headers(compute), headers(filter));
    }

    @Test
    void tableHeadersFollowTheLanguage() {
        XMText.setLanguage(0);
        List<String> calculate = List.of("Select", "Column Name", "Type");
        assertEquals(List.of(calculate, calculate,
                List.of("Select", "Column Name", "Type", "Mean", "Max", "Min", "Mode", "Missing(%)"),
                List.of("Column Name", "Column Type", "Computed Column"),
                List.of("Filtered Value", "Frequency", "Ratio")), tableHeaders());

        XMText.setLanguage(1);
        assertEquals(List.of(), tableHeaders().stream().flatMap(List::stream).filter(t -> !hasHangul(t)).toList());
    }

    private static final Pattern LITERAL = Pattern.compile("(setText\\(|setToolTipText\\(|TitledBorder\\([^\"\\n]*?"
            + "|jTabbedPane1\\.add\\(\\w+, |PrgBar\\(frame, |XMDialog\\w*\\((?:m_)?frame, ?"
            + "|connectionNotice\\.accept\\(frame, |Warn\\w*\\((?:frame, )?|showMessageDialog\\([^\"\\n]*?"
            + "|confirm\\(|options ?= ?\\{|table_column\\[\\d\\] ?= ?)\\s*\"[^\"]*[A-Za-z가-힣]");

    @Test
    void dNodeSourcesTakeTheirTextFromTheBundle() throws IOException {
        Path dir = Path.of(System.getProperty("xm.client.src.dir"), "xmminer/xmclient/xmgraph/xmdnode");
        List<String> found = new ArrayList<>();
        List<Path> files;
        try (Stream<Path> walk = Files.walk(dir)) {
            files = walk.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
        for (Path file : files) {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                // 문구 키는 화면에 보이는 문자열이 아니므로 지우고 봅니다.
                String text = line.replaceAll("XMText\\.(get|format)\\(\"[^\"]*\"", "XMText(");
                if (!line.strip().startsWith("//") && LITERAL.matcher(text).find()) {
                    found.add(file.getFileName() + ": " + line.strip());
                }
            }
        }
        assertEquals(List.of(), found);
    }
}
