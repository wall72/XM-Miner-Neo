package xmminer.xmclient.xmlib;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JMenu;
import javax.swing.JMenuItem;

import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.XYPlot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xmminer.xmclient.XMText;

// SPEC-20261230-ui-language-data-nodes AC-4 (REQ-3)
// 차트 우클릭 메뉴는 JVM locale이 아니라 선택한 언어로 보이고, 속성 편집 항목은 없습니다.
class ChartMenuLanguageTest {

    private Locale jvmLocale;

    @BeforeEach
    void koreanJvm() {
        jvmLocale = Locale.getDefault();
        Locale.setDefault(Locale.KOREA);
    }

    @AfterEach
    void restore() {
        Locale.setDefault(jvmLocale);
        XMText.setLanguage(0);
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    private static List<String> menuTexts() {
        ChartPanel panel = (ChartPanel) XMDialogChart.CreateChartStack(List.of(new JFreeChart(new XYPlot())))
                .getComponent(0);
        List<String> texts = new ArrayList<>();
        collect(panel.getPopupMenu().getComponents(), texts);
        return texts;
    }

    private static void collect(Component[] items, List<String> texts) {
        for (Component item : items) {
            if (item instanceof JMenuItem menuItem) {
                texts.add(menuItem.getText());
            }
            if (item instanceof JMenu menu) {
                collect(menu.getMenuComponents(), texts);
            }
        }
    }

    @Test
    void englishModeShowsAnEnglishMenuWithoutProperties() {
        XMText.setLanguage(0);
        List<String> texts = menuTexts();

        assertTrue(texts.containsAll(List.of("Copy", "Save as", "Print...", "Zoom In", "Zoom Out", "Auto Range")),
                texts.toString());
        assertEquals(List.of(), texts.stream().filter(t -> hasHangul(t) || t.startsWith("Properties")).toList());
        assertEquals(Locale.KOREA, Locale.getDefault());
    }

    @Test
    void koreanModeShowsAKoreanMenuWithoutProperties() {
        Locale.setDefault(Locale.US);
        XMText.setLanguage(1);
        List<String> texts = menuTexts();

        assertTrue(!texts.isEmpty(), "menu");
        assertEquals(List.of(), texts.stream()
                .filter(t -> !hasHangul(t) && !List.of("PNG...", "SVG...", "PDF...").contains(t)).toList());
        assertEquals(List.of(), texts.stream().filter(t -> t.contains("속성")).toList());
        assertEquals(Locale.US, Locale.getDefault());
    }

    // 키가 하나라도 빠지면 ChartPanel이 메뉴를 만들다 MissingResourceException을 냅니다.
    @Test
    void everyLibraryKeyHasATextInBothLanguages() {
        for (String key : ResourceBundle.getBundle("org.jfree.chart.LocalizationBundle").keySet()) {
            for (int language = 0; language <= 1; language++) {
                XMText.setLanguage(language);
                assertTrue(!XMText.get("chart." + key).isEmpty(), key);
            }
        }
    }
}
