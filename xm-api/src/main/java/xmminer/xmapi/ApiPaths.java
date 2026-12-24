package xmminer.xmapi;

// REST 경로와 API 버전(SPEC-20261223-rest-foundation REQ-4, REQ-7, D-3).
// 핸들 경로는 /sessions/{세션}/{종류}/{핸들}/{메서드}이고, 메서드마다 경로 하나를 둡니다
// (SPEC-20261223-rest-table-vnode REQ-3, REQ-5, REQ-7, D-5).
public final class ApiPaths {

    public static final String API_VERSION = "1";
    public static final String BASE = "/api/v1";
    public static final String HEALTH = BASE + "/health";
    public static final String SESSIONS = BASE + "/sessions";

    // 핸들 종류: 표(XMBCORBATable), F표(XMBCORBAFTable), V노드(XMBDialogVNode).
    public static final String TABLES = "tables";
    public static final String FTABLES = "ftables";
    public static final String VNODES = "vnodes";

    // 핸들 메서드 경로 조각. 레거시 메서드 이름과 하나씩 대응합니다.
    public static final String COLUMN_NAMES = "column-names";
    public static final String NUMBER_OF_ROWS = "number-of-rows";
    public static final String PROFILE = "profile";
    public static final String PROFILES = "profiles";
    public static final String QUERY_COLUMNS = "query-columns";
    public static final String ROWS = "rows";
    public static final String ALL_ROWS = "all-rows";
    public static final String SAVE_ALL_ROWS = "save-all-rows";
    public static final String INITIALIZE_RUNNING = "initialize-running";
    public static final String RUN = "run";
    // 실행 상태와 레거시 IsRunning 값을 함께 돌려줍니다.
    public static final String RUN_STATUS = "run-status";
    public static final String STOP_RUNNING = "stop-running";
    public static final String PB_MIN = "pb-min";
    public static final String PB_MAX = "pb-max";
    public static final String PB_VALUE = "pb-value";
    public static final String PB_DESCRIPTION = "pb-description";
    public static final String FINALIZE_RUNNING = "finalize-running";
    public static final String UNIQUE_VALUE_COUNT = "unique-value-count";
    public static final String RESULT = "result";

    // 파일 X노드(XMBXNodeFile) 핸들 종류와 메서드 경로 조각(SPEC-20261224-rest-file-xnode REQ-1~REQ-11, D-2).
    // rows·run·run-status·stop-running은 위의 조각을 함께 씁니다.
    public static final String XNODEFILES = "xnodefiles";
    public static final String PROJECT_INFO = "project-info";
    public static final String DIRECTORY_INFO = "directory-info";
    public static final String DATE_PATTERNS = "date-patterns";
    public static final String LINES = "lines";
    public static final String NEXT_LINES = "next-lines";
    public static final String PREVIOUS_LINES = "previous-lines";
    public static final String PARSE_HEADER_FILE = "parse-header-file";
    public static final String PARSE = "parse";
    public static final String SET_ALL_INFO = "set-all-info";
    public static final String ALL_INFO = "all-info";
    public static final String CREATE_METAFILE = "create-metafile";
    public static final String PROCESSED_RATE = "processed-rate";
    public static final String UPLOAD = "upload";

    // 분할·샘플링 데이터 노드 핸들 종류와 메서드 경로 조각(SPEC-20261224-rest-dnode-split REQ-1~REQ-12, D-5).
    // run·run-status·stop-running·pb-*는 위의 조각을 함께 씁니다.
    public static final String PARTITIONINGS = "partitionings";
    public static final String SAMPLINGS = "samplings";
    public static final String FILE_STATUS = "file-status";
    public static final String COLUMN_LIST = "column-list";
    public static final String CLOSE = "close";
    public static final String NUM_TO_PER = "num-to-per";
    public static final String PER_TO_NUM = "per-to-num";
    public static final String K_VALUE = "k-value";
    public static final String TOTAL_ROWS = "total-rows";
    public static final String SELECTED_INDEX = "selected-index";
    public static final String TRAINING_NUMBER = "training-number";
    public static final String VALIDATION_NUMBER = "validation-number";
    public static final String TRAINING_VALUE = "training-value";
    public static final String VALIDATION_VALUE = "validation-value";
    public static final String SAMPLING_NUMBER = "sampling-number";
    public static final String CHECK_BOX_VALUE = "check-box-value";
    public static final String CLUSTERING_NUMBER = "clustering-number";

    private ApiPaths() {
    }

    public static String session(String sessionId) {
        return SESSIONS + "/" + sessionId;
    }

    // 핸들을 여는 경로(POST)입니다.
    public static String handles(String sessionId, String kind) {
        return session(sessionId) + "/" + kind;
    }

    // 핸들을 닫는 경로(DELETE)입니다.
    public static String handle(String sessionId, String kind, String handleId) {
        return handles(sessionId, kind) + "/" + handleId;
    }

    public static String call(String sessionId, String kind, String handleId, String method) {
        return handle(sessionId, kind, handleId) + "/" + method;
    }
}
