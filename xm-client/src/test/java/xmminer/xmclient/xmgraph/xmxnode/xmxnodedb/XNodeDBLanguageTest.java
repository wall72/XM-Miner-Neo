package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;
import java.util.regex.Pattern;

import javax.swing.JFrame;
import javax.swing.JLabel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMText;
import xmminer.xmclient.rest.FakeDbServer;
import xmminer.xmclient.rest.RemoteXNodeDB;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;

// SPEC-20261230-ui-language-file-db AC-4 (REQ-2)
// DB 노드의 안내 문구와 headless에서 만들 수 있는 화면의 문구가 선택한 언어인지 봅니다. 영문은 지금 문구
// 그대로입니다. 창(JDialog)은 만들 수 없어 소스의 문구 리터럴을 봅니다.
class XNodeDBLanguageTest {

    @TempDir
    Path home;

    private String previousMinerdir;

    @BeforeEach
    void setUp() {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
    }

    @AfterEach
    void restore() {
        XMText.setLanguage(0);
        FakeDbServer.stopEmbedded();
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    // 내장 서버가 내려간 뒤의 모듈입니다. 모든 호출이 "서버에 닿지 않음"으로 실패합니다.
    private static DBExt_Client_Module unreachable() {
        FakeDbServer.startEmbedded();
        DBExt_Client_Module dcm = new DBExt_Client_Module(null, new RemoteXNodeDB());
        FakeDbServer.stopEmbedded();
        return dcm;
    }

    private static final class Node extends XMXNodeDB {
        final List<String> notices = new ArrayList<>();

        Node() {
            super(0);
        }

        @Override
        protected void showNotice(JFrame frame, String message) {
            notices.add(message);
        }
    }

    // 로그인 거절, 접속 실패, 설정 읽기·저장 실패, 출력 노드 없는 실행의 안내입니다.
    private List<String> notices() {
        List<String> shown = new ArrayList<>();
        shown.add(DBLogin_Dialog.connectAndSave(null, "a^", "b", "c", true, "p"));
        shown.add(DBLogin_Dialog.connectAndSave(unreachable(), "a", "b", "c", true, "p"));
        Node node = new Node();
        node.readSettings(null, unreachable());
        node.Run(null, new XMGraph());
        shown.addAll(node.notices);
        shown.add(XMDialogXNodeDB.save(unreachable(), node, new Vector<>(), new Vector<>(), new Vector<>(), 2));
        return shown;
    }

    @Test
    void englishNoticesKeepTheirWording() {
        XMText.setLanguage(0);

        assertEquals(List.of("The URL, login ID and password must not contain '^' or a line break.",
                "Could not connect to the database. Check the URL, login ID and password.",
                "Could not read the saved settings. The server could not be reached.",
                "DB Extract has no output data node.",
                "Could not save the settings. The server could not be reached."), notices());
    }

    @Test
    void koreanNoticesAreKorean() {
        XMText.setLanguage(1);

        List<String> shown = notices();

        assertEquals(5, shown.size());
        assertKorean(shown);
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    private static void assertKorean(List<String> texts) {
        List<String> wrong = texts.stream()
                .filter(t -> !hasHangul(t) || t.replaceAll("URL|ID|DB|SQL|Oracle|\\^", "").matches("(?s).*[A-Za-z].*"))
                .toList();
        assertEquals(List.of(), wrong);
    }

    private static void labels(Component c, List<String> texts) {
        if (c instanceof JLabel label && !label.getText().isBlank()) {
            texts.add(label.getText().strip());
        }
        // 트리 안의 셀 렌더러 라벨은 값입니다.
        if (c instanceof Container container && !(c instanceof javax.swing.JTree)) {
            for (Component child : container.getComponents()) {
                labels(child, texts);
            }
        }
    }

    // 트리의 뿌리, 화면의 라벨, 열 머리글입니다. 테이블 이름과 Oracle은 값입니다.
    private static List<String> screenTexts() {
        p_Tree tree = new p_Tree(null, new DBExt_Client_Module(null, null) {
            @Override
            public String[] getTableNames() {
                return new String[] {"EMP"};
            }
        });
        List<String> texts = new ArrayList<>();
        texts.add(tree.jTree1.getModel().getRoot().toString());
        labels(tree, texts);
        texts.remove("Oracle");
        TableModel model = new TableModel();
        for (int i = 1; i < model.getColumnCount(); i++) {
            texts.add(model.getColumnName(i));
        }
        return texts;
    }

    @Test
    void englishScreenTextsKeepTheirWording() {
        XMText.setLanguage(0);

        List<String> texts = screenTexts();

        assertTrue(texts.contains("Database Extract"), texts.toString());
        assertEquals(List.of("Column Name", "Type", "Length", "isNull"), texts.subList(texts.size() - 4,
                texts.size()));
        assertEquals(List.of(), texts.stream().filter(XNodeDBLanguageTest::hasHangul).toList());
    }

    @Test
    void koreanScreenTextsAreKorean() {
        XMText.setLanguage(1);

        assertKorean(screenTexts());
    }

    // 조회 결과가 없을 때의 열 머리글입니다. 창이 있어야 채워지는 표라 문구 키와 소스만 봅니다.
    @Test
    void theEmptyResultColumnHeaderFollowsTheLanguage() throws Exception {
        String source = Files.readString(Path.of(System.getProperty("xm.client.src.dir"),
                "xmminer/xmclient/xmgraph/xmxnode/xmxnodedb/XMDialogXNodeDB.java"), StandardCharsets.UTF_8);
        assertEquals(List.of(), source.lines().map(String::strip).filter(l -> l.contains("{\"data\"}")).toList());
        assertEquals(2, source.split("XMText\\.get\\(\"db\\.col\\.data\"\\)", -1).length - 1);

        XMText.setLanguage(0);
        assertEquals("data", XMText.get("db.col.data"));
        XMText.setLanguage(1);
        assertEquals("데이터", XMText.get("db.col.data"));
    }

    private static final Pattern LITERAL = Pattern.compile(
            "(setText\\(|TitledBorder\\(|jTabbedPane1\\.add\\(\\w+, |showError\\(|super\\(\\w+, |return "
                    + "|Dialog\\([^\"\\n]*?, |showNotice\\(frame, ?|new DefaultMutableTreeNode\\()"
                    + "\\s*\"[^\"]*[A-Za-z가-힣]");

    // Oracle과 URL은 그대로 쓰고, jTextArea3은 탭을 열면 지워지는 자리표시입니다. "none"·"NONE"은 값입니다.
    private static final Pattern ALLOWED = Pattern.compile("\"(Oracle|URL|jTextArea3)\"|super\\.toString\\(\\)");

    @Test
    void dbNodeWindowsTakeTheirTextFromTheBundle() throws Exception {
        Path node = Path.of(System.getProperty("xm.client.src.dir"), "xmminer/xmclient/xmgraph/xmxnode/xmxnodedb");
        List<String> found = new ArrayList<>();
        for (String name : List.of("XMXNodeDB.java", "XMDialogXNodeDB.java", "DBLogin_Dialog.java",
                "DBExt_Client_Module.java", "XNodeDBDialogPrgBar.java", "p_Tree.java")) {
            for (String line : Files.readAllLines(node.resolve(name), StandardCharsets.UTF_8)) {
                if (!line.strip().startsWith("//") && LITERAL.matcher(line).find()
                        && !ALLOWED.matcher(line).find()) {
                    found.add(name + ": " + line.strip());
                }
            }
        }
        assertEquals(List.of(), found);
    }
}
