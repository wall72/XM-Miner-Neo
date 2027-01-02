package xmminer.xmapi;

// 새 컬럼 이름·수식 검사 결과의 code(SPEC-20270102-column-compute REQ-3, D-5~D-8, D-11).
// 입력한 글자는 싣지 않고 code와 위치만 돌려줍니다. 화면 문구는 클라이언트가 code로 고릅니다.
public final class ComputeCodes {

    public static final String OK = "OK";

    // 이름 오류. 위치는 -1입니다.
    public static final int NO_POSITION = -1;
    public static final String NAME_EMPTY = "NAME_EMPTY";
    // [ ] ^, 제어 문자, 앞뒤 공백, 메타 파일에 그대로 적을 수 없는 글자.
    public static final String NAME_INVALID = "NAME_INVALID";
    public static final String NAME_DUPLICATE = "NAME_DUPLICATE";
    public static final String NAME_RESERVED = "NAME_RESERVED";

    // 수식 오류. 위치는 0부터 센 글자(UTF-16) 위치입니다.
    public static final String FORMULA_EMPTY = "FORMULA_EMPTY";
    public static final String FORMULA_TOO_LONG = "FORMULA_TOO_LONG";
    public static final String FORMULA_TOO_DEEP = "FORMULA_TOO_DEEP";
    public static final String FORMULA_CONTROL_CHARACTER = "FORMULA_CONTROL_CHARACTER";
    public static final String FORMULA_SYNTAX = "FORMULA_SYNTAX";
    // 수식이 중간에 끝남(닫히지 않은 [는 그 [의 위치).
    public static final String FORMULA_INCOMPLETE = "FORMULA_INCOMPLETE";
    // double로 나타낼 수 없이 큰 상수.
    public static final String FORMULA_BAD_NUMBER = "FORMULA_BAD_NUMBER";
    public static final String FORMULA_UNKNOWN_COLUMN = "FORMULA_UNKNOWN_COLUMN";
    public static final String FORMULA_UNKNOWN_FUNCTION = "FORMULA_UNKNOWN_FUNCTION";
    public static final String FORMULA_ARGUMENT_COUNT = "FORMULA_ARGUMENT_COUNT";

    private ComputeCodes() {
    }
}
