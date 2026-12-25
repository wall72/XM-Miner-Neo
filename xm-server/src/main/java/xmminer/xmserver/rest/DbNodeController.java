package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;

// DB X노드(XMBXNodeDB) 핸들 엔드포인트의 골격(SPEC-20261225-rest-db-node Plan 2).
@RestController
public class DbNodeController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.DBNODES;
    static final String HANDLE = HANDLES + "/{h}";

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public DbNodeController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.DbNode(factory.newDbNode()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }
}
