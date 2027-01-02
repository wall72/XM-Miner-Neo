package xmminer.xmapi;

// Episode Rule 노드의 설정 검사 code, 시간 창의 단위, 실행 결과 값(SPEC-20270102-episode-rule REQ-3, REQ-5, REQ-6).
public final class EpisodeCodes {

    // 설정 검사(check-settings)의 code입니다.
    public static final String OK = "OK";
    // 시간 필드: 비었음, 입력에 없는 컬럼, INTEGER나 DATE가 아님.
    public static final String TIME_EMPTY = "TIME_EMPTY";
    public static final String TIME_UNKNOWN = "TIME_UNKNOWN";
    public static final String TIME_TYPE = "TIME_TYPE";
    // 이벤트 필드: 비었음, 입력에 없는 컬럼.
    public static final String EVENT_EMPTY = "EVENT_EMPTY";
    public static final String EVENT_UNKNOWN = "EVENT_UNKNOWN";
    // 시간 창의 폭: 양의 정수가 아님, 단위를 곱한 값이 2,147,483,647을 넘음, 모르는 단위.
    public static final String WINDOW_INVALID = "WINDOW_INVALID";
    public static final String WINDOW_TOO_LARGE = "WINDOW_TOO_LARGE";
    public static final String UNIT_INVALID = "UNIT_INVALID";
    // 백분율: 0~100의 수(소수 6자리까지)가 아님.
    public static final String FREQUENCY_INVALID = "FREQUENCY_INVALID";
    public static final String CONFIDENCE_INVALID = "CONFIDENCE_INVALID";
    // 최대 길이가 2~8이 아님.
    public static final String LENGTH_INVALID = "LENGTH_INVALID";

    // 시간 창의 단위입니다. 일반 정수 컬럼에서 SECOND는 값 1입니다.
    public static final String SECOND = "SECOND";
    public static final String MINUTE = "MINUTE";
    public static final String HOUR = "HOUR";
    public static final String DAY = "DAY";

    // file-status(0~2), save-settings(0~1), 실행 상태의 result(모두)입니다. 0이 아니면 이전 결과는 그대로입니다.
    public static final int RESULT_OK = 0;
    public static final int RESULT_FAILED = 1;
    // 입력의 컬럼 이름이나 타입이 설정을 저장할 때와 다릅니다.
    public static final int RESULT_CHANGED = 2;
    public static final int RESULT_STOPPED = 3;
    // 시각이 비었거나 정수가 아닌 행이 있습니다.
    public static final int RESULT_BAD_TIME = 4;
    // 이벤트가 빈 행이 있습니다.
    public static final int RESULT_EMPTY_EVENT = 5;
    // 한도를 넘었습니다(D-11): 입력 행, 이벤트 종류, 시간 창, 후보 누계, 결과 행.
    public static final int RESULT_LIMIT_ROWS = 6;
    public static final int RESULT_LIMIT_EVENTS = 7;
    public static final int RESULT_LIMIT_WINDOWS = 8;
    public static final int RESULT_LIMIT_CANDIDATES = 9;
    public static final int RESULT_LIMIT_RULES = 10;

    private EpisodeCodes() {
    }
}
