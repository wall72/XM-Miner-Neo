package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;

// SPEC-20261225-rest-mnode-rules AC-4 (REQ-10, REQ-11)
// 취소·닫기·거절은 노드와 파일을 바꾸지 않고, 진행 창은 실행 스레드가 끝날 때까지 남습니다.
class RuleNodeDialogCancelTest {

    private static final int NOCHANGE = XMGraphElement.XMGESTAT_EDIT_NOCHANGE;
    private static final int CHANGED = XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE;

    private TestHome home;
    private FakeRuleServer fake;
    private Path dir;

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

    private void realServer(Path tmp) {
        dir = tmp;
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(tmp);
    }

    private Map<String, byte[]> files() {
        return NeuralNodeFields.snapshot(home.projectDir("prj"));
    }

    private static int edit(XMNode node, XMGraph graph) {
        int[] result = new int[1];
        assertDoesNotThrow(() -> {
            result[0] = node.Edit(null, graph);
        });
        return result[0];
    }

    private static void assertSameFiles(Map<String, byte[]> expected, Map<String, byte[]> actual) {
        assertEquals(expected.keySet(), actual.keySet());
        expected.forEach((name, bytes) -> assertTrue(java.util.Arrays.equals(bytes, actual.get(name)), name));
    }

    // 행 단위 연관의 기본값(20건, 60%) 그대로 고객·품목 열만 고릅니다.
    private static void chooseAndOk(Object d) {
        RuleNodeFields.chooseTransactions(d, "TID", "Items");
        RuleNodeFields.ok(d);
    }

    private static void sequenceChooseAndOk(Object d) {
        RuleNodeFields.chooseSequence(d, "cid", "pid", "date");
        RuleNodeFields.support(d, 0, "2");
        RuleNodeFields.text(d, "jTextField3", "30");
        RuleNodeFields.ok(d);
    }

    private void cancelAndClose(XMNode node, XMGraph graph, Consumer<Consumer<Object>> script) {
        Map<String, Object> state = RuleNodeFields.state(node);
        Map<String, byte[]> files = files();
        script.accept(d -> {
            RuleNodeFields.text(d, "jTextField1", "changed");
            RuleNodeFields.text(d, "jTextField2", "3");
            RuleNodeFields.cancel(d);
        });
        assertEquals(NOCHANGE, edit(node, graph), "cancel");
        script.accept(d -> RuleNodeFields.text(d, "jTextField1", "changed"));
        assertEquals(NOCHANGE, edit(node, graph), "close");
        assertEquals(state, RuleNodeFields.state(node));
        assertSameFiles(files, files());
    }

    @Test
    void openSaveCancelAndRunOnTheAssociationSample(@TempDir Path tmp) {
        realServer(tmp);
        RuleNodeFields.extractAssociation(home);
        RuleNodeFields.AssoNode node = new RuleNodeFields.AssoNode();
        XMGraph graph = RuleNodeFields.graph(node, dir);

        cancelAndClose(node, graph, s -> node.screen.script = s);
        assertEquals(List.of(), node.screen.notices);

        int disposed = node.screen.disposals;
        node.screen.script = RuleNodeDialogCancelTest::chooseAndOk;
        assertEquals(CHANGED, edit(node, graph));
        assertEquals(disposed + 1, node.screen.disposals);
        assertEquals(List.of(), node.screen.inputErrors);
        assertEquals(List.of(), node.screen.notices);
        assertEquals("TID", RuleNodeFields.get(node, "transIDFld"));
        assertEquals(2, RuleNodeFields.get(node, "dbType"));
        assertTrue(files().containsKey("meta/model01_asso_par.meta"));
        assertTrue(files().containsKey("meta/model01_asso_rule.meta"));
        assertEquals(RuleNodeFields.PLAIN_MENU, RuleNodeFields.menu(node.CreatePopupMenu(null, graph)));

        node.screen.script = d -> {
            assertEquals("Items", RuleNodeFields.text(d, "jTextField5"), "reopened value");
            RuleNodeFields.cancel(d);
        };
        assertEquals(NOCHANGE, edit(node, graph), "reopen");
        cancelAndClose(node, graph, s -> node.screen.script = s);

        // 20건은 거래 6건보다 크므로 규칙 0개입니다. 표가 비어도 예외 없이 열려야 합니다(D-5).
        assertDoesNotThrow(() -> assertEquals(0, node.Run(null, graph)));
        assertEquals(List.of(), node.screen.notices);
        var popup = node.CreatePopupMenu(null, graph);
        assertEquals(RuleNodeFields.RULE_MENU, RuleNodeFields.menu(popup));
        RuleNodeFields.showRule(popup);
        assertNotNull(node.screen.rules, "rule table");
        assertEquals(0, node.screen.rules.getRowCount());
        for (int i = 0; i < node.screen.rules.getColumnCount(); i++) {
            assertNotNull(node.screen.rules.getColumnClass(i), "column " + i);
        }

        // 다시 저장하면 지난 규칙은 버립니다.
        node.screen.script = d -> {
            RuleNodeFields.support(d, 0, "2");
            RuleNodeFields.ok(d);
        };
        assertEquals(CHANGED, edit(node, graph));
        assertEquals(RuleNodeFields.PLAIN_MENU, RuleNodeFields.menu(node.CreatePopupMenu(null, graph)));
        assertDoesNotThrow(() -> assertEquals(0, node.Run(null, graph)));
        popup = node.CreatePopupMenu(null, graph);
        RuleNodeFields.showRule(popup);
        assertTrue(node.screen.rules.getRowCount() > 0);
    }

