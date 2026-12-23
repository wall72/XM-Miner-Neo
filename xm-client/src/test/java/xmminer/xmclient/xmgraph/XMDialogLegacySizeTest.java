package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Dimension;
import java.util.function.UnaryOperator;

import org.junit.jupiter.api.Test;

import xmminer.xmclient.xmgraph.xmmnode.xmmnodeassociationrule.XMMNodeAssociationRule;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodec45.XMMNodeC45;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeneuralnetwork.XMMNodeNeuralNetwork;
import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMMNodeRegression;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodesequencerule.XMMNodeSequenceRule;

// SPEC-20261223-client-ui-english-dialogs AC-4 REQ-5
// 고정 setSize를 지운 다섯 노드의 Edit 대화상자는 생성자가 pack() 전에 실패해도 옛 고정 크기보다 작게 뜨지 않고,
// pack() 크기가 더 크면 그 크기를 지킵니다. 옛 크기는 d325711에서 지운 setSize 값입니다.
class XMDialogLegacySizeTest {

    // 77x98: 감사 프로브가 본, pack() 전에 실패한 대화상자의 크기입니다.
    private static void assertLegacyFloor(UnaryOperator<Dimension> sizer, int legacyWidth, int legacyHeight) {
        assertEquals(new Dimension(legacyWidth, legacyHeight), sizer.apply(new Dimension(0, 0)));
        assertEquals(new Dimension(legacyWidth, legacyHeight), sizer.apply(new Dimension(77, 98)));
        assertEquals(new Dimension(legacyWidth, legacyHeight), sizer.apply(new Dimension(legacyWidth - 1, legacyHeight - 1)));
        assertEquals(new Dimension(legacyWidth, legacyHeight), sizer.apply(new Dimension(legacyWidth, legacyHeight)));
        assertEquals(new Dimension(legacyWidth + 1, legacyHeight + 1), sizer.apply(new Dimension(legacyWidth + 1, legacyHeight + 1)));
        assertEquals(new Dimension(576, legacyHeight), sizer.apply(new Dimension(576, 98)));
        assertEquals(new Dimension(legacyWidth, 517), sizer.apply(new Dimension(77, 517)));
    }

    @Test
    void associationRuleKeepsLegacyFloor() {
        assertLegacyFloor(XMMNodeAssociationRule::atLeastLegacyDialogSize, 500, 460);
    }

    @Test
    void sequenceRuleKeepsLegacyFloor() {
        assertLegacyFloor(XMMNodeSequenceRule::atLeastLegacyDialogSize, 500, 420);
    }

    @Test
    void neuralNetworkKeepsLegacyFloor() {
        assertLegacyFloor(XMMNodeNeuralNetwork::atLeastLegacyDialogSize, 500, 460);
    }

    @Test
    void c45KeepsLegacyFloor() {
        assertLegacyFloor(XMMNodeC45::atLeastLegacyDialogSize, 500, 420);
    }

    @Test
    void regressionKeepsLegacyFloor() {
        assertLegacyFloor(XMMNodeRegression::atLeastLegacyDialogSize, 500, 400);
    }

    @Test
    void inputIsNotModified() {
        Dimension packed = new Dimension(77, 98);
        XMMNodeAssociationRule.atLeastLegacyDialogSize(packed);
        assertEquals(new Dimension(77, 98), packed);
    }
}
