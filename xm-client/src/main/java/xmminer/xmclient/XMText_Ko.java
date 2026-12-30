package xmminer.xmclient;

import java.util.ListResourceBundle;

public class XMText_Ko extends ListResourceBundle
{
  @Override
  protected Object[][] getContents()
  {
    return new Object[][]{
	{ "node.fileExtract", "파일추출" },
	{ "node.dbExtract", "DB추출" },
	{ "node.sampling", "데이터 추출" },
	{ "node.partitioning", "데이터 분할" },
	{ "node.calculate", "컬럼 생성" },
	{ "node.columnSelect", "컬럼 선택" },
	{ "node.dataQuery", "데이터 선택" },
	{ "node.regression", "회귀분석" },
	{ "node.association", "연관규칙" },
	{ "node.sequence", "순차패턴규칙" },
	{ "node.c45", "C4.5" },
	{ "node.neuralNetwork", "인공신경망" },
	{ "node.data", "데이터" },
	{ "about.title","정보" },
	{ "about.ok", "확인" },
	{ "start.failed","XM-Miner의 내장 서버를 시작할 수 없습니다." },
	{ "appHome.failed", "앱 홈을 준비할 수 없습니다: %s (%s)" },
	{ "appHome.missingResource", "함께 배포한 파일이 없습니다: %s" },
    };
  }
}
