package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.stream.Stream;

import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.plaf.basic.BasicHTML;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMVNode;

// 노드 이름은 프로젝트 파일에서 옵니다. JOptionPane은 메시지를 줄마다 레이블 하나로 만들고 <html>로 시작하는 줄을
// HTML로 그리므로, 안내를 띄우기만 해도 img 주소로 요청이 나갈 수 있습니다.
class NodeNameNoticeTest {

    private static final String HTML = "<html><img src='http://127.0.0.1:1/x'>";

    private ResourceBundle previous;

    @BeforeEach
    void keepTheBundle() {
        previous = XMMinerFrame.res;
    }

    @AfterEach
    void restore() {
        XMMinerFrame.res = previous;
        XMText.setLanguage(0);
    }

    private static void assertNoHtml(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof JComponent j) {
                assertNull(j.getClientProperty(BasicHTML.propertyKey), c.getClass().getName());
            }
            if (c instanceof Container container) {
                assertNoHtml(container);
            }
        }
    }

    // 실행 오류와 중대 변경 안내를 두 언어로 봅니다.
    @ParameterizedTest
    @ValueSource(strings = {"", "a", "a\n", "a\r\n", "a\r", "a\u0085", "a\u2028", "a\u2029", "a\n\n\t"})
    void theRunErrorNoticeShowsTheNameAsOneLineOfText(String before) throws Exception {
        List<String> notices = FrameFixtures.notices();
        XMMinerFrame frame = FrameFixtures.frame(notices);
        XMNode node = new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL);
        node.SetName(before + HTML);
        for (String language : new String[] {"En", "Ko"}) {
            XMMinerFrame.res = ResourceBundle.getBundle("xmminer.xmclient.XMMinerFrame_Res_" + language);
            node.SetStatRun(XMGraphElement.XMGESTAT_RUN_ERROR);
            frame.ShowRunError(node);
            node.SetStatRun(XMGraphElement.XMGESTAT_RUN_NORUN);
            node.SetStatEdit(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE);
            frame.ShowRunError(node);
        }

        assertEquals(4, notices.size());
        for (String notice : notices) {
            assertTrue(notice.contains(HTML), notice);
            assertFalse(notice.startsWith("<"), notice);
            assertEquals(1, notice.split("\\R", -1).length, notice);
            assertNoHtml(new JOptionPane(notice));
        }
    }

    // 노드마다 JOptionPane을 바로 띄워 headless에서 문구를 받을 수 없습니다. 모든 호출이 같은 도우미를 거치는지 소스로 봅니다.
    @Test
    void everySchemaNoticeGoesThroughTheSharedHelper() throws IOException {
        List<String> direct = new ArrayList<>();
        int calls = 0;
        try (Stream<Path> files = Files.walk(Path.of(System.getProperty("xm.client.src.dir")))) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                if (file.getFileName().toString().startsWith("XMText_")) {
                    continue;
                }
                for (String line : Files.readAllLines(file)) {
                    if (line.contains("\"notice.cannotGetSchema\"")) {
                        calls++;
                        if (!line.contains("XMText.singleLine(XMText.format(\"notice.cannotGetSchema\", ")
                                || line.contains("replaceAll")) {
                            direct.add(file.getFileName() + ": " + line.trim());
                        }
                    }
                }
            }
        }

        assertEquals(List.of(), direct);
        assertEquals(13, calls);
    }

    // 일부러 줄을 나눈 고정 문구는 그대로 둡니다.
    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void fixedTextsKeepTheirLineBreaks(int language) {
        XMText.setLanguage(language);

        assertTrue(XMText.get("dnode.query.notConfigured").contains("\n"));
        assertTrue(XMText.get("dnode.query.inputChanged").contains("\n"));
    }
}
