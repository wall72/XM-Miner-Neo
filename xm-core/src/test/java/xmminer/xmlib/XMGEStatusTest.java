package xmminer.xmlib;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

// SPEC-20261222-gradle-core-server AC-8
// 기대값은 xmminer/xmclient/xmgraph/XMGraphElement.java의 XMGESTAT_RUN_* 상수(311-313행)입니다.
// 클라이언트 모듈은 xm-core가 참조할 수 없어서 값을 그대로 적었습니다. 두 쪽을 함께 바꿔야 합니다.
class XMGEStatusTest {

    @Test
    void runStatusValuesMatchXMGraphElement() {
        assertEquals(1, XMGEStatus.RUN_NORUN);
        assertEquals(0, XMGEStatus.RUN_SUCCESS);
        assertEquals(-1, XMGEStatus.RUN_ERROR);
    }
}
