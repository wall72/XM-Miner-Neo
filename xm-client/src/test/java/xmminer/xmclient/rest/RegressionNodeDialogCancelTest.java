package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;

// SPEC-20261224-rest-mnode-regression AC-4 (REQ-10, REQ-11)
// 취소·창 닫기·입력 검사 실패·서버 실패에서는 y·x·절편이 그대로이고 "변경 없음"입니다.
// 설정을 바꾸면 지난 실행 상태를 버립니다. 설정하지 않은 새 노드의 팝업·스키마는 서버를 부르지 않습니다.
// 새 노드와 설정한 노드는 실제 내장 서버로 '열기 → 확인 → 스키마'와 '열기 → 취소 → 불변'을 확인합니다.
class RegressionNodeDialogCancelTest {

    private TestHome home;
    private FakeRegressionServer fake;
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

    private void realServer(Path tmp) {
        dir = tmp;
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(tmp);
        RegressionNodeFields.extract(home, tmp, RegressionNodeFields.CSV, RegressionNodeFields.TYPES);
    }

    private static int edit(RegressionNodeFields.Node node, XMGraph graph,
            Consumer<RegressionNodeFields.Dialog> script) {
        node.script = script;
        int[] result = new int[1];
        assertDoesNotThrow(() -> {
            result[0] = node.Edit(null, graph);
        });
        return result[0];
    }

    private Map<String, byte[]> files() {
        return NeuralNodeFields.snapshot(home.projectDir("prj"));
    }

    // y = 셋째 열, x = 첫째 열입니다.
    private static void chooseAndOk(RegressionNodeFields.Dialog d) {
        RegressionNodeFields.select(d, "X", "<NONE>", "Y", "<NONE>");
        RegressionNodeFields.ok(d);
    }

    @Test
    void aNewNodeIsSavedByOkAndItsSchemaIsWritten(@TempDir Path tmp) {
        realServer(tmp);
        RegressionNodeFields.Node node = new RegressionNodeFields.Node();
        XMGraph graph = RegressionNodeFields.graph(node, dir);
        assertEquals(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE,
                edit(node, graph, RegressionNodeDialogCancelTest::chooseAndOk));
        assertEquals(1, node.last.disposed);
        assertEquals("y", node.m_y);
        assertEquals(List.of("x"), List.of(node.m_x));
        assertEquals(List.of(), node.notices);
        assertDoesNotThrow(() -> assertEquals(0, node.SetSchema(graph)));
        assertTrue(files().containsKey("meta/arc2.meta"), "result meta");
    }

    @Test
    void cancelAndCloseKeepTheValues(@TempDir Path tmp) {
        realServer(tmp);
        RegressionNodeFields.Node node = new RegressionNodeFields.Node();
        XMGraph graph = RegressionNodeFields.graph(node, dir);
        Map<String, Object> fresh = RegressionNodeFields.state(node);
        Map<String, byte[]> files = files();
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, edit(node, graph, d -> {
            RegressionNodeFields.intercept(d, false);
            RegressionNodeFields.cancel(d);
        }));
        assertEquals(fresh, RegressionNodeFields.state(node));
        assertEquals(files.keySet(), files().keySet());

