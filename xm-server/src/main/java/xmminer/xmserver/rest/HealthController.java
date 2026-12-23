package xmminer.xmserver.rest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HealthResponse;

// GET /api/v1/health(SPEC-20261223-rest-foundation REQ-4, D-6). Actuator 대신 이 엔드포인트만 둡니다.
@RestController
public class HealthController {

    @GetMapping(ApiPaths.HEALTH)
    public HealthResponse health() {
        return new HealthResponse("UP", ApiPaths.API_VERSION);
    }
}
