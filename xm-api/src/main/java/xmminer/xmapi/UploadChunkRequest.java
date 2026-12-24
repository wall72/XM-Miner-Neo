package xmminer.xmapi;

// 업로드 조각(SPEC-20261224-rest-file-xnode REQ-9, REQ-10, D-7). data는 원본 바이트이고 JSON에서는 base64 문자열입니다.
// offset은 이 조각이 원본에서 시작하는 위치이고, last가 true인 조각을 받으면 서버가 파일을 제자리로 옮깁니다.
public record UploadChunkRequest(String name, long offset, byte[] data, boolean last) {
}
