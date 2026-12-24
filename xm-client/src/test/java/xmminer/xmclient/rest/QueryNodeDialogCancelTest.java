package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.awt.event.ActionEvent;
import java.awt.event.WindowEvent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xmminer.xmclient.xmgraph.xmdnode.xmdnodecalculate.XMDialogDNodeCalculate;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumnselect.XMDialogDNodeColumnSelect;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDialogDNodeDataQuery;

// SPEC-20261224-rest-dnode-query AC-4 (REQ-10)
// 열 선택·계산·질의 대화상자의 취소와 창 닫기, 필터링값 창을 닫는 호출은 서버에 닿지 않아도 닫히고 예외를 던지거나
// 출력하지 않습니다.
class QueryNodeDialogCancelTest {

    private final java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
    private java.io.PrintStream out;
    private java.io.PrintStream err;

    static class ColumnSelect extends XMDialogDNodeColumnSelect {
        int disposed;

        ColumnSelect() {
            super(null, null, false, null, null);
        }

        @Override
        public void dispose() {
            disposed++;
        }
    }

    static class Calculate extends XMDialogDNodeCalculate {
        int disposed;

        Calculate() {
            super(null, null, false, null, null, (XMDialogDNodeColumnSelect) null);
        }

        @Override
        public void dispose() {
            disposed++;
        }
    }

    static class DataQuery extends XMDialogDNodeDataQuery {
        int disposed;

        DataQuery() {
            super(null, null, false, null, null);
        }

        @Override
        public void dispose() {
            disposed++;
        }
    }

    @BeforeEach
    void capture() {
        XmRemote.shutdown();
        out = System.out;
        err = System.err;
        java.io.PrintStream sink = new java.io.PrintStream(output, true);
        System.setOut(sink);
        System.setErr(sink);
    }

    @AfterEach
    void restore() {
        System.setOut(out);
        System.setErr(err);
        XmRemote.shutdown();
    }

    private <T> void assertCloses(T dialog, Class<?> owner, String handler, Class<?> event,
            java.util.function.ToIntFunction<T> disposed) {
        assertDoesNotThrow(() -> QueryNodeFields.invoke(dialog, owner, handler, event));
        assertEquals(1, disposed.applyAsInt(dialog), "disposed");
        assertEquals("", output.toString(), "output");
    }

    @Test
    void columnSelectCancelAndCloseCloseTheDialog() {
        assertCloses(QueryNodeFields.withoutConstructor(ColumnSelect.class), XMDialogDNodeColumnSelect.class,
                "button_cancel_actionPerformed", ActionEvent.class, d -> d.disposed);
        assertCloses(QueryNodeFields.withoutConstructor(ColumnSelect.class), XMDialogDNodeColumnSelect.class,
                "this_windowClosing", WindowEvent.class, d -> d.disposed);
    }

    @Test
    void calculateCancelAndCloseCloseTheDialog() {
        assertCloses(QueryNodeFields.withoutConstructor(Calculate.class), XMDialogDNodeCalculate.class,
                "jButton2_actionPerformed", ActionEvent.class, d -> d.disposed);
        assertCloses(QueryNodeFields.withoutConstructor(Calculate.class), XMDialogDNodeCalculate.class,
                "this_windowClosing", WindowEvent.class, d -> d.disposed);
    }

    @Test
    void dataQueryCancelAndCloseCloseTheDialog() {
        assertCloses(QueryNodeFields.withoutConstructor(DataQuery.class), XMDialogDNodeDataQuery.class,
                "button_cancel_actionPerformed", ActionEvent.class, d -> d.disposed);
        assertCloses(QueryNodeFields.withoutConstructor(DataQuery.class), XMDialogDNodeDataQuery.class,
                "this_windowClosing", WindowEvent.class, d -> d.disposed);
    }

    // 필터링값 창의 확인은 서버의 조회 상태를 닫은 뒤 창을 닫습니다. 그 호출이 실패해도 창이 닫혀야 하므로 예외를 던지지
    // 않아야 합니다.
    @Test
    void closingTheFilterValueQueryDoesNotThrowWhenTheServerIsUnreachable() {
        DataQuery d = QueryNodeFields.withoutConstructor(DataQuery.class);
        if (QueryNodeFields.type(XMDialogDNodeDataQuery.class, "sdq") == RemoteDNodeDataQuery.class) {
            set(d, XMDialogDNodeDataQuery.class, "sdq", new RemoteDNodeDataQuery());
        }
        assertDoesNotThrow(
                () -> QueryNodeFields.invoke(d, XMDialogDNodeDataQuery.class, "filerValueQueryStatusClose"));
        assertEquals("", output.toString(), "output");
    }
}
