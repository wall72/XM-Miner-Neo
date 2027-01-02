package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule.XMMNodeEpisodeRule;

// SPEC-20270102-episode-rule AC-10 (REQ-1)
// JFrame은 headless에서 만들 수 없으므로 메뉴를 만드는 소스를 훑습니다. 주석 줄은 셈하지 않습니다.
class EpisodeRuleMenuTest {

    private String code;

    @BeforeEach
    void readSource() throws IOException {
        StringBuilder out = new StringBuilder();
        for (String line : Files.readAllLines(
                Path.of(System.getProperty("xm.client.src.dir"), "xmminer/xmclient/XMMinerFrame.java"),
                StandardCharsets.UTF_8)) {
            out.append(line.strip().startsWith("//") ? "" : line).append('\n');
        }
        code = out.toString();
    }

    /** menu.add(...)와 menu.addSeparator()를 소스에 나온 순서로 모읍니다. 구분선은 "-"입니다. */
    private List<String> items(String menu) {
        List<String> items = new ArrayList<>();
        Matcher m = Pattern.compile("\\b" + menu + "\\.(?:add\\((\\w+)\\)|addSeparator\\(\\));").matcher(code);
        while (m.find()) {
            items.add(m.group(1) == null ? "-" : m.group(1));
        }
        return items;
    }

    @ParameterizedTest
    @CsvSource({"menuDrawAdd,menuDrawAdd", "nodeBar,nodeBarAdd", "popupOWAdd,popupOWAdd"})
    void episodeRuleIsBetweenSequenceRuleAndC45(String menu, String prefix) {
        List<String> items = items(menu);
        int at = items.indexOf(prefix + "EpisodeRule");
        assertTrue(at > 0, menu + " " + items);
        assertEquals(List.of(prefix + "SequenceRule", prefix + "EpisodeRule", prefix + "C45"),
                items.subList(at - 1, at + 2));
        assertEquals(at, items.lastIndexOf(prefix + "EpisodeRule"), "added once");
    }

    @ParameterizedTest
    @ValueSource(strings = {"menuDrawAdd", "popupOWAdd"})
    void onlyEpisodeRuleUsesItsMnemonic(String menu) {
        List<String> users = new ArrayList<>();
        for (String item : items(menu)) {
            if (Pattern.compile("\\b" + item + "\\.setMnemonic\\('E'\\)").matcher(code).find()) {
                users.add(item);
            }
        }
        assertEquals(List.of(menu + "EpisodeRule"), users);
    }

    // 세 메뉴가 고르는 동작이 실제 노드를 만듭니다.
    @Test
    void theMenuActionCreatesTheNode() {
        for (String handler : List.of("menuDrawAddEpisodeRule", "popupOWAddEpisodeRule")) {
            assertTrue(Pattern.compile("void " + handler + "_actionPerformed\\(ActionEvent e\\)\\s*\\{\\s*"
                    + "SetDrawAction\\(e, XMDRAWACTION_ADDEPISODERULE\\);").matcher(code).find(), handler);
        }
        assertTrue(Pattern.compile("void nodeBarAddEpisodeRule_actionPerformed\\(ActionEvent e\\)\\s*\\{\\s*"
                + "menuDrawAddEpisodeRule_actionPerformed\\(e\\);").matcher(code).find());
        assertTrue(Pattern.compile("case XMDRAWACTION_ADDEPISODERULE:\\s*"
                + "graphPanel_mouseReleasedAddNode\\(e, XMGraphElement\\.XMGESTAT_MNODE_EPISODERULE\\);")
                .matcher(code).find());
        assertInstanceOf(XMMNodeEpisodeRule.class, XMGraphElement.Create(XMGraphElement.XMGESTAT_MNODE_EPISODERULE));
    }
}
