package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.SessionResponse;

// POST /api/v1/sessions, DELETE /api/v1/sessions/{id}(SPEC-20261223-rest-foundation REQ-7, REQ-8).
// 알 수 없음·닫힘(404)과 한도 초과(429)는 ApiErrorHandler가 응답으로 바꿉니다.
@RestController
public class SessionController {

    private final SessionRegistry registry;

    public SessionController(SessionRegistry registry) {
        this.registry = registry;
    }

    @PostMapping(ApiPaths.SESSIONS)
    public ResponseEntity<SessionResponse> create() {
        return ResponseEntity.status(HttpStatus.CREATED).body(new SessionResponse(registry.create()));
    }

    @DeleteMapping(ApiPaths.SESSIONS + "/{id}")
    public ResponseEntity<Void> close(@PathVariable String id) {
        registry.close(id);
        return ResponseEntity.noContent().build();
    }
}
