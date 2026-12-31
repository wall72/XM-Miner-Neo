package xmminer.xmclient.rest;

import java.time.Duration;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.DbConnectRequest;
import xmminer.xmapi.DbLoginInfo;
import xmminer.xmapi.DbQueryRequest;
import xmminer.xmapi.DbRunRequest;
import xmminer.xmapi.DbSaveRequest;
import xmminer.xmapi.DbSettings;
import xmminer.xmapi.DbTableViewRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;
import xmminer.xmclient.XMText;

// DB X노드 REST 프록시(SPEC-20261225-rest-db-node REQ-1, REQ-10~REQ-12). 메서드 이름은 레거시 객체를 따릅니다.
// 핸들은 첫 서버 호출에서 열고 닫지 않습니다(접속은 재접속·Run 끝·창 닫기에서 닫힙니다).
public final class RemoteXNodeDB {

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.DBNODES);
    private final RemoteRun run = new RemoteRun(handle);
    // 실행 요청이 거절된 이유입니다. 없으면 GetRunError가 서버에 묻습니다.
    private volatile String rejected;

    // 진행 스레드와 실행 스레드가 함께 부르므로 한 번만 엽니다.
    private synchronized void ensureOpen() {
        if (!handle.isOpen()) {
            handle.open(null);
        }
    }

    private <T> T call(String method, Object body, Class<T> type, Duration timeout) {
        ensureOpen();
        return handle.call(method, body, type, timeout);
    }

    // DB_FAILED의 문구는 서버가 만든 것입니다. 그 밖은 code만 보입니다.
    private static String reason(XmApiException e) {
        if (ErrorCodes.DB_FAILED.equals(e.code())) {
            return e.getLocalizedMessage();
        }
        return ErrorCodes.UNAVAILABLE.equals(e.code()) ? XMText.get("db.server.unreachable")
                : XMText.format("db.server.requestFailed", e.code());
    }

    private <T> T request(String method, Object body, Class<T> type) throws DbNodeException {
        try {
            return call(method, body, type, XmRemote.LONG_CALL);
        } catch (XmApiException e) {
            throw new DbNodeException(reason(e));
        }
    }

    public void connect(String project, String url, String loginId, String password, boolean resetSettings)
            throws DbNodeException {
        request(ApiPaths.CONNECT, new DbConnectRequest(project, url, loginId, password, resetSettings), null);
    }

    public void connectSaved(String project) throws DbNodeException {
        request(ApiPaths.CONNECT_SAVED, new NameRequest(project), null);
    }

    // 닫기 실패는 알릴 곳이 없습니다. 서버의 접속은 다음 접속이나 앱 종료에서 닫힙니다.
    public void dbDisConnect() {
        if (!handle.isOpen()) {
            return;
        }
        try {
            call(ApiPaths.DISCONNECT, null, null, XmRemote.SHORT_CALL);
        } catch (XmApiException e) {
            // 위의 설명대로입니다.
        }
    }

    // {URL, 로그인 ID}. 저장된 것이 없으면 null입니다.
    public String[] loginInfo(String project) throws DbNodeException {
        DbLoginInfo info = request(ApiPaths.LOGIN_INFO, new NameRequest(project), DbLoginInfo.class);
        return info.url() == null ? null : new String[] {info.url(), info.loginId()};
    }

    // 아래 조회는 레거시처럼 실패를 null(또는 "none")로 알립니다.
    private String[] names(String method, Object body) {
        try {
            return request(method, body, StringArrayValue.class).value();
        } catch (DbNodeException e) {
            return null;
        }
    }

    private String[][] table(String method, Object body) {
        try {
            return request(method, body, StringTableValue.class).value();
        } catch (DbNodeException e) {
            return null;
        }
    }

    public String[] getTableNames() {
        return names(ApiPaths.TABLE_NAMES, null);
    }

    public String[] getColumnAll(String table) {
        return names(ApiPaths.COLUMN_DETAILS, new NameRequest(table));
    }

    public String[] getColumnList(String table) {
        return names(ApiPaths.COLUMN_LIST, new NameRequest(table));
    }

    public String[] getFKTable(String table) {
        return names(ApiPaths.RELATED_TABLES, new NameRequest(table));
    }

    public String[][] sqlGenView(String table, int rowSet) {
        String[][] rows = table(ApiPaths.TABLE_VIEW, new DbTableViewRequest(table, rowSet));
        return rows == null ? new String[][] {{"none"}} : rows;
    }

    public String[][] sqlQuery(String table) {
        return table(ApiPaths.TABLE_ROWS, new NameRequest(table));
    }

    public String getSql(String[] columns, String[] tables) throws DbNodeException {
        return request(ApiPaths.SQL, new DbQueryRequest(columns, tables, 1), StringValue.class).value();
    }

    public String[][] sqlGenPreview(String[] columns, String[] tables, int rowSet) throws DbNodeException {
        return request(ApiPaths.PREVIEW, new DbQueryRequest(columns, tables, rowSet), StringTableValue.class)
                .value();
    }

    public DbSettings settings(String project) throws DbNodeException {
        return request(ApiPaths.SETTINGS, new NameRequest(project), DbSettings.class);
    }

    public void saveSettings(String project, String[] columns, String[] types, String[] tables, int index,
            int treeRow) throws DbNodeException {
        request(ApiPaths.SAVE_SETTINGS, new DbSaveRequest(project, columns, types, tables, index, treeRow), null);
    }

    // ---- 실행 ----

    // 실행 스레드를 띄우기 전에 부릅니다. 실패하면 XmApiException입니다.
    public void InitRunning() {
        rejected = null;
        call(ApiPaths.INITIALIZE_RUNNING, null, null, XmRemote.SHORT_CALL);
    }

    // 원격 실행이 끝날 때까지 기다립니다. 0 성공, 1 실행 안 함, -1 실패입니다.
    public int Run(String project, int index) {
        try {
            ensureOpen();
            return run.run(new DbRunRequest(project, index));
        } catch (XmApiException e) {
            rejected = reason(e);
            return RunStates.FAILED_RESULT;
        }
    }

    public String GetRunError() {
        String reason = rejected;
        if (reason != null) {
            return reason;
        }
        try {
            return call(ApiPaths.RUN_ERROR, null, StringValue.class, XmRemote.SHORT_CALL).value();
        } catch (XmApiException e) {
            return reason(e);
        }
    }

    // false면 서버가 중지를 받지 않았습니다. 요청이 실패하면 XmApiException입니다.
    public boolean StopRunning() {
        return handle.isOpen()
                && call(ApiPaths.STOP_RUNNING, null, BooleanValue.class, XmRemote.SHORT_CALL).value();
    }

    public boolean IsRunning() {
        try {
            return handle.isOpen() && run.isRunning();
        } catch (XmApiException e) {
            return false;
        }
    }

    private int intCall(String method) {
        return call(method, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    public int GetPBMin() {
        return intCall(ApiPaths.PB_MIN);
    }

    public int GetPBMax() {
        return intCall(ApiPaths.PB_MAX);
    }

    public int GetPBValue() {
        return intCall(ApiPaths.PB_VALUE);
    }
}
