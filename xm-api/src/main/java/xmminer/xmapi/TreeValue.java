package xmminer.xmapi;

// 트리 보기의 줄들(SPEC-20261224-rest-mnode-c45 REQ-12). indents[i]와 lines[i]는 레거시 GetIndentNum(i), GetTreeString(i)입니다.
public record TreeValue(int[] indents, String[] lines) {
}
