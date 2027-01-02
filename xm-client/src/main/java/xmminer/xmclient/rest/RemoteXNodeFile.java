package xmminer.xmclient.rest;

import java.time.Duration;
import java.util.Arrays;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.DirectoryListValue;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.FileLinesRequest;
import xmminer.xmapi.FileRowsRequest;
import xmminer.xmapi.HeaderFileRequest;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.OutputRequest;
import xmminer.xmapi.ParseRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.UploadChunkRequest;
import xmminer.xmapi.XNodeFileInfoDto;
import xmminer.xmapi.XNodeFileInfoValue;
import xmminer.xmclient.XMText;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.DirectoryType;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FaultDataException;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FileNodeDtos;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;

// XMBXNodeFile과 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-file-xnode REQ-5, REQ-11, D-1, D-2, D-5, D-7, D-11).
// 같은 프로세스 안에서는 setAllInfo(info)가 객체 하나를 서버와 대화상자가 함께 쓰게 합니다. 프록시는 그 객체를 기억해
// info를 읽는 호출 전에 보내고, info를 바꾸는 호출(parcing, parcingHeaderFile) 뒤와 getAllInfo에서는 서버 값을 그
// 객체에 복사해 그 객체를 돌려줍니다(D-1). 핸들은 첫 setProjectInfo에서 열고 닫지 않으며, disconnect는 아무것도
// 하지 않습니다(D-2). 실패는 XmApiException(RuntimeException)이고, 409 COLUMNS_NOT_SET·PREVIEW_NOT_STARTED는 레거시와
// 같은 생성자 모양의 FaultDataException으로 되살립니다(D-5).
public final class RemoteXNodeFile {

    // 업로드 조각 크기(D-7): base64 JSON 본문이 서버 본문 한도 8 MiB 안에 듭니다.
    static final int UPLOAD_CHUNK = 4 * 1024 * 1024;

