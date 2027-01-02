package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static xmminer.xmclient.rest.QueryNodeFields.set;

import java.awt.event.ActionEvent;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import xmminer.xmapi.ApiPaths;
import xmminer.xmclient.ProjectStreams;
import xmminer.xmclient.XMAppHome;
import xmminer.xmclient.XMText;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.XMNode;
import xmminer.xmclient.xmgraph.XMSArc;
import xmminer.xmclient.xmgraph.XMVNode;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDNodeDataQuery;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDNodeQueryTextParsing;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodedataquery.XMDialogDNodeDataQuery;
import xmminer.xmlib.xmtable.CXMMetaDataReader;
import xmminer.xmlib.xmtable.CXMTableQuerier;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;

// 그래프에서 돌린 Data Query는 설정 창에서 마지막으로 저장·삭제한 조건을 지금 입력에 다시 적용합니다. 프로젝트를 다시
// 열었거나 입력을 다시 추출했어도 같습니다. 설정이 없거나 입력 컬럼이 바뀌었으면 아무것도 쓰지 않고 실행 오류입니다.
class DataQueryGraphRunTest {

    private static final Map<String, String> TYPES = Map.of("id", "INTEGER", "age", "INTEGER");
    private static final int ID = 0;
    private static final int AGE = 1;

    private Path files;
    private TestHome home;
    private FakeQueryNodeServer fake;

    private enum Progress {
        FINISH, STOP, CLOSE
    }

    // 진행 창 없이 실행 스레드의 일만 돌리고, 안내는 창 대신 적어 둡니다.
    static class Node extends XMDNodeDataQuery {
        final List<String> warnings = new ArrayList<>();
        Progress progress = Progress.FINISH;

        Node() {
            super(XMGraphElement.XMGESTAT_DNODE_DATAQUERY);
        }

        @Override
        protected void showProgress(JFrame frame) {
            if (progress == Progress.CLOSE) {
                return;
            }
            new ThreadRun().run();
            if (progress == Progress.STOP) {
                StopRunning();
            }
        }

        protected void showWarning(JFrame frame, String message, String title) {
            warnings.add(message);
        }
    }

    static class Dialog extends XMDialogDNodeDataQuery {
        boolean refuse;
        int failures;

        Dialog() {
            super(null, null, false, null, null);
        }

        @Override
        protected boolean confirm(String message, String title) {
            return !refuse && !title.equals(XMText.get("dnode.query.profileTitle"));
        }

        @Override
        protected void showRunFailure() {
            failures++;
        }

        @Override
        public void dispose() {
        }
    }

