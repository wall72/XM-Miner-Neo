package xmminer.xmclient;

import java.util.ListResourceBundle;

public class XMText_Ko extends ListResourceBundle
{
  @Override
  protected Object[][] getContents()
  {
    return new Object[][]{
	{ "about.title", "정보" },
	{ "about.ok", "확인" },
	{ "start.failed","XM-Miner의 내장 서버를 시작할 수 없습니다." },
	{ "appHome.failed", "앱 홈을 준비할 수 없습니다: %s (%s)" },
	{ "appHome.missingResource", "함께 배포한 파일이 없습니다: %s" },
    };
  }
}
