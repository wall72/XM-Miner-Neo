package xmminer.xmapi;

// REST 경로와 API 버전(SPEC-20261223-rest-foundation REQ-4, REQ-7, D-3).
public final class ApiPaths {

    public static final String API_VERSION = "1";
    public static final String BASE = "/api/v1";
    public static final String HEALTH = BASE + "/health";
    public static final String SESSIONS = BASE + "/sessions";

    private ApiPaths() {
    }

    public static String session(String sessionId) {
        return SESSIONS + "/" + sessionId;
    }
}