    @BeforeEach
    void start(@TempDir Path dir) {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(dir);
        files = dir.resolve(XMAppHome.FILES_DIR);
    }

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
        home.close();
    }

    private void extract(String header, Map<String, String> types, String... rows) throws IOException {
        Files.writeString(files.resolve("query.csv"), header + "\n" + String.join("\n", rows) + "\n");
        assertEquals(rows.length, home.extract("prj", "query.csv", types));
    }

    private void extract(String... rows) throws IOException {
        extract("id,age", TYPES, rows);
    }

    private static <T extends XMNode> T add(XMGraph graph, T node, int id) {
        set(node, XMGraphElement.class, "m_uniqueId", id);
        graph.AddNode(node);
        return node;
    }

    private static void connect(XMGraph graph, XMNode from, XMNode to) {
        XMSArc arc = new XMSArc(XMGraphElement.XMGESTAT_SARC_NORMAL);
        Class<?> type = XMSArc.class.getSuperclass();
        set(arc, type, "m_fromNode", from);
        set(arc, type, "m_toNode", to);
        graph.AddArc(arc);
    }

    // arc1(입력 V노드) -> Data Query -> arc2(출력 V노드)
    private int run(Node node) {
        XMGraph graph = new XMGraph();
        graph.m_file = home.projectDir("prj").resolve("prj.xmf").toFile();
        XMVNode in = add(graph, new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL), 1);
        add(graph, node, 3);
        XMVNode out = add(graph, new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL), 2);
        connect(graph, in, node);
        connect(graph, node, out);
        return assertDoesNotThrow(() -> node.Run(null, graph));
    }

    // Edit처럼 노드와 프록시를 나눠 갖는 설정 창을 엽니다.
    private Dialog open(Node node) throws Exception {
        node.project_name = "prj";
        node.previous_index = 1;
        node.next_index = 2;
        assertDoesNotThrow(() -> QueryNodeFields.invoke(node, XMDNodeDataQuery.class, "SetCORBA"));
        Dialog d = QueryNodeFields.withoutConstructor(Dialog.class);
        Class<?> owner = XMDialogDNodeDataQuery.class;
        Field server = XMDNodeDataQuery.class.getDeclaredField("m_sDNodeDataQuery");
        server.setAccessible(true);
        set(d, owner, "sdq", server.get(node));
        set(d, owner, "cdq", node);
        set(d, owner, "project_name", "prj");
        set(d, owner, "previous_arc", "arc1");
        set(d, owner, "next_arc", "arc2");
        set(d, owner, "jTable1", new JTable());
        set(d, owner, "jComboBox1", new JComboBox<>());
        set(d, owner, "jTextArea1", new JTextArea());
        for (int i = 6; i <= 10; i++) {
            set(d, owner, "jTextField" + i, new JTextField());
        }
        assertDoesNotThrow(() -> QueryNodeFields.invoke(d, owner, "openServer"));
        return d;
    }

    private static Object field(Object target, Class<?> owner, String name) throws Exception {
        Field f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    // column < value 조건을 넣습니다.
    private static void condition(Dialog d, int column, String value) throws Exception {
        XMDNodeQueryTextParsing parsing =
                (XMDNodeQueryTextParsing) field(d, XMDialogDNodeDataQuery.class, "qtp");
        parsing.setSelectedColumnStatus(column == ID ? "id" : "age", column);
        ((JTextField) field(d, XMDialogDNodeDataQuery.class, "jTextField8")).setText(value);
        press(d, "jTextField8_actionPerformed");
    }

    private static void press(Dialog d, String handler) {
        assertDoesNotThrow(
                () -> QueryNodeFields.invoke(d, XMDialogDNodeDataQuery.class, handler, ActionEvent.class));
    }

    private static final String QUERY = "jButton2_actionPerformed";
    private static final String SAVE = "jButton3_actionPerformed";
    private static final String DELETE = "jButton4_actionPerformed";
    private static final String OK = "button_ok_actionPerformed";
    private static final String CANCEL = "button_cancel_actionPerformed";

    // age < 55인 행을 저장(또는 삭제)한 노드입니다.
    private Node configured(String button) throws Exception {
        Node node = new Node();
        Dialog d = open(node);
        condition(d, AGE, "55");
        press(d, button);
        press(d, OK);
        assertEquals(0, d.failures);
        return node;
    }

    private static void copyFields(Object from, Object to) throws IllegalAccessException {
        for (Class<?> c = XMDNodeDataQuery.class; c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers())) {
                    f.setAccessible(true);
                    f.set(to, f.get(from));
                }
            }
        }
    }

    private static Node headless(XMDNodeDataQuery restored) throws Exception {
        Node node = new Node();
        copyFields(restored, node);
        return node;
    }

    // 제품 노드로 저장했다가 프로젝트 파일의 클래스 필터를 거쳐 다시 읽습니다.
    private static Node reopened(Node node) throws Exception {
        XMDNodeDataQuery saved = new XMDNodeDataQuery(XMGraphElement.XMGESTAT_DNODE_DATAQUERY);
        copyFields(node, saved);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
            out.writeObject(saved);
        }
        try (ObjectInputStream in = project(new ByteArrayInputStream(bytes.toByteArray()))) {
            return headless((XMDNodeDataQuery) in.readObject());
        }
    }

    private static ObjectInputStream project(InputStream in) throws Exception {
        Method m = ProjectStreams.class.getDeclaredMethod("project", InputStream.class);
        m.setAccessible(true);
        return (ObjectInputStream) m.invoke(null, in);
    }

    private static String meta(String arc, String key) {
        CXMMetaDataReader reader = new CXMMetaDataReader();
        reader.setFileStatus("prj", arc);
        try {
            return reader.getProfile(key);
        } finally {
            reader.close();
        }
    }

    private static List<String> output() {
        CXMMetaDataReader reader = new CXMMetaDataReader();
        reader.setFileStatus("prj", "arc2");
        String[] columns = reader.getProfiles("COLUMN_LIST");
        int n = Integer.parseInt(reader.getProfile("NUMBER_OF_ROWS"));
        reader.close();
        CXMTableQuerier q = new CXMTableQuerier();
        q.setFileStatus("prj", "arc2", null, columns);
        List<String> rows = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            rows.add(String.join(",", q.getStringArrayInColArray(i)));
        }
        q.close();
        return rows;
    }

    private Map<String, String> project() throws IOException {
        Path root = home.projectDir("prj");
        Map<String, String> all = new TreeMap<>();
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                all.put(root.relativize(p).toString(),
                        new String(Files.readAllBytes(p), StandardCharsets.ISO_8859_1));
            }
        }
        return all;
    }

    private void assertRefused(Node node, String notice) throws IOException {
        Map<String, String> before = project();

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));

        assertEquals(List.of(XMText.get(notice)), node.warnings);
        assertEquals(before, project());
    }

    private static final String NOT_CONFIGURED = "dnode.query.notConfigured";
    private static final String INPUT_CHANGED = "dnode.query.inputChanged";

    @Test
    void savedQueryRunsInAReopenedProjectOnTheNewInput() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        assertEquals(List.of("1,10", "2,50"), output());

        extract("1,70", "2,20", "3,30", "4,80", "5,40");

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals(List.of("2,20", "3,30", "5,40"), output());
        assertEquals("3", meta("arc2", "NUMBER_OF_ROWS"));
        assertEquals("arc2", meta("arc2", "ROW_INDEX"));
    }

    @Test
    void deletedQueryRunsInAReopenedProjectOnTheNewInput() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(DELETE);
        assertEquals(List.of("3,60"), output());

        extract("1,70", "2,20", "3,30", "4,80", "5,40");

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals(List.of("1,70", "4,80"), output());
        assertEquals("2", meta("arc2", "NUMBER_OF_ROWS"));
    }

    // 같은 세션의 핸들은 설정할 때의 행 수를 들고 있습니다.
    @Test
    void theSameSessionUsesTheRowsExtractedAfterTheConfiguration() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);

        extract("1,70", "2,20", "3,30", "4,80", "5,40");

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node));
        assertEquals(List.of("2,20", "3,30", "5,40"), output());
    }

    @Test
    void queryFollowedByOkNeverDeletes() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = new Node();
        Dialog d = open(node);
        condition(d, AGE, "55");
        press(d, QUERY);
        press(d, OK);

        assertRefused(node, NOT_CONFIGURED);
        assertEquals(List.of("1,10", "2,50", "3,60"), output());
    }

    // 확인만 누르면 서버는 출력 메타를 입력 그대로로 되돌립니다. 다음 실행은 마지막으로 저장한 조건을 다시 적용합니다.
    @Test
    void okWithoutSavingKeepsTheLastSavedQuery() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        Dialog d = open(node);
        condition(d, ID, "2");
        press(d, QUERY);
        press(d, OK);
        assertEquals("arc1", meta("arc2", "ROW_INDEX"));

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals(List.of("1,10", "2,50"), output());
        assertEquals("arc2", meta("arc2", "ROW_INDEX"));
    }

    // 저장을 누른 때 서버의 메타와 색인이 이미 바뀌었으므로, 그 뒤의 취소는 조건을 되돌리지 않습니다.
    @Test
    void cancelAfterSavingKeepsTheNewQuery() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(DELETE);
        Dialog d = open(node);
        condition(d, ID, "2");
        press(d, SAVE);
        press(d, CANCEL);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(node));
        assertEquals(List.of("1,10"), output());
    }

    // 조회한 뒤의 저장은 조건을 다시 보내지 않습니다. 이때 새로 입력한 조건이 아니라 서버가 쓴 조건을 기록합니다.
    @Test
    void theRecordedQueryIsTheOneTheServerUsed() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = new Node();
        Dialog d = open(node);
        condition(d, AGE, "55");
        press(d, QUERY);
        ((XMDNodeQueryTextParsing) field(d, XMDialogDNodeDataQuery.class, "qtp")).setSelectedColumnStatus("id", ID);
        ((JTextField) field(d, XMDialogDNodeDataQuery.class, "jTextField9")).setText("1");
        press(d, "jTextField9_actionPerformed");
        press(d, SAVE);
        press(d, OK);
        List<String> saved = output();
        assertEquals(List.of("1,10", "2,50"), saved);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals(saved, output());
    }

    @Test
    void answeringNoRecordsNothing() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = new Node();
        Dialog d = open(node);
        d.refuse = true;
        condition(d, AGE, "55");
        press(d, DELETE);
        press(d, CANCEL);

        assertRefused(node, NOT_CONFIGURED);
    }

    @Test
    void changedColumnNamesAreRefused() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);

        extract("age,id", TYPES, "10,1", "50,2");

        assertRefused(reopened(node), INPUT_CHANGED);
    }

    @Test
    void changedColumnTypesAreRefused() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);

        extract("id,age", Map.of("id", "INTEGER"), "1,10", "2,50");

        assertRefused(reopened(node), INPUT_CHANGED);
    }

    // 조건을 기록하지 않던 판이 저장한 노드입니다.
    @Test
    void aNodeOfAnOldProjectIsRefusedWithANotice() throws Exception {
        extract("1,10", "2,50", "3,60");
        XMGraph graph;
        try (InputStream file = XMText.class.getResourceAsStream("saved-by-c11d.xmf")) {
            assertNotNull(file);
            try (ObjectInputStream in = project(file)) {
                graph = (XMGraph) in.readObject();
            }
        }

        assertRefused(headless((XMDNodeDataQuery) graph.GetUniqueNode(6)), NOT_CONFIGURED);
    }

    @Test
    void theRunKeepsTheStatisticsOfTheOutput() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        XMBDNodeCalculate calculate = new XMBDNodeCalculate();
        calculate.setFileStatus("prj", "arc2");
        calculate.setCalColumnList(new String[] {"age"});
        calculate.setCalColumnType(new String[] {"INTEGER"});
        calculate.setCalOptionList("age", new int[] {1, 1, 1, 1, 1});
        calculate.GetPBMin();
        calculate.GetPBMax();
        assertEquals(0, calculate.Run());
        calculate.close();
        assertEquals("arc2_filtering", meta("arc2", "FILTERING_FILE"));
        String column = meta("arc2", "age");
        String statistics = project().get("meta/arc2_filtering.meta");

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));

        assertEquals("arc2_filtering", meta("arc2", "FILTERING_FILE"));
        assertEquals(column, meta("arc2", "age"));
        assertEquals(statistics, project().get("meta/arc2_filtering.meta"));
    }

    @Test
    void theRunMakesTheOutputMetaWhenItIsMissing() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        Files.delete(home.projectDir("prj").resolve("meta/arc2.meta"));

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));

        assertEquals(List.of("1,10", "2,50"), output());
    }

    // 이름과 형식이 같아도 데이터 파일 안의 컬럼 위치나 구분자는 바뀔 수 있습니다. 출력은 지금 입력의 것을 씁니다.
    @Test
    void theRunTakesTheLayoutOfTheInputAsItIsNow() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        Path input = home.projectDir("prj").resolve("meta/arc1.meta");
        Files.writeString(input, Files.readString(input, StandardCharsets.UTF_8) + "[LAYOUT]changed\n",
                StandardCharsets.UTF_8);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));

        assertEquals("changed", meta("arc2", "LAYOUT"));
    }

    @Test
    void missingInputIsAnErrorWithoutANotice() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        Files.delete(home.projectDir("prj").resolve("meta/arc1.meta"));

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));
        assertEquals(List.of(), node.warnings);
    }

    @Test
    void unreachableServerIsAnErrorWithoutANotice() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        XmRemote.shutdown();

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));
        assertEquals(List.of(), node.warnings);
    }

    // 중지하거나 진행 창을 먼저 닫으면 실행 안 함이고 출력 메타는 그대로입니다.
    @ParameterizedTest
    @EnumSource(value = Progress.class, names = {"STOP", "CLOSE"})
    void aStoppedRunIsNorunAndKeepsTheMeta(Progress progress) throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        extract("1,10");
        String before = project().get("meta/arc2.meta");
        node.progress = progress;

        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, run(node));

        assertEquals(before, project().get("meta/arc2.meta"));
        assertEquals(List.of(), node.warnings);
    }

    // 앞 실행의 창을 닫아 그 실행이 아직 돌고 있으면, 새 설정으로 앞 실행의 결과를 저장하지 않게 오류로 끝냅니다.
    @Test
    void aRunWhileTheFormerRunIsAliveIsAnError() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        Map<String, String> before = project();
        Thread former = new Thread(() -> {
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException e) {
                // 테스트가 끝냅니다.
            }
        });
        former.start();
        try {
            set(node, XMDNodeDataQuery.class, "m_threadRun", former);
            assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));
        } finally {
            former.interrupt();
        }
        assertEquals(before, project());
    }

    private void startFake(FakeQueryNodeServer.Outcome outcome) throws IOException {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
        fake = new FakeQueryNodeServer(outcome);
        fake.start();
    }

    // CLOSE_FAILS는 실행은 끝나고 메타 저장만 실패하는 서버입니다.
    @ParameterizedTest
    @EnumSource(value = FakeQueryNodeServer.Outcome.class, names = {"FAILED", "ACTIVE", "BUSY", "CLOSE_FAILS"})
    void aFailedRunIsAnErrorWithoutANotice(FakeQueryNodeServer.Outcome outcome) throws Exception {
        startFake(FakeQueryNodeServer.Outcome.DONE);
        Node node = new Node();
        Dialog d = open(node);
        press(d, SAVE);
        press(d, OK);
        startFake(outcome);

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(node));

        assertEquals(List.of(), node.warnings);
        assertEquals(outcome == FakeQueryNodeServer.Outcome.CLOSE_FAILS ? 1 : 0, fake.count("save-run-meta-data"));
        assertEquals(0, fake.count(ApiPaths.SAVE_META_DATA));
    }

    @Test
    void theNoticesTellWhatToDoInBothLanguages() {
        try {
            for (int language = 0; language < 2; language++) {
                XMText.setLanguage(language);
                for (String key : List.of(NOT_CONFIGURED, INPUT_CHANGED)) {
                    String text = XMText.get(key);
                    for (String word : List.of("popup.properties", "dnode.query.save", "dnode.query.delete")) {
                        assertTrue(text.contains(XMText.get(word)), text + " / " + XMText.get(word));
                    }
                }
            }
        } finally {
            XMText.setLanguage(0);
        }
    }
}
