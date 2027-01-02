package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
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
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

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
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute.XMBDNodeColumnCompute;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumnselect.XMBDNodeColumnSelect;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;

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

    // 설정하고 실행할 입력과 출력 arc의 번호입니다. 다른 노드의 출력을 입력으로 쓰는 테스트만 바꿉니다.
    private int from = 1;
    private int to = 2;

    // arc1(입력 V노드) -> Data Query -> arc2(출력 V노드)
    private int run(Node node) {
        XMGraph graph = new XMGraph();
        graph.m_file = home.projectDir("prj").resolve("prj.xmf").toFile();
        XMVNode in = add(graph, new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL), from);
        add(graph, node, 9);
        XMVNode out = add(graph, new XMVNode(XMGraphElement.XMGESTAT_VNODE_NORMAL), to);
        connect(graph, in, node);
        connect(graph, node, out);
        return assertDoesNotThrow(() -> node.Run(null, graph));
    }

    // Edit처럼 노드와 프록시를 나눠 갖는 설정 창을 엽니다.
    private Dialog open(Node node) throws Exception {
        node.project_name = "prj";
        node.previous_index = from;
        node.next_index = to;
        assertDoesNotThrow(() -> QueryNodeFields.invoke(node, XMDNodeDataQuery.class, "SetCORBA"));
        Dialog d = QueryNodeFields.withoutConstructor(Dialog.class);
        Class<?> owner = XMDialogDNodeDataQuery.class;
        Field server = XMDNodeDataQuery.class.getDeclaredField("m_sDNodeDataQuery");
        server.setAccessible(true);
        set(d, owner, "sdq", server.get(node));
        set(d, owner, "cdq", node);
        set(d, owner, "project_name", "prj");
        set(d, owner, "previous_arc", "arc" + from);
        set(d, owner, "next_arc", "arc" + to);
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

    private List<String> output() {
        CXMMetaDataReader reader = new CXMMetaDataReader();
        reader.setFileStatus("prj", "arc" + to);
        String[] columns = reader.getProfiles("COLUMN_LIST");
        int n = Integer.parseInt(reader.getProfile("NUMBER_OF_ROWS"));
        reader.close();
        CXMTableQuerier q = new CXMTableQuerier();
        q.setFileStatus("prj", "arc" + to, null, columns);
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

    private Path file(String name) {
        return home.projectDir("prj").resolve(name);
    }

    // 파일의 뒤쪽 절반을 잘라 읽는 도중에 실패하게 합니다.
    private static void cut(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        Files.write(file, Arrays.copyOf(bytes, bytes.length / 2));
    }

    private void blockWithAFolder(String name) throws IOException {
        Files.deleteIfExists(file(name));
        Files.createFile(Files.createDirectory(file(name)).resolve("keep"));
    }

    private static void readOnly(Path path) {
        assertTrue(path.toFile().setWritable(false));
        // root는 쓰기 금지를 무시합니다. 같은 실패를 폴더로 막는 경우가 대신 확인합니다.
        assumeFalse(Files.isWritable(path));
    }

    private enum Broken {
        OUTPUT_INDEX_IS_A_FOLDER, OUTPUT_INDEX_CANNOT_BE_WRITTEN, INDEX_FOLDER_IS_READ_ONLY,
        DATA_MISSING, DATA_CUT, ROW_OFFSETS_MISSING, ROW_OFFSETS_CUT, COLUMN_LENGTHS_MISSING, COLUMN_LENGTHS_CUT,
        ROW_INDEX_MISSING, ROW_INDEX_CUT
    }

    private void breakFile(Broken broken) throws IOException {
        switch (broken) {
            case OUTPUT_INDEX_IS_A_FOLDER -> blockWithAFolder("index/arc2.nidx");
            case OUTPUT_INDEX_CANNOT_BE_WRITTEN -> blockWithAFolder("index/arc2.nidx.tmp");
            case INDEX_FOLDER_IS_READ_ONLY -> readOnly(file("index"));
            case DATA_MISSING -> Files.delete(file("data/arc1.data"));
            case DATA_CUT -> cut(file("data/arc1.data"));
            case ROW_OFFSETS_MISSING -> Files.delete(file("index/arc1.ridx"));
            case ROW_OFFSETS_CUT -> cut(file("index/arc1.ridx"));
            case COLUMN_LENGTHS_MISSING -> Files.delete(file("index/arc1.cidx"));
            case COLUMN_LENGTHS_CUT -> cut(file("index/arc1.cidx"));
            case ROW_INDEX_MISSING -> Files.delete(file("index/arc1.nidx"));
            case ROW_INDEX_CUT -> cut(file("index/arc1.nidx"));
        }
    }

    @AfterEach
    void allowWriting() {
        for (String folder : new String[] {"index", "meta"}) {
            file(folder).toFile().setWritable(true);
        }
    }

    // 입력을 읽지 못했거나 출력 색인을 쓰지 못했습니다. 이전 출력은 그대로 읽힙니다.
    @ParameterizedTest
    @EnumSource(Broken.class)
    void aRunThatCannotReadOrWriteIsAnErrorAndKeepsTheOutput(Broken broken) throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        extract("1,70", "2,20", "3,30", "4,80");
        breakFile(broken);
        Map<String, String> before = project();

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(reopened(node)));

        assertEquals(List.of(), node.warnings);
        assertEquals(before, project());
    }

    @Test
    void theDialogTellsThatTheInputCannotBeRead() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        Dialog d = open(node);
        condition(d, AGE, "15");
        Files.delete(file("data/arc1.data"));
        Map<String, String> before = project();

        press(d, SAVE);

        assertEquals(1, d.failures);
        assertEquals(before, project());
    }

    // 빈 칸만 있는 행은 읽기 실패가 아닙니다. 조건에 맞지 않는 행으로 봅니다.
    @ParameterizedTest
    @ValueSource(strings = {SAVE, DELETE})
    void rowsWithoutValuesAreNotAReadFailure(String button) throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(button);

        extract("1,10", ",", "3,60");

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals(button.equals(SAVE) ? List.of("1,10") : List.of(",", "3,60"), output());
    }

    // 첫 Data Query의 출력이 0행이면 다음 Data Query의 입력이 0행입니다.
    @Test
    void anInputWithoutRowsGivesAnOutputWithoutRows() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node first = configured(SAVE);
        from = 2;
        to = 3;
        Node second = configured(SAVE);
        assertEquals(List.of("1,10", "2,50"), output());
        extract("1,70", "2,80");
        from = 1;
        to = 2;
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(first)));
        assertEquals("0", meta("arc2", "NUMBER_OF_ROWS"));
        from = 2;
        to = 3;

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(second)));

        assertEquals("0", meta("arc3", "NUMBER_OF_ROWS"));
        assertEquals("arc3", meta("arc3", "ROW_INDEX"));
        assertEquals(0, Files.size(file("index/arc3.nidx")));
        assertEquals(List.of(), output());
    }

    private static void columnSelect(String... columns) {
        XMBDNodeColumnSelect select = new XMBDNodeColumnSelect();
        assertEquals(0, select.setFileStatus("prj", "arc1", "arc2"));
        select.setNewColumnList(columns);
        select.close();
    }

    @Test
    void theInputCanBeTheOutputOfSampling() throws Exception {
        extract("1,10", "2,20", "3,30", "4,40");
        for (String job : new String[] {"edit", "run"}) {
            XMBDNodeSampling sampling = new XMBDNodeSampling();
            assertEquals(0, sampling.setFileStatus("prj", "arc1", "arc2", job));
            if (job.equals("edit")) {
                sampling.setSamplingNumber(3);
                sampling.setSelectedIndex(0);
                sampling.setCheckBoxValue(0);
                sampling.close();
            } else {
                sampling.GetPBMin();
                sampling.GetPBMax();
                assertEquals(0, sampling.Run());
            }
        }
        List<String> sample = output();
        assertEquals(3, sample.size());
        from = 2;
        to = 3;
        Node node = configured(SAVE);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals(sample, output());
    }

    // 컬럼 선택의 출력은 원본 데이터 파일을 함께 쓰므로 COLUMN_INDEX가 1부터가 아닙니다.
    @Test
    void theInputCanBeTheOutputOfColumnSelect() throws Exception {
        extract("x,id,age", TYPES, "a,1,10", "b,2,50", "c,3,60");
        columnSelect("id", "age");
        from = 2;
        to = 3;
        Node node = configured(SAVE);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals(List.of("1,10", "2,50"), output());
    }

    // 원본을 다시 추출하고 가운데 노드는 다시 실행하지 않았습니다. 행 번호의 자릿수가 지금 데이터와 달라도 읽습니다.
    @Test
    void theInputCanPointToDataThatHasGrownSince() throws Exception {
        extract("1,10", "2,50", "3,60");
        columnSelect("id", "age");
        from = 2;
        to = 3;
        Node node = configured(SAVE);
        extract(IntStream.rangeClosed(1, 200).mapToObj(i -> i + "," + (56 - i)).toArray(String[]::new));

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals(List.of("2,54", "3,53"), output());
    }

    @Test
    void theInputCanBeTheOutputOfColumnCompute() throws Exception {
        extract("1,10", "2,50", "3,60");
        XMBDNodeColumnCompute edit = new XMBDNodeColumnCompute();
        assertEquals(0, edit.setFileStatus("prj", "arc1", "arc2", "edit"));
        assertEquals(0, edit.saveSettings("twice", "age*2"));
        XMBDNodeColumnCompute compute = new XMBDNodeColumnCompute();
        assertEquals(0, compute.setFileStatus("prj", "arc1", "arc2", "run"));
        compute.InitializeRunning();
        assertEquals(0, compute.Run());
        from = 2;
        to = 3;
        Node node = configured(DELETE);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals(List.of("3,60,120.0"), output());
    }

    private static final String[] TABLE_FILES = {"data/%s.data", "index/%s.ridx", "index/%s.cidx", "index/%s.nidx",
        "meta/%s.meta"};

    private void copyTable(String from, String to) throws IOException {
        for (String name : TABLE_FILES) {
            Files.copy(file(name.formatted(from)), file(name.formatted(to)), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void addToTheInputMeta(String lines) throws IOException {
        Files.writeString(file("meta/arc1.meta"), lines, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
    }

    // 예전 판의 Column Compute가 계산한 컬럼은 NEW_* 키가 가리키는 다른 파일에 있습니다.
    private void addComputedColumns() throws IOException {
        copyTable("arc1", "new_arc1");
        addToTheInputMeta("[NEW_COLUMN_LIST]a^b\n[NEW_COLUMN_INDEX]2^1\n[NEW_DATA_FILE]new_arc1\n"
                + "[NEW_ROW_INDEX]new_arc1\n[NUMBER_OF_NEW_COLUMNS]2\n[a]INTEGER\n[b]INTEGER\n");
    }

    // 입력 메타에서 key의 값을 바꿉니다. value가 null이면 키를 지웁니다.
    private void setInputMeta(String key, String value) throws IOException {
        List<String> lines = new ArrayList<>(Files.readAllLines(file("meta/arc1.meta")));
        lines.removeIf(line -> line.startsWith("[" + key + "]"));
        if (value != null) {
            lines.add("[" + key + "]" + value);
        }
        Files.write(file("meta/arc1.meta"), lines);
    }

    // 예전 판에서 계산한 컬럼만 고른 Column Select의 출력에는 DATA_FILE과 ROW_INDEX가 없습니다.
    @Test
    void theInputCanHaveOnlyTheComputedColumnsOfAnOldVersion() throws Exception {
        extract("1,10", "2,50", "3,60");
        addComputedColumns();
        for (String key : new String[] {"COLUMN_LIST", "DATA_FILE", "ROW_INDEX", "COLUMN_INDEX",
            "NUMBER_OF_COLUMNS"}) {
            setInputMeta(key, null);
        }
        Node node = new Node();
        Dialog d = open(node);
        condition(d, ID, "55");
        press(d, SAVE);
        press(d, OK);
        assertEquals(0, d.failures);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));

        assertEquals("new_arc2", meta("arc2", "NEW_ROW_INDEX"));
        assertEquals("2", meta("arc2", "NUMBER_OF_ROWS"));
        assertEquals(2, Files.size(file("index/new_arc2.nidx")));
    }

    private enum Escape {
        PARENT, LINK
    }

    // 메타는 프로젝트 폴더와 함께 받은 것이라 믿을 수 없습니다. 이름으로 프로젝트 폴더 밖의 파일을 열지 않습니다.
    @ParameterizedTest
    @CsvSource({"ROW_INDEX,PARENT", "ROW_INDEX,LINK", "DATA_FILE,PARENT", "DATA_FILE,LINK", "NEW_ROW_INDEX,PARENT",
        "NEW_ROW_INDEX,LINK", "NEW_DATA_FILE,PARENT", "NEW_DATA_FILE,LINK"})
    void aNameThatLeavesTheFolderIsAnErrorAndKeepsTheOutput(String key, Escape escape) throws Exception {
        extract("1,10", "2,50", "3,60");
        addComputedColumns();
        Node node = configured(SAVE);
        setInputMeta(key, outside(escape));
        Map<String, String> before = project();

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(reopened(node)));

        assertEquals(List.of(), node.warnings);
        assertEquals(before, project());
    }

    // 입력의 표를 폴더 밖에도 두고, 그것을 가리키는 이름을 돌려줍니다.
    private String outside(Escape escape) throws IOException {
        for (String name : TABLE_FILES) {
            Path copy = file(name.formatted("../x")).normalize();
            Files.copy(file(name.formatted("arc1")), copy);
            if (escape == Escape.LINK) {
                Files.createSymbolicLink(file(name.formatted("link")), copy);
            }
        }
        return escape == Escape.LINK ? "link" : "../x";
    }

    // NEW_COLUMN_LIST가 없으면 NEW_ROW_INDEX는 이 입력의 것이 아닙니다.
    @Test
    void aNewRowIndexWithoutNewColumnsIsNotOpened() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        addToTheInputMeta("[NEW_ROW_INDEX]" + outside(Escape.PARENT) + "\n");

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));

        assertEquals(List.of("1,10", "2,50"), output());
        assertTrue(Files.notExists(file("index/new_arc2.nidx")));
    }

    // 출력이나 임시 파일의 자리에 링크가 있으면 링크를 바꾸고, 링크가 가리키는 파일에는 쓰지 않습니다.
    @ParameterizedTest
    @ValueSource(strings = {"index/arc2.nidx", "index/arc2.nidx.tmp", "meta/arc2.meta", "meta/arc2.tmp.meta"})
    void linksInThePlaceOfTheOutputAreNotWrittenThrough(String name) throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        Path target = file("keep");
        Files.copy(file("meta/arc2.meta"), target);
        byte[] kept = Files.readAllBytes(target);
        Files.deleteIfExists(file(name));
        Files.createSymbolicLink(file(name), target);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));

        assertArrayEquals(kept, Files.readAllBytes(target));
        assertFalse(Files.isSymbolicLink(file(name)));
        assertEquals(List.of("1,10", "2,50"), output());
    }

    @Test
    void theInputCanHaveTheComputedColumnsOfAnOldVersion() throws Exception {
        extract("1,10", "2,50", "3,60");
        addComputedColumns();
        Node node = configured(DELETE);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));
        assertEquals("new_arc2", meta("arc2", "NEW_ROW_INDEX"));
        assertEquals(List.of("3,60,60,3"), output());

        Files.delete(file("data/new_arc1.data"));
        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(reopened(node)));
    }

    // 입력 메타의 쓰기 금지가 출력 메타로 옮겨 가지 않고, 그래프 실행은 입력 메타를 쓰지 않습니다.
    @Test
    void aReadOnlyInputMetaDoesNotSpoilTheOutputMeta() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        extract("1,70", "2,20", "3,30", "4,80");
        String input = project().get("meta/arc1.meta");
        assertTrue(file("meta/arc1.meta").toFile().setWritable(false));

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));

        assertEquals(input, project().get("meta/arc1.meta"));
        assertEquals("2", meta("arc2", "NUMBER_OF_ROWS"));
        assertEquals("arc2", meta("arc2", "ROW_INDEX"));
        assertEquals(List.of("2,20", "3,30"), output());
        assertTrue(Files.getPosixFilePermissions(file("meta/arc2.meta")).contains(PosixFilePermission.OWNER_WRITE));
    }

    // 출력 메타는 입력 메타의 키를 순서까지 그대로 두고, 이 노드가 맡는 키만 바꿉니다.
    @Test
    void theOutputMetaKeepsEveryOtherFieldOfTheInput() throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        List<String> expected = new ArrayList<>(Files.readAllLines(file("meta/arc1.meta")));
        expected.removeIf(line -> line.startsWith("[NEXT_NODE]"));
        expected.replaceAll(line -> line.startsWith("[NUMBER_OF_ROWS]") ? "[NUMBER_OF_ROWS]2"
                : line.startsWith("[ROW_INDEX]") ? "[ROW_INDEX]arc2" : line);
        expected.removeIf(line -> line.startsWith("[PREVIOUS_NODE]"));

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, run(reopened(node)));

        List<String> actual = new ArrayList<>(Files.readAllLines(file("meta/arc2.meta")));
        assertTrue(actual.remove("[PREVIOUS_NODE]XMDNodeDataQuery"));
        assertEquals(expected, actual);
    }

    private enum BrokenMeta {
        TEMPORARY_FILE_CANNOT_BE_WRITTEN, FOLDER_IS_READ_ONLY
    }

    @ParameterizedTest
    @EnumSource(BrokenMeta.class)
    void aMetaThatCannotBeWrittenIsAnErrorAndKeepsTheFormerMeta(BrokenMeta broken) throws Exception {
        extract("1,10", "2,50", "3,60");
        Node node = configured(SAVE);
        extract("1,70", "2,20", "3,30", "4,80", "5,40");
        if (broken == BrokenMeta.FOLDER_IS_READ_ONLY) {
            readOnly(file("meta"));
        } else {
            blockWithAFolder("meta/arc2.tmp.meta");
        }
        Map<String, String> before = project();

        assertEquals(XMGraphElement.XMGESTAT_RUN_ERROR, run(reopened(node)));

        Map<String, String> after = project();
        for (String name : new String[] {"meta/arc1.meta", "meta/arc2.meta"}) {
            assertEquals(before.get(name), after.get(name));
        }
        assertEquals(before.keySet(), after.keySet());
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
