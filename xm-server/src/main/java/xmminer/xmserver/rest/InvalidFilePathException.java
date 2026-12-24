package xmminer.xmserver.rest;

// 허용하지 않는 FilePath나 업로드 이름(SPEC-20261224-rest-file-xnode REQ-4, REQ-10, D-6). 응답은 400
// INVALID_FILE_PATH입니다. 경로 값은 메시지에 싣지 않습니다.
public final class InvalidFilePathException extends RuntimeException {

    public InvalidFilePathException() {
        super("File path is not allowed.");
    }
}
