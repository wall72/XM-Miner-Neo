package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;

// C4.5 모델 노드(XMBMNodeC45) 핸들 엔드포인트(SPEC-20261224-rest-mnode-c45 REQ-1~REQ-9).
@RestController
public class C45Controller {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.C45S;

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public C45Controller(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.C45(factory.newC45()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }
}
