package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;

// XMBCORBAFTable과 같은 시그니처의 REST 프록시(SPEC-20261223-rest-table-vnode REQ-9, REQ-10, D-4, D-8).
public final class RemoteCorbaFTable {

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.FTABLES);
    final RemoteRun run = new RemoteRun(handle);

    public int Initialize(String projectName, String metaFilename) {
        return 0;
    }

    public void Finalize() {
    }

    public int InitializeRunning() {
        return 0;
    }

    public int Run(String columnName) {
        return 0;
    }

    public boolean IsRunning() {
        return false;
    }

    public void StopRunning() {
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

    public String GetPBDescription() {
        return null;
    }

    public void FinalizeRunning() {
    }

    public String[][] GetUniqueValueCount(String columnName) {
        return null;
    }
}