    @Test
    void theColumnBasedAssociationIsSaved(@TempDir Path tmp) {
        realServer(tmp);
        RuleNodeFields.extractAssociation(home);
        RuleNodeFields.AssoNode node = new RuleNodeFields.AssoNode();
        XMGraph graph = RuleNodeFields.graph(node, dir);
        node.screen.script = d -> {
            RuleNodeFields.chooseColumns(d, "TID", "Items");
            RuleNodeFields.support(d, 1, "50");
            RuleNodeFields.ok(d);
        };
        assertEquals(CHANGED, edit(node, graph), node.screen.inputErrors.toString());
        assertEquals("TID^Items", RuleNodeFields.get(node, "selAttributes"));
        assertEquals(50f, RuleNodeFields.get(node, "min_sup"));
        assertDoesNotThrow(() -> assertEquals(0, node.Run(null, graph)));
        assertEquals(List.of(), node.screen.notices);
    }

    @Test
    void openSaveAndCancelOnTheSequenceSample(@TempDir Path tmp) {
        realServer(tmp);
        RuleNodeFields.extractSequence(home);
        RuleNodeFields.SeqNode node = new RuleNodeFields.SeqNode();
        XMGraph graph = RuleNodeFields.graph(node, dir);
        cancelAndClose(node, graph, s -> node.screen.script = s);
        node.screen.script = RuleNodeDialogCancelTest::sequenceChooseAndOk;
        assertEquals(CHANGED, edit(node, graph), node.screen.inputErrors.toString());
        assertEquals("date", RuleNodeFields.get(node, "timeFld"));
        cancelAndClose(node, graph, s -> node.screen.script = s);
        assertDoesNotThrow(() -> assertEquals(0, node.Run(null, graph)));
        RuleNodeFields.showRule(node.CreatePopupMenu(null, graph));
        assertTrue(node.screen.rules.getRowCount() > 0);
        assertEquals(List.of(), node.screen.notices);
    }

    @Test
    void rejectedInputKeepsTheNodeAndTheFiles(@TempDir Path tmp) {
        realServer(tmp);
        RuleNodeFields.extractAssociation(home);
        RuleNodeFields.AssoNode node = new RuleNodeFields.AssoNode();
        XMGraph graph = RuleNodeFields.graph(node, dir);
        Map<String, Object> state = RuleNodeFields.state(node);
        Map<String, byte[]> files = files();

        // 숫자가 아닌 값, 고르지 않은 열, 빈 모델 이름은 입력 검사입니다.
        List<Consumer<Object>> inputs = List.of(
                d -> {
                    RuleNodeFields.chooseTransactions(d, "TID", "Items");
                    RuleNodeFields.support(d, 0, "many");
                    RuleNodeFields.ok(d);
                },
                // 열 단위의 기본값은 모두 체크이므로 모두 풉니다.
                d -> {
                    RuleNodeFields.chooseColumns(d);
                    RuleNodeFields.ok(d);
                },
                d -> {
                    RuleNodeFields.chooseTransactions(d, "TID", "Items");
                    RuleNodeFields.text(d, "jTextField1", "");
                    RuleNodeFields.ok(d);
                });
        for (Consumer<Object> input : inputs) {
            node.screen.inputErrors.clear();
            node.screen.script = input;
            assertEquals(NOCHANGE, edit(node, graph));
            assertEquals(1, node.screen.inputErrors.size(), node.screen.inputErrors.toString());
        }
        assertEquals(0, node.screen.disposals);
        // 서버가 거절하는 값: 모델 이름 ".."과 0건입니다.
        for (String[] rejected : new String[][] {{"..", "2"}, {"model01", "0"}}) {
            node.screen.serverFailures = 0;
            node.screen.script = d -> {
                RuleNodeFields.chooseTransactions(d, "TID", "Items");
                RuleNodeFields.text(d, "jTextField1", rejected[0]);
                RuleNodeFields.support(d, 0, rejected[1]);
                RuleNodeFields.ok(d);
            };
            assertEquals(NOCHANGE, edit(node, graph), rejected[0]);
            assertEquals(1, node.screen.serverFailures, rejected[0]);
        }
        assertEquals(0, node.screen.disposals);
        assertEquals(state, RuleNodeFields.state(node));
        assertSameFiles(files, files());
    }

