package xmminer.xmlib;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

// SPEC-20261222-gradle-core-server AC-8
// 기대값은 옛 xmminer/xmclient/xmgraph/XMGraphElement.java의 XMGESTAT_RUN_* 리터럴 값입니다.
// 지금 xm-client/src/main/java/xmminer/xmclient/xmgraph/XMGraphElement.java의 XMGESTAT_RUN_*는
// 이 상수의 별칭이며, xm-client의 XMGEStatusAliasTest가 둘이 같은지 확인합니다.
// xm-core는 클라이언트 모듈을 참조할 수 없어서 값을 그대로 적었습니다.
class XMGEStatusTest {

    @Test
    void runStatusValuesMatchXMGraphElement() {
        assertEquals(1, XMGEStatus.RUN_NORUN);
        assertEquals(0, XMGEStatus.RUN_SUCCESS);
        assertEquals(-1, XMGEStatus.RUN_ERROR);
    }
}
