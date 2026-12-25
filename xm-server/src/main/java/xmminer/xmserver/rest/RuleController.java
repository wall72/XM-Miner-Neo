package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import xmminer.xmapi.HandleResponse;

// 연관·순차 규칙 모델 노드 핸들 엔드포인트의 공통 부분(SPEC-20261225-rest-mnode-rules REQ-1~REQ-9).
abstract class RuleController<H extends LegacyHandles.Rule> {

    final HandleCalls calls;
    final LegacyFactory factory;
    private final Class<H> type;

    RuleController(HandleCalls calls, LegacyFactory factory, Class<H> type) {
        this.calls = calls;
        this.factory = factory;
        this.type = type;
    }

    abstract H newHandle();

    @PostMapping("")
    public ResponseEntity<HandleResponse> open(@PathVariable("sid") String sid) {
        String h = calls.open(sid, this::newHandle);
        return ResponseEntity.status(HttpStatus.CREATED).body(new HandleResponse(h, 0));
    }
}
