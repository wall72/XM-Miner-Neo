package xmminer.xmserver.rest;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.MetaEntry;
import xmminer.xmapi.MetaFile;
import xmminer.xmapi.MetaFileRequest;
import xmminer.xmapi.MetaWriteRequest;
import xmminer.xmapi.ModelRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.TreeValue;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;

// C4.5 모델 노드(XMBMNodeC45) 핸들 엔드포인트(SPEC-20261224-rest-mnode-c45 REQ-1~REQ-9).
// 메타 읽기·쓰기·상태·트리·실행은 exclusive입니다. 이름과 값은 레거시를 부르기 전에 검사합니다.
@RestController
public class C45Controller {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.C45S;
    static final String HANDLE = HANDLES + "/{h}";

    private static final String PROJECT_PASS = "PROJECT_PASS";
    private static final String PAR_SUFFIX = "_par";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public C45Controller(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.C45(factory.newC45()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    private <R> R exclusive(String sid, String h, Function<LegacyHandles.C45, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.C45.class, f);
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.C45, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.C45.class, f);
    }

    // 메타의 모든 키와 레거시 리더가 돌려주는 값입니다. 속성 창은 키마다 요청을 보내지 않고 이 응답을 씁니다.
    @PostMapping(HANDLE + "/" + ApiPaths.META_READ)
    public StringTableValue metaRead(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody MetaFileRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.metaFile());
        return new StringTableValue(exclusive(sid, h, x -> {
            Set<String> keys = keys(req.projectName(), req.metaFile());
            XMBMNodeC45 legacy = x.legacy;
            legacy.Read_setFileStatus(req.projectName(), req.metaFile());
            List<String[]> rows = new ArrayList<>();
            for (String key : keys) {
                rows.add(new String[] {key, legacy.Read_getProfile(key)});
            }
            legacy.Read_close();
            return rows.toArray(String[][]::new);
        }));
    }

    // 레거시 CXMMetaDataReader와 같은 방식으로 키를 나눕니다. 레거시는 읽지 못하는 줄에서 멈춥니다.
    private static Set<String> keys(String project, String name) {
        Path file = ProjectNamePolicy.userRoot().resolve(project).resolve("meta").resolve(name + ".meta");
        DNodePolicy.require(Files.isRegularFile(file));
        Set<String> keys = new LinkedHashSet<>();
        try (BufferedReader in = new BufferedReader(new FileReader(file.toFile()))) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                int open = line.indexOf('[');
                int close = line.indexOf(']');
                if (close < open + 1) {
                    break;
                }
                keys.add(line.substring(open + 1, close));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return keys;
    }

    // 모든 파일의 모든 이름·키·값을 검사한 뒤에 파일 순서대로 씁니다. 하나라도 거절되면 아무것도 쓰지 않습니다(REQ-5, REQ-6).
    @PostMapping(HANDLE + "/" + ApiPaths.META_WRITE)
    public ResponseEntity<Void> metaWrite(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody MetaWriteRequest req) {
        checkWrite(req);
        exclusive(sid, h, x -> {
            for (MetaFile file : req.files()) {
                write(x.legacy, req.projectName(), file);
            }
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    private static void checkWrite(MetaWriteRequest req) {
        DNodePolicy.require(req.files() != null && req.files().length > 0);
        for (MetaFile file : req.files()) {
            DNodePolicy.require(file != null);
            ProjectNamePolicy.check(req.projectName(), file.metaFile());
            // 매개변수 메타는 모델 이름 자체도 상태·실행·트리와 같은 규칙이어야 다시 열 수 있습니다.
            if (file.metaFile().endsWith(PAR_SUFFIX)) {
                ModelPolicy.checkModelName(req.projectName(),
                        file.metaFile().substring(0, file.metaFile().length() - PAR_SUFFIX.length()));
            }
            DNodePolicy.require(file.entries() != null && file.entries().length > 0);
            for (MetaEntry e : file.entries()) {
                DNodePolicy.require(e != null);
                ModelPolicy.checkKey(e.key());
                DNodePolicy.require((e.value() == null) != (e.values() == null));
                if (e.values() == null) {
                    ModelPolicy.checkC45Value(req.projectName(), e.key(), e.value());
                } else {
                    DNodePolicy.require(e.values().length > 0);
                    for (String value : e.values()) {
                        ModelPolicy.checkC45Value(req.projectName(), e.key(), value);
                    }
                }
            }
        }
    }

    // 프로젝트 경로는 목록으로 와도 서버 값 하나를 씁니다. 레거시는 Write_setProfile만 값을 바꿉니다.
    private static void write(XMBMNodeC45 legacy, String project, MetaFile file) {
        legacy.Write_setFileStatus(project, file.metaFile());
        for (MetaEntry e : file.entries()) {
            if (PROJECT_PASS.equals(e.key())) {
                legacy.Write_setProfile(e.key(), ProjectNamePolicy.userPath());
            } else if (e.values() == null) {
                legacy.Write_setProfile(e.key(), e.value());
            } else {
                legacy.Write_setProfiles(e.key(), e.values());
            }
        }
        legacy.Write_close();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.METHOD_STATUS)
    public IntValue methodStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ModelRequest req) {
        ModelPolicy.checkModelName(req.projectName(), req.modelName());
        return new IntValue(exclusive(sid, h, x -> {
            ModelPolicy.checkC45Status(req.projectName(), req.modelName());
            return x.legacy.Getm_iMethodStatus(req.projectName(), req.modelName());
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.TREE)
    public TreeValue tree(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ModelRequest req) {
        ModelPolicy.checkModelName(req.projectName(), req.modelName());
        return exclusive(sid, h, x -> {
            ModelPolicy.checkC45Tree(req.projectName(), req.modelName());
            x.legacy.Setm_sProjectName(req.projectName());
            x.legacy.Setms_modelname(req.modelName());
            int size = x.legacy.GetTreeSize();
            int[] indents = new int[size];
            String[] lines = new String[size];
            for (int i = 0; i < size; i++) {
                indents[i] = x.legacy.GetIndentNum(i);
                lines[i] = x.legacy.GetTreeString(i);
            }
            return new TreeValue(indents, lines);
        });
    }

    // 202로 바로 돌아오고 작업 스레드가 exclusive 잠금을 잡은 채 저장 값을 검사하고 진행 값을 초기화한 뒤 Run을 부릅니다(REQ-7, REQ-8).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ModelRequest req) {
        ModelPolicy.checkModelName(req.projectName(), req.modelName());
        calls.startRun(sid, h, LegacyHandles.C45.class, x -> x.run, x -> {
            x.legacy.Setm_sProjectName(req.projectName());
            x.legacy.Setms_modelname(req.modelName());
            ModelPolicy.checkC45Run(req.projectName(), req.modelName());
            x.legacy.GetPBMin();
            x.legacy.GetPBMax();
            return x.legacy.Run();
        });
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    // 진행 값·상태·중지는 잠금 없이 처리합니다(REQ-7).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return concurrent(sid, h, x -> x.run.status(x.legacy.IsRunning()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.STOP_RUNNING)
    public ResponseEntity<Void> stopRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        concurrent(sid, h, x -> {
            x.legacy.StopRunning();
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MIN)
    public IntValue pbMin(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBMin()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MAX)
    public IntValue pbMax(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBMax()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_VALUE)
    public IntValue pbValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, x -> x.legacy.GetPBValue()));
    }
}
