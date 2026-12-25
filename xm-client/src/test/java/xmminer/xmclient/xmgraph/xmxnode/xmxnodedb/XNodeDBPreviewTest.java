package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Vector;

import javax.swing.JList;
import javax.swing.JTextArea;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import sun.reflect.ReflectionFactory;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XMBXNodeDB;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XNodeDBException;

// SPEC-20261225-db-server-sql REQ-12
// 미리보기가 실패하거나 0행이거나 선택을 모두 지우면 지난 결과 행이 현재 결과처럼 남지 않는지 봅니다.
// JDialog는 headless에서 만들 수 없으므로 생성자 없이 만들고 쓰는 필드만 채웁니다.
class XNodeDBPreviewTest {

    static final class Server extends XMBXNodeDB {
        int total = 2;
        String failure;

        // 서버처럼 rowSet번째 행부터 20개를 돌려주고, 행이 없으면 NONE입니다.
        @Override
        public String[][] sqlGenPreview(String[] colList, String[] tabList, int rowSet) throws XNodeDBException {
            if (failure != null) {
                throw new XNodeDBException(failure);
            }
            if (rowSet > total) {
                return new String[][] {{"NONE"}};
            }
            String[][] page = new String[Math.min(20, total - rowSet + 1)][1];
            for (int i = 0; i < page.length; i++) {
                page[i][0] = "row" + (rowSet + i);
            }
            return page;
        }
    }

    private Server server;
    private XMDialogXNodeDB dialog;

    @BeforeEach
    void setUp() throws Exception {
        server = new Server();
        Constructor<?> c = ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(XMDialogXNodeDB.class, Object.class.getDeclaredConstructor());
        dialog = (XMDialogXNodeDB) c.newInstance();
        dialog.DCM = new DBExt_Client_Module(null, server);
        dialog._vec = new Vector<>(Arrays.asList("EMP.ENAME"));
        dialog._vec2 = new Vector<>(Arrays.asList("EMP"));
        dialog._vec3 = new Vector<>(Arrays.asList("VARCHAR2"));
        dialog.pt_2 = new p_Table();
        dialog.jList1 = new JList();
        dialog.jTextArea1 = new JTextArea();
        dialog.jTextArea3 = new JTextArea();
        dialog.rowSet2 = 1;
        dialog.tableDynamicPreview2();
        assertEquals(2, shown());
    }

    private int shown() {
        return dialog.pt_2.jTable1.getRowCount();
    }

    @Test
    void aFailedPreviewLeavesNoOldRows() {
        server.failure = "DB error (code 942, SQLState 42000)";
        assertThrows(XNodeDBException.class, () -> dialog.tableDynamicPreview2());
        assertEquals(0, shown());
    }

    @Test
    void anEmptyPreviewLeavesNoOldRows() throws Exception {
        server.total = 0;
        dialog.tableDynamicPreview2();
        assertEquals(0, shown());
    }

    private Object firstShown() {
        return dialog.pt_2.jTable1.getValueAt(0, 0);
    }

    private void openFirstPage(int total) throws Exception {
        server.total = total;
        dialog.tableDynamicPreview2();
    }

    @Test
    void nextAndPreviousMoveBetweenPages() throws Exception {
        openFirstPage(25);
        dialog.jButton7_actionPerformed(null);
        assertEquals(5, shown());
        assertEquals("row21", firstShown());
        dialog.jButton6_actionPerformed(null);
        assertEquals(20, shown());
        assertEquals("row1", firstShown());
        dialog.jButton6_actionPerformed(null);
        assertEquals(1, dialog.rowSet2);
        assertEquals("row1", firstShown());
    }

    @Test
    void nextPastTheLastPageKeepsTheLastPage() throws Exception {
        openFirstPage(25);
        dialog.jButton7_actionPerformed(null);
        dialog.jButton7_actionPerformed(null);
        dialog.jButton7_actionPerformed(null);
        assertEquals(21, dialog.rowSet2);
        assertEquals(5, shown());
        assertEquals("row21", firstShown());
        dialog.jButton6_actionPerformed(null);
        assertEquals("row1", firstShown());
    }

    @Test
    void aPreviewWithoutColumnsLeavesNoOldRows() throws Exception {
        dialog._vec.clear();
        dialog.tableDynamicPreview2();
        assertEquals(0, shown());
    }

    @Test
    void removingEveryColumnClearsThePreviewAndTheSqlText() {
        dialog.jTextArea1.setText("SELECT");
        dialog.jTextArea3.setText("old error");
        dialog.jButton1_actionPerformed(null);
        assertEquals(0, shown());
        assertEquals("", dialog.jTextArea1.getText());
        assertEquals("", dialog.jTextArea3.getText());
    }
}
