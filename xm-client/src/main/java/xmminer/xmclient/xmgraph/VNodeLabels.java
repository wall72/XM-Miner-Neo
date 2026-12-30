package xmminer.xmclient.xmgraph;

import java.awt.Component;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

import xmminer.xmclient.XMText;

/**
 * V 노드 창의 차트 종류·차트 선택 값을 선택한 언어로 보이는 렌더러입니다(SPEC-20261230-ui-language-data-nodes D-3).
 */
// @cc:careful 표시만 바꿉니다. 콤보와 표의 값(PLOT, <NONE>, Chart 1 등)은 차트를 만들 때 그대로 비교합니다.
final class VNodeLabels {

    private VNodeLabels() {
    }

    static String display(Object value) {
        String text = String.valueOf(value);
        return switch (text) {
            case "<NONE>" -> XMText.get("vnode.none");
            case "Chart 1" -> XMText.get("vnode.chart1");
            case "Chart 2" -> XMText.get("vnode.chart2");
            case "PLOT", "SCATTER_PLOT", "BAR", "STACKING_BAR", "AREA", "PIE", "HILO", "HILO_OPEN_CLOSE",
                    "CANDLE" -> XMText.get("vnode.type." + text);
            default -> text;
        };
    }

    static ListCellRenderer<Object> listRenderer() {
        return new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                    boolean focused) {
                return super.getListCellRendererComponent(list, display(value), index, selected, focused);
            }
        };
    }

    static TableCellRenderer tableRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                super.setValue(display(value));
            }
        };
    }
}
