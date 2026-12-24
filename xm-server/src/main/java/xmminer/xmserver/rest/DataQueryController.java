package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;

// 질의 노드(XMBDNodeDataQuery) 핸들 엔드포인트(SPEC-20261224-rest-dnode-query REQ-1~REQ-8).
@RestController
public class DataQueryController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.DATAQUERIES;

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public DataQueryController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.DataQuery(factory.newDataQuery()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }
}
