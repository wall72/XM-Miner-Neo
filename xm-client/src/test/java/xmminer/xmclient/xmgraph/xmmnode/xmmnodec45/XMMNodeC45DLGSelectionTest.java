package xmminer.xmclient.xmgraph.xmmnode.xmmnodec45;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

// SPEC-20261224-model-node-defects AC-1 (REQ-1, REQ-2, REQ-3, REQ-4)
// C4.5 속성 창은 headless로 만들 수 없어, 콤보 위치와 arc 이름을 오가는 도우미와 새 노드 기본값을 봅니다.
// 화면 연결(jbInit의 선택, OK의 저장)은 AC-7 화면 확인이 판정합니다.
class XMMNodeC45DLGSelectionTest {

    private static final String[] ARCS = {"arc7", "arc9"};

    @Test
    void savedArcRestoresItsPosition() {
        assertEquals(0, XMMNodeC45DLG.selectionIndex(ARCS, "arc7"));
        assertEquals(1, XMMNodeC45DLG.selectionIndex(ARCS, "arc9"));
    }

    @Test
    void savedArcNotConnectedSelectsFirst() {
        assertEquals(0, XMMNodeC45DLG.selectionIndex(ARCS, "arc8"));
        assertEquals(0, XMMNodeC45DLG.selectionIndex(new String[] {XMMNodeC45DLG.NOOUTPUTDATA}, "arc9"));
    }

    @Test
    void sameDisplayNameStoresArcOfSelectedPosition() {
        // 두 출력 노드의 표시 이름은 기본값 Data로 같고, arc 이름만 다릅니다.
        assertEquals("arc7", XMMNodeC45DLG.arcAt(ARCS, 0));
        assertEquals("arc9", XMMNodeC45DLG.arcAt(ARCS, 1));
    }

    @Test
    void storedArcRoundTripsThroughPosition() {
        for (int i = 0; i < ARCS.length; i++) {
            assertEquals(i, XMMNodeC45DLG.selectionIndex(ARCS, XMMNodeC45DLG.arcAt(ARCS, i)));
        }
    }

    @Test
    void newNodeDefaultsToGainRatio() {
        assertTrue(XMMNodeC45DLG.DEFAULT_GAIN_RATIO);
    }
}
