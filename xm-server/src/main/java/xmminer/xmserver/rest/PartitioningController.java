package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;

// 분할 노드(XMBDNodePartitioning) 핸들 엔드포인트의 골격입니다(SPEC-20261224-rest-dnode-split Plan 2).
@RestController
public class PartitioningController {

    static final String HANDLES = ApiPaths.SESSIONS + "/{sid}/" + ApiPaths.PARTITIONINGS;

    private final HandleCalls calls;
    private final LegacyFactory factory;

    public PartitioningController(HandleCalls calls, LegacyFactory factory) {
        this.calls = calls;
        this.factory = factory;
    }

    @PostMapping(HANDLES)
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, () -> new LegacyHandles.Partitioning(factory.newPartitioning()));
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }
}
