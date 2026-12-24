package xmminer.xmclient.rest;

import java.time.Duration;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.FloatValue;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.MetaKeyRequest;
import xmminer.xmapi.MetaValueRequest;
import xmminer.xmapi.MetaValuesRequest;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.ProjectArcRequest;
import xmminer.xmapi.SchemaRequest;
import xmminer.xmapi.StringValue;

// XMBMNodeNeuralNetwork와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-mnode-neural REQ-1, REQ-12).
// 핸들은 첫 호출에서 열고 닫지 않습니다. 거절·연결 실패는 XmApiException이며 값을 지어내지 않습니다.
// 메타 파일을 읽고 쓰는 호출은 긴 타임아웃입니다.
public final class RemoteMNodeNeuralNetwork {

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.NEURALNETWORKS);
    private final RemoteRun run = new RemoteRun(handle);
    private volatile boolean stopRequested;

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

    private void file(String method, Object body) {
        call(method, body, null, XmRemote.LONG_CALL);
    }

    private int intCall(String method) {
        return call(method, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    public String getProfile(String projectName, String metaFile, String key) {
        return call(ApiPaths.PROFILE, new MetaKeyRequest(projectName, metaFile, key), StringValue.class,
                XmRemote.LONG_CALL).value();
    }

    public void setProfile(String projectName, String metaFile, String key, String value) {
        file(ApiPaths.SET_PROFILE, new MetaValueRequest(projectName, metaFile, key, value));
    }

    public void setProfiles(String projectName, String metaFile, String key, String[] value) {
        file(ApiPaths.SET_PROFILES, new MetaValuesRequest(projectName, metaFile, key, value));
    }

    public void setSchema(String projectName, String parameterFile) {
        file(ApiPaths.SET_SCHEMA, new SchemaRequest(projectName, parameterFile));
    }

    public void setParameterFileName(String parameterFileName) {
        file(ApiPaths.PARAMETER_FILE_NAME, new NameRequest(parameterFileName));
    }

    public void setProjectName(String projectName, String nextArcFile) {
        file(ApiPaths.PROJECT_NAME, new ProjectArcRequest(projectName, nextArcFile));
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

    public float GetTSSValue() {
        return call(ApiPaths.TSS_VALUE, null, FloatValue.class, XmRemote.SHORT_CALL).value();
    }

    public int Run() {
        ensureOpen();
        return run.run(null);
    }

    // 요청이 실패해도 중지를 누른 사실은 남도록 먼저 적습니다.
    public void StopRunning() {
        stopRequested = true;
        call(ApiPaths.STOP_RUNNING, null, null, XmRemote.SHORT_CALL);
    }

    public boolean IsRunning() {
        ensureOpen();
        return run.isRunning();
    }

    // 지난 clearStopRequested 뒤에 StopRunning을 불렀습니다. 진행 창의 중지 버튼은 프록시를 직접 부릅니다.
    public boolean stopRequested() {
        return stopRequested;
    }

    public void clearStopRequested() {
        stopRequested = false;
    }
}
