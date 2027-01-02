package xmminer.xmserver.rest;

import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ComputeCheckValue;
import xmminer.xmapi.ComputeCodes;
import xmminer.xmapi.ComputeSettingRequest;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SamplingStatusRequest;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute.XMBDNodeColumnCompute;

// Column Compute 노드(XMBDNodeColumnCompute) 핸들 엔드포인트(SPEC-20270102-column-compute REQ-2~REQ-4, REQ-7).
// 형태는 SamplingController를 따릅니다. setFileStatus와 설정은 exclusive이고, 진행·상태·중지는 잠금 없이 처리합니다.
@RestController
public class ColumnComputeController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.COLUMNCOMPUTES;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public ColumnComputeController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    // 입력을 읽은(setFileStatus) 뒤에만 부를 수 있는 설정 호출입니다. 아니면 400입니다.
    private <R> R settings(String sid, String h, Function<XMBDNodeColumnCompute, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.ColumnCompute.class, x -> {
            DNodePolicy.require(x.legacy.getColumnList() != null);
            return f.apply(x.legacy);
        });
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.ColumnCompute, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.ColumnCompute.class, f);
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.ColumnCompute(factory.newColumnCompute()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    // 0 성공, 1 실패, 2 입력 컬럼이 저장 때와 다름(job=run)입니다. job=run이 0일 때만 실행을 시작할 수 있습니다.
    @PostMapping(HANDLE + "/" + ApiPaths.FILE_STATUS)
    public IntValue fileStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody SamplingStatusRequest req) {
        DNodePolicy.checkStatus(req.projectName(), req.job(), req.previousArc(), req.nextArc());
        return new IntValue(calls.exclusive(sid, h, LegacyHandles.ColumnCompute.class, x -> {
            x.runReady = false;
            int result = x.legacy.setFileStatus(req.projectName(), req.previousArc(), req.nextArc(), req.job());
            x.runReady = DNodePolicy.RUN.equals(req.job()) && result == XMBDNodeColumnCompute.OK;
            return result;
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_LIST)
    public StringArrayValue columnList(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringArrayValue(settings(sid, h, XMBDNodeColumnCompute::getColumnList));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_TYPE)
    public StringArrayValue columnType(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringArrayValue(settings(sid, h, XMBDNodeColumnCompute::getColumnType));
    }

    // 저장한 이름과 수식입니다. 아직 없으면 빈 문자열입니다.
    @PostMapping(HANDLE + "/" + ApiPaths.SETTINGS)
    public ComputeSettingRequest settings(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return settings(sid, h, x -> new ComputeSettingRequest(x.getComputeName(), x.getComputeFormula()));
    }

    // 규칙에 맞지 않는 이름·수식도 200이고, 이유는 code와 위치로 답합니다(REQ-3).
    @PostMapping(HANDLE + "/" + ApiPaths.CHECK_SETTINGS)
    public ComputeCheckValue checkSettings(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ComputeSettingRequest req) {
        DNodePolicy.checkSetting(req.name(), req.formula());
        return settings(sid, h, x -> x.check(req.name(), req.formula()));
    }

    // 규칙에 맞지 않으면 400이고 저장하지 않습니다. 저장하지 못했으면(입력이 바뀜, 쓰기 실패) 1입니다.
    @PostMapping(HANDLE + "/" + ApiPaths.SAVE_SETTINGS)
    public IntValue saveSettings(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody ComputeSettingRequest req) {
        DNodePolicy.checkSetting(req.name(), req.formula());
        return new IntValue(settings(sid, h, x -> {
            DNodePolicy.require(ComputeCodes.OK.equals(x.check(req.name(), req.formula()).code()));
            return x.saveSettings(req.name(), req.formula());
        }));
    }

    // 202로 바로 돌아오고 작업 스레드가 exclusive 잠금을 잡은 채 Run을 부릅니다. 지난 중지 표시는 202 전에 지웁니다.
    // 그래서 202 뒤 Run이 시작되기 전에 온 중지가 사라지지 않습니다.
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.startRun(sid, h, LegacyHandles.ColumnCompute.class, x -> x.run, x -> {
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
