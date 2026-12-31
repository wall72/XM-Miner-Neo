package xmminer.xmserver;

import java.util.ListResourceBundle;

/** 서버 화면 문구의 한글 묶음입니다(SPEC-20261231-ui-language-server D-2). */
public class ServerText_Ko extends ListResourceBundle {

    @Override
    protected Object[][] getContents() {
        return new Object[][] {
            { "db.notConnected", "데이터베이스에 접속되어 있지 않습니다." },
            { "db.notConfigured", "DB Extract가 설정되지 않았습니다. 먼저 노드의 속성을 여세요." },
            { "db.badLoginText", "URL, 로그인 ID, 비밀번호에는 '^'나 줄바꿈을 넣을 수 없습니다." },
            { "db.loginNotSaved", "로그인 정보를 저장하지 못했습니다." },
            { "db.settingsNotSaved", "설정 파일을 쓰지 못했습니다." },
            { "db.emptyLogin", "로그인 ID와 비밀번호를 입력하세요." },
            { "db.unreadableLogin", "저장된 비밀번호를 읽지 못했습니다. 노드의 속성을 열어 다시 로그인하세요." },
            { "db.connectFailed", "Oracle 데이터베이스에 접속하지 못했습니다." },
            { "db.connectFailedCode", "Oracle 데이터베이스에 접속하지 못했습니다(오류 코드 %d)." },
            { "db.onlyThin", "Oracle thin URL(%s...)만 지원합니다." },
            { "db.settingsUnreadable", "설정 파일을 읽지 못했습니다." },
            { "db.tableListFailed", "데이터베이스의 테이블 목록을 읽지 못했습니다." },
            { "db.columnListFailed", "테이블의 컬럼 목록을 읽지 못했습니다." },
            { "db.relatedFailed", "관련 테이블을 읽지 못했습니다." },
            { "db.tableDataFailed", "테이블 데이터를 읽지 못했습니다." },
            { "db.sqlFailed", "SQL을 만들지 못했습니다." },
            { "db.previewFailed", "미리보기를 읽지 못했습니다." },
            { "db.errorSql", "DB 오류(코드 %d, SQLState %s)" },
            { "db.errorOther", "DB 오류(%s)" },
            { "db.extractNotConfigured", "DB Extract가 설정되지 않았습니다." },
            { "db.metadataNotWritten", "메타데이터 파일을 쓰지 못했습니다." },
            { "db.columnTypeRequired", "모든 컬럼에는 컬럼 형식이 필요합니다." },
            { "db.columnTypeUnsupported", "지원하지 않는 컬럼 형식입니다." },
            { "db.multipleForeignKeys", "선택한 두 테이블 사이에 외래 키가 둘 이상 있습니다." },
            { "db.tablesNotConnected", "선택한 테이블이 외래 키로 모두 연결되어 있지 않습니다." },
            { "db.tableNameNotPlain", "테이블 이름이 일반 Oracle 식별자가 아닙니다." },
            { "db.tableNameUnknown", "테이블 이름이 이 접속의 테이블 목록에 없습니다." },
            { "db.columnNameNotPlain", "컬럼 이름이 일반 Oracle 식별자가 아닙니다." },
            { "db.columnNameUnknown", "컬럼 이름이 해당 테이블의 컬럼 목록에 없습니다." },
            { "db.listsRequired", "컬럼 목록과 테이블 목록이 필요합니다." },
            { "db.columnNotQualified", "컬럼 이름에는 이 질의의 테이블 이름을 붙여야 합니다." },
            { "db.selectColumn", "컬럼과 그 테이블을 하나 이상 선택하세요." },
            { "db.extractFilesNotWritten", "추출한 데이터 파일이나 인덱스 파일을 쓰지 못했습니다." },
            { "db.extractRowMismatch", "추출한 파일의 행 수가 질의 결과와 다릅니다." },
            { "db.extractNotWritten", "추출한 데이터를 쓰지 못했습니다(%s)." },
            { "db.extractRowDelimiter", "추출이 %d행에서 실패했습니다(값에 ';'나 줄바꿈이 있습니다)." },
            { "db.extractRowCode", "추출이 %d행에서 실패했습니다(오류 코드 %d)." },
            { "db.extractRowError", "추출이 %d행에서 실패했습니다(%s)." },
            { "db.tempFile", "임시 추출 파일을 만들지 못했습니다." },
            { "db.noValue", "(값 없음)" },
            { "progress.preparing", "준비 중..." },
            { "progress.calculating", "계산 중..." },
            { "progress.estimating", "추정 중..." },
            { "progress.finished", "완료!" },
            { "date.am", "오전" },
            { "date.pm", "오후" },
        };
    }
}
