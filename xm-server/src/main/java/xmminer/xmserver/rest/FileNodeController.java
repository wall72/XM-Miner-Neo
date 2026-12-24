package xmminer.xmserver.rest;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.DirectoryListValue;
import xmminer.xmapi.FileLinesRequest;
import xmminer.xmapi.FileRowsRequest;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.HeaderFileRequest;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.OutputRequest;
import xmminer.xmapi.ParseRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.UploadChunkRequest;
import xmminer.xmapi.XNodeFileInfoValue;

// 파일 X노드(XMBXNodeFile) 핸들 엔드포인트(SPEC-20261224-rest-file-xnode REQ-1~REQ-10).
// 골격: 메서드는 아직 비어 있습니다(Plan 6~8에서 채움).
@RestController
public class FileNodeController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.XNODEFILES;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public FileNodeController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    private static <T> T todo() {
        throw new UnsupportedOperationException("C8b skeleton");
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid, @RequestBody NameRequest req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PROJECT_INFO)
    public ResponseEntity<Void> projectInfo(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.DIRECTORY_INFO)
    public DirectoryListValue directoryInfo(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.DATE_PATTERNS)
    public StringArrayValue datePatterns(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.LINES)
    public StringArrayValue lines(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody FileLinesRequest req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.NEXT_LINES)
    public StringArrayValue nextLines(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PREVIOUS_LINES)
    public StringArrayValue previousLines(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.ROWS)
    public StringTableValue rows(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody FileRowsRequest req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PARSE_HEADER_FILE)
    public XNodeFileInfoValue parseHeaderFile(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody HeaderFileRequest req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PARSE)
    public XNodeFileInfoValue parse(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ParseRequest req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SET_ALL_INFO)
    public ResponseEntity<Void> setAllInfo(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody XNodeFileInfoValue req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.ALL_INFO)
    public XNodeFileInfoValue allInfo(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody XNodeFileInfoValue req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CREATE_METAFILE)
    public ResponseEntity<Void> createMetafile(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody OutputRequest req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody OutputRequest req) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PROCESSED_RATE)
    public IntValue processedRate(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.STOP_RUNNING)
    public ResponseEntity<Void> stop(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return todo();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.UPLOAD)
    public ResponseEntity<Void> upload(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody UploadChunkRequest req) {
        return todo();
    }
}
