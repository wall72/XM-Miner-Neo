package xmminer.xmserver.rest;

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

// 회귀 모델 노드(XMBMNodeRegression) 핸들 엔드포인트(SPEC-20261224-rest-mnode-regression).
// 골격: 경로만 두고 레거시를 부르지 않습니다.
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

    @PostMapping(HANDLE + "/" + ApiPaths.SET_SCHEMA)
    public IntValue setSchema(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody RegressionRequest req) {
        return new IntValue(0);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody RegressionRequest req) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new RunStatus(RunStates.IDLE, 0, false);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.STOP_RUNNING)
    public ResponseEntity<Void> stopRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MIN)
    public IntValue pbMin(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(0);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MAX)
    public IntValue pbMax(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(0);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_VALUE)
    public IntValue pbValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(0);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_DESCRIPTION)
    public StringValue pbDescription(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringValue("");
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RESULT)
    public RegressionResult result(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new RegressionResult(new double[0], new double[0]);
    }
}
