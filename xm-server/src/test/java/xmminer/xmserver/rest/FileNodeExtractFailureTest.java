package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.OutputRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SessionResponse;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FileNodeDtos;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// 실제 추출 코드로 돌린 실행의 끝 상태입니다. 원본을 읽지 못하거나 결과 파일을 쓰지 못하면 FAILED이고, 예외 없이 끝난
// 추출은 행이 없거나 오류 행이 있어도 DONE입니다.
class FileNodeExtractFailureTest {

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private static final String SOURCE = "source.csv";

    private static int port;
    private String sessionId;
    private String handle;
    private FileNodeHome home;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN, TestLegacyFactory.class));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void openNode(@TempDir Path tmp) throws Exception {
        home = new FileNodeHome(tmp);
        TestLegacyFactory.reset();
        sessionId = read(post(ApiPaths.SESSIONS, null), 201, SessionResponse.class).id();
        handle = read(post(ApiPaths.handles(sessionId, ApiPaths.XNODEFILES), new NameRequest("prj")), 201,
                HandleResponse.class).handle();
    }

    @AfterEach
    void closeSession() throws Exception {
        RawHttp.delete(port, ApiPaths.session(sessionId));
        home.close();
    }

    private static RawHttp.Response post(String path, Object body) throws IOException {
        return body == null
                ? RawHttp.exchange(port,
                        RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null)
                : RawHttp.postJson(port, path, JSON.writeValueAsString(body));
    }

    private static <T> T read(RawHttp.Response r, int status, Class<T> type) {
        assertEquals(status, r.status(), r.body());
        return JSON.readValue(r.body(), type);
    }

    private String call(String method) {
        return ApiPaths.call(sessionId, ApiPaths.XNODEFILES, handle, method);
    }

    private static XMXNodeFileInfo info() {
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {"DIR0"}, SOURCE);
        info.hdrdata = new FilePath(new String[] {"DIR0"}, "");
        info.ignoreLinePointer = 0;
        info.columnNameLinePointer = 0;
        info.delimiter = ",";
        info.nullvalue = "";
        info.datePattern = "yyyy-MM-dd";
        info.numberOfColumns = 2;
        info.columnInfo = new ColumnInfoType[] {new ColumnInfoType("id", "INTEGER", true),
            new ColumnInfoType("name", "STRING", true)};
        info.enumList = new EnumerationType[0];
        return info;
    }

    private Path source(String text) throws IOException {
        return Files.writeString(home.files.resolve(SOURCE), text);
    }

    private void createMetafile() throws IOException {
        RawHttp.Response r = post(call(ApiPaths.CREATE_METAFILE), new OutputRequest(FileNodeDtos.toDto(info()), 1));
        assertEquals(204, r.status(), r.body());
    }

    private RunStatus run(XMXNodeFileInfo info) throws Exception {
        RunStatus s = read(post(call(ApiPaths.RUN), new OutputRequest(FileNodeDtos.toDto(info), 1)), 202,
                RunStatus.class);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = read(post(call(ApiPaths.RUN_STATUS), null), 200, RunStatus.class);
        }
        return s;
    }

    private static void assertFailed(RunStatus s) {
        assertEquals(RunStates.FAILED, s.state());
        assertEquals(RunStates.FAILED_RESULT, s.result());
    }

    private String rows() throws IOException {
        return Files.readAllLines(home.project("prj").resolve("meta/arc1.meta"), StandardCharsets.UTF_8).stream()
                .filter(line -> line.startsWith("[NUMBER_OF_ROWS]")).findFirst().orElseThrow();
    }

    @Test
    void sourceRemovedAfterTheConfigurationIsFailed() throws Exception {
        Path source = source("id,name\n1,a\n");
        createMetafile();
        Files.delete(source);

        assertFailed(run(info()));
    }

    // root로 돌려도 열 수 없도록 결과 파일 자리에 폴더를 둡니다.
    @ParameterizedTest
    @ValueSource(strings = {"data/arc1.data", "index/arc1.cidx", "index/arc1.ridx", "index/arc1.err",
        "index/arc1.nidx", "meta/arc1.meta"})
    void outputThatCannotBeWrittenIsFailed(String output) throws Exception {
        source("id,name\n1,a\n");
        Files.createDirectories(home.project("prj").resolve(output));

        assertFailed(run(info()));
    }

    @Test
    void unexpectedExceptionIsFailed() throws Exception {
        source("id,name\n1,a\n");
        XMXNodeFileInfo info = info();
        info.columnInfo = new ColumnInfoType[] {info.columnInfo[0]};

        assertFailed(run(info));
    }

    @Test
    void aRunAfterAFailureSucceeds() throws Exception {
        assertFailed(run(info()));
        source("id,name\n1,a\n2,b\n");

        assertEquals(RunStates.DONE, run(info()).state());
        assertEquals("[NUMBER_OF_ROWS]2", rows());
    }

    @Test
    void zeroRowsWithoutAnExceptionIsDone() throws Exception {
        source("id,name\n");

        RunStatus s = run(info());

        assertEquals(RunStates.DONE, s.state());
        assertEquals(0, s.result());
        assertEquals("[NUMBER_OF_ROWS]0", rows());
    }

    @Test
    void rejectedRowsAreStillDone() throws Exception {
        source("id,name\n1,a\nx,b\n3,c\n");

        RunStatus s = run(info());

        assertEquals(RunStates.DONE, s.state());
        assertEquals(0, s.result());
        assertEquals("[NUMBER_OF_ROWS]2", rows());
        List<String> errors = Files.readAllLines(home.project("prj").resolve("index/arc1.err"),
                StandardCharsets.UTF_8);
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).endsWith("x,b"), errors.get(0));
    }

    // 임시 메타의 행 수는 원본을 읽지 못하면 그대로 0입니다.
    @Test
    void temporaryRowCountOfAMissingSourceIsStillZero() throws Exception {
        createMetafile();

        assertEquals("[NUMBER_OF_ROWS]0", rows());
    }
}
