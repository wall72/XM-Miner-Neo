package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;

// XMBCORBATable과 같은 시그니처의 REST 프록시(SPEC-20261223-rest-table-vnode REQ-9, D-4, D-6).
public final class RemoteCorbaTable {

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.TABLES);

    public int Initialize(String projectPath, String projectName, String metaFilename, int id) {
        return 0;
    }

    public void Finalize() {
    }

    public String GetProfile(String name) {
        return null;
    }

    public String[] GetProfiles(String name) {
        return null;
    }

    public String[] GetColumnNames() {
        return null;
    }

    public int GetNumberOfRows() {
        return 0;
    }

    public int SetQueryColumns(String[] columnNames) {
        return 0;
    }

    public String[][] GetRows(int nStart, int nRows) {
        return null;
    }

    public String[][] GetAllRows() {
        return null;
    }

    public void SaveAllRows() {
    }
}
