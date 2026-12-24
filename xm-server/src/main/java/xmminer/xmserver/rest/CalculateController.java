package xmminer.xmserver.rest;

import java.util.function.Consumer;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.CalOptionRequest;
import xmminer.xmapi.CalculateStatusRequest;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecalculate.XMBDNodeCalculate;

// 계산 노드(XMBDNodeCalculate) 핸들 엔드포인트(SPEC-20261224-rest-dnode-query REQ-1~REQ-8).
// 설정·setFileStatus·결과·close는 exclusive입니다. 이름과 값은 레거시를 부르기 전에 검사합니다.
@RestController
public class CalculateController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.CALCULATES;
    static final String HANDLE = HANDLES + "/{h}";

    // close가 입력 arc의 메타 옆에 쓰는 파일의 접미사입니다(CXMCalculateMetaDataManager).
    private static final String FILTERING = "_filtering";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public CalculateController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    private <R> R exclusive(String sid, String h, Function<LegacyHandles.Calculate, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.Calculate.class, f);
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.Calculate, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.Calculate.class, f);
    }

    private ResponseEntity<Void> apply(String sid, String h, Consumer<XMBDNodeCalculate> call) {
        exclusive(sid, h, x -> {
            call.accept(x.legacy);
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.Calculate(factory.newCalculate()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FILE_STATUS)
    public ResponseEntity<Void> fileStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody CalculateStatusRequest req) {
        DNodePolicy.checkNames(req.projectName(), req.previousArc());
        DNodePolicy.checkNames(req.projectName(), req.previousArc() + FILTERING);
        return apply(sid, h, legacy -> legacy.setFileStatus(req.projectName(), req.previousArc()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CLOSE)
    public ResponseEntity<Void> close(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return apply(sid, h, XMBDNodeCalculate::close);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CAL_COLUMN_LIST)
    public ResponseEntity<Void> calColumnList(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody StringArrayValue req) {
        DNodePolicy.checkColumnNames(req.value());
        exclusive(sid, h, x -> {
            x.legacy.setCalColumnList(req.value());
            x.columns = req.value().length;
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    // 유형 수는 지난 열 목록과 같아야 하므로 잠금 안에서 검사합니다(REQ-6).
    @PostMapping(HANDLE + "/" + ApiPaths.CAL_COLUMN_TYPE)
    public ResponseEntity<Void> calColumnType(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody StringArrayValue req) {
        exclusive(sid, h, x -> {
            DNodePolicy.checkColumnTypes(req.value(), x.columns);
            x.legacy.setCalColumnType(req.value());
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CAL_OPTION_LIST)
    public ResponseEntity<Void> calOptionList(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody CalOptionRequest req) {
        DNodePolicy.checkColumnName(req.column());
        DNodePolicy.checkOptions(req.option());
        return apply(sid, h, legacy -> legacy.setCalOptionList(req.column(), req.option()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RESULT_VALUE)
    public StringArrayValue resultValue(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        DNodePolicy.checkColumnName(req.name());
        return new StringArrayValue(exclusive(sid, h, x -> x.legacy.getResultValue(req.name())));
    }

    // 202로 바로 돌아오고 작업 스레드가 exclusive 잠금을 잡은 채 진행 범위를 갱신한 뒤 Run을 부릅니다(REQ-7).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.startRun(sid, h, LegacyHandles.Calculate.class, x -> x.run, x -> {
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
