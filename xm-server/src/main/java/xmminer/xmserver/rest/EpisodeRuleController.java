package xmminer.xmserver.rest;

import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.EpisodeCheckValue;
import xmminer.xmapi.EpisodeCodes;
import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SamplingStatusRequest;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule.XMBMNodeEpisodeRule;

// Episode Rule 노드(XMBMNodeEpisodeRule) 핸들 엔드포인트(SPEC-20270102-episode-rule REQ-2~REQ-4, REQ-7).
// 형태는 ColumnComputeController와 같습니다. 결과는 일반 표라 TableController로 읽고, 여기에는 규칙을 읽는 호출이 없습니다.
@RestController
public class EpisodeRuleController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.EPISODERULES;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public EpisodeRuleController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    // 입력을 읽은(setFileStatus) 뒤에만 부를 수 있는 설정 호출입니다. 아니면 400입니다.
    private <R> R settings(String sid, String h, Function<XMBMNodeEpisodeRule, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.EpisodeRule.class, x -> {
            DNodePolicy.require(x.legacy.getColumnList() != null);
            return f.apply(x.legacy);
        });
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.EpisodeRule, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.EpisodeRule.class, f);
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.EpisodeRule(factory.newEpisodeRule()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    // EpisodeCodes의 RESULT_*입니다. job=edit는 OK나 FAILED이고, job=run은 CHANGED와 LIMIT_ROWS도 답합니다.
    // job=run이 OK일 때만 실행을 시작할 수 있습니다.
    @PostMapping(HANDLE + "/" + ApiPaths.FILE_STATUS)
    public IntValue fileStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody SamplingStatusRequest req) {
        DNodePolicy.checkStatus(req.projectName(), req.job(), req.previousArc(), req.nextArc());
        return new IntValue(calls.exclusive(sid, h, LegacyHandles.EpisodeRule.class, x -> {
            x.runReady = false;
            int result = x.legacy.setFileStatus(req.projectName(), req.previousArc(), req.nextArc(), req.job());
            x.runReady = DNodePolicy.RUN.equals(req.job()) && result == EpisodeCodes.RESULT_OK;
            return result;
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_LIST)
    public StringArrayValue columnList(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringArrayValue(settings(sid, h, XMBMNodeEpisodeRule::getColumnList));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_TYPE)
    public StringArrayValue columnType(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringArrayValue(settings(sid, h, XMBMNodeEpisodeRule::getColumnType));
    }

    // 저장한 설정입니다. 아직 없으면 두 필드가 빈 기본값입니다.
    @PostMapping(HANDLE + "/" + ApiPaths.SETTINGS)
    public EpisodeSettingRequest settings(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return settings(sid, h, XMBMNodeEpisodeRule::getSettings);
    }

    // 규칙에 맞지 않는 설정도 200이고, 이유는 code로 답합니다(REQ-3).
    @PostMapping(HANDLE + "/" + ApiPaths.CHECK_SETTINGS)
    public EpisodeCheckValue checkSettings(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody EpisodeSettingRequest req) {
        DNodePolicy.checkSetting(req);
        return settings(sid, h, x -> x.check(req));
    }

    // 규칙에 맞지 않으면 400이고 저장하지 않습니다. 저장하지 못했으면(입력이 바뀜, 쓰기 실패) 1입니다.
    @PostMapping(HANDLE + "/" + ApiPaths.SAVE_SETTINGS)
    public IntValue saveSettings(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody EpisodeSettingRequest req) {
        DNodePolicy.checkSetting(req);
        return new IntValue(settings(sid, h, x -> {
            DNodePolicy.require(EpisodeCodes.OK.equals(x.check(req).code()));
            return x.saveSettings(req);
        }));
    }

    // 202로 바로 돌아오고 작업 스레드가 exclusive 잠금을 잡은 채 Run을 부릅니다. 지난 중지 표시는 202 전에 지웁니다.
    // 그래서 202 뒤 Run이 시작되기 전에 온 중지가 사라지지 않습니다.
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.startRun(sid, h, LegacyHandles.EpisodeRule.class, x -> x.run, x -> {
            DNodePolicy.require(x.runReady);
            x.legacy.InitializeRunning();
        }, x -> {
            DNodePolicy.require(x.runReady);
            return x.legacy.Run();
        });
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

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
