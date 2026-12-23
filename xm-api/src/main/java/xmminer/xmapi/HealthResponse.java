package xmminer.xmapi;

// GET /api/v1/health 응답(SPEC-20261223-rest-foundation REQ-4).
public record HealthResponse(String status, String apiVersion) {
}
