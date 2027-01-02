package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ComputeCheckValue;
import xmminer.xmapi.ComputeSettingRequest;
import xmminer.xmapi.SamplingStatusRequest;

// XMBDNodeColumnCompute와 같은 이름·시그니처의 REST 프록시(SPEC-20270102-column-compute REQ-2~REQ-4, REQ-7).
// 노드와 대화상자가 인스턴스 하나를 함께 씁니다.
public final class RemoteDNodeColumnCompute extends RemoteDNode {

    private volatile boolean stopRequested;

    public RemoteDNodeColumnCompute() {
        super(ApiPaths.COLUMNCOMPUTES);
        run.started = this::resendStop;
    }

    // 0 성공, 1 실패, 2 입력 컬럼이 저장 때와 다름(job이 run일 때)입니다.
    public int setFileStatus(String projectName, String previousArc, String nextArc, String job) {
        return intCall(ApiPaths.FILE_STATUS, new SamplingStatusRequest(projectName, previousArc, nextArc, job),
                XmRemote.LONG_CALL);
    }

    public String[] getColumnType() {
        return strings(ApiPaths.COLUMN_TYPE);
    }

    private ComputeSettingRequest settings() {
        return call(ApiPaths.SETTINGS, null, ComputeSettingRequest.class, XmRemote.SHORT_CALL);
    }

    // 저장한 이름과 수식입니다. 아직 없으면 빈 문자열입니다.
    public String getComputeName() {
        return settings().name();
    }

    public String getComputeFormula() {
        return settings().formula();
    }

    public ComputeCheckValue check(String name, String formula) {
        return call(ApiPaths.CHECK_SETTINGS, new ComputeSettingRequest(name, formula), ComputeCheckValue.class,
                XmRemote.SHORT_CALL);
    }

    // 0 저장함, 1 저장하지 못함입니다. 규칙에 맞지 않으면 XmApiException입니다.
    public int saveSettings(String name, String formula) {
        return intCall(ApiPaths.SAVE_SETTINGS, new ComputeSettingRequest(name, formula), XmRemote.LONG_CALL);
    }

    // 새 실행의 준비입니다. 실행 스레드를 시작하기 전에 부릅니다.
    public void InitializeRunning() {
        stopRequested = false;
    }

    @Override
    public void StopRunning() {
        stopRequested = true;
        super.StopRunning();
    }

    // 서버는 실행 요청을 받을 때 지난 중지 표시를 지웁니다. 그 전에 누른 중지는 여기서 다시 보냅니다.
    private void resendStop() {
        if (!stopRequested) {
            return;
        }
        try {
            super.StopRunning();
        } catch (XmApiException e) {
            // 중지를 전하지 못해도 실행 결과는 Run이 그대로 알립니다.
        }
    }
}
