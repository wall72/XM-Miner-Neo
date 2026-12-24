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
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.PartitioningStatusRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;

// 분할 노드(XMBDNodePartitioning) 핸들 엔드포인트(SPEC-20261224-rest-dnode-split REQ-1~REQ-8, D-5).
// 설정·계산·setFileStatus·close는 exclusive입니다. 이름과 값은 레거시를 부르기 전에 검사합니다.
@RestController
public class PartitioningController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.PARTITIONINGS;
    static final String HANDLE = HANDLES + "/{h}";

    // 무작위·순차 탭입니다.
    static final int LAST_TAB = 1;
    // 레거시 setFileStatus의 실패 값입니다.
    static final int LEGACY_FAILURE = 1;

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public PartitioningController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    private <R> R exclusive(String sid, String h, Function<LegacyHandles.Partitioning, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.Partitioning.class, f);
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.Partitioning, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.Partitioning.class, f);
    }

    private ResponseEntity<Void> apply(String sid, String h, Consumer<XMBDNodePartitioning> call) {
        exclusive(sid, h, x -> {
            call.accept(x.legacy);
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.Partitioning(factory.newPartitioning()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FILE_STATUS)
    public IntValue fileStatus(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody PartitioningStatusRequest req) {
        DNodePolicy.checkStatus(req.projectName(), req.job(), req.previousArc(), req.trainingArc(),
                req.validationArc());
        // job=run은 사전 조건이 맞을 때만 레거시를 부릅니다. 아니면 레거시의 실패 값 1이고 실행 시작을 거절합니다(REQ-8).
        boolean run = DNodePolicy.RUN.equals(req.job());
        return new IntValue(exclusive(sid, h, x -> {
            x.runReady = false;
            if (run && !DNodeRunPolicy.partitioning(req.projectName(), req.previousArc(), req.trainingArc(),
                    req.validationArc())) {
                return LEGACY_FAILURE;
            }
            int result = x.legacy.setFileStatus(req.projectName(), req.previousArc(), req.trainingArc(),
                    req.validationArc(), req.job());
            x.runReady = run && result == 0;
            return result;
        }));
    }

    // 202로 바로 돌아오고 작업 스레드가 exclusive 잠금을 잡은 채 Run을 부릅니다(REQ-9). 실행용 setFileStatus가 성공하지
    // 않은 핸들은 400입니다. 202 전과 잠금 안에서 두 번 봅니다(그 사이에 다른 setFileStatus가 끼는 경우).
    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.startRun(sid, h, LegacyHandles.Partitioning.class, x -> x.run, x -> DNodePolicy.require(x.runReady),
                x -> {
                    DNodePolicy.require(x.runReady);
                    // Run의 반복 범위는 GetPBMin·GetPBMax만 갱신합니다. 호출자가 부르지 않았거나 그 뒤 메타가 바뀌어도
                    // 마지막 setFileStatus를 따르게 여기서 부릅니다.
                    x.legacy.GetPBMin();
                    x.legacy.GetPBMax();
                    return x.legacy.Run();
                });
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    // 진행 값·상태·중지는 잠금 없이 처리합니다(REQ-9).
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

    @PostMapping(HANDLE + "/" + ApiPaths.COLUMN_LIST)
    public StringArrayValue columnList(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringArrayValue(exclusive(sid, h, x -> x.legacy.getColumnList()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.CLOSE)
    public ResponseEntity<Void> close(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return apply(sid, h, XMBDNodePartitioning::close);
    }

    @PostMapping(HANDLE + "/" + ApiPaths.NUM_TO_PER)
    public IntValue numToPer(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody IntValue req) {
        return new IntValue(exclusive(sid, h, x -> x.legacy.calNumToPer(req.value())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PER_TO_NUM)
    public IntValue perToNum(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody IntValue req) {
        return new IntValue(exclusive(sid, h, x -> x.legacy.calPerToNum(req.value())));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.TOTAL_ROWS)
    public IntValue totalRows(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(exclusive(sid, h, x -> x.legacy.getTotalRows()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.SELECTED_INDEX)
    public ResponseEntity<Void> selectedIndex(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody IntValue req) {
        DNodePolicy.checkChoice(req.value(), LAST_TAB);
        return apply(sid, h, legacy -> legacy.setSelectedIndex(req.value()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.TRAINING_NUMBER)
    public ResponseEntity<Void> trainingNumber(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody IntValue req) {
        DNodePolicy.checkCount(req.value());
        return apply(sid, h, legacy -> legacy.setTrainingNumber(req.value()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.VALIDATION_NUMBER)
    public ResponseEntity<Void> validationNumber(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody IntValue req) {
        DNodePolicy.checkCount(req.value());
        return apply(sid, h, legacy -> legacy.setValidationNumber(req.value()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.TRAINING_VALUE)
    public ResponseEntity<Void> trainingValue(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody StringTableValue req) {
        DNodePolicy.checkRanges(req.value());
        return apply(sid, h, legacy -> legacy.setTrainingValue(req.value()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.VALIDATION_VALUE)
    public ResponseEntity<Void> validationValue(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody StringTableValue req) {
        DNodePolicy.checkRanges(req.value());
        return apply(sid, h, legacy -> legacy.setValidationValue(req.value()));
    }
}
