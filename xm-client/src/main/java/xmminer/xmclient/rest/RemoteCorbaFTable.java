package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NodeOpenRequest;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.StringValue;

// XMBCORBAFTable과 같은 시그니처의 REST 프록시(SPEC-20261223-rest-table-vnode REQ-9, REQ-10, D-4, D-8).
// Run은 202 뒤 상태를 폴링하고, IsRunning은 RemoteRun의 규칙(REQ-10, D-8)을 따릅니다.
public final class RemoteCorbaFTable {

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.FTABLES);
    final RemoteRun run = new RemoteRun(handle);

    public int Initialize(String projectName, String metaFilename) {
        return handle.open(new NodeOpenRequest(projectName, metaFilename));
    }

    public void Finalize() {
        handle.close();
    }

    public int InitializeRunning() {
        return handle.call(ApiPaths.INITIALIZE_RUNNING, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    public int Run(String columnName) {
        return run.run(new NameRequest(columnName));
    }

    public boolean IsRunning() {
        return run.isRunning();
    }

    public void StopRunning() {
        handle.call(ApiPaths.STOP_RUNNING, null, null, XmRemote.SHORT_CALL);
    }

    public int GetPBMin() {
        return handle.call(ApiPaths.PB_MIN, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    public int GetPBMax() {
        return handle.call(ApiPaths.PB_MAX, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    public int GetPBValue() {
        return handle.call(ApiPaths.PB_VALUE, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    public String GetPBDescription() {
        return handle.call(ApiPaths.PB_DESCRIPTION, null, StringValue.class, XmRemote.SHORT_CALL).value();
    }

    public void FinalizeRunning() {
        handle.call(ApiPaths.FINALIZE_RUNNING, null, null, XmRemote.SHORT_CALL);
    }

    public String[][] GetUniqueValueCount(String columnName) {
        return handle.call(ApiPaths.UNIQUE_VALUE_COUNT, new NameRequest(columnName), StringTableValue.class,
                XmRemote.SHORT_CALL).value();
    }
}
