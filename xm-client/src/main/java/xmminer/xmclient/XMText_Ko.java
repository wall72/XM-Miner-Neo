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
	{ "popup.properties", "설정" },
	{ "popup.rename", "이름 바꾸기" },
	{ "popup.addData", "데이터 추가" },
	{ "popup.runAlone", "단독 실행" },
	{ "popup.runToHere", "여기까지 실행" },
	{ "popup.connect", "연결" },
	{ "popup.showResult", "결과 보기" },
	{ "popup.showRule", "규칙 보기" },
	{ "popup.showTree", "트리 보기" },
	{ "popup.resultLearn", "학습 결과" },
	{ "popup.resultTest", "테스트 결과" },
	{ "notice.initError", "초기화 오류" },
	{ "notice.noInput", "연결된 입력 노드가 없습니다." },
	{ "notice.dataNotPrepared", "데이터가 준비되지 않았습니다." },
	{ "notice.cannotGetSchema", "%s의 스키마를 가져올 수 없습니다." },
	{ "about.title", "정보" },
	{ "about.ok", "확인" },
	{ "start.failed", "XM-Miner의 내장 서버를 시작할 수 없습니다." },
	{ "appHome.failed", "앱 홈을 준비할 수 없습니다: %s (%s)" },
	{ "appHome.missingResource", "함께 배포한 파일이 없습니다: %s" },
    };
  }
}
