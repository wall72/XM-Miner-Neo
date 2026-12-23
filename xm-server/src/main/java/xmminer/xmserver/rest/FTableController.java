package xmminer.xmserver.rest;

import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NodeOpenRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;
import xmminer.xmserver.xmlib.XMBCORBAFTable;

// F표(XMBCORBAFTable) 핸들 엔드포인트(SPEC-20261223-rest-table-vnode REQ-3, REQ-5, REQ-7, D-5).
// 메서드 12개: Initialize(열기)·Finalize(닫기)·InitializeRunning·GetUniqueValueCount는 exclusive, Run은 202 뒤 작업
// 스레드, IsRunning(run-status)·StopRunning·GetPB*·FinalizeRunning은 concurrent입니다. XMCORBARun은 실행 중에
// FinalizeRunning을 부르므로 그것도 실행을 기다리지 않게 concurrent로 둡니다(레거시는 아무것도 하지 않음).
@RestController
public class FTableController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.FTABLES;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public FTableController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    private <R> R exclusive(String sid, String h, Function<LegacyHandles.FTable, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.FTable.class, f);
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.FTable, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.FTable.class, f);
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid, @RequestBody NodeOpenRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.metaFilename());
        int[] result = new int[1];
        String h = calls.open(sid, () -> {
            XMBCORBAFTable f = factory.newFTable();
            result[0] = f.Initialize(req.projectName(), req.metaFilename());
            return new LegacyHandles.FTable(f);
        });
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, result[0]));
    }

    @DeleteMapping(HANDLE)
    public ResponseEntity<Void> close(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.close(sid, h, LegacyHandles.FTable.class, f -> f.legacy.Finalize());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.INITIALIZE_RUNNING)
    public IntValue initializeRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(exclusive(sid, h, f -> {
            f.run.reset();
            return f.legacy.InitializeRunning();
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        calls.startRun(sid, h, LegacyHandles.FTable.class, f -> f.run, f -> f.legacy.Run(req.name()));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return concurrent(sid, h, f -> f.run.status(f.legacy.IsRunning()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.STOP_RUNNING)
    public ResponseEntity<Void> stopRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        concurrent(sid, h, f -> {
            f.legacy.StopRunning();
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MIN)
    public IntValue pbMin(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, f -> f.legacy.GetPBMin()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MAX)
    public IntValue pbMax(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, f -> f.legacy.GetPBMax()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_VALUE)
    public IntValue pbValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, f -> f.legacy.GetPBValue()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_DESCRIPTION)
    public StringValue pbDescription(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringValue(concurrent(sid, h, f -> f.legacy.GetPBDescription()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FINALIZE_RUNNING)
    public ResponseEntity<Void> finalizeRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        concurrent(sid, h, f -> {
            f.legacy.FinalizeRunning();
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.UNIQUE_VALUE_COUNT)
    public StringTableValue uniqueValueCount(@PathVariable("sid") String sid, @PathVariable("h") String h,
            @RequestBody NameRequest req) {
        return new StringTableValue(exclusive(sid, h, f -> f.legacy.GetUniqueValueCount(req.name())));
    }
}
