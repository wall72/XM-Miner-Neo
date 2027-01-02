package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.awt.event.ActionEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Vector;

import javax.swing.JFrame;
import javax.swing.JTable;
import javax.swing.JTextArea;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecalculate.XMDNodeCalculate;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecalculate.XMDialogDNodeCalculate;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumnselect.XMDialogDNodeColumnSelect;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDNodeDataQuery;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDNodeQueryTextParsing;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDialogDNodeDataQuery;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodedataquery.XMBDNodeDataQuery;

// SPEC-20261224-rest-dnode-query AC-4 (REQ-8, REQ-9)
// 서버가 실행에 실패하거나 닿지 않으면 계산·질의 노드 Run은 성공을 돌려주지 않고, 대화상자는 결과를 읽거나 메타를
// 저장하지 않고 실패를 알립니다. 진행 창은 headless에서 만들 수 없으므로 showProgress를 덮어써 실행 스레드 몫만 돌립니다.
// 필드 타입이 아직 레거시인 판에서도 같은 시나리오가 돌도록, 그때는 같은 프로세스 안 레거시 객체를 넣습니다.
class QueryNodeRunFailureTest {

    private static final Map<String, String> TYPES = Map.of("ID", "INTEGER", "age", "INTEGER");

    private FakeQueryNodeServer fake;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
    }

    static class Calculate extends XMDNodeCalculate {
        Calculate() {
            super(XMGraphElement.XMGESTAT_DNODE_PARTITIONING);
        }

        @Override
        protected void showProgress(JFrame frame) {
            new ThreadRun().run();
        }
    }

    static class DataQuery extends XMDNodeDataQuery {
        DataQuery() {
            super(XMGraphElement.XMGESTAT_DNODE_PARTITIONING);
        }

        @Override
        protected void showProgress(JFrame frame) {
            new ThreadRun().run();
        }
    }

    static class CalculateDialog extends XMDialogDNodeCalculate {
        int failures;
        int disposed;

        CalculateDialog() {
            super(null, null, false, null, null, (XMDialogDNodeColumnSelect) null);
        }

        @Override
        protected void showRunFailure() {
            failures++;
        }

        @Override
        public void dispose() {
            disposed++;
        }
    }

    static class DataQueryDialog extends XMDialogDNodeDataQuery {
        int failures;
        int disposed;
        List<String> questions;

        DataQueryDialog() {
            super(null, null, false, null, null);
        }

        @Override
        protected boolean confirm(String message, String title) {
            questions.add(title);
            // 실행 확인만 "예"입니다. 열 속성 생성은 "아니오"입니다.
            return !title.equals(xmminer.xmclient.XMText.get("dnode.query.profileTitle"));
        }

        @Override
        protected void showRunFailure() {
            failures++;
        }

        @Override
        public void dispose() {
            disposed++;
        }
    }

    private static void prepare(TestHome home) {
        assertTrue(home.extract("prj", "cosmetic.csv", TYPES) > 0);
    }

    // 노드의 서버 객체 필드에 프록시를, 필드가 레거시 타입이면 준비한 레거시 객체를 넣습니다.
    private static Object calculateServer() {
        if (QueryNodeFields.type(XMDNodeCalculate.class, "m_sDNodeCalculate") == RemoteDNodeCalculate.class) {
            return new RemoteDNodeCalculate();
        }
        XMBDNodeCalculate legacy = new XMBDNodeCalculate();
        legacy.setFileStatus("prj", "arc1");
        legacy.setCalColumnList(new String[] {"age"});
        legacy.setCalColumnType(new String[] {"INTEGER"});
        legacy.setCalOptionList("age",new int[] {1, 0, 0, 0, 0});
        return legacy;
    }

    private static Object dataQueryServer() {
        if (QueryNodeFields.type(XMDNodeDataQuery.class, "m_sDNodeDataQuery") == RemoteDNodeDataQuery.class) {
            return new RemoteDNodeDataQuery();
        }
        XMBDNodeDataQuery legacy = new XMBDNodeDataQuery();
        assertEquals(0, legacy.setFileStatus("prj", "arc1", "arc2"));
        legacy.setQueryArray(new String[0], new int[0], new String[0], new String[0]);
        legacy.setTransStatus(1);
        return legacy;
    }

    private static Calculate calculate(Object server) {
        Calculate node = new Calculate();
        set(node, XMDNodeCalculate.class, "m_sDNodeCalculate", server);
        return node;
    }

    private static DataQuery dataQuery(Object server) {
        DataQuery node = new DataQuery();
        set(node, XMDNodeDataQuery.class, "m_sDNodeDataQuery", server);
        return node;
    }

    private void startFake(FakeQueryNodeServer.Outcome outcome) throws IOException {
        fake = new FakeQueryNodeServer(outcome);
        fake.start();
    }

    private static int run(XMGraphElement node) {
        return assertDoesNotThrow(() -> ((xmminer.xmclient.xmgraph.XMNode) node).Run(null, null));
    }

    private static void assertNotSuccess(int result) {
        assertTrue(result == XMGraphElement.XMGESTAT_RUN_NORUN || result == XMGraphElement.XMGESTAT_RUN_ERROR,
                "node Run returned " + result);
    }

    @Test
    void calculateIsNotSuccessWhenTheServerIsUnreachable(@TempDir Path dir) {
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            assertNotSuccess(run(calculate(calculateServer())));
        }
    }

    @Test
    void dataQueryIsNotSuccessWhenTheServerIsUnreachable(@TempDir Path dir) {
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            assertNotSuccess(run(dataQuery(dataQueryServer())));
        }
    }

    // 질의 노드는 설정 창이 부르는 실행(graph가 null)만 "실행 안 함"입니다. 그래프에서 부른 실행의 실패는 실행 오류이고
    // DataQueryGraphRunTest가 봅니다.
    private void assertNorun(Path dir, FakeQueryNodeServer.Outcome outcome) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            startFake(outcome);
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(calculate(calculateServer())), "calculate");
            assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(dataQuery(dataQueryServer())), "data query");
            assertEquals(2, fake.count(ApiPaths.RUN));
        }
    }

    @Test
    void nodesAreNorunWhenTheRemoteRunFails(@TempDir Path dir) throws IOException {
        assertNorun(dir, FakeQueryNodeServer.Outcome.FAILED);
    }

    @Test
    void nodesAreNorunWhenARunIsAlreadyActive(@TempDir Path dir) throws IOException {
        assertNorun(dir, FakeQueryNodeServer.Outcome.ACTIVE);
    }

    @Test
    void successfulRemoteRunIsStillSuccess(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            startFake(FakeQueryNodeServer.Outcome.DONE);
            assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(calculate(calculateServer())));
            assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(dataQuery(dataQueryServer())));
            assertEquals(2, fake.count(ApiPaths.RUN));
        }
    }

    private static CalculateDialog calculateDialog() {
        Object server = calculateServer();
        CalculateDialog d = QueryNodeFields.withoutConstructor(CalculateDialog.class);
        Class<?> owner = XMDialogDNodeCalculate.class;
        set(d, owner, "sc", server);
        set(d, owner, "cc", calculate(server));
        Hashtable<String, boolean[]> columns = new Hashtable<>();
        columns.put("age", new boolean[] {true, false, false, false, false});
        set(d, owner, "column_h", columns);
        Hashtable<String, String> types = new Hashtable<>();
        types.put("age", "INTEGER");
        set(d, owner, "type_h", types);
        set(d, owner, "set_property_h", new Hashtable<>());
        set(d, owner, "cal_option_list", new int[5]);
        XMDialogDNodeColumnSelect parent = QueryNodeFields.withoutConstructor(XMDialogDNodeColumnSelect.class);
        set(parent, XMDialogDNodeColumnSelect.class, "column_v", new Vector<>());
        set(d, owner, "dcs", parent);
        return d;
    }

    private void assertCalculateDialogKeepsTheMeta(Path dir, FakeQueryNodeServer.Outcome outcome) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            startFake(outcome);
            CalculateDialog d = calculateDialog();
            assertDoesNotThrow(() -> QueryNodeFields.invoke(d, XMDialogDNodeCalculate.class,
                    "jButton1_actionPerformed", ActionEvent.class));
            assertEquals(1, d.failures, "failure notice");
            assertEquals(1, fake.count(ApiPaths.RUN));
            assertEquals(0, fake.count(ApiPaths.RESULT_VALUE), "result reads");
            assertEquals(0, fake.count(ApiPaths.CLOSE), "meta saves");
            assertEquals(0, d.disposed, "the dialog stays for a retry or a cancel");
        }
    }

    @Test
    void calculateDialogKeepsTheMetaWhenTheRunFails(@TempDir Path dir) throws IOException {
        assertCalculateDialogKeepsTheMeta(dir, FakeQueryNodeServer.Outcome.FAILED);
    }

    @Test
    void calculateDialogKeepsTheMetaWhenARunIsAlreadyActive(@TempDir Path dir) throws IOException {
        assertCalculateDialogKeepsTheMeta(dir, FakeQueryNodeServer.Outcome.ACTIVE);
    }

    @Test
    void calculateDialogStillSavesAfterASuccessfulRun(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            startFake(FakeQueryNodeServer.Outcome.DONE);
            CalculateDialog d = calculateDialog();
            assertDoesNotThrow(() -> QueryNodeFields.invoke(d, XMDialogDNodeCalculate.class,
                    "jButton1_actionPerformed", ActionEvent.class));
            assertEquals(0, d.failures);
            assertEquals(1, fake.count(ApiPaths.RESULT_VALUE));
            assertEquals(1, fake.count(ApiPaths.CLOSE));
            assertEquals(1, d.disposed);
        }
    }

    // D-4: 대화상자는 배열 하나를 고쳐 쓰지만 서버에는 열마다 고른 값이 갑니다.
    @Test
    void calculateDialogSendsEachColumnItsOwnOptions(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            startFake(FakeQueryNodeServer.Outcome.DONE);
            CalculateDialog d = calculateDialog();
            Hashtable<String, boolean[]> columns = new Hashtable<>();
            columns.put("age", new boolean[] {true, false, true, false, false});
            columns.put("job", new boolean[] {false, false, false, true, true});
            set(d, XMDialogDNodeCalculate.class, "column_h", columns);
            Hashtable<String, String> types = new Hashtable<>();
            types.put("age", "INTEGER");
            types.put("job", "STRING");
            set(d, XMDialogDNodeCalculate.class, "type_h", types);
            assertDoesNotThrow(() -> QueryNodeFields.invoke(d, XMDialogDNodeCalculate.class,
                    "jButton1_actionPerformed", ActionEvent.class));
            Map<String, List<Integer>> sent = new java.util.HashMap<>();
            for (String body : fake.optionBodies) {
                xmminer.xmapi.CalOptionRequest r = tools.jackson.databind.json.JsonMapper.builder().build()
                        .readValue(body, xmminer.xmapi.CalOptionRequest.class);
                sent.put(r.column(), java.util.Arrays.stream(r.option()).boxed().toList());
            }
            assertEquals(2, fake.optionBodies.size());
            assertEquals(Map.of("age", List.of(1, 0, 1, 0, 0), "job",List.of(0, 0, 0, 1, 1)), sent);
        }
    }

    private static DataQueryDialog dataQueryDialog() {
        Object server = dataQueryServer();
        DataQueryDialog d = QueryNodeFields.withoutConstructor(DataQueryDialog.class);
        d.questions = new ArrayList<>();
        Class<?> owner = XMDialogDNodeDataQuery.class;
        set(d, owner, "sdq", server);
        set(d, owner, "cdq", dataQuery(server));
        set(d, owner, "column_list", new String[] {"c"});
        set(d, owner, "jTable1", new JTable());
        set(d, owner, "jTextArea1", new JTextArea());
        XMDNodeQueryTextParsing parsing = new XMDNodeQueryTextParsing();
        parsing.setInitStatus(1);
        set(d, owner, "qtp", parsing);
        // 조건을 넣지 않고 누른 것과 같습니다. 레거시 객체에는 이미 빈 조건을 넣었습니다.
        set(d, owner, "query_flag", true);
        return d;
    }

    private void assertDataQueryDialogKeepsTheMeta(Path dir, String button, FakeQueryNodeServer.Outcome outcome)
            throws IOException {
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            startFake(outcome);
            DataQueryDialog d = dataQueryDialog();
            assertDoesNotThrow(
                    () -> QueryNodeFields.invoke(d, XMDialogDNodeDataQuery.class, button, ActionEvent.class));
            assertEquals(1, d.failures, "failure notice");
            assertEquals(1, fake.count(ApiPaths.RUN));
            assertEquals(0, fake.count(ApiPaths.SAVE_META_DATA), "meta saves");
            assertEquals(0, fake.count(ApiPaths.NEW_ROW_SET));
            assertEquals(1, d.questions.size(), "no column property question");
            // 그 뒤 확인을 눌러도 실패한 실행의 메타를 저장하지 않습니다.
            assertDoesNotThrow(() -> QueryNodeFields.invoke(d, XMDialogDNodeDataQuery.class,
                    "button_ok_actionPerformed", ActionEvent.class));
            assertEquals(0, fake.count(ApiPaths.CLOSE), "meta saves on OK");
            assertEquals(1, d.disposed);
        }
    }

    @Test
    void deleteKeepsTheMetaWhenTheRunFails(@TempDir Path dir) throws IOException {
        assertDataQueryDialogKeepsTheMeta(dir, "jButton4_actionPerformed", FakeQueryNodeServer.Outcome.FAILED);
    }

    @Test
    void saveKeepsTheMetaWhenTheRunFails(@TempDir Path dir) throws IOException {
        assertDataQueryDialogKeepsTheMeta(dir, "jButton3_actionPerformed", FakeQueryNodeServer.Outcome.FAILED);
    }

    @Test
    void saveKeepsTheMetaWhenARunIsAlreadyActive(@TempDir Path dir) throws IOException {
        assertDataQueryDialogKeepsTheMeta(dir, "jButton3_actionPerformed", FakeQueryNodeServer.Outcome.ACTIVE);
    }

    @Test
    void dataQueryDialogStillSavesAfterASuccessfulRun(@TempDir Path dir) throws IOException {
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            startFake(FakeQueryNodeServer.Outcome.DONE);
            DataQueryDialog d = dataQueryDialog();
            assertDoesNotThrow(() -> QueryNodeFields.invoke(d, XMDialogDNodeDataQuery.class,
                    "jButton3_actionPerformed", ActionEvent.class));
            assertEquals(0, d.failures);
            assertEquals(1, fake.count(ApiPaths.SAVE_META_DATA));
            assertEquals(2, d.questions.size());
            assertDoesNotThrow(() -> QueryNodeFields.invoke(d, XMDialogDNodeDataQuery.class,
                    "button_ok_actionPerformed", ActionEvent.class));
            assertEquals(1, fake.count(ApiPaths.CLOSE));
        }
    }
}
