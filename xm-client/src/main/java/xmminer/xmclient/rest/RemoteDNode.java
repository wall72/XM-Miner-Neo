package xmminer.xmclient.rest;

import java.time.Duration;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.StringArrayValue;

// 데이터 노드 프록시가 함께 쓰는 핸들과 호출(SPEC-20261224-rest-dnode-split REQ-1, REQ-9, REQ-11, D-5,
// SPEC-20261224-rest-dnode-query D-1).
// 핸들은 첫 호출에서 열고 닫지 않습니다(D-5: 생성 때는 서버 연결을 확인하기 전입니다). 거절·연결 실패는
// XmApiException이며 값을 지어내지 않습니다. setFileStatus·close는 메타 파일을 읽고 쓰므로 긴 타임아웃입니다.
abstract class RemoteDNode {

    private final RemoteHandle handle;
    final RemoteRun run;

    RemoteDNode(String kind) {
        this.handle = new RemoteHandle(kind);
        this.run = new RemoteRun(handle);
    }

    // 진행 스레드와 실행 스레드가 함께 부르므로 한 번만 엽니다.
    private synchronized void ensureOpen() {
        if (!handle.isOpen()) {
            handle.open(null);
        }
    }

    final <T> T call(String method, Object body, Class<T> type, Duration timeout) {
        ensureOpen();
        return handle.call(method, body, type, timeout);
    }

    final int intCall(String method, Object body, Duration timeout) {
        return call(method, body, IntValue.class, timeout).value();
    }

    final void send(String method, Object body) {
        call(method, body, null, XmRemote.SHORT_CALL);
    }

    final String[] strings(String method) {
        return call(method, null, StringArrayValue.class, XmRemote.SHORT_CALL).value();
    }

    public String[] getColumnList() {
        return strings(ApiPaths.COLUMN_LIST);
    }

    public void close() {
        call(ApiPaths.CLOSE, null, null, XmRemote.LONG_CALL);
    }

    public int calNumToPer(int number) {
        return intCall(ApiPaths.NUM_TO_PER, new IntValue(number), XmRemote.SHORT_CALL);
    }

    public int calPerToNum(int percent) {
        return intCall(ApiPaths.PER_TO_NUM, new IntValue(percent), XmRemote.SHORT_CALL);
    }

    public int getTotalRows() {
        return intCall(ApiPaths.TOTAL_ROWS, null, XmRemote.SHORT_CALL);
    }

    public void setSelectedIndex(int index) {
        send(ApiPaths.SELECTED_INDEX, new IntValue(index));
    }

    public int GetPBMin() {
        return intCall(ApiPaths.PB_MIN, null, XmRemote.SHORT_CALL);
    }

    public int GetPBMax() {
        return intCall(ApiPaths.PB_MAX, null, XmRemote.SHORT_CALL);
    }

    public int GetPBValue() {
        return intCall(ApiPaths.PB_VALUE, null, XmRemote.SHORT_CALL);
    }

    public int Run() {
        ensureOpen();
        return run.run(null);
    }

    public void StopRunning() {
        send(ApiPaths.STOP_RUNNING, null);
    }

    public boolean IsRunning() {
        ensureOpen();
        return run.isRunning();
    }
}
