package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.EpisodeCheckValue;
import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmapi.SamplingStatusRequest;

// XMBMNodeEpisodeRule와 같은 이름·시그니처의 REST 프록시(SPEC-20270102-episode-rule REQ-2~REQ-4, REQ-7).
// 노드와 설정 창이 인스턴스 하나를 함께 씁니다. 반환 값은 EpisodeCodes의 RESULT_*입니다.
public final class RemoteMNodeEpisodeRule extends RemoteDNode {

    private volatile boolean stopRequested;

    public RemoteMNodeEpisodeRule() {
        super(ApiPaths.EPISODERULES);
        run.started = this::resendStop;
    }

    // job이 run이면 실행할 수 있는지도 답합니다. 0일 때만 Run을 부릅니다.
    public int setFileStatus(String projectName, String previousArc, String nextArc, String job) {
        return intCall(ApiPaths.FILE_STATUS, new SamplingStatusRequest(projectName, previousArc, nextArc, job),
                XmRemote.LONG_CALL);
    }

    public String[] getColumnType() {
        return strings(ApiPaths.COLUMN_TYPE);
    }

    // 저장한 설정입니다. 아직 없으면 두 필드가 빈 기본값입니다.
    public EpisodeSettingRequest getSettings() {
        return call(ApiPaths.SETTINGS, null, EpisodeSettingRequest.class, XmRemote.SHORT_CALL);
    }

    public EpisodeCheckValue check(EpisodeSettingRequest settings) {
        return call(ApiPaths.CHECK_SETTINGS, settings, EpisodeCheckValue.class, XmRemote.SHORT_CALL);
    }

    // 0 저장함, 1 저장하지 못함입니다. 규칙에 맞지 않으면 XmApiException입니다.
    public int saveSettings(EpisodeSettingRequest settings) {
        return intCall(ApiPaths.SAVE_SETTINGS, settings, XmRemote.LONG_CALL);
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