    @Test
    void anOpenThatFailsShowsANoticeAndSendsNoSave(@TempDir Path tmp) throws IOException {
        fakeServer(FakeRuleServer.Outcome.BUSY);
        for (XMNode node : new XMNode[] {new RuleNodeFields.AssoNode(), new RuleNodeFields.SeqNode()}) {
            XMGraph graph = RuleNodeFields.graph(node, tmp);
            RuleNodeFields.Screen screen = node instanceof RuleNodeFields.AssoNode a
                    ? a.screen : ((RuleNodeFields.SeqNode) node).screen;
            screen.script = RuleNodeFields::ok;
            Map<String, Object> state = RuleNodeFields.state(node);
            assertEquals(NOCHANGE, edit(node, graph));
            assertEquals(List.of("Data was not prepared."), screen.notices);
            assertEquals(state, RuleNodeFields.state(node));
        }
        assertEquals(0, fake.count(ApiPaths.META_WRITE));
    }

    @Test
    void anUnconfiguredNodeMakesNoServerCall(@TempDir Path tmp) throws IOException {
        fakeServer(FakeRuleServer.Outcome.DONE);
        for (XMNode node : new XMNode[] {new RuleNodeFields.AssoNode(), new RuleNodeFields.SeqNode()}) {
            XMGraph graph = RuleNodeFields.graph(node, tmp);
            assertEquals(RuleNodeFields.PLAIN_MENU, RuleNodeFields.menu(node.CreatePopupMenu(null, graph)));
            assertDoesNotThrow(() -> assertEquals(1, node.Run(null, graph)));
        }
        assertEquals(List.of(), fake.paths);
    }

    @Test
    void aStatusQueryThatFailsAddsNoMenuItem(@TempDir Path tmp) throws IOException {
        fakeServer(FakeRuleServer.Outcome.BUSY);
        RuleNodeFields.AssoNode node = new RuleNodeFields.AssoNode();
        RuleNodeFields.configured(node, "_asso");
        XMGraph graph = RuleNodeFields.graph(node, tmp);
        // 지난번에 읽은 상태가 남아 있어도 보이지 않습니다.
        RuleNodeFields.set(node, "IsExistRule", "true");
        var popup = node.CreatePopupMenu(null, graph);
        assertEquals(RuleNodeFields.PLAIN_MENU, RuleNodeFields.menu(popup));
        assertEquals(5, popup.getComponentCount(), "four items and one separator");
    }

    // 실행 요청의 답이 늦거나 진행 값 조회가 실패해도 실행 스레드가 살아 있으면 진행 창을 닫지 않습니다.
    @Test
    void theProgressWindowStaysWhileTheRunThreadLives(@TempDir Path tmp) throws IOException {
        for (FakeRuleServer.Outcome outcome : new FakeRuleServer.Outcome[] {FakeRuleServer.Outcome.LATE,
                FakeRuleServer.Outcome.PB_FAILS}) {
            for (boolean sequence : new boolean[] {false, true}) {
                fakeServer(outcome);
                XMNode node = sequence ? new RuleNodeFields.SeqNode() : new RuleNodeFields.AssoNode();
                RuleNodeFields.Screen screen = node instanceof RuleNodeFields.AssoNode a
                        ? a.screen : ((RuleNodeFields.SeqNode) node).screen;
                RuleNodeFields.configured(node, sequence ? "_seq" : "_asso");
                XMGraph graph = RuleNodeFields.graph(node, tmp);
                long[] early = new long[1];
                FakeRuleServer server = fake;
                screen.whileShown = () -> {
                    try {
                        Thread.sleep(300);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    early[0] = screen.progress.disposed.getCount();
                    server.released = true;
                };
                String what = outcome + (sequence ? " sequence" : " association");
                assertDoesNotThrow(() -> assertEquals(0, node.Run(null, graph), what));
                assertEquals(1, early[0], what + ": closed while the run thread was alive");
            }
        }
    }
}
