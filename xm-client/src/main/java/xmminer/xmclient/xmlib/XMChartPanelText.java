package xmminer.xmclient.xmlib;

import java.util.Collections;
import java.util.Enumeration;
import java.util.ResourceBundle;

import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;

import xmminer.xmclient.XMText;

/**
 * JFreeChart ChartPanel의 우클릭 메뉴를 선택한 언어로 만듭니다(SPEC-20261230-ui-language-data-nodes REQ-3).
 * 라이브러리에 한국어 문구가 없고 JVM locale은 바꾸지 않으므로, ChartPanel이 읽는 묶음을 XMText로 바꿉니다.
 */
// @cc:careful JFreeChart를 올릴 때 LocalizationBundle에 키가 늘면 XMText의 chart.* 키도 함께 늘려야 합니다.
final class XMChartPanelText extends ChartPanel {

    private XMChartPanelText(JFreeChart chart) {
        super(chart);
    }

    static ChartPanel create(JFreeChart chart) {
        localizationResources = new Texts();
        // 속성 편집 창은 한국어가 없어 메뉴에서 뺍니다. 순서는 속성, 저장, 인쇄, 확대, 도구 설명입니다.
        return new ChartPanel(chart, false, true, true, true, true);
    }

    private static final class Texts extends ResourceBundle {

        @Override
        protected Object handleGetObject(String key) {
            return XMText.get("chart." + key);
        }

        @Override
        public Enumeration<String> getKeys() {
            return Collections.emptyEnumeration();
        }
    }
}
