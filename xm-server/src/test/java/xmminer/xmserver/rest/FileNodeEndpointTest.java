package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.DirectoryEntryDto;
import xmminer.xmapi.DirectoryListValue;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.ErrorResponse;
import xmminer.xmapi.FileLinesRequest;
import xmminer.xmapi.FilePathDto;
import xmminer.xmapi.FileRowsRequest;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.HeaderFileRequest;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.OutputRequest;
import xmminer.xmapi.ParseRequest;
import xmminer.xmapi.SessionResponse;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.XNodeFileInfoDto;
import xmminer.xmapi.XNodeFileInfoValue;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.ColumnInfoType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.EnumerationType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FileNodeDtos;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// SPEC-20261224-rest-file-xnode AC-1 (REQ-1, REQ-2, REQ-3, REQ-4), AC-2 (REQ-5)
// 프로젝트 이름과 FilePath는 레거시를 부르기 전에 검사하고, 거절하면 400이며 레거시 생성·호출과 새 파일이 없습니다.
// 레거시 FaultDataException은 예외 메시지 대신 409 COLUMNS_NOT_SET·PREVIEW_NOT_STARTED입니다.
class FileNodeEndpointTest {

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private static int port;
    private String sessionId;
    private FileNodeHome home;
    private RecordingXNodeFile recorder;

    @TempDir
    Path tmp;