    // 레거시 FaultDataException 문구(XMBXNodeFile.java:519, 557, 577). 앞의 것은 두 인자 생성자라 getMessage()로도
    // 읽히고, 뒤의 것은 한 인자 생성자라 getMessage()가 null입니다.
    // @cc:careful 레거시 문구를 XMText에 복제합니다. RemoteXNodeFileEquivalenceTest가 비교합니다.
    // 앞의 문구(file.columnsNotSet)는 영문이, 뒤의 문구(file.previewNotStarted)는 한글이 레거시와 같습니다.

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.XNODEFILES);
    // setAllInfo로 받은 객체(서버 info가 null이면 null)입니다.
    private XMXNodeFileInfo shared;

    private <T> T call(String method, Object body, Class<T> type, Duration timeout) {
        return handle.call(method, body, type, timeout);
    }

    private XNodeFileInfoDto sharedDto() {
        return FileNodeDtos.toDto(shared);
    }

    // 서버 info를 기억한 객체에 복사하고 그 객체를 돌려줍니다. 기억한 객체가 없으면 서버 값으로 만들어 기억합니다
    // (같은 프로세스 안에서 레거시가 만든 info 객체를 getAllInfo가 계속 돌려주는 것과 같음).
    private XMXNodeFileInfo adopt(XNodeFileInfoValue value) {
        XNodeFileInfoDto dto = value == null ? null : value.value();
        if (dto == null) {
            shared = null;
            return null;
        }
        if (shared == null) {
            shared = new XMXNodeFileInfo();
        }
        FileNodeDtos.copyInto(dto, shared);
        return shared;
    }

    private interface FaultCall<T> {
        T run();
    }

    private static <T> T withFaults(FaultCall<T> c) throws FaultDataException {
        try {
            return c.run();
        } catch (XmApiException e) {
            if (ErrorCodes.COLUMNS_NOT_SET.equals(e.code())) {
                String message = XMText.get("file.columnsNotSet");
                throw new FaultDataException(message, message);
            }
            if (ErrorCodes.PREVIEW_NOT_STARTED.equals(e.code())) {
                throw new FaultDataException(XMText.get("file.previewNotStarted"));
            }
            throw e;
        }
    }

    // 레거시는 prj.filename만 씁니다. 첫 호출에서 핸들을 엽니다(D-2).
    public void setProjectInfo(FilePath prj) {
        NameRequest req = new NameRequest(prj.filename);
        if (!handle.isOpen()) {
            handle.open(req);
        } else {
            call(ApiPaths.PROJECT_INFO, req, null, XmRemote.SHORT_CALL);
        }
    }

    // D-2: 레거시 플래그를 읽는 곳이 없어 로컬에서 아무것도 하지 않습니다.
    public void disconnect() {
    }

    // 원본 전체를 읽어 데이터 행을 셉니다(D-11: 긴 호출).
    public void createMetafile(int outputID) {
        call(ApiPaths.CREATE_METAFILE, new OutputRequest(sharedDto(), outputID), null, XmRemote.LONG_CALL);
    }

    // 202로 바로 돌아옵니다. 진행 창은 getProcessedRate로 끝을 봅니다(REQ-6, REQ-8).
    public void PerformRunning(int outputID) {
        call(ApiPaths.RUN, new OutputRequest(sharedDto(), outputID), RunStatus.class, XmRemote.SHORT_CALL);
    }

    public int getProcessedRate() {
        return call(ApiPaths.PROCESSED_RATE, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    // 마지막 실행이 성공으로 끝났는지입니다. 진행률은 실패해도 100이므로 끝난 뒤 이 값으로 가립니다.
    public boolean isExtracted() {
        RunStatus s = call(ApiPaths.RUN_STATUS, null, RunStatus.class, XmRemote.SHORT_CALL);
        return RunStates.DONE.equals(s.state()) && s.result() == 0;
    }

    public void stop() {
        call(ApiPaths.STOP_RUNNING, null, null, XmRemote.SHORT_CALL);
    }

    public void parcingHeaderFile(FilePath hdr) {
        adopt(call(ApiPaths.PARSE_HEADER_FILE, new HeaderFileRequest(sharedDto(), FileNodeDtos.toDto(hdr)),
                XNodeFileInfoValue.class, XmRemote.LONG_CALL));
    }

    // 읽기만 합니다. 응답은 기억한 info에 복사하지 않고 새 객체입니다. 서버가 읽지 못하면 null입니다.
    public XMXNodeFileInfo readHeaderFile(FilePath hdr) {
        return FileNodeDtos.fromDto(call(ApiPaths.READ_HEADER_FILE,
                new HeaderFileRequest(null, FileNodeDtos.toDto(hdr)), XNodeFileInfoValue.class, XmRemote.LONG_CALL)
                .value());
    }

    public void parcing(String delimiter, int cnamePointer, int ignoreLinePointer) {
        adopt(call(ApiPaths.PARSE, new ParseRequest(sharedDto(), delimiter, cnamePointer, ignoreLinePointer),
                XNodeFileInfoValue.class, XmRemote.LONG_CALL));
    }

    public void setAllInfo(XMXNodeFileInfo info) {
        shared = info;
        call(ApiPaths.SET_ALL_INFO, new XNodeFileInfoValue(sharedDto()), null, XmRemote.SHORT_CALL);
    }

    // 대화상자가 기억한 객체를 직접 고쳤을 수 있으므로 먼저 보내고, 서버 값을 그 객체에 복사해 돌려줍니다(D-1).
    public XMXNodeFileInfo getAllInfo() {
        return adopt(call(ApiPaths.ALL_INFO, new XNodeFileInfoValue(sharedDto()), XNodeFileInfoValue.class,
                XmRemote.SHORT_CALL));
    }

    // 4 MiB 조각으로 나눠 보냅니다. 빈 파일은 빈 조각 하나입니다(D-7).
    public void fileUpload(String filename, byte[] buf) {
        int offset = 0;
        do {
            int length = Math.min(UPLOAD_CHUNK, buf.length - offset);
            boolean last = offset + length >= buf.length;
            call(ApiPaths.UPLOAD, new UploadChunkRequest(filename, offset, Arrays.copyOfRange(buf, offset,
                    offset + length), last), null, XmRemote.LONG_CALL);
            offset += length;
        } while (offset < buf.length);
    }

    public DirectoryType[] getDirectoryInfo() {
        return FileNodeDtos.fromDto(call(ApiPaths.DIRECTORY_INFO, null, DirectoryListValue.class,
                XmRemote.LONG_CALL).value());
    }

    public String[] getAvailablePatterns() {
        return call(ApiPaths.DATE_PATTERNS, null, StringArrayValue.class, XmRemote.SHORT_CALL).value();
    }

    public String[][] getRows(FilePath file, int numberOfRows) throws FaultDataException {
        FileRowsRequest req = new FileRowsRequest(sharedDto(), FileNodeDtos.toDto(file), numberOfRows);
        return withFaults(() -> call(ApiPaths.ROWS, req, StringTableValue.class, XmRemote.LONG_CALL).value());
    }

    public String[] getLines(FilePath file, int numOfLines) throws FaultDataException {
        FileLinesRequest req = new FileLinesRequest(FileNodeDtos.toDto(file), numOfLines);
        return withFaults(() -> call(ApiPaths.LINES, req, StringArrayValue.class, XmRemote.LONG_CALL).value());
    }

    public String[] getDefaultNextLines() throws FaultDataException {
        return withFaults(() -> call(ApiPaths.NEXT_LINES, null, StringArrayValue.class, XmRemote.LONG_CALL).value());
    }

    public String[] getDefaultPreviousLines() throws FaultDataException {
        return withFaults(() -> call(ApiPaths.PREVIOUS_LINES, null, StringArrayValue.class, XmRemote.LONG_CALL)
                .value());
    }
}
