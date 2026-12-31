package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMNode;

// SPEC-20261225-rest-mnode-rules AC-3 (REQ-7~REQ-9)
// 실패·거절·중지는 성공이 아니고, 안내에는 서버 메시지가 없습니다.
class RuleNodeRunFailureTest {

    private static final String SEQUENCE_ADVICE = "Try a higher minimum support";
    private static final int SUCCESS = 0;
    private static final int NORUN = 1;
    private static final int ERROR = -1;

    private TestHome home;
    private FakeRuleServer fake;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
        if (home != null) {
            home.close();
        }
    }

    private void fakeServer(FakeRuleServer.Outcome outcome) throws IOException {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
        fake = new FakeRuleServer(outcome);
        fake.start();
    }

    private void realServer(Path dir) {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(dir);
    }

    private static int run(XMNode node, XMGraph graph) {
        int[] result = new int[1];
        assertDoesNotThrow(() -> {
            result[0] = node.Run(null, graph);
        });
        return result[0];
    }

    private static RuleNodeFields.AssoNode asso() {
        RuleNodeFields.AssoNode node = new RuleNodeFields.AssoNode();
        RuleNodeFields.configured(node, "_asso");
        return node;
    }

    private static RuleNodeFields.SeqNode seq() {
        RuleNodeFields.SeqNode node = new RuleNodeFields.SeqNode();
        RuleNodeFields.configured(node, "_seq");
        return node;
    }

    private static void assertNotices(List<String> notices, String advice) {
        assertEquals(1, notices.size(), notices.toString());
        assertFalse(notices.get(0).contains(FakeRuleServer.SENTINEL), notices.get(0));
        assertTrue(notices.get(0).contains(advice), notices.get(0));
        // 영문 모드의 안내에는 한글이 섞이지 않습니다(SPEC-20261231-ui-language-m-nodes AC-2).
        assertFalse(notices.get(0).codePoints()
                .anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL), notices.get(0));
    }

    @Test
    void serverFailuresAreAnErrorWithOneNotice(@TempDir Path dir) throws IOException {
        for (FakeRuleServer.Outcome outcome : new FakeRuleServer.Outcome[] {FakeRuleServer.Outcome.FAILED,
                FakeRuleServer.Outcome.RUN_FAILS, FakeRuleServer.Outcome.BUSY}) {
            fakeServer(outcome);
            RuleNodeFields.AssoNode a = asso();
            assertEquals(ERROR, run(a, RuleNodeFields.graph(a, dir)), outcome + " association");
            assertNotices(a.screen.notices, "Association Rule Learning");
            RuleNodeFields.SeqNode s = seq();
            assertEquals(ERROR, run(s, RuleNodeFields.graph(s, dir)), outcome + " sequence");
            assertNotices(s.screen.notices, SEQUENCE_ADVICE);
        }
    }

    @Test
    void anUnreachableServerIsNotSuccess(@TempDir Path dir) throws IOException {
        fakeServer(FakeRuleServer.Outcome.DONE);
        fake.close();
        RuleNodeFields.AssoNode a = asso();
        assertEquals(ERROR, run(a, RuleNodeFields.graph(a, dir)));
        assertEquals(1, a.screen.notices.size());
    }

    @Test
    void successAndNotRunHaveNoNotice(@TempDir Path dir) throws IOException {
        fakeServer(FakeRuleServer.Outcome.DONE);
        RuleNodeFields.AssoNode a = asso();
        assertEquals(SUCCESS, run(a, RuleNodeFields.graph(a, dir)));
        assertEquals(1, fake.count(ApiPaths.RUN));
        assertEquals(List.of(), a.screen.notices);

        fakeServer(FakeRuleServer.Outcome.NOT_RUN);
        RuleNodeFields.SeqNode s = seq();
        assertEquals(NORUN, run(s, RuleNodeFields.graph(s, dir)));
        assertEquals(1, fake.count(ApiPaths.RUN));
        assertEquals(List.of(), s.screen.notices);
    }

    @Test
    void aSequencePastTheLengthLimitIsNotSuccess(@TempDir Path dir) {
        realServer(dir);
        RuleNodeFields.extractLongSequence(home, dir);
        RuleNodeFields.SeqNode node = new RuleNodeFields.SeqNode();
        XMGraph graph = RuleNodeFields.graph(node, dir);
        node.screen.script = d -> {
            RuleNodeFields.chooseSequence(d, "cid", "pid", "date");
            RuleNodeFields.support(d, 0, "1");
            RuleNodeFields.text(d, "jTextField3", "60");
            RuleNodeFields.ok(d);
        };
        assertDoesNotThrow(() -> node.Edit(null, graph));
        assertEquals(ERROR, run(node, graph));
        assertEquals(1, node.screen.notices.size(), node.screen.notices.toString());
        assertTrue(node.screen.notices.get(0).contains(SEQUENCE_ADVICE), node.screen.notices.get(0));
        assertEquals(RuleNodeFields.PLAIN_MENU, RuleNodeFields.menu(node.CreatePopupMenu(null, graph)));
    }

    // Stop을 실행 요청이 서버에 닿기 전에 누르거나 창을 바로 닫아도 그 실행은 "실행 안 함"이고 규칙이 남지 않습니다.
    @Test
    void anEarlyStopOrCloseEndsNotRunWithoutARule(@TempDir Path dir) throws Exception {
        realServer(dir);
        RuleNodeFields.extractSequence(home);
        RuleNodeFields.SeqNode node = new RuleNodeFields.SeqNode();
        XMGraph graph = RuleNodeFields.graph(node, dir);
        node.screen.script = d -> {
            RuleNodeFields.chooseSequence(d, "cid", "pid", "date");
            RuleNodeFields.support(d, 0, "2");
            RuleNodeFields.text(d, "jTextField3", "30");
            RuleNodeFields.ok(d);
        };
        assertDoesNotThrow(() -> node.Edit(null, graph));
        assertEquals(SUCCESS, run(node, graph), node.screen.notices.toString());
        assertEquals(RuleNodeFields.RULE_MENU, RuleNodeFields.menu(node.CreatePopupMenu(null, graph)));

        for (boolean close : new boolean[] {false, true}) {
            assertEquals(SUCCESS, run(node, graph), "run again " + close);
            node.screen.userCloses = close;
            node.screen.whileShown = close ? () -> { } : node::StopRunning;
            assertEquals(NORUN, run(node, graph), "close " + close);
            awaitRuleFalse();
            assertEquals(RuleNodeFields.PLAIN_MENU, RuleNodeFields.menu(node.CreatePopupMenu(null, graph)));
            node.screen.userCloses = false;
            node.screen.whileShown = () -> { };
        }
        assertEquals(List.of(), node.screen.notices);
    }

    private void awaitRuleFalse() throws Exception {
        Path par = home.projectDir("prj").resolve("meta/model01_seq_par.meta");
        long deadline = System.nanoTime() + 10_000_000_000L;
        boolean rule = true;
        while (rule && System.nanoTime() < deadline) {
            Thread.sleep(50);
            rule = !Files.readString(par, StandardCharsets.UTF_8).contains("[RULE]false");
        }
        assertFalse(rule, "RULE stayed true");
    }
}
