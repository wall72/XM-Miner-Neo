package xmminer.xmclient.rest;

import java.time.Duration;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.RegressionRequest;
import xmminer.xmapi.RegressionResult;
import xmminer.xmapi.StringValue;

// XMBMNodeRegression과 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-mnode-regression REQ-1, REQ-12).
// 핸들은 첫 서버 호출에서 열고 닫지 않습니다. 거절·연결 실패는 XmApiException이며 값을 지어내지 않습니다.
// Initialize는 값을 보관만 합니다. 서버가 스키마·실행 요청 하나 안에서 Initialize와 Finalize를 부릅니다.
public final class RemoteMNodeRegression {

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.REGRESSIONS);
    private final RemoteRun run = new RemoteRun(handle);
    private volatile boolean stopRequested;

    private String projectName;
    private String metaFilename;
    // GetResultB와 GetResultSS가 같은 실행의 값을 읽게, 한 번 받은 결과를 다음 실행까지 씁니다.
    private RegressionResult result;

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

    private int intCall(String method) {
        return call(method, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    public int Initialize(String projectName, String metaFilename) {
        this.projectName = projectName;
        this.metaFilename = metaFilename;
        return 0;
    }

    public void Finalize() {
    }

    private RegressionRequest request(String nextMetaFilename, String y, String[] x, boolean intercept) {
        return new RegressionRequest(projectName, metaFilename, nextMetaFilename, y, x, intercept);
    }

    public int SetSchema(String nextMetaFilename, String y, String[] x, boolean intercept) {
        return call(ApiPaths.SET_SCHEMA, request(nextMetaFilename, y, x, intercept), IntValue.class,
                XmRemote.LONG_CALL).value();
    }

    // 새 실행의 준비입니다. 서버의 InitializeRunning은 실행 작업 스레드가 부릅니다.
    public int InitializeRunning() {
        stopRequested = false;
        result = null;
        return 0;
    }

    public int Run(String nextMetaFilename, String y, String[] x, boolean intercept) {
        ensureOpen();
        return run.run(request(nextMetaFilename, y, x, intercept));
    }

    public boolean IsRunning() {
        ensureOpen();
        return run.isRunning();
    }

    // 요청이 실패해도 중지를 누른 사실은 남도록 먼저 적습니다.
    public void StopRunning() {
        stopRequested = true;
        call(ApiPaths.STOP_RUNNING, null, null, XmRemote.SHORT_CALL);
    }

    // 지난 InitializeRunning 뒤에 StopRunning을 불렀습니다. 진행 창의 중지 버튼은 노드를 거쳐 여기로 옵니다.
    public boolean stopRequested() {
        return stopRequested;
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

    public String GetPBDescription() {
        return call(ApiPaths.PB_DESCRIPTION, null, StringValue.class, XmRemote.SHORT_CALL).value();
    }

    public void FinalizeRunning() {
    }

    private RegressionResult result() {
        if (result == null) {
            result = call(ApiPaths.RESULT, null, RegressionResult.class, XmRemote.SHORT_CALL);
        }
        return result;
    }

    public double[] GetResultB() {
        return result().b();
    }

    public double[] GetResultSS() {
        return result().ss();
    }
}
