package xmminer.xmclient.xmgraph.xmmnode.xmmnodec45;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import javax.swing.JFrame;
import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;

// SPEC-20261224-legacy-progress-tree-ui AC-4 (REQ-5, REQ-6)
// Show Tree는 서버 객체에 프로젝트·모델 이름을 넘긴 뒤 트리를 읽고, 읽기가 실패하면 EDT 예외 대신 영문 안내를 띄웁니다.
// 서버 객체는 호출 순서를 기록하는 가짜(XMBMNodeC45의 하위 클래스)이고, 안내는 기록기로 바꿔 끼웁니다.
class XMMNodeC45ShowTreeTest {

    // 골든 c45/tree.txt와 같은 형태의 줄(들여쓰기, 문자열)입니다. 뿌리 자식은 들여쓰기 0인 4줄입니다.
    private static final Object[][] GOLDEN_SHAPED = {
        {0, "education = HS-grad :    <=50K  (192.0/31.03)"},
        {0, "education = Some-college : "},
        {1, "age <= 33.0:   <=50K  (99.0/2.6)"},
        {1, "age > 33.0:"},
        {2, "workclass = ? :    <=50K  (9.0/1.28)"},
        {2, "workclass = Private : "},
        {3, "age <= 34.0:   >50K  (3.0/1.11)"},
        {0, "education = Doctorate : "},
        {1, "workclass = ? :    >50K  (0.0)"},
        {1, "workclass = Private :    <=50K  (3.0/2.05)"},
        {0, "education = Prof-school : "},
        {1, "age <= 33.0:   <=50K  (6.0/3.34)"},
        {1, "age > 33.0:   >50K  (12.0/1.3)"},
    };

    /** 이름 전달과 읽기 순서를 기록하는 서버 객체입니다. fail이면 트리 읽기가 예외를 던집니다. */
    static final class FakeServer extends XMBMNodeC45 {
        final List<String> events = new ArrayList<>();
        private final Object[][] lines;
        private final boolean fail;

        FakeServer(Object[][] lines, boolean fail) {
            this.lines = lines;
            this.fail = fail;
        }

        @Override
        public void Setm_sProjectName(String projectName) {
            events.add("project:" + projectName);
        }

        @Override
        public void Setms_modelname(String modelname) {
            events.add("model:" + modelname);
        }

        @Override
        public int GetTreeSize() {
            events.add("size");
            if (fail) {
                throw new IllegalStateException("cannot read the tree file");
            }
            return lines.length;
        }

        @Override
        public int GetIndentNum(int index) {
            return (Integer) lines[index][0];
        }

        @Override
        public String GetTreeString(int index) {
            return (String) lines[index][1];
        }
    }

    private final List<String> notices = new ArrayList<>();
    private BiConsumer<JFrame, String> previousNotice;

    @BeforeEach
    void recordNotices() {
        previousNotice = XMMNodeC45.treeReadNotice;
        XMMNodeC45.treeReadNotice = (owner, message) -> notices.add(message);
    }

    @AfterEach
    void restoreNotice() {
        XMMNodeC45.treeReadNotice = previousNotice;
    }

    @Test
    void namesArePassedBeforeTheTreeIsRead() {
        FakeServer server = new FakeServer(GOLDEN_SHAPED, false);
        XMMNodeC45.buildDecisionTree(server, "prj", "c45m", "prj : c45m");
        assertEquals(List.of("project:prj", "model:c45m", "size"), server.events);
    }

    @Test
    void goldenShapedLinesBuildTheTree() {
        DefaultMutableTreeNode root = XMMNodeC45.buildDecisionTree(new FakeServer(GOLDEN_SHAPED, false), "prj",
                "c45m", "prj : c45m");
        assertEquals("prj : c45m", root.getUserObject());
        assertEquals(4, root.getChildCount());
        DefaultMutableTreeNode someCollege = (DefaultMutableTreeNode) root.getChildAt(1);
        assertEquals(2, someCollege.getChildCount());
        assertEquals(2, ((DefaultMutableTreeNode) someCollege.getChildAt(1)).getChildCount());
        DefaultMutableTreeNode profSchool = (DefaultMutableTreeNode) root.getChildAt(3);
        assertEquals("education = Prof-school : ", profSchool.getUserObject());
        assertEquals(2, profSchool.getChildCount());
        assertEquals("age > 33.0:   >50K  (12.0/1.3)", ((DefaultMutableTreeNode) profSchool.getChildAt(1)).getUserObject());
    }

    @Test
    void singleLeafTreeIsOneChild() {
        DefaultMutableTreeNode root = XMMNodeC45.buildDecisionTree(
                new FakeServer(new Object[][] {{0, "   <=50K  (732.0/171.0)"}}, false), "prj", "c45m", "prj : c45m");
        assertEquals(1, root.getChildCount());
    }

    @Test
    void readFailureShowsNoticeOnce() {
        XMMNodeC45 node = new XMMNodeC45(XMGraphElement.XMGESTAT_MNODE_C45);
        node.m_sProjectName = "prj";
        node.Setms_modelname("c45m");
        FakeServer server = new FakeServer(GOLDEN_SHAPED, true);
        node.m_sXMMNodeC45 = server;
        XMMNodeC45.popupNodeShowTree_actionPerformed action = node.new popupNodeShowTree_actionPerformed(null, null, node);
        assertDoesNotThrow(() -> action.actionPerformed(null));
        assertEquals(List.of("The decision tree could not be read."), notices);
        assertEquals(List.of("project:prj", "model:c45m", "size"), server.events);
    }
}
