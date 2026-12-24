package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NamesRequest;
import xmminer.xmapi.RowsRequest;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;
import xmminer.xmapi.TableOpenRequest;

// XMBCORBATable과 같은 시그니처의 REST 프록시(SPEC-20261223-rest-table-vnode REQ-9, D-4, D-6).
// 실패는 XmApiException(RuntimeException)입니다. projectPath는 보내지만 서버는 앱 홈 경로를 씁니다(REQ-12).
public final class RemoteCorbaTable {

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.TABLES);

    public int Initialize(String projectPath, String projectName, String metaFilename, int id) {
        return handle.open(new TableOpenRequest(projectPath, projectName, metaFilename, id));
    }

    public void Finalize() {
        handle.close();
    }

    public String GetProfile(String name) {
        return handle.call(ApiPaths.PROFILE, new NameRequest(name), StringValue.class, XmRemote.SHORT_CALL).value();
    }

    public String[] GetProfiles(String name) {
        return handle.call(ApiPaths.PROFILES, new NameRequest(name), StringArrayValue.class, XmRemote.SHORT_CALL)
                .value();
    }

    public String[] GetColumnNames() {
        return handle.call(ApiPaths.COLUMN_NAMES, null, StringArrayValue.class, XmRemote.SHORT_CALL).value();
    }

    public int GetNumberOfRows() {
        return handle.call(ApiPaths.NUMBER_OF_ROWS, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    public int SetQueryColumns(String[] columnNames) {
        return handle.call(ApiPaths.QUERY_COLUMNS, new NamesRequest(columnNames), IntValue.class,
                XmRemote.SHORT_CALL).value();
    }

    public String[][] GetRows(int nStart, int nRows) {
        return handle.call(ApiPaths.ROWS, new RowsRequest(nStart, nRows), StringTableValue.class,
                XmRemote.SHORT_CALL).value();
    }

    public String[][] GetAllRows() {
        return handle.call(ApiPaths.ALL_ROWS, null, StringTableValue.class, XmRemote.LONG_CALL).value();
    }

    public void SaveAllRows() {
        handle.call(ApiPaths.SAVE_ALL_ROWS, null, null, XmRemote.LONG_CALL);
    }
}
