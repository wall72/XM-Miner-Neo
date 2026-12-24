package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;

// 계산 노드(XMBDNodeCalculate) 핸들 엔드포인트(SPEC-20261224-rest-dnode-query REQ-1~REQ-8).
@RestController
public class CalculateController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.CALCULATES;

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public CalculateController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.Calculate(factory.newCalculate()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }
}
