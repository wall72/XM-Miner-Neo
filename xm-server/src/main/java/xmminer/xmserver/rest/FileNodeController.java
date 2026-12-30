package xmminer.xmserver.rest;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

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
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.UploadChunkRequest;
import xmminer.xmapi.XNodeFileInfoValue;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FaultDataException;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FileNodeDtos;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMBXNodeFile;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XMXNodeFileInfo;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.Keeper;

// 파일 X노드(XMBXNodeFile) 핸들 엔드포인트(SPEC-20261224-rest-file-xnode REQ-1~REQ-10, D-2, D-3, D-5).
// 클라이언트가 부르는 메서드 17개 가운데 disconnect는 프록시가 로컬에서 처리하고(D-2), 나머지는 메서드마다 경로 하나입니다.
// 열기·setProjectInfo는 프로젝트 이름을, FilePath를 읽는 호출(lines, rows, parse-header-file, read-header-file, next-lines,
// previous-lines)과 저장된 srcdata를 쓰는 호출(parse, create-metafile, run)은 그 경로를 레거시를 부르기 전에 검사합니다
// (REQ-2, REQ-4). info를 읽는 호출은 프록시가 보낸 info를 먼저 setAllInfo로 넣습니다(D-1). 레거시 호출은 exclusive이고,
// 진행률·상태·중지만 concurrent입니다(REQ-6).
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

    private <R> R exclusive(String sid, String h, Function<LegacyHandles.XNodeFile, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.XNodeFile.class, f);
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.XNodeFile, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.XNodeFile.class, f);
    }

    private interface LegacyCall<R> {
        R call() throws FaultDataException;
    }

    // 레거시 FaultDataException을 엔드포인트별 409로 바꿉니다(REQ-5). 레거시 메시지는 버립니다.
    private static <R> R fault(Supplier<FileNodeFaultException> mapped, LegacyCall<R> call) {
        try {
            return call.call();
        } catch (FaultDataException e) {
            throw mapped.get();
        }
    }

    // 클라이언트처럼 <minerdir>/xmminer/user/를 path에 둡니다. 레거시 setProjectInfo는 filename만 씁니다.
    private static FilePath projectPath(String projectName) {
        return new FilePath(new String[] {ProjectNamePolicy.userPath()}, projectName);
    }

    // 저장된 srcdata를 쓰는 호출(parse, create-metafile, run)은 경로를 검사한 뒤 info의 열 수·줄 포인터도 묶습니다
    // (감사 N1, D-10).
    private static XMXNodeFileInfo checkedSource(XMXNodeFileInfo info) {
        FilePathPolicy.checkFile(info == null ? null : info.srcdata);
        FilePathPolicy.checkInfo(info);
        return info;
    }

    // 줄 미리보기(lines, next-lines, previous-lines)용입니다. 레거시는 열 수 없는 파일(없음, 폴더, 읽기 권한 없음)이면
    // NullPointerException(500)으로 끝나므로 읽을 수 있는 일반 파일만 넘깁니다.
    private static void checkReadableFile(FilePath file) {
        Path path = FilePathPolicy.checkFile(file);
        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            throw new InvalidFilePathException();
        }
    }

    private static XNodeFileInfoValue infoOf(XMBXNodeFile legacy) {
        return new XNodeFileInfoValue(FileNodeDtos.toDto(legacy.getAllInfo()));
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid, @RequestBody NameRequest req) {
        String project = req.name();
        FilePathPolicy.checkProject(project);
        String h = calls.open(sid, () -> {
            XMBXNodeFile legacy = factory.newXNodeFile();
            legacy.setProjectInfo(projectPath(project));
            return new LegacyHandles.XNodeFile(legacy, project);
        });
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PROJECT_INFO)
    public ResponseEntity<Void> projectInfo(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        String project = req.name();
        FilePathPolicy.checkProject(project);
        exclusive(sid, h, x -> {
            x.legacy.setProjectInfo(projectPath(project));
            x.project = project;
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.DIRECTORY_INFO)
    public DirectoryListValue directoryInfo(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new DirectoryListValue(exclusive(sid, h, x -> FileNodeDtos.toDto(x.legacy.getDirectoryInfo())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.DATE_PATTERNS)
    public StringArrayValue datePatterns(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringArrayValue(exclusive(sid, h, x -> x.legacy.getAvailablePatterns()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.LINES)
    public StringArrayValue lines(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody FileLinesRequest req) {
        FilePathPolicy.checkCount(req.count());
        FilePath file = FileNodeDtos.fromDto(req.file());
        checkReadableFile(file);
        return new StringArrayValue(exclusive(sid, h, x -> {
            // 레거시 getLines처럼 미리보기 파일을 먼저 바꿉니다.
            x.previewFile = file;
            return fault(FileNodeFaultException::previewNotStarted, () -> x.legacy.getLines(file, req.count()));
        }));
    }

    // 다음·이전 줄은 지난 getLines의 파일을 다시 열므로 쓰는 때 다시 검사합니다(D-6). getLines 전이면 레거시가
    // FaultDataException을 던집니다(409 PREVIEW_NOT_STARTED).
    private StringArrayValue preview(String sid, String h, boolean next) {
        return new StringArrayValue(exclusive(sid, h, x -> {
            FilePath file = x.previewFile;
            if (file != null) {
                checkReadableFile(file);
            }
            return fault(FileNodeFaultException::previewNotStarted,
                    () -> next ? x.legacy.getDefaultNextLines() : x.legacy.getDefaultPreviousLines());
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.NEXT_LINES)
    public StringArrayValue nextLines(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return preview(sid, h, true);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PREVIOUS_LINES)
    public StringArrayValue previousLines(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return preview(sid, h, false);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.ROWS)
    public StringTableValue rows(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody FileRowsRequest req) {
        FilePathPolicy.checkCount(req.count());
        FilePath file = FileNodeDtos.fromDto(req.file());
        FilePathPolicy.checkFile(file);
        XMXNodeFileInfo info = FileNodeDtos.fromDto(req.info());
        // getRows가 info의 열 수로 new String[count][열]을 선할당합니다(감사 N1, D-10). 곱도 칸 예산 안이어야 합니다
        // (보안 리뷰 1).
        FilePathPolicy.checkInfo(info);
        if (info != null) {
            FilePathPolicy.checkCells(req.count(), info.numberOfColumns);
        }
        return new StringTableValue(exclusive(sid, h, x -> {
            x.legacy.setAllInfo(info);
            return fault(FileNodeFaultException::columnsNotSet, () -> x.legacy.getRows(file, req.count()));
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PARSE_HEADER_FILE)
    public XNodeFileInfoValue parseHeaderFile(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody HeaderFileRequest req) {
        FilePath header = FileNodeDtos.fromDto(req.header());
        ParsePrecount.checkHeader(FilePathPolicy.checkFile(header));
        XMXNodeFileInfo info = FileNodeDtos.fromDto(req.info());
        return exclusive(sid, h, x -> {
            x.legacy.setAllInfo(info);
            x.legacy.parcingHeaderFile(header);
            return infoOf(x.legacy);
        });
    }

    // 헤더 파일만 읽어 돌려주고 노드 info는 바꾸지 않습니다. 읽지 못하면 value가 null입니다. 요청의 info는 쓰지 않습니다.
    @PostMapping(HANDLE + "/" + ApiPaths.READ_HEADER_FILE)
    public XNodeFileInfoValue readHeaderFile(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody HeaderFileRequest req) {
        FilePath header = FileNodeDtos.fromDto(req.header());
        ParsePrecount.checkHeader(FilePathPolicy.checkFile(header));
        return exclusive(sid, h, x -> new XNodeFileInfoValue(FileNodeDtos.toDto(x.legacy.readHeaderFile(header))));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PARSE)
    public XNodeFileInfoValue parse(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ParseRequest req) {
        XMXNodeFileInfo info = checkedSource(FileNodeDtos.fromDto(req.info()));
        // parcing이 info의 포인터를 이 두 값으로 바꿉니다(감사 N1).
        FilePathPolicy.checkLinePointer(req.columnNameLine());
        FilePathPolicy.checkLinePointer(req.ignoreLine());
        // parcing은 열 수를 파일 줄에서 세어 readRows(머리 줄 + 1)로 선할당합니다. 레거시가 읽을 줄을 먼저 세어 묶습니다
        // (보안 리뷰 2). info는 checkedSource를 지났으므로 null이 아닙니다.
        ParsePrecount.check(FilePathPolicy.checkFile(info.srcdata), req.delimiter(), req.columnNameLine(),
                req.ignoreLine());
        return exclusive(sid, h, x -> {
            x.legacy.setAllInfo(info);
            x.legacy.parcing(req.delimiter(), req.columnNameLine(), req.ignoreLine());
            return infoOf(x.legacy);
        });
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SET_ALL_INFO)
    public ResponseEntity<Void> setAllInfo(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody XNodeFileInfoValue req) {
        XMXNodeFileInfo info = FileNodeDtos.fromDto(req.value());
        exclusive(sid, h, x -> {
            x.legacy.setAllInfo(info);
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    // 프록시가 기억한 info를 넣은 뒤 서버 info를 돌려줍니다(D-1: 대화상자가 직접 고친 값이 덮이지 않음).
    @PostMapping(HANDLE + "/" + ApiPaths.ALL_INFO)
    public XNodeFileInfoValue allInfo(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody XNodeFileInfoValue req) {
        XMXNodeFileInfo info = FileNodeDtos.fromDto(req.value());
        return exclusive(sid, h, x -> {
            x.legacy.setAllInfo(info);
            return infoOf(x.legacy);
        });
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CREATE_METAFILE)
    public ResponseEntity<Void> createMetafile(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody OutputRequest req) {
        XMXNodeFileInfo info = checkedSource(FileNodeDtos.fromDto(req.info()));
        exclusive(sid, h, x -> {
            x.legacy.setAllInfo(info);
            x.legacy.createMetafile(req.outputId());
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    // 실행 중 진행률 상한과 끝난 뒤의 값(REQ-8, D-4). 클라이언트 진행 루프(XMXNodeFile.run)는 95 이상이면 창을 닫으므로
    // 추출이 실제로 끝나기 전에는 94를 넘기지 않습니다.
    static final int RUNNING_RATE_CAP = 94;
    static final int ENDED_RATE = 100;

    // 레거시 PerformRunning은 스스로 스레드를 띄우고 Keeper를 늦게 만들므로 쓰지 않습니다(D-3). 202 전에 새 Keeper를
    // 두고, 작업 스레드가 exclusive 잠금을 잡은 채 info를 넣고 extract를 부른 뒤 Keeper를 멈춥니다(레거시 run()과 같음).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody OutputRequest req) {
        XMXNodeFileInfo info = checkedSource(FileNodeDtos.fromDto(req.info()));
        int outputId = req.outputId();
        calls.startRun(sid, h, LegacyHandles.XNodeFile.class, x -> x.run, x -> x.legacy.keeper = new Keeper(),
                x -> {
                    x.legacy.setAllInfo(info);
                    x.legacy.extract(outputId);
                    x.legacy.keeper.setState(false);
                    return 0;
                });
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    // running은 실행 슬롯이 RUNNING인지입니다(레거시에 IsRunning이 없음).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return concurrent(sid, h, x -> {
            RunStatus s = x.run.status(false);
            return new RunStatus(s.state(), s.result(), RunStates.RUNNING.equals(s.state()));
        });
    }

    // Keeper가 아직 없을 때의 진행률입니다(new Keeper().getRate()와 같음).
    static final int NO_KEEPER_RATE = 0;

    // 감사 N9: 레거시 getProcessedRate는 keeper가 null이면 새 Keeper를 만듭니다. 실행 시작은 요청 스레드에서 잠금 없이
    // Keeper를 두므로, 진행률이 그 사이에 두 번째 Keeper를 만들지 않게 Keeper가 없으면 레거시를 부르지 않습니다.
    // keeper를 null로 되돌리는 곳은 레거시 setProjectInfo(XMBXNodeFile.java:68, REST에서는 open과 project-info의
    // exclusive 호출)뿐이므로, 그 호출이 없는 동안에는 null이 아닌 keeper를 레거시가 새로 만들지 않습니다.
    // @cc:careful 감사 NB-4: 실행 시작(beforeStart가 잠금 없이 Keeper를 둠)과 작업 스레드의 extract 사이, 또는 이 null 확인과
    // 레거시 getProcessedRate 사이에 project-info가 끼면 keeper가 null이 되어 extract가 실패(FAILED)하거나 진행률이 새 Keeper를
    // 만들 수 있습니다. 클라이언트는 실행 중에 setProjectInfo를 부르지 않으므로 막지 않습니다(가설, 재현 테스트 없음).
    @PostMapping(HANDLE + "/" + ApiPaths.PROCESSED_RATE)
    public IntValue processedRate(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> {
            int rate = x.legacy.keeper == null ? NO_KEEPER_RATE : x.legacy.getProcessedRate();
            String state = x.run.status(false).state();
            if (RunStates.RUNNING.equals(state)) {
                return Math.min(rate, RUNNING_RATE_CAP);
            }
            if (RunStates.DONE.equals(state) || RunStates.FAILED.equals(state)) {
                return ENDED_RATE;
            }
            return rate;
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.STOP_RUNNING)
    public ResponseEntity<Void> stop(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        concurrent(sid, h, x -> {
            x.legacy.stop();
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    // 업로드 임시 파일: 프로젝트 폴더 안, 사용자 파일 이름과 겹치지 않는 숨김 이름입니다(REQ-9).
    // 감사 N6, N7: 이름은 핸들 ID(레지스트리가 찾은 22자 Base64url)와 업로드 이름 SHA-256 앞 16바이트(32자)로 만들어
    // 길이가 71자로 고정되고(긴 이름의 ENAMETOOLONG 없음), 두 핸들이 같은 이름을 올려도 임시 파일이 따로입니다.
    static Path uploadTemp(Path target, String handle) {
        byte[] digest;
        try {
            digest = MessageDigest.getInstance("SHA-256")
                    .digest(target.getFileName().toString().getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            // 모든 Java 플랫폼은 SHA-256을 제공해야 합니다(MessageDigest 문서).
            throw new IllegalStateException(e);
        }
        return target.resolveSibling(".xm-upload-" + handle + "-"
                + HexFormat.of().formatHex(digest, 0, 16) + ".part");
    }

    // 조각을 임시 파일에 이어 쓰고 마지막 조각에서 <DIR1>/<project>/<name>으로 원자적으로 옮깁니다(REQ-9, D-7).
    // 레거시 fileUpload처럼 있는 파일은 덮어씁니다. 이름이 나쁘면 아무것도 만들지 않고 400 INVALID_FILE_PATH, 오프셋이
    // 임시 파일 크기와 다르면 임시 파일을 지우고 400 BAD_REQUEST입니다(REQ-10). 링크는 따라가지 않고 엽니다.
    // @cc:careful 서버가 조각 사이에 죽으면 .part가 남습니다(Risks). 다음 offset 0 조각이 그 파일을 비우고 다시 씁니다.
    @PostMapping(HANDLE + "/" + ApiPaths.UPLOAD)
    public ResponseEntity<Void> upload(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody UploadChunkRequest req) {
        exclusive(sid, h, x -> {
            Path target = FilePathPolicy.uploadTarget(x.project, req.name());
            Path temp = uploadTemp(target, h);
            try {
                if (req.data() == null || req.offset() < 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
                }
                OpenOption[] options;
                if (req.offset() == 0) {
                    options = new OpenOption[] {StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                        StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS};
                } else {
                    if (!Files.isRegularFile(temp, LinkOption.NOFOLLOW_LINKS) || Files.size(temp) != req.offset()) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
                    }
                    options = new OpenOption[] {StandardOpenOption.WRITE, StandardOpenOption.APPEND,
                        LinkOption.NOFOLLOW_LINKS};
                }
                try (OutputStream out = Files.newOutputStream(temp, options)) {
                    out.write(req.data());
                }
                if (req.last()) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                }
            } catch (IOException | RuntimeException e) {
                // 감사 N2: 임시 파일 자리에 링크가 있으면 NOFOLLOW_LINKS로 여는 데서 실패합니다(ELOOP). 링크 너머에 쓰지
                // 않았으므로 500 대신 400 INVALID_FILE_PATH입니다. 링크 자체는 아래에서 지웁니다(링크 너머는 그대로).
                boolean link = Files.isSymbolicLink(temp);
                deleteQuietly(temp);
                if (e instanceof RuntimeException r) {
                    throw r;
                }
                if (link) {
                    throw new InvalidFilePathException();
                }
                throw new UncheckedIOException((IOException) e);
            }
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // 거절 응답이 먼저입니다.
        }
    }
}
