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
    // 노드 상태를 바꾸지 않고 헤더 파일만 읽습니다(SPEC-20261230-file-extractor-fixes REQ-8, REQ-15).
    public static final String READ_HEADER_FILE = "read-header-file";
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

    // 열 선택·계산·질의 데이터 노드 핸들 종류와 메서드 경로 조각(SPEC-20261224-rest-dnode-query REQ-1~REQ-12).
    // file-status·column-list·close·run·run-status·stop-running·pb-*는 위의 조각을 함께 씁니다.
    public static final String COLUMNSELECTS = "columnselects";
    public static final String CALCULATES = "calculates";
    public static final String DATAQUERIES = "dataqueries";
    // 열 선택 노드 Run의 색인 갱신(SPEC-20261225-file-node-row-count REQ-6).
    public static final String REFRESH_ROW_INDEX = "refresh-row-index";
    public static final String COLUMN_TYPE = "column-type";
    public static final String AVERAGE_VALUE = "average-value";
    public static final String MAX_VALUE = "max-value";
    public static final String MIN_VALUE = "min-value";
    public static final String MAX_FREQ_VALUE = "max-freq-value";
    public static final String MISS_PERCENT = "miss-percent";
    public static final String NEW_COLUMN_LIST = "new-column-list";
    public static final String CAL_DIALOG_OPEN = "cal-dialog-open";
    public static final String CAL_COLUMN_LIST = "cal-column-list";
    public static final String CAL_COLUMN_TYPE = "cal-column-type";
    public static final String CAL_OPTION_LIST = "cal-option-list";
    public static final String RESULT_VALUE = "result-value";
    public static final String SAVE_META_DATA = "save-meta-data";
    // 질의 노드를 그래프에서 실행한 뒤의 출력 메타 갱신. save-meta-data와 달리 출력의 통계를 남깁니다.
    public static final String SAVE_RUN_META_DATA = "save-run-meta-data";
    public static final String READ_STATUS = "read-status";
    public static final String DATA = "data";
    public static final String FILTER_VALUE_QUERY_INIT = "filter-value-query-init";
    public static final String FILTER_VALUE_READ_STATUS = "filter-value-read-status";
    public static final String SET_FILTER_VALUE = "set-filter-value";
    public static final String FILTER_VALUE_QUERY_CLOSE = "filter-value-query-close";
    public static final String FILTER_VALUE = "filter-value";
    public static final String FREQUENCY_VALUE = "frequency-value";
    public static final String PERCENT_VALUE = "percent-value";
    public static final String QUERY_ARRAY = "query-array";
    public static final String NEW_ROW_SET = "new-row-set";
    public static final String TRANS_STATUS = "trans-status";

    // 신경망 모델 노드 핸들 종류와 메서드 경로 조각(SPEC-20261224-rest-mnode-neural REQ-1~REQ-12).
    // profile·run·run-status·stop-running·pb-*는 위의 조각을 함께 씁니다.
    public static final String NEURALNETWORKS = "neuralnetworks";
    public static final String SET_PROFILE = "set-profile";
    public static final String SET_PROFILES = "set-profiles";
    public static final String SET_SCHEMA = "set-schema";
    public static final String PARAMETER_FILE_NAME = "parameter-file-name";
    public static final String PROJECT_NAME = "project-name";
    public static final String TSS_VALUE = "tss-value";

    // C4.5 모델 노드 핸들 종류와 메서드 경로 조각(SPEC-20261224-rest-mnode-c45 REQ-1~REQ-12).
    // run·run-status·stop-running·pb-*는 위의 조각을 함께 씁니다.
    public static final String C45S = "c45s";
    public static final String META_READ = "meta-read";
    public static final String META_WRITE = "meta-write";
    public static final String METHOD_STATUS = "method-status";
    public static final String TREE = "tree";

    // 회귀 모델 노드 핸들 종류(SPEC-20261224-rest-mnode-regression REQ-1~REQ-12).
    // set-schema·run·run-status·stop-running·pb-*·result는 위의 조각을 함께 씁니다.
    public static final String REGRESSIONS = "regressions";

    // 연관·순차 규칙 모델 노드 핸들 종류와 메서드 경로 조각(SPEC-20261225-rest-mnode-rules REQ-1~REQ-12).
    // meta-read·meta-write·run·run-status·stop-running·pb-*는 위의 조각을 함께 씁니다.
    public static final String ASSOCIATIONRULES = "associationrules";
    public static final String SEQUENCERULES = "sequencerules";
    public static final String RULE_STATUS = "rule-status";
    public static final String TRANS_NUMBER = "trans-number";

    // DB X노드(XMBXNodeDB) 핸들 종류와 메서드 경로 조각(SPEC-20261225-rest-db-node REQ-1~REQ-12).
    // column-list·initialize-running·run·run-status·stop-running·pb-*는 위의 조각을 함께 씁니다.
    public static final String DBNODES = "dbnodes";
    public static final String CONNECT = "connect";
    public static final String CONNECT_SAVED = "connect-saved";
    public static final String DISCONNECT = "disconnect";
    public static final String LOGIN_INFO = "login-info";
    public static final String TABLE_NAMES = "table-names";
    public static final String COLUMN_DETAILS = "column-details";
    public static final String RELATED_TABLES = "related-tables";
    public static final String TABLE_VIEW = "table-view";
    public static final String TABLE_ROWS = "table-rows";
    public static final String SQL = "sql";
    public static final String PREVIEW = "preview";
    public static final String SETTINGS = "settings";
    public static final String SAVE_SETTINGS = "save-settings";
    public static final String RUN_ERROR = "run-error";

    // Column Compute 데이터 노드 핸들 종류와 메서드 경로 조각(SPEC-20270102-column-compute REQ-2~REQ-4, REQ-7).
    // file-status·column-list·column-type·settings·save-settings·run·run-status·stop-running·pb-*는 위의 조각을 함께
    // 씁니다.
    public static final String COLUMNCOMPUTES = "columncomputes";
    public static final String CHECK_SETTINGS = "check-settings";

    // Episode Rule 모델 노드 핸들 종류(SPEC-20270102-episode-rule REQ-2~REQ-4, REQ-7). 메서드 조각은 Column Compute와
    // 같습니다.
    public static final String EPISODERULES = "episoderules";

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
