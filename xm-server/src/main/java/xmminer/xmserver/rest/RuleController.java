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
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.MetaFileRequest;
import xmminer.xmapi.MetaWriteRequest;
import xmminer.xmapi.ModelRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringTableValue;

// 연관·순차 규칙 모델 노드 핸들 엔드포인트의 공통 부분(SPEC-20261225-rest-mnode-rules REQ-1~REQ-9).
// 메타 읽기·저장·상태·실행은 exclusive입니다. 이름과 값은 레거시를 부르기 전에 RulePolicy로 검사합니다.
abstract class RuleController<H extends LegacyHandles.Rule> {

    private static final String RULE = "RULE";
    private static final String HANDLE = "/{h}/";

    // 실행 결과입니다(클라이언트의 XMGESTAT_RUN_SUCCESS, NORUN, ERROR).
    private static final int SUCCESS = 0;
    private static final int NOT_RUN = 1;
    private static final int ERROR = -1;

    // 거래 표 .ridx의 한 행 길이입니다.
    private static final int ROW_INDEX_BYTES = 5;

    private final HandleCalls calls;
    final LegacyFactory factory;
    private final Class<H> type;
    private final RulePolicy.Kind kind;

    RuleController(HandleCalls calls, LegacyFactory factory, Class<H> type, RulePolicy.Kind kind) {
        this.calls = calls;
        this.factory = factory;
        this.type = type;
        this.kind = kind;
    }

    abstract H newHandle();

    @PostMapping("")
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, this::newHandle);
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    private <R> R exclusive(String sid, String h, Function<H, R> call) {
        return calls.exclusive(sid, h, type, call);
    }

    private <R> R concurrent(String sid, String h, Function<H, R> call) {
        return calls.concurrent(sid, h, type, call);
    }

    @PostMapping(HANDLE + ApiPaths.META_READ)
    public StringTableValue metaRead(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody MetaFileRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.metaFile());
        return new StringTableValue(exclusive(sid, h, x -> {
            Set<String> keys = keys(req.projectName(), req.metaFile());
            List<String[]> rows = new ArrayList<>();
            for (String key : keys) {
                rows.add(new String[] {key, x.getProfile(req.projectName(), req.metaFile(), key)});
            }
            return rows.toArray(String[][]::new);
        }));
    }

    // 레거시 CXMMetaDataReader와 같은 방식으로 키를 나눕니다. 레거시는 읽지 못하는 줄에서 멈춥니다.
    private static Set<String> keys(String project, String name) {
        Path file = metaFile(project, name);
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

    private static Path metaFile(String project, String name) {
        return ProjectNamePolicy.userRoot().resolve(project).resolve("meta").resolve(name + ".meta");
    }

    // 저장 하나를 모두 검사한 뒤 한 잠금 안에서 매개변수, RULE=false, 규칙 표 스키마를 씁니다(REQ-5). 다시 저장하면
    // 지난 규칙은 버립니다(D-3).
    @PostMapping(HANDLE + ApiPaths.META_WRITE)
    public ResponseEntity<Void> metaWrite(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody MetaWriteRequest req) {
        exclusive(sid, h, x -> {
            Map<String, String> values = RulePolicy.checkWrite(kind, req);
            String par = req.files()[0].metaFile();
            values.forEach((key, value) -> x.setProfile(req.projectName(), par, key, value));
            x.setProfile(req.projectName(), par, RULE, "false");
            x.setSchema(req.projectName(), kind.ruleArc(values.get("MODEL_NAME")));
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + ApiPaths.RULE_STATUS)
    public BooleanValue ruleStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ModelRequest req) {
        RulePolicy.checkModel(kind, req.projectName(), req.modelName());
        String par = kind.parameterFile(req.modelName());
        return new BooleanValue(exclusive(sid, h, x -> Files.isRegularFile(metaFile(req.projectName(), par))
                && "true".equals(x.isRuleComplete(req.projectName(), par))));
    }

    // 202로 바로 돌아오고 작업 스레드가 exclusive 잠금을 잡은 채 실행합니다(REQ-6).
    @PostMapping(HANDLE + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ModelRequest req) {
        RulePolicy.checkModel(kind, req.projectName(), req.modelName());
        calls.startRun(sid, h, type, x -> x.run, x -> {
            x.stop = false;
            x.project = req.projectName();
            x.model = req.modelName();
        }, x -> runRule(x, req.projectName(), req.modelName()));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    // 레거시 Run은 실패를 삼키고 0을 돌려줄 수 있으므로, RULE이 true이고 거래 표가 온전할 때만 성공입니다(REQ-7~REQ-9).
    // 성공이 아니면 RULE=false를 남깁니다.
    private int runRule(H x, String project, String model) {
        String par = kind.parameterFile(model);
        x.prepare(project, par, kind.ruleArc(model));
        discard(x, project, model);
        int transactions = RulePolicy.checkRun(kind, project, model);
        if (x.stop) {
            return NOT_RUN;
        }
        boolean success = false;
        try {
            deleteLeftovers(project, model);
            x.pbMin();
            x.pbMax();
            x.runLegacy();
            if (x.stop) {
                return NOT_RUN;
            }
            success = "true".equals(x.isRuleComplete(project, par))
                    && (transactions == 0 || rows(project, kind.transTable(model)) == transactions);
            return success ? SUCCESS : ERROR;
        } finally {
            if (!success) {
                discard(x, project, model);
            }
        }
    }

    private void discard(H x, String project, String model) {
        String par = kind.parameterFile(model);
        if (Files.isRegularFile(metaFile(project, par))) {
            x.setProfile(project, par, RULE, "false");
        }
    }

    // 지우지 못하면 던집니다. Run을 부르지 않고 FAILED가 됩니다. 링크는 링크 자체만 지웁니다.
    private void deleteLeftovers(String project, String model) {
        ProjectNamePolicy.check(project, model);
        for (String name : kind.leftovers(model)) {
            try {
                Files.deleteIfExists(ProjectNamePolicy.userRoot().resolve(project).resolve(name));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private static long rows(String project, String table) {
        Path index = ProjectNamePolicy.userRoot().resolve(project).resolve("index").resolve(table + ".ridx");
        try {
            return Files.isRegularFile(index) ? Files.size(index) / ROW_INDEX_BYTES : -1;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @PostMapping(HANDLE + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return concurrent(sid, h, x -> x.run.status(x.isRunning()));
    }

    // 실행 중이면 표시만 남기고 작업 스레드가 결과를 버립니다. 이미 끝났으면 여기서 규칙을 버립니다(REQ-9, D-1).
    @PostMapping(HANDLE + ApiPaths.STOP_RUNNING)
    public ResponseEntity<Void> stopRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        boolean running = concurrent(sid, h, x -> {
            x.stop = true;
            x.stopLegacy();
            return RunStates.RUNNING.equals(x.run.status(false).state());
        });
        if (!running) {
            exclusive(sid, h, x -> {
                if (x.model != null) {
                    discard(x, x.project, x.model);
                }
                return null;
            });
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + ApiPaths.TRANS_NUMBER)
    public IntValue transNumber(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, H::transNumber));
    }

    @PostMapping(HANDLE + ApiPaths.PB_MIN)
    public IntValue pbMin(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, H::pbMin));
    }

    @PostMapping(HANDLE + ApiPaths.PB_MAX)
    public IntValue pbMax(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, H::pbMax));
    }

    @PostMapping(HANDLE + ApiPaths.PB_VALUE)
    public IntValue pbValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, H::pbValue));
    }
}
