package xmminer.xmserver.rest;

// 레거시 FaultDataException을 호출한 엔드포인트에 따라 나눈 것(SPEC-20261224-rest-file-xnode REQ-5, D-5).
// getRows는 열 수가 정해지기 전(409 COLUMNS_NOT_SET), getDefaultNextLines·getDefaultPreviousLines는 getLines 전
// (409 PREVIEW_NOT_STARTED)입니다. 레거시 메시지(한글 포함)는 싣지 않습니다.
final class FileNodeFaultException extends RuntimeException {

    final ApiError error;

    private FileNodeFaultException(ApiError error) {
        super(error.body.message());
        this.error = error;
    }

    static FileNodeFaultException columnsNotSet() {
        return new FileNodeFaultException(ApiError.COLUMNS_NOT_SET);
    }

    static FileNodeFaultException previewNotStarted() {
        return new FileNodeFaultException(ApiError.PREVIEW_NOT_STARTED);
    }
}