        edit(node, graph, RegressionNodeDialogCancelTest::chooseAndOk);
        Map<String, Object> configured = RegressionNodeFields.state(node);
        // 지난 확인 뒤에 X로 닫으면(처리기 없음) 변경 없음입니다.
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, edit(node, graph, d -> {
            RegressionNodeFields.select(d, "Y", "X", "X", "<NONE>");
            RegressionNodeFields.intercept(d, false);
        }));
        assertEquals(configured, RegressionNodeFields.state(node));
    }

    @Test
    void aRejectedInputKeepsTheValues(@TempDir Path tmp) {
        realServer(tmp);
        RegressionNodeFields.Node node = new RegressionNodeFields.Node();
        XMGraph graph = RegressionNodeFields.graph(node, dir);
        edit(node, graph, RegressionNodeDialogCancelTest::chooseAndOk);
        Map<String, Object> state = RegressionNodeFields.state(node);
        node.m_retRun = XMGraphElement.XMGESTAT_RUN_SUCCESS;
        Map<String, String[]> cases = Map.of(
                "Variable Y is not specified.", new String[] {"X", "X", "<NONE>", "<NONE>"},
                "Variables Xs are not specified.", new String[] {"Y", "<NONE>", "<NONE>", "<NONE>"});
        cases.forEach((message, choices) -> {
            assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, edit(node, graph, d -> {
                RegressionNodeFields.select(d, choices);
                RegressionNodeFields.intercept(d, false);
                RegressionNodeFields.ok(d);
            }), message);
            assertEquals(List.of(message), node.last.inputErrors);
            assertEquals(0, node.last.disposed, message);
            assertEquals(state, RegressionNodeFields.state(node), message);
            assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, node.m_retRun, message);
        });
    }

    @Test
    void aServerFailureAtOkKeepsTheValues(@TempDir Path tmp) {
        realServer(tmp);
        RegressionNodeFields.Node node = new RegressionNodeFields.Node();
        XMGraph graph = RegressionNodeFields.graph(node, dir);
        edit(node, graph, RegressionNodeDialogCancelTest::chooseAndOk);
        Map<String, Object> state = RegressionNodeFields.state(node);
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, edit(node, graph, d -> {
            RegressionNodeFields.select(d, "Y", "X", "<NONE>", "<NONE>");
            XmRemote.shutdown();
            RegressionNodeFields.ok(d);
        }));
        assertEquals(1, node.last.serverFailures);
        assertEquals(state, RegressionNodeFields.state(node));
    }

    @Test
    void aServerFailureAtOpenKeepsTheValues() throws IOException {
        fake = new FakeRegressionServer(FakeRegressionServer.Outcome.DONE);
        fake.start();
        RegressionNodeFields.Node node = new RegressionNodeFields.Node();
        XMGraph graph = RegressionNodeFields.graph(node, Path.of("/unused"));
        Map<String, Object> state = RegressionNodeFields.state(node);
        // 가짜 서버에는 표 경로가 없어 속성 창을 열 수 없습니다.
        assertEquals(XMGraphElement.XMGESTAT_EDIT_NOCHANGE, edit(node, graph, RegressionNodeFields::ok));
        assertEquals(List.of("Data was not prepared."), node.notices);
        assertEquals(state, RegressionNodeFields.state(node));
    }

    private static void markRun(RegressionNodeFields.Node node) {
        node.m_retRun = XMGraphElement.XMGESTAT_RUN_SUCCESS;
        node.SetStatRun(XMGraphElement.XMGESTAT_RUN_SUCCESS);
        node.m_b = new double[] {1, 2};
    }

    @Test
    void changingTheSettingsDropsTheLastRun(@TempDir Path tmp) {
        realServer(tmp);
        RegressionNodeFields.Node node = new RegressionNodeFields.Node();
        XMGraph graph = RegressionNodeFields.graph(node, dir);
        edit(node, graph, RegressionNodeDialogCancelTest::chooseAndOk);

        // 같은 설정으로 확인하면 지난 결과는 남습니다.
        markRun(node);
        assertEquals(XMGraphElement.XMGESTAT_EDIT_CRITICALCHANGE, edit(node, graph, RegressionNodeFields::ok));
        assertEquals(List.of(), node.last.inputErrors);
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, node.m_retRun);
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, node.GetStatRun());

        List<Consumer<RegressionNodeFields.Dialog>> changes = List.of(
                d -> RegressionNodeFields.select(d, "Y", "<NONE>", "X", "<NONE>"),
                d -> RegressionNodeFields.select(d, "Y", "X", "X", "<NONE>"),
                d -> RegressionNodeFields.intercept(d, false));
        for (int i = 0; i < changes.size(); i++) {
            markRun(node);
            Consumer<RegressionNodeFields.Dialog> change = changes.get(i);
            edit(node, graph, d -> {
                change.accept(d);
                RegressionNodeFields.ok(d);
            });
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, node.m_retRun, "change " + i);
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, node.GetStatRun(), "change " + i);
            assertNull(node.m_b, "change " + i);
        }
    }

    @Test
    void anUnconfiguredNodesPopupAndSchemaSendNothing() throws IOException {
        fake = new FakeRegressionServer(FakeRegressionServer.Outcome.DONE);
        fake.start();
        RegressionNodeFields.Node node = new RegressionNodeFields.Node();
        XMGraph graph = RegressionNodeFields.graph(node, Path.of("/unused"));
        assertDoesNotThrow(() -> node.CreatePopupMenu(null, graph));
        assertDoesNotThrow(() -> assertEquals(1, node.SetSchema(graph)));
        assertEquals(List.of(), fake.paths);
    }
}
