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
import xmminer.xmapi.NodeOpenRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringTableValue;
import xmminer.xmserver.xmgraph.XMBDialogVNode;

// V노드(XMBDialogVNode) 핸들 엔드포인트(SPEC-20261223-rest-table-vnode REQ-3, REQ-5, REQ-7, D-5).
// 메서드 11개: Initialize(열기)·Finalize(닫기)·InitializeRunning·GetResult는 exclusive, Run은 202 뒤 작업 스레드,
// IsRunning(run-status)·StopRunning·GetPB*·FinalizeRunning은 concurrent입니다.
@RestController
public class VNodeController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.VNODES;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public VNodeController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    private <R> R exclusive(String sid, String h, Function<LegacyHandles.VNode, R> f) {
        return calls.exclusive(sid, h, LegacyHandles.VNode.class, f);
    }

    private <R> R concurrent(String sid, String h, Function<LegacyHandles.VNode, R> f) {
        return calls.concurrent(sid, h, LegacyHandles.VNode.class, f);
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid, @RequestBody NodeOpenRequest req) {
        ProjectNamePolicy.check(req.projectName(), req.metaFilename());
        int[] result = new int[1];
        String h = calls.open(sid, () -> {
            XMBDialogVNode v = factory.newVNode();
            result[0] = v.Initialize(req.projectName(), req.metaFilename());
            return new LegacyHandles.VNode(v);
        });
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, result[0]));
    }

    @DeleteMapping(HANDLE)
    public ResponseEntity<Void> close(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.close(sid, h, LegacyHandles.VNode.class, v -> v.legacy.Finalize());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.INITIALIZE_RUNNING)
    public IntValue initializeRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(exclusive(sid, h, v -> {
            v.run.reset();
            return v.legacy.InitializeRunning();
        }));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN)
    public ResponseEntity<RunStatus> run(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        calls.startRun(sid, h, LegacyHandles.VNode.class, v -> v.run, v -> v.legacy.Run());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(runStatus(sid, h));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RUN_STATUS)
    public RunStatus runStatus(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return concurrent(sid, h, v -> v.run.status(v.legacy.IsRunning()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.STOP_RUNNING)
    public ResponseEntity<Void> stopRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        concurrent(sid, h, v -> {
            v.legacy.StopRunning();
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MIN)
    public IntValue pbMin(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, v -> v.legacy.GetPBMin()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_MAX)
    public IntValue pbMax(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, v -> v.legacy.GetPBMax()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.PB_VALUE)
    public IntValue pbValue(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new IntValue(concurrent(sid, h, v -> v.legacy.GetPBValue()));
    }

    @PostMapping(HANDLE + "/" + ApiPaths.FINALIZE_RUNNING)
    public ResponseEntity<Void> finalizeRunning(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        concurrent(sid, h, v -> {
            v.legacy.FinalizeRunning();
            return null;
        });
        return ResponseEntity.noContent().build();
    }

    @PostMapping(HANDLE + "/" + ApiPaths.RESULT)
    public StringTableValue result(@PathVariable("sid") String sid, @PathVariable("h") String h) {
        return new StringTableValue(exclusive(sid, h, v -> v.legacy.GetResult()));
    }
}