    @TempDir
    Path outside;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN, TestLegacyFactory.class));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void openSession() throws Exception {
        home = new FileNodeHome(tmp);
        home.copySample("cosmetic.csv");
        Files.writeString(outside.resolve("secret.csv"), "s,t\n1,2\n");
        TestLegacyFactory.reset();
        recorder = new RecordingXNodeFile();
        TestLegacyFactory.xNodeFiles = () -> recorder;
        RawHttp.Response r = RawHttp.exchange(port,
                RawHttp.head("POST", ApiPaths.SESSIONS, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        assertEquals(201, r.status(), r.body());
        sessionId = JSON.readValue(r.body(), SessionResponse.class).id();
    }

    @AfterEach
    void closeSession() throws Exception {
        RawHttp.delete(port, ApiPaths.session(sessionId));
        TestLegacyFactory.reset();
        home.close();
    }

    private static RawHttp.Response post(String path, Object body) throws IOException {
        if (body == null) {
            return RawHttp.exchange(port,
                    RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null);
        }
        return RawHttp.postJson(port, path, JSON.writeValueAsString(body));
    }

    private String open(String project) throws IOException {
        RawHttp.Response r = post(ApiPaths.handles(sessionId, ApiPaths.XNODEFILES), new NameRequest(project));
        assertEquals(201, r.status(), r.body());
        HandleResponse h = JSON.readValue(r.body(), HandleResponse.class);
        assertNotNull(h.handle());
        return h.handle();
    }

    private String call(String handle, String method) {
        return ApiPaths.call(sessionId, ApiPaths.XNODEFILES, handle, method);
    }

    // 클라이언트 XMXNodeFile.init과 같은 기본값에 원본 파일만 정한 info입니다.
    static XMXNodeFileInfo info(FilePath src) {
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        String[] s = {""};
        info.srcdata = src;
        info.ignoreLinePointer = -1;
        info.columnNameLinePointer = -1;
        info.hdrdata = new FilePath(s, "");
        info.delimiter = ",";
        info.nullvalue = "";
        info.datePattern = "yyyy-MM-dd";
        info.numberOfColumns = -1;
        info.columnInfo = new ColumnInfoType[] {new ColumnInfoType("", "STRING", false)};
        info.enumList = new EnumerationType[] {new EnumerationType("", s)};
        return info;
    }

    static FilePath cosmetic() {
        return new FilePath(new String[] {"DIR0"}, "cosmetic.csv");
    }

    private static FilePathDto dto(String[] path, String filename) {
        return new FilePathDto(path, filename);
    }

    private static XNodeFileInfoDto infoDto(FilePathDto src) {
        return FileNodeDtos.toDto(info(FileNodeDtos.fromDto(src)));
    }

    private void assertError(RawHttp.Response r, int status, String code, String label) {
        assertEquals(status, r.status(), label + " " + r.body());
        assertEquals(code, r.error().code(), label);
    }

    @Test
    void invalidProjectNamesAre400AndCreateNothing() throws Exception {
        Files.createSymbolicLink(home.user.resolve("evil"), outside);
        Files.createSymbolicLink(home.user.resolve("broken"), tmp.resolve("missing"));
        List<Path> before = FileNodeHome.tree(tmp);
        for (String name : new String[] {"..", ".", "a/b", "a\\b", "", "\u0000", "a\u0000b", "C:x", null, "evil",
                "broken"}) {
            String label = String.valueOf(name).replace('\u0000', '0');
            RawHttp.Response r = post(ApiPaths.handles(sessionId, ApiPaths.XNODEFILES), new NameRequest(name));
            assertError(r, 400, ErrorCodes.INVALID_PATH, label);
        }
        assertEquals(0, TestLegacyFactory.CREATED.get(), "legacy objects created for rejected names");
        assertEquals(before, FileNodeHome.tree(tmp), "files created under the temporary app home");
        assertEquals(List.of(outside, outside.resolve("secret.csv")), FileNodeHome.tree(outside), "files outside");

        // 열린 핸들의 setProjectInfo도 같습니다.
        String h = open("prj");
        assertEquals(1, recorder.count("setProjectInfo"));
        List<Path> opened = FileNodeHome.tree(tmp);
        for (String name : new String[] {"..", "a/b", "", null, "evil"}) {
            assertError(post(call(h, ApiPaths.PROJECT_INFO), new NameRequest(name)), 400, ErrorCodes.INVALID_PATH,
                    String.valueOf(name));
        }
        assertEquals(1, recorder.count("setProjectInfo"), "setProjectInfo calls for rejected names");
        assertEquals(opened, FileNodeHome.tree(tmp));
        assertEquals(204, post(call(h, ApiPaths.PROJECT_INFO), new NameRequest("prj2")).status());
        assertEquals(2, recorder.count("setProjectInfo"));
        assertTrue(Files.isDirectory(home.project("prj2").resolve("meta")), "project folder of setProjectInfo");
    }

    @Test
    void unreadableEnvironmentIs400AndCreatesNoProjectFolder() throws Exception {
        Files.delete(home.environment());
        assertError(post(ApiPaths.handles(sessionId, ApiPaths.XNODEFILES), new NameRequest("prj")), 400,
                ErrorCodes.INVALID_PATH, "no environment.properties");
        assertEquals(0, TestLegacyFactory.CREATED.get());
        assertFalse(Files.exists(home.project("prj")), "project folder");
    }

    @Test
    void openCreatesTheProjectFolderUnderDir1() throws Exception {
        open("prj");
        assertEquals(1, TestLegacyFactory.CREATED.get());
        for (String sub : new String[] {"meta", "data", "index"}) {
            assertTrue(Files.isDirectory(home.project("prj").resolve(sub)), sub);
        }
    }

    private List<FilePathDto> badPaths() throws IOException {
        Files.createSymbolicLink(home.files.resolve("evil"), outside);
        Files.createSymbolicLink(home.files.resolve("out.csv"), outside.resolve("secret.csv"));
        Files.createSymbolicLink(home.files.resolve("broken"), tmp.resolve("missing"));
        List<FilePathDto> bad = new ArrayList<>();
        bad.add(null);
        bad.add(dto(null, "cosmetic.csv"));
        bad.add(dto(new String[] {"DIR9"}, "cosmetic.csv"));
        for (String name : new String[] {"..", "a/b", "a\\b", "", "\u0000", "C:x"}) {
            bad.add(dto(new String[] {"DIR0"}, name));
            bad.add(dto(new String[] {"DIR0", name}, "cosmetic.csv"));
        }
        bad.add(dto(new String[] {"DIR0", "evil"}, "secret.csv"));
        bad.add(dto(new String[] {"DIR0"}, "out.csv"));
        bad.add(dto(new String[] {"DIR0"}, "broken"));
        return bad;
    }

    @Test
    void invalidFilePathsAre400AndCallNoLegacyMethod() throws Exception {
        String h = open("prj");
        List<FilePathDto> bad = badPaths();
        List<Path> before = FileNodeHome.tree(tmp);
        for (FilePathDto f : bad) {
            String label = JSON.writeValueAsString(f);
            XNodeFileInfoDto withSource = f == null ? null : infoDto(f);
            List<RawHttp.Response> responses = List.of(
                    post(call(h, ApiPaths.LINES), new FileLinesRequest(f, 10)),
                    post(call(h, ApiPaths.ROWS), new FileRowsRequest(infoDto(dto(new String[] {"DIR0"},
                            "cosmetic.csv")), f, 10)),
                    post(call(h, ApiPaths.PARSE_HEADER_FILE), new HeaderFileRequest(null, f)),
                    post(call(h, ApiPaths.READ_HEADER_FILE), new HeaderFileRequest(null, f)),
                    post(call(h, ApiPaths.PARSE), new ParseRequest(withSource, ",", 0, 0)),
                    post(call(h, ApiPaths.CREATE_METAFILE), new OutputRequest(withSource, 1)),
                    post(call(h, ApiPaths.RUN), new OutputRequest(withSource, 1)));
            for (RawHttp.Response r : responses) {
                assertError(r, 400, ErrorCodes.INVALID_FILE_PATH, label);
            }
        }
        assertEquals(0, recorder.fileCalls(), "legacy calls for rejected paths " + recorder.calls);
        assertEquals(before, FileNodeHome.tree(tmp), "files created under the temporary app home");
        assertEquals(List.of(outside, outside.resolve("secret.csv")), FileNodeHome.tree(outside), "files outside");
    }

    // 없는 파일이나 폴더의 줄 미리보기는 500이 아니라 400 INVALID_FILE_PATH이고 레거시를 부르지 않습니다.
    @Test
    void linesOfAMissingFileOrAFolderIs400AndCallsNoLegacyMethod() throws Exception {
        String h = open("prj");
        Files.createDirectory(home.files.resolve("folder"));
        for (String name : new String[] {"missing.csv", "folder"}) {
            RawHttp.Response r = post(call(h, ApiPaths.LINES),
                    new FileLinesRequest(dto(new String[] {"DIR0"}, name), 10));
            assertError(r, 400, ErrorCodes.INVALID_FILE_PATH, name);
            assertFalse(r.body().contains(name), r.body());
        }
        assertEquals(0, recorder.fileCalls(), "legacy calls " + recorder.calls);
    }

    // 읽기 권한이 없는 파일의 줄 미리보기도 500이 아니라 400 INVALID_FILE_PATH이고 레거시를 부르지 않습니다.
    @Test
    void linesOfAnUnreadableFileIs400AndCallsNoLegacyMethod() throws Exception {
        String h = open("prj");
        Path file = Files.writeString(home.files.resolve("locked.csv"), "a,b\n");
        Files.setPosixFilePermissions(file, Set.of());
        assumeFalse(Files.isReadable(file), "running as a user who can read anything");

        RawHttp.Response r = post(call(h, ApiPaths.LINES),
                new FileLinesRequest(dto(new String[] {"DIR0"}, "locked.csv"), 10));

        assertError(r, 400, ErrorCodes.INVALID_FILE_PATH, "lines");
        assertFalse(r.body().contains("locked.csv"), r.body());
        assertEquals(0, recorder.fileCalls(), "legacy calls " + recorder.calls);
    }

    // 미리보기 뒤에 파일이 지워지거나 읽을 수 없게 되면 다음·이전 줄은 400 INVALID_FILE_PATH입니다.
    @Test
    void nextAndPreviousLinesOfADeletedFileAre400() throws Exception {
        assertNextAndPreviousRejected(Files::delete);
    }

    @Test
    void nextAndPreviousLinesOfAnUnreadableFileAre400() throws Exception {
        assertNextAndPreviousRejected(file -> {
            Files.setPosixFilePermissions(file, Set.of());
            assumeFalse(Files.isReadable(file), "running as a user who can read anything");
        });
    }

    private interface FileChange {
        void apply(Path file) throws IOException;
    }

    private void assertNextAndPreviousRejected(FileChange change) throws Exception {
        String h = open("prj");
        Path file = Files.writeString(home.files.resolve("gone.csv"), "a,b\n1,2\n");
        assertEquals(200, post(call(h, ApiPaths.LINES),
                new FileLinesRequest(dto(new String[] {"DIR0"}, "gone.csv"), 1)).status());
        change.apply(file);

        for (String method : new String[] {ApiPaths.NEXT_LINES, ApiPaths.PREVIOUS_LINES}) {
            RawHttp.Response r = post(call(h, method), null);
            assertError(r, 400, ErrorCodes.INVALID_FILE_PATH, method);
            assertFalse(r.body().contains("gone.csv"), r.body());
        }
        assertEquals(0, recorder.count("getDefaultNextLines"));
        assertEquals(0, recorder.count("getDefaultPreviousLines"));
    }

    @Test
    void countsOutsideOneToTenThousandAre400BadRequest()throws Exception {
        String h = open("prj");
        FilePathDto src = FileNodeDtos.toDto(cosmetic());
        XNodeFileInfoDto info = infoDto(src);
        for (int n : new int[] {0, 10001, -1}) {
            assertError(post(call(h, ApiPaths.LINES), new FileLinesRequest(src, n)), 400, ErrorCodes.BAD_REQUEST,
                    "lines " + n);
            assertError(post(call(h, ApiPaths.ROWS), new FileRowsRequest(info, src, n)), 400, ErrorCodes.BAD_REQUEST,
                    "rows " + n);
        }
        assertEquals(0, recorder.fileCalls(), "legacy calls for rejected counts " + recorder.calls);

        assertEquals(200, post(call(h, ApiPaths.LINES), new FileLinesRequest(src, 1)).status());
        assertEquals(200, post(call(h, ApiPaths.LINES), new FileLinesRequest(src, 10000)).status());
        RawHttp.Response parsed = post(call(h, ApiPaths.PARSE), new ParseRequest(info, ",", 0, 0));
        assertEquals(200, parsed.status(), parsed.body());
        XNodeFileInfoDto columns = JSON.readValue(parsed.body(), XNodeFileInfoValue.class).value();
        assertEquals(200, post(call(h, ApiPaths.ROWS), new FileRowsRequest(columns, src, 1)).status());
        RawHttp.Response all = post(call(h, ApiPaths.ROWS), new FileRowsRequest(columns, src, 10000));
        assertEquals(200, all.status());
        assertEquals(10000, JSON.readValue(all.body(), StringTableValue.class).value().length);
    }

    private List<RawHttp.Response> infoCalls(String h, XNodeFileInfoDto info) throws IOException {
        FilePathDto src = FileNodeDtos.toDto(cosmetic());
        return List.of(post(call(h, ApiPaths.ROWS), new FileRowsRequest(info, src, 1)),
                post(call(h, ApiPaths.PARSE), new ParseRequest(info, ",", -1, -1)),
                post(call(h, ApiPaths.CREATE_METAFILE), new OutputRequest(info, 1)),
                post(call(h, ApiPaths.RUN), new OutputRequest(info, 1)));
    }

    // 감사 N1(API4, D-10): info의 열 수가 10000을 넘으면 레거시 선할당(CXMDataFileReader.readRows의
    // new String[행][열], ExtractRunner의 new int[열][2]) 전에 400 BAD_REQUEST입니다. 1보다 작은 값은 레거시가
    // 409 COLUMNS_NOT_SET으로 답합니다(AC-2). 수정 전 코드가 멈추지 않게 싼 값을 앞에 둡니다.
    @Test
    void columnCountsAboveTenThousandAre400AndCallNoLegacyMethod() throws Exception {
        String h = open("prj");
        for (int n : new int[] {FilePathPolicy.MAX_COUNT + 1, Integer.MAX_VALUE - 2, Integer.MAX_VALUE}) {
            XMXNodeFileInfo wide = info(cosmetic());
            wide.numberOfColumns = n;
            for (RawHttp.Response r : infoCalls(h, FileNodeDtos.toDto(wide))) {
                assertError(r, 400, ErrorCodes.BAD_REQUEST, "numberOfColumns " + n);
            }
        }
        assertEquals(0, recorder.fileCalls(), "legacy calls for rejected column counts " + recorder.calls);

        XMXNodeFileInfo edge = info(cosmetic());
        edge.numberOfColumns = FilePathPolicy.MAX_COUNT;
        RawHttp.Response r = post(call(h, ApiPaths.ROWS),
                new FileRowsRequest(FileNodeDtos.toDto(edge), FileNodeDtos.toDto(cosmetic()), 1));
        assertEquals(200, r.status(), r.body());
        assertEquals(FilePathPolicy.MAX_COUNT, JSON.readValue(r.body(), StringTableValue.class).value()[0].length);
    }

    // 감사 N1(API4, D-10): 머리 줄·건너뛸 줄 포인터는 -1(없음, 클라이언트 XMXNodeFile.init의 기본값)부터
    // MAX_COUNT줄 미리보기의 마지막 줄 번호(MAX_COUNT - 1)까지입니다. 클라이언트 HeaderSelectPanel은 미리보기 표에서 고른 줄
    // 번호만 넣습니다. 밖이면 레거시 readRows(포인터 + 1) 선할당과 for (i <= 포인터) 반복 전에 400 BAD_REQUEST입니다.
    @Test
    void linePointersOutsideMinusOneToLastPreviewLineAre400AndCallNoLegacyMethod() throws Exception {
        String h = open("prj");
        XNodeFileInfoDto plain = infoDto(FileNodeDtos.toDto(cosmetic()));
        for (int p : new int[] {-2, FilePathPolicy.MAX_COUNT, Integer.MIN_VALUE, Integer.MAX_VALUE - 2,
                Integer.MAX_VALUE}) {
            assertError(post(call(h, ApiPaths.PARSE), new ParseRequest(plain, ",", p, -1)), 400,
                    ErrorCodes.BAD_REQUEST, "columnNameLine " + p);
            assertError(post(call(h, ApiPaths.PARSE), new ParseRequest(plain, ",", -1, p)), 400,
                    ErrorCodes.BAD_REQUEST, "ignoreLine " + p);
            for (boolean nameLine : new boolean[] {true, false}) {
                XMXNodeFileInfo pointed = info(cosmetic());
                if (nameLine) {
                    pointed.columnNameLinePointer = p;
                } else {
                    pointed.ignoreLinePointer = p;
                }
                String label = (nameLine ? "columnNameLinePointer " : "ignoreLinePointer ") + p;
                for (RawHttp.Response r : infoCalls(h, FileNodeDtos.toDto(pointed))) {
                    assertError(r, 400, ErrorCodes.BAD_REQUEST, label);
                }
            }
        }
        assertEquals(0, recorder.fileCalls(), "legacy calls for rejected line pointers " + recorder.calls);

        int last = FilePathPolicy.MAX_COUNT - 1;
        for (int[] ok : new int[][] {{-1, -1}, {last, -1}, {-1, last}, {0, 0}}) {
            RawHttp.Response r = post(call(h, ApiPaths.PARSE), new ParseRequest(plain, ",", ok[0], ok[1]));
            assertEquals(200, r.status(), ok[0] + "," + ok[1] + " " + r.body());
        }
    }

    // 보안 리뷰 1: 행 수와 열 수를 따로 묶어도 곱은 1억 칸(new String[10000][10000])이 됩니다. rows는 행 수 × info 열 수가
    // 칸 예산 1,000,000(FilePathPolicy.CELL_BUDGET)을 넘으면 레거시 readRows 전에 400 BAD_REQUEST입니다. 클라이언트
    // HeaderSelectPanel·HeaderSetPanel은 getRows(줄 수 + 10)만 부르므로(미리보기 10줄이면 20행 안팎) 예산보다 훨씬 작습니다.
    @Test
    void rowsOverTheCellBudgetAre400AndCallNoLegacyMethod() throws Exception {
        String h = open("prj");
        FilePathDto src = FileNodeDtos.toDto(cosmetic());
        for (int[] over : new int[][] {{101, 10000}, {10000, 101}, {10000, 10000}}) {
            XMXNodeFileInfo wide = info(cosmetic());
            wide.numberOfColumns = over[1];
            assertError(post(call(h, ApiPaths.ROWS), new FileRowsRequest(FileNodeDtos.toDto(wide), src, over[0])),
                    400, ErrorCodes.BAD_REQUEST, over[0] + " rows x " + over[1] + " columns");
        }
        assertEquals(0, recorder.fileCalls(), "legacy calls for rejected cell counts " + recorder.calls);

        for (int[] fits : new int[][] {{100, 10000}, {10000, 100}}) {
            XMXNodeFileInfo wide = info(cosmetic());
            wide.numberOfColumns = fits[1];
            RawHttp.Response r = post(call(h, ApiPaths.ROWS),
                    new FileRowsRequest(FileNodeDtos.toDto(wide), src, fits[0]));
            assertEquals(200, r.status(), fits[0] + " x " + fits[1]);
            String[][] rows = JSON.readValue(r.body(), StringTableValue.class).value();
            assertEquals(fits[0], rows.length);
            assertEquals(fits[1], rows[0].length);
        }
    }

    // 열 columns개짜리 줄(구분자 ,)을 lines번 쓴 DIR0 파일입니다.
    private FilePathDto columnsFile(String name, int columns, int lines) throws IOException {
        String line = "c" + ",c".repeat(columns - 1) + "\n";
        Files.writeString(home.files.resolve(name), line.repeat(lines));
        return dto(new String[] {"DIR0"}, name);
    }

    private RawHttp.Response parse(String h, FilePathDto src, String delimiter, int nameLine, int ignoreLine)
            throws IOException {
        return post(call(h, ApiPaths.PARSE), new ParseRequest(infoDto(src), delimiter, nameLine, ignoreLine));
    }

    // 보안 리뷰 2: parse의 열 수는 요청이 아니라 레거시 parcing이 파일 줄에서 셉니다(CXMDataFileReader.calNumberOfColumns).
    // 서버가 레거시가 읽을 줄을 먼저 같은 규칙으로 세어, 열 수가 10000을 넘거나 (머리 줄 + 1)행 × 열 수가 칸 예산
    // 1,000,000을 넘으면 레거시 호출 전에 400 BAD_REQUEST입니다.
    @Test
    void parseOfAFileWithTooManyColumnsIs400AndCallsNoLegacyMethod() throws Exception {
        String h = open("prj");
        FilePathDto c10001 = columnsFile("c10001.csv", 10001, 1);
        FilePathDto c20000 = columnsFile("c20000.csv", 20000, 2);
        for (FilePathDto f : List.of(c10001, c20000)) {
            assertError(parse(h, f, ",", -1, -1), 400, ErrorCodes.BAD_REQUEST, f.filename() + " no name line");
            assertError(parse(h, f, ",", 0, -1), 400, ErrorCodes.BAD_REQUEST, f.filename() + " name line 0");
        }
        // 머리 줄이 없으면(-1) 레거시는 건너뛸 줄(ignoreLine) 다음 줄을 셉니다.
        Files.writeString(home.files.resolve("second.csv"), "a,b\n" + "c" + ",c".repeat(10000) + "\n");
        FilePathDto second = dto(new String[] {"DIR0"}, "second.csv");
        assertError(parse(h, second, ",", -1, 0), 400, ErrorCodes.BAD_REQUEST, "second line after ignoreLine 0");
        // 200열 파일에서 머리 줄 5000(5001행 × 200열 > 1,000,000)과 9999는 예산을 넘습니다.
        FilePathDto c200 = columnsFile("c200.csv", 200, 1);
        for (int nameLine : new int[] {5000, 9999}) {
            assertError(parse(h, c200, ",", nameLine, -1), 400, ErrorCodes.BAD_REQUEST, "c200 name line " + nameLine);
        }
        assertEquals(0, recorder.fileCalls(), "legacy calls for rejected parses " + recorder.calls);

        // 10000열과 5000행 × 200열(= 1,000,000)은 통과합니다. 머리 줄이 있으면 레거시는 건너뛸 줄을 보지 않습니다.
        assertEquals(200, parse(h, columnsFile("c10000.csv", 10000, 1), ",", -1, -1).status());
        assertEquals(200, parse(h, c200, ",", 4999, -1).status());
        assertEquals(200, parse(h, second, ",", 0, 0).status());
        assertEquals(200, parse(h, second, ",", -1, -1).status());
    }

    // SPEC-20261230-file-extractor-fixes AC-6 (REQ-9): parcing이 컬럼명 줄에서 열 수를 세므로 미리 세기도 같은 줄을 셉니다.
    @Test
    void parseCountsTheColumnsOfTheNameLine() throws Exception {
        String h = open("prj");
        String wideLine = "c" + ",c".repeat(FilePathPolicy.MAX_COUNT) + "\n";
        Files.writeString(home.files.resolve("widename.csv"), "t\n" + wideLine);
        FilePathDto wideName = dto(new String[] {"DIR0"}, "widename.csv");
        assertError(parse(h, wideName, ",", 1, 1), 400, ErrorCodes.BAD_REQUEST, "wide name line");
        assertEquals(0, recorder.fileCalls(), "legacy calls for rejected parses " + recorder.calls);

        Files.writeString(home.files.resolve("widetitle.csv"), wideLine + "a,b\n");
        assertEquals(200, parse(h, dto(new String[] {"DIR0"}, "widetitle.csv"), ",", 1, 1).status());
    }

    // 컬럼 columns개를 적은 DIR0 헤더 파일입니다.
    private FilePathDto headerFile(String name, int columns) throws IOException {
        StringBuilder list = new StringBuilder("c0");
        StringBuilder types = new StringBuilder("[c0]INTEGER\n");
        for (int i = 1; i < columns; i++) {
            list.append("^c").append(i);
            types.append("[c").append(i).append("]INTEGER\n");
        }
        Files.writeString(home.files.resolve(name), "[NUMBER_OF_COLUMNS]" + columns + "\n[COLUMN_LIST]" + list + "\n"
                + types + "[COLUMN_DELIMITER];\n");
        return dto(new String[] {"DIR0"}, name);
    }

    // SPEC-20261230-file-extractor-fixes AC-5 (REQ-7, REQ-8): 읽기만 하는 호출은 값을 돌려주고 노드 info를 바꾸지 않습니다.
    @Test
    void readHeaderFileReturnsTheHeaderWithoutChangingTheNode() throws Exception {
        String h = open("prj");
        XNodeFileInfoDto before = infoDto(FileNodeDtos.toDto(cosmetic()));
        assertEquals(204, post(call(h, ApiPaths.SET_ALL_INFO), new XNodeFileInfoValue(before)).status());

        RawHttp.Response r = post(call(h, ApiPaths.READ_HEADER_FILE),
                new HeaderFileRequest(null, headerFile("two.hdr", 2)));
        assertEquals(200, r.status(), r.body());
        XNodeFileInfoDto read = JSON.readValue(r.body(), XNodeFileInfoValue.class).value();
        assertEquals(2, read.numberOfColumns());
        assertEquals(";", read.delimiter());
        assertEquals("c1", read.columnInfo()[1].name());
        assertEquals(",", recorder.getAllInfo().delimiter);

        r = post(call(h, ApiPaths.READ_HEADER_FILE),
                new HeaderFileRequest(null, dto(new String[] {"DIR0"}, "none.hdr")));
        assertEquals(200, r.status(), r.body());
        assertEquals(null, JSON.readValue(r.body(), XNodeFileInfoValue.class).value());
    }

    // 헤더 파일의 컬럼 수는 레거시가 new ColumnInfoType[수]로 선할당하므로 MAX_COUNT까지입니다.
    @Test
    void headerFilesWithMoreThanTenThousandColumnsAre400AndCallNoLegacyMethod() throws Exception {
        String h = open("prj");
        FilePathDto over = headerFile("over.hdr", FilePathPolicy.MAX_COUNT + 1);
        Files.writeString(home.files.resolve("huge.hdr"), "[NUMBER_OF_COLUMNS]2000000000\n");
        for (FilePathDto f : List.of(over, dto(new String[] {"DIR0"}, "huge.hdr"))) {
            for (String method : new String[] {ApiPaths.READ_HEADER_FILE, ApiPaths.PARSE_HEADER_FILE}) {
                assertError(post(call(h, method), new HeaderFileRequest(null, f)), 400, ErrorCodes.BAD_REQUEST,
                        method + " " + f.filename());
            }
        }
        assertEquals(0, recorder.fileCalls(), "legacy calls for rejected headers " + recorder.calls);

        RawHttp.Response r = post(call(h, ApiPaths.READ_HEADER_FILE),
                new HeaderFileRequest(null, headerFile("edge.hdr", FilePathPolicy.MAX_COUNT)));
        assertEquals(200, r.status(), r.body());
        assertEquals(FilePathPolicy.MAX_COUNT,
                JSON.readValue(r.body(), XNodeFileInfoValue.class).value().numberOfColumns());
    }

    // CXMMetaDataReader는 [가 없는 줄도 ] 앞을 키로 읽으므로 미리 검사도 같은 키를 봐야 합니다.
    @Test
    void aColumnCountKeyWithoutTheOpeningBracketIsStillBounded() throws Exception {
        String h = open("prj");
        Files.writeString(home.files.resolve("nobracket.hdr"), "NUMBER_OF_COLUMNS]2000000000\n");
        FilePathDto f = dto(new String[] {"DIR0"}, "nobracket.hdr");
        for (String method : new String[] {ApiPaths.READ_HEADER_FILE, ApiPaths.PARSE_HEADER_FILE}) {
            assertError(post(call(h, method), new HeaderFileRequest(null, f)), 400, ErrorCodes.BAD_REQUEST, method);
        }
        assertEquals(0, recorder.fileCalls(), "legacy calls for rejected headers " + recorder.calls);

        // ]가 [보다 앞인 줄은 레거시처럼 헤더 오류이고 500이 아닙니다.
        Files.writeString(home.files.resolve("reversed.hdr"), "]x[\n");
        RawHttp.Response r = post(call(h, ApiPaths.READ_HEADER_FILE),
                new HeaderFileRequest(null, dto(new String[] {"DIR0"}, "reversed.hdr")));
        assertEquals(200, r.status(), r.body());
    }

    // 보안 리뷰 2: 미리 세는 동안 한 줄은 1 MiB(1,048,576자, FilePathPolicy.MAX_LINE_CHARS)까지만 읽습니다. 레거시 추출의
    // cidx는 줄당 16383바이트까지라 그보다 훨씬 긴 줄은 정상 데이터가 아닙니다. 넘으면 400 BAD_REQUEST입니다.
    @Test
    void parseOfAFileWithAnOverlongLineIs400AndCallsNoLegacyMethod() throws Exception {
        String h = open("prj");
        int max = 1_048_576;
        Files.writeString(home.files.resolve("long.csv"), "x".repeat(max + 1) + "\n");
        FilePathDto longFirst = dto(new String[] {"DIR0"}, "long.csv");
        Files.writeString(home.files.resolve("skipped.csv"), "x".repeat(max + 1) + "\r\na,b\r\n");
        FilePathDto longSkipped = dto(new String[] {"DIR0"}, "skipped.csv");
        assertError(parse(h, longFirst, ",", -1, -1), 400, ErrorCodes.BAD_REQUEST, "first line");
        assertError(parse(h, longFirst, ",", 0, -1), 400, ErrorCodes.BAD_REQUEST, "name line");
        assertError(parse(h, longSkipped, ",", -1, 0), 400, ErrorCodes.BAD_REQUEST, "skipped line");
        // 감사 NB-1: 첫 줄은 짧고, readRows가 머리 줄까지 읽는 범위(머리 줄 2 = 세 번째 줄) 안에 긴 줄이 있습니다.
        Files.writeString(home.files.resolve("inside.csv"), "a,b\nc,d\n" + "x".repeat(max + 1) + "\n");
        FilePathDto longInside = dto(new String[] {"DIR0"}, "inside.csv");
        assertError(parse(h, longInside, ",", 2, -1), 400, ErrorCodes.BAD_REQUEST, "line inside the readRows span");
        assertEquals(0, recorder.fileCalls(), "legacy calls for overlong lines " + recorder.calls);

        Files.writeString(home.files.resolve("max.csv"), "x".repeat(max) + "\r\n");
        assertEquals(200, parse(h, dto(new String[] {"DIR0"}, "max.csv"), ",", 0, -1).status());
    }

    // 다음·이전 줄은 지난 getLines의 파일을 다시 읽으므로 쓰는 때 다시 검사합니다(D-6).
    @Test
    void nextAndPreviousLinesRecheckTheStoredPreviewFile() throws Exception {
        String h = open("prj");
        Path link = home.files.resolve("link.csv");
        Files.createSymbolicLink(link, home.files.resolve("cosmetic.csv"));
        FilePathDto viaLink = dto(new String[] {"DIR0"}, "link.csv");
        assertEquals(200, post(call(h, ApiPaths.LINES), new FileLinesRequest(viaLink, 5)).status());
        assertEquals(200, post(call(h, ApiPaths.NEXT_LINES), null).status());
        Files.delete(link);
        Files.createSymbolicLink(link, outside.resolve("secret.csv"));
        assertError(post(call(h, ApiPaths.NEXT_LINES), null), 400, ErrorCodes.INVALID_FILE_PATH, "next");
        assertError(post(call(h, ApiPaths.PREVIOUS_LINES), null), 400, ErrorCodes.INVALID_FILE_PATH, "previous");
        assertEquals(1, recorder.count("getDefaultNextLines"));
        assertEquals(0, recorder.count("getDefaultPreviousLines"));
    }

    private static void assertNoLegacyText(RawHttp.Response r) {
        for (char c : r.body().toCharArray()) {
            assertTrue(c < 0x7f, "non-ASCII text in " + r.body());
        }
        assertFalse(r.body().contains("Select a delimiter"), r.body());
    }

    @Test
    void rowsBeforeTheColumnsAreSetIs409ColumnsNotSet() throws Exception {
        String h = open("prj");
        FilePathDto src = FileNodeDtos.toDto(cosmetic());
        RawHttp.Response r = post(call(h, ApiPaths.ROWS), new FileRowsRequest(infoDto(src), src, 10));
        assertError(r, 409, ErrorCodes.COLUMNS_NOT_SET, "rows");
        assertEquals(new ErrorResponse(ErrorCodes.COLUMNS_NOT_SET, "Columns are not set."), r.error());
        assertNoLegacyText(r);
        assertEquals(1, recorder.count("getRows"));
    }

    @Test
    void nextAndPreviousLinesBeforeLinesAre409PreviewNotStarted() throws Exception {
        String h = open("prj");
        for (String method : new String[] {ApiPaths.NEXT_LINES, ApiPaths.PREVIOUS_LINES}) {
            RawHttp.Response r = post(call(h, method), null);
            assertError(r, 409, ErrorCodes.PREVIEW_NOT_STARTED, method);
            assertEquals(new ErrorResponse(ErrorCodes.PREVIEW_NOT_STARTED, "Preview has not started."), r.error());
            assertNoLegacyText(r);
        }
        assertEquals(1, recorder.count("getDefaultNextLines"));
        assertEquals(1, recorder.count("getDefaultPreviousLines"));
    }

    private static DirectoryEntryDto[] withoutDates(DirectoryEntryDto[] ds) {
        DirectoryEntryDto[] out = new DirectoryEntryDto[ds.length];
        for (int i = 0; i < ds.length; i++) {
            out[i] = new DirectoryEntryDto(ds[i].nodeName(), ds[i].nodeType(), ds[i].nodeSize(), "-",
                    ds[i].childnodeNames());
        }
        return out;
    }

    // 실행 밖 메서드는 같은 프로세스 안 레거시와 같은 값을 돌려줍니다(prjA: 같은 프로세스, prjB: REST).
    @Test
    void fileMethodsReturnTheInProcessValues() throws Exception {
        XMBXNodeFile local = new XMBXNodeFile();
        local.setProjectInfo(new FilePath(new String[] {home.user + "/"}, "prjA"));
        String h = open("prjB");
        FilePath src = cosmetic();
        FilePathDto srcDto = FileNodeDtos.toDto(src);

        assertArrayEquals(local.getAvailablePatterns(), JSON.readValue(post(call(h, ApiPaths.DATE_PATTERNS), null)
                .body(), StringArrayValue.class).value());
        assertArrayEquals(local.getLines(src, 7), JSON.readValue(post(call(h, ApiPaths.LINES),
                new FileLinesRequest(srcDto, 7)).body(), StringArrayValue.class).value());
        assertArrayEquals(local.getDefaultNextLines(), JSON.readValue(post(call(h, ApiPaths.NEXT_LINES), null)
                .body(), StringArrayValue.class).value());
        assertArrayEquals(local.getDefaultPreviousLines(), JSON.readValue(post(call(h, ApiPaths.PREVIOUS_LINES),
                null).body(), StringArrayValue.class).value());

        XMXNodeFileInfo localInfo = info(src);
        local.setAllInfo(localInfo);
        local.parcing(",", 0, 0);
        RawHttp.Response parsed = post(call(h, ApiPaths.PARSE), new ParseRequest(infoDto(srcDto), ",", 0, 0));
        assertEquals(200, parsed.status(), parsed.body());
        XNodeFileInfoDto remoteInfo = JSON.readValue(parsed.body(), XNodeFileInfoValue.class).value();
        assertEquals(local.getAllInfo().toString(), FileNodeDtos.fromDto(remoteInfo).toString());
        assertArrayEquals(local.getRows(src, 15), JSON.readValue(post(call(h, ApiPaths.ROWS),
                new FileRowsRequest(remoteInfo, srcDto, 15)).body(), StringTableValue.class).value());

        RawHttp.Response all = post(call(h, ApiPaths.ALL_INFO), new XNodeFileInfoValue(remoteInfo));
        assertEquals(local.getAllInfo().toString(),
                FileNodeDtos.fromDto(JSON.readValue(all.body(), XNodeFileInfoValue.class).value()).toString());

        DirectoryEntryDto[] localDirs = FileNodeDtos.toDto(local.getDirectoryInfo());
        DirectoryEntryDto[] remoteDirs = JSON.readValue(post(call(h, ApiPaths.DIRECTORY_INFO), null).body(),
                DirectoryListValue.class).value();
        assertTrue(localDirs.length > 3, "directory entries");
        assertEquals(dump(withoutDates(localDirs)), dump(withoutDates(remoteDirs)));
    }

    private static List<String> dump(DirectoryEntryDto[] ds) {
        List<String> out = new ArrayList<>();
        for (DirectoryEntryDto d : ds) {
            out.add(d.nodeName() + "|" + d.nodeType() + "|" + d.nodeSize() + "|" + d.nodeDate() + "|"
                    + (d.childnodeNames() == null ? "null" : String.join(",", d.childnodeNames())));
        }
        return out;
    }
}
