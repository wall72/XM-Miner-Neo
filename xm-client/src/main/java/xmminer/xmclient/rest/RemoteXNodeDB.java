package xmminer.xmclient.rest;

import xmminer.xmapi.DbSettings;

// DB X노드 REST 프록시의 골격(SPEC-20261225-rest-db-node Plan 6).
public final class RemoteXNodeDB {

    public void connect(String project, String url, String loginId, String password, boolean resetSettings)
            throws DbNodeException {
    }

    public void connectSaved(String project) throws DbNodeException {
    }

    public void dbDisConnect() {
    }

    public String[] loginInfo(String project) throws DbNodeException {
        return null;
    }

    public String[] getTableNames() {
        return null;
    }

    public String[] getColumnAll(String table) {
        return null;
    }

    public String[] getColumnList(String table) {
        return null;
    }

    public String[] getFKTable(String table) {
        return null;
    }

    public String[][] sqlGenView(String table, int rowSet) {
        return new String[][] {{"none"}};
    }

    public String[][] sqlQuery(String table) {
        return null;
    }

    public String getSql(String[] columns, String[] tables) throws DbNodeException {
        return "";
    }

    public String[][] sqlGenPreview(String[] columns, String[] tables, int rowSet) throws DbNodeException {
        return new String[][] {{"NONE"}};
    }

    public DbSettings settings(String project) throws DbNodeException {
        return new DbSettings(new String[0], new String[0], new String[0]);
    }

    public void saveSettings(String project, String[] columns, String[] types, String[] tables, int index,
            int treeRow) throws DbNodeException {
    }

    public void InitRunning() {
    }

    public int Run(String project, int index) {
        return 1;
    }

    public String GetRunError() {
        return null;
    }

    public boolean StopRunning() {
        return false;
    }

    public boolean IsRunning() {
        return false;
    }

    public int GetPBMin() {
        return 0;
    }

    public int GetPBMax() {
        return 0;
    }

    public int GetPBValue() {
        return 0;
    }
}
