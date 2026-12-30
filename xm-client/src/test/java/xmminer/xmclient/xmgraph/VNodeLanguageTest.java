package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.ListCellRenderer;
import javax.swing.table.TableCellRenderer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import xmminer.xmclient.XMText;
import xmminer.xmclient.xmlib.XMDialogTable;
import xmminer.xmclient.xmlib.XMFChartDataModel;

// SPEC-20261230-ui-language-data-nodes AC-3 (REQ-2, REQ-4)
// V 노드의 콤보·셀 표시는 선택한 언어이고 모델 값은 그대로인지, 통계 머리글은 번역되고 CSV 머리줄은 영문인지
// 봅니다. 창(JDialog)은 headless에서 만들 수 없어 렌더러·표 모델과 소스의 문구 리터럴을 봅니다.
class VNodeLanguageTest {

    @AfterEach
    void restore() {
        XMText.setLanguage(0);
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    private static final List<String> STAT_HEADERS = List.of("Column", "Average", "Variance", "Minimum", "Maximum");

    private static List<String> headers(TableModelStatistics model) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < model.getColumnCount(); i++) {
            names.add(model.getColumnName(i));
        }
        return names;
    }

    @Test
    void statisticsHeadersAreTranslatedButTheCsvHeaderStaysEnglish() {
        TableModelStatistics model = new TableModelStatistics(new String[0][0]);
        XMText.setLanguage(0);
        assertEquals(STAT_HEADERS, headers(model));

        XMText.setLanguage(1);
        assertEquals(List.of(), headers(model).stream().filter(t -> !hasHangul(t)).toList());
        assertEquals("Column,Average,Variance,Minimum,Maximum", XMDialogTable.csvLine(model.m_columnNames));
    }

    @Test
    void theFrequencySeriesNameFollowsTheLanguage() {
        XMFChartDataModel model = new XMFChartDataModel("n", null, "c", "BAR");
        XMText.setLanguage(0);
        assertEquals("Frequency", model.getSeriesName(0));
        XMText.setLanguage(1);
        assertEquals("빈도", model.getSeriesName(0));
    }

    private static Object renderer(String factory) {
        return assertDoesNotThrow(() -> {
            Method method = Class.forName("xmminer.xmclient.xmgraph.VNodeLabels").getDeclaredMethod(factory);
            method.setAccessible(true);
            return method.invoke(null);
        });
    }

    private static final List<String> VALUES = List.of("PLOT", "SCATTER_PLOT", "BAR", "STACKING_BAR", "AREA", "PIE",
            "HILO", "HILO_OPEN_CLOSE", "CANDLE", "<NONE>", "Chart 1", "Chart 2");

    @SuppressWarnings("unchecked")
    private static List<String> listTexts() {
        ListCellRenderer<Object> renderer = (ListCellRenderer<Object>) renderer("listRenderer");
        return VALUES.stream().map(value -> ((JLabel) renderer
                .getListCellRendererComponent(new JList<>(), value, 0, false, false)).getText()).toList();
    }

    private static List<String> cellTexts() {
        TableCellRenderer renderer = (TableCellRenderer) renderer("tableRenderer");
        return VALUES.stream().map(value -> ((JLabel) renderer
                .getTableCellRendererComponent(new JTable(), value, false, false, 0, 0)).getText()).toList();
    }

    @Test
    void comboAndCellTextsFollowTheLanguageAndValuesStay() {
        XMText.setLanguage(0);
        assertEquals(VALUES, listTexts());
        assertEquals(VALUES, cellTexts());

        XMText.setLanguage(1);
        for (List<String> shown : List.of(listTexts(), cellTexts())) {
            assertEquals(List.of(), shown.stream().filter(t -> !hasHangul(t)).toList());
        }

        @SuppressWarnings("unchecked")
        ListCellRenderer<Object> renderer = (ListCellRenderer<Object>) renderer("listRenderer");
        JComboBox<Object> combo = new JComboBox<>(VALUES.toArray());
        combo.setRenderer(renderer);
        combo.setSelectedIndex(2);
        assertEquals("BAR", combo.getSelectedItem());
    }

    private static final Pattern LITERAL = Pattern.compile("(setText\\(|setToolTipText\\("
            + "|XMDialog\\w*\\((?:m_)?frame, (?:this, )?|setProgress\\(\\w+, |showMessageDialog\\([^\"\\n]*?"
            + "|m_columnNames ?= ?\\{)\\s*\"[^\"]*[A-Za-z가-힣]");

    // 축 이름 X·Y는 약어로 둡니다(Interview Q1).
    private static final Pattern ALLOWED = Pattern.compile("setText\\(\"[XY]\"\\)");

    @Test
    void windowSourcesTakeTheirTextFromTheBundle() throws IOException {
        Path root = Path.of(System.getProperty("xm.client.src.dir"), "xmminer/xmclient");
        List<String> found = new ArrayList<>();
        for (String name : List.of("xmgraph/XMVNode.java", "xmgraph/XMDialogVNode.java",
                "xmgraph/XMDialogVNodeStatistics.java", "xmgraph/XMDialogDialogVNode.java",
                "xmgraph/XMDialogGraphElement.java", "xmgraph/XMGraphElement.java", "xmlib/XMDialogTable.java",
                "xmlib/XMDialogChart.java", "xmlib/XMDialogProgress.java", "xmlib/XMCORBARunModel.java")) {
            for (String line : Files.readAllLines(root.resolve(name), StandardCharsets.UTF_8)) {
                String text = line.replaceAll("XMText\\.(get|format)\\(\"[^\"]*\"", "XMText(");
                if (!line.strip().startsWith("//") && LITERAL.matcher(text).find() && !ALLOWED.matcher(text).find()) {
                    found.add(name + ": " + line.strip());
                }
                if (line.contains("res.getString")) {
                    found.add(name + ": " + line.strip());
                }
            }
        }
        assertEquals(List.of(), found);
        assertFalse(Files.exists(root.resolve("xmgraph/XMDialogVNode_Res_En.java")));
        assertFalse(Files.exists(root.resolve("xmgraph/XMDialogVNode_Res_Ko.java")));
    }
}
