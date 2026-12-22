package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import xmminer.xmlib.XMGEStatus;

// SPEC-20261222-client-build-jfreechart AC-8
class XMGEStatusAliasTest {

    @Test
    void runStatusConstantsEqualXMGEStatus() {
        assertEquals(XMGEStatus.RUN_NORUN, XMGraphElement.XMGESTAT_RUN_NORUN);
        assertEquals(XMGEStatus.RUN_SUCCESS, XMGraphElement.XMGESTAT_RUN_SUCCESS);
        assertEquals(XMGEStatus.RUN_ERROR, XMGraphElement.XMGESTAT_RUN_ERROR);
    }
}
