package xmminer.xmlib;

// 그래프 요소 실행 결과 상수입니다. 서버가 클라이언트의 XMGraphElement를 참조하지 않도록
// XMGraphElement.XMGESTAT_RUN_* 값을 그대로 옮겼습니다.
// @cc:careful 클라이언트 xm-client/src/main/java/xmminer/xmclient/xmgraph/XMGraphElement.java의
// XMGESTAT_RUN_NORUN/SUCCESS/ERROR는 이 상수의 별칭입니다. 값을 바꾸면 클라이언트도 함께 바뀝니다.
public final class XMGEStatus
{
  public static final int RUN_NORUN   = 1;
  public static final int RUN_SUCCESS = 0;
  public static final int RUN_ERROR   = -1;

  private XMGEStatus()
  {
  }
}
