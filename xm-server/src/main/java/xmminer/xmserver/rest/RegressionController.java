package xmminer.xmserver.rest;

import java.util.function.Function;
import java.util.function.ToIntFunction;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.RegressionRequest;
import xmminer.xmapi.RegressionResult;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringValue;
import xmminer.xmlib.XMGEStatus;
import xmminer.xmserver.xmgraph.xmmnode.xmmnoderegression.XMBMNodeRegression;

// 회귀 모델 노드(XMBMNodeRegression) 핸들 엔드포인트(SPEC-20261224-rest-mnode-regression REQ-1~REQ-9).
// 스키마·실행은 exclusive이고, 결과는 끝난 실행의 것만 잠금 없이 읽습니다. 이름은 요청에서, 입력 메타와 y·x는 잠금 안에서 레거시를 부르기 전에 검사합니다.
@RestController
public class RegressionController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.REGRESSIONS;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public RegressionController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.Regression(factory.newRegression()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    private <R> R exclusive(String sid, String h, Function<LegacyHandles.Regression, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.Regression.class, f);
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.Regression, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.Regression.class, f);
    }

    private static void checkNames(RegressionRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.metaFile());
        ProjectNamePolicy.check(req.projectName(), req.nextMetaFile());
    }

    // 검사를 통과한 요청만 Initialize, call, Finalize를 부릅니다. 호출자는 exclusive 잠금을 잡고 있습니다.
    private static int legacyCall(XMBMNodeRegression legacy, RegressionRequest req,
            ToIntFunction<XMBMNodeRegression> call) {
        ModelPolicy.checkRegression(req.projectName(), req.metaFile(), req.y(), req.x());
        legacy.Initialize(req.projectName(), req.metaFile());
        try {
            return call.applyAsInt(legacy);
        } finally {
            legacy.Finalize();
        }
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SET_SCHEMA)
    public IntValue setSchema(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody RegressionRequest req) {
        checkNames(req);
        return new IntValue(exclusive(sid, h, x -> legacyCall(x.legacy, req,
                legacy -> legacy.SetSchema(req.nextMetaFile(), req.y(), req.x(), req.intercept()))));
    }

    // 202로 바로 돌아오고 작업 스레드가 exclusive 잠금을 잡은 채 검사한 뒤 Initialize, InitializeRunning, Run,
    // Finalize를 부릅니다(REQ-5). 진행 설명은 레거시가 초기화하지 않으므로 202 전에 지웁니다.
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody RegressionRequest req) {
        checkNames(req);
        calls.startRun(sid, h, LegacyHandles.Regression.class, x -> x.run, x -> x.legacy.setProgress(1, ""),
                x -> legacyCall(x.legacy, req, legacy -> {
                    legacy.InitializeRunning();
                    return legacy.Run(req.nextMetaFile(), req.y(), req.x(), req.intercept());
                }));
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

    @PostMapping(HANDLE + "/" + ApiPaths.PB_DESCRIPTION)
    public StringValue pbDescription(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringValue(concurrent(sid, h, x -> x.legacy.GetPBDescription()));
    }

    // 지난 실행이 성공했을 때만 돌려줍니다. 레거시 필드에는 그 전 실행의 결과가 남아 있을 수 있습니다.
    @PostMapping(HANDLE + "/" + ApiPaths.RESULT)
    public RegressionResult result(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return concurrent(sid, h, x -> {
            RunStatus last = x.run.status(false);
            DNodePolicy.require(RunStates.DONE.equals(last.state()) && last.result() == XMGEStatus.RUN_SUCCESS);
            return new RegressionResult(x.legacy.GetResultB(), x.legacy.GetResultSS());
        });
    }
}
