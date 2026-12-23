package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;

// XMBDialogVNode와 같은 시그니처의 REST 프록시(SPEC-20261223-rest-table-vnode REQ-9, REQ-10, D-4, D-8).
public final class RemoteDialogVNode {

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.VNODES);
    final RemoteRun run = new RemoteRun(handle);

    public int Initialize(String projectName, String metaFilename) {
        return 0;
    }

    public void Finalize() {
    }

    public int InitializeRunning() {
        return 0;
    }

    public int Run() {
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

    public void FinalizeRunning() {
    }

    public String[][] GetResult() {
        return null;
    }
}
