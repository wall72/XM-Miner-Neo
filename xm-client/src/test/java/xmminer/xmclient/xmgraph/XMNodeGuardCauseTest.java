package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.HeadlessException;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.xmmnode.xmmnoderegression.XMMNodeRegression;

// SPEC-20261223-client-ui-english-dialogs AC-3
// V노드와 회귀 노드가 대화상자를 만들지 못하면 기존 안내에 더해 원인 스택을 stderr에 남깁니다.
// headless에서는 대화상자 생성이 HeadlessException으로 실패하고, 뒤이은 안내 JOptionPane도 같은 예외를 던지므로 그것은 받아 넘깁니다.
class XMNodeGuardCauseTest {

    @TempDir
    Path tmp;

    private String previousMinerdir;
    private PrintStream previousErr;

    @BeforeEach
    void setUp() {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", tmp.toString());
        previousErr = System.err;
    }

    @AfterEach
    void tearDown() {
        System.setErr(previousErr);
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    // 입력 V노드를 이어 둡니다. 입력이 없으면 연결 안내에서 끝나 대화상자 생성까지 가지 않습니다(같은 SPEC REQ-2).
    private String stderrOfEdit(XMNode node) {
        XMGraph g = new XMGraph();
        g.m_file = tmp.resolve("p.xmf").toFile();
        XMVNode input = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        g.AddNode(input);
        g.AddNode(node);
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        arc.m_fromNode = input;
        arc.m_toNode = node;
        g.AddArc(arc);
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        System.setErr(new PrintStream(err, true, StandardCharsets.UTF_8));
        try {
            node.Edit(null, g);
        } catch (HeadlessException expectedNotice) {
            // 안내 메시지 경로: 화면이 없으니 JOptionPane이 던집니다.
        } finally {
            System.setErr(previousErr);
        }
        return err.toString(StandardCharsets.UTF_8);
    }

    @Test
    void vNodePrintsTheCauseOfTheDialogFailure() {
        String err = stderrOfEdit(new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL));
        assertTrue(err.contains("XMDialogVNode.<init>"), err);
    }

    @Test
    void regressionPrintsTheCauseOfTheDialogFailure() {
        String err = stderrOfEdit(new XMMNodeRegression(XMGraphElement.XMGESTAT_MNODE_REGRESSION));
        assertTrue(err.contains("XMDialogEditMNodeRegression.<init>"), err);
    }
}
