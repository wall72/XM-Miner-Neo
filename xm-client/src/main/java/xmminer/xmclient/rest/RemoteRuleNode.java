package xmminer.xmclient.rest;

import java.util.Map;

// 연관·순차 규칙 노드 REST 프록시의 공통 부분(SPEC-20261225-rest-mnode-rules REQ-1, REQ-12).
public abstract class RemoteRuleNode {

    public void setParameterFileName(String parameterFile) {
    }

    public void setProjectName(String projectName, String nextArc) {
    }

    public void initializeRunning() {
    }

    public int Run() {
        return 0;
    }

    public void StopRunning() {
    }

    public boolean stopRequested() {
        return false;
    }

    public boolean IsRunning() {
        return false;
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

    public int getTransNumber() {
        return 0;
    }

    public String getIsRuleComplete(String projectName, String parameterFile) {
        return "false";
    }

    public Map<String, String> readMeta(String projectName, String metaFile) {
        return Map.of();
    }

    public void beginWrites() {
    }

    public void setProfile(String projectName, String metaFile, String key, String value) {
    }

    public void setSchema(String projectName, String ruleArc) {
    }

    public void commitWrites() {
    }

    public void abortWrites() {
    }
}
