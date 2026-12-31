package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.Vector;

import javax.swing.JList;
import javax.swing.JTextArea;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import sun.reflect.ReflectionFactory;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.XMText;
import xmminer.xmclient.rest.DbNodeException;
import xmminer.xmclient.rest.FakeDbServer;
import xmminer.xmclient.rest.RemoteXNodeDB;

// SPEC-20261225-db-server-sql REQ-12, SPEC-20261225-rest-db-node AC-5
// 미리보기가 실패하거나 0행이거나 선택을 모두 지우면 지난 결과 행이 현재 결과처럼 남지 않는지 봅니다.
// JDialog는 headless에서 만들 수 없으므로 생성자 없이 만들고 쓰는 필드만 채웁니다.
class XNodeDBPreviewTest {

    private FakeDbServer server;
    private XMDialogXNodeDB dialog;

    @BeforeEach
    void setUp() throws Exception {
        server = new FakeDbServer();
        server.start();
        Constructor<?> c = ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(XMDialogXNodeDB.class, Object.class.getDeclaredConstructor());
        dialog = (XMDialogXNodeDB) c.newInstance();
        dialog.DCM = new DBExt_Client_Module(null, new RemoteXNodeDB());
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

    @AfterEach
    void stop() throws IOException {
        FakeDbServer.stopEmbedded();
        server.close();
    }

    private int shown() {
        return dialog.pt_2.jTable1.getRowCount();
    }

    @Test
    void aFailedPreviewLeavesNoOldRows() {
        server.dbFailed(ApiPaths.PREVIEW, "DB error (code 942, SQLState 42000)");
        DbNodeException e = assertThrows(DbNodeException.class, () -> dialog.tableDynamicPreview2());
        assertEquals("DB error (code 942, SQLState 42000)", e.getMessage());
        assertEquals(0, shown());
    }

    // SPEC-20261231-ui-language-server AC-3 (REQ-6): DbNodeException의 문구는 화면에 보이므로 서버 문구 그대로입니다.
    @Test
    void aKoreanDatabaseFailureShowsTheServerText() {
        server.dbFailed(ApiPaths.PREVIEW, "DB error (code 942)");
        XMText.setLanguage(1);
        try {
            DbNodeException e = assertThrows(DbNodeException.class, () -> dialog.tableDynamicPreview2());
            assertEquals("DB error (code 942)", e.getMessage());
        } finally {
            XMText.setLanguage(0);
        }
    }

    @Test
    void aPreviewWithoutAServerLeavesNoOldRows() {
        server.close();
        assertThrows(DbNodeException.class, () -> dialog.tableDynamicPreview2());
        assertEquals(0, shown());
    }

    @Test
    void anEmptyPreviewLeavesNoOldRows() throws Exception {
        server.previewTotal = 0;
        dialog.tableDynamicPreview2();
        assertEquals(0, shown());
    }

    private Object firstShown() {
        return dialog.pt_2.jTable1.getValueAt(0, 0);
    }

    private void openFirstPage(int total) throws Exception {
        server.previewTotal = total;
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
