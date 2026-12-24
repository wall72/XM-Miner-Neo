package xmminer.xmapi;

// info 하나를 보내거나 돌려받는 본문(SPEC-20261224-rest-file-xnode REQ-11, D-1): setAllInfo·getAllInfo의 요청과
// info를 바꾸는 호출(parcing, parcingHeaderFile)의 응답입니다. value가 null이면 레거시 info도 null입니다.
public record XNodeFileInfoValue(XNodeFileInfoDto value) {
}
