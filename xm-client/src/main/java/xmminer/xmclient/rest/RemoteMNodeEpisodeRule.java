package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.EpisodeCheckValue;
import xmminer.xmapi.EpisodeSettingRequest;

// XMBMNodeEpisodeRule와 같은 이름·시그니처의 REST 프록시(SPEC-20270102-episode-rule REQ-2~REQ-4, REQ-7).
public final class RemoteMNodeEpisodeRule extends RemoteDNode {

    public RemoteMNodeEpisodeRule() {
        super(ApiPaths.EPISODERULES);
    }

    public int setFileStatus(String projectName, String previousArc, String nextArc, String job) {
        return -1;
    }

    public String[] getColumnType() {
        return null;
    }

    public EpisodeSettingRequest getSettings() {
        return null;
    }

    public EpisodeCheckValue check(EpisodeSettingRequest settings) {
        return null;
    }

    public int saveSettings(EpisodeSettingRequest settings) {
        return -1;
    }

    public void InitializeRunning() {
    }
}
