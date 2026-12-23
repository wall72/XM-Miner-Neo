package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Vector;

import org.junit.jupiter.api.Test;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;

// SPEC-20261223-file-data-encoding AC-7 (REQ-9)
// 헤더 선택 대화상자의 확인이 입력 검사에서 거부되면 결과 목록에 아무 값도 남기지 않아야 합니다.
// 예전에는 검사 전에 OK를 넣어서, 거부 뒤 취소하면 [OK, CANCEL]이 남고 ModifyPanel이 get(2)에서 죽었습니다.
class DialogHeaderSelectOkTest {

    @Test
    void rejectedOkLeavesNoValues() {
        Vector<Object> values = new Vector<>();

        assertFalse(Dialog_HeaderSelect.addOkValues(values, false, false, null, ""));

        assertEquals(List.of(), values);
    }

    @Test
    void validOkAfterARejectionHoldsOnlyTheDelimiterAnswer() {
        Vector<Object> values = new Vector<>();
        Dialog_HeaderSelect.addOkValues(values, false, false, null, "");

        assertTrue(Dialog_HeaderSelect.addOkValues(values, false, true, null, ","));

        assertEquals(List.of("OK", "DELIMITER", ","), values);
    }

    @Test
    void headerFileOkHoldsTheHeaderFile() {
        Vector<Object> values = new Vector<>();
        FilePath header = new FilePath(new String[] {"DIR0"}, "h.meta");

        assertTrue(Dialog_HeaderSelect.addOkValues(values, true, false, header, ""));

        assertEquals(List.of("OK", "HEADERFILE", header), values);
    }
}
