package xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule;

import xmminer.xmapi.EpisodeCheckValue;
import xmminer.xmapi.EpisodeCodes;
import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmlib.xmtable.CXMTableSaver;

// Episode Rule 모델 노드의 서버 객체(SPEC-20270102-episode-rule REQ-2~REQ-9). 아직 구현이 없는 틀입니다.
public class XMBMNodeEpisodeRule {

    public int setFileStatus(String project, String previousArc, String nextArc, String job) {
        return EpisodeCodes.RESULT_OK;
    }

    public String[] getColumnList() {
        return new String[0];
    }

    public String[] getColumnType() {
        return new String[0];
    }

    public EpisodeSettingRequest getSettings() {
        return null;
    }

    public EpisodeCheckValue check(EpisodeSettingRequest settings) {
        return new EpisodeCheckValue("");
    }

    public int saveSettings(EpisodeSettingRequest settings) {
        return EpisodeCodes.RESULT_OK;
    }

    CXMTableSaver newSaver() {
        return new CXMTableSaver();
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

    public int InitializeRunning() {
        return EpisodeCodes.RESULT_OK;
    }

    public int Run() {
        return EpisodeCodes.RESULT_OK;
    }

    public boolean IsRunning() {
        return false;
    }

    public void StopRunning() {
    }
}
