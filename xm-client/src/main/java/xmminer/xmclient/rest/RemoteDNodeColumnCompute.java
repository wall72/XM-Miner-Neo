package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ComputeCheckValue;

// XMBDNodeColumnCompute와 같은 이름·시그니처의 REST 프록시(SPEC-20270102-column-compute REQ-2~REQ-4, REQ-7).
// 노드와 대화상자가 인스턴스 하나를 함께 씁니다.
public final class RemoteDNodeColumnCompute extends RemoteDNode {

    public RemoteDNodeColumnCompute() {
        super(ApiPaths.COLUMNCOMPUTES);
    }

    public int setFileStatus(String projectName, String previousArc, String nextArc, String job) {
        return -1;
    }

    public String[] getColumnType() {
        return null;
    }

    public String getComputeName() {
        return null;
    }

    public String getComputeFormula() {
        return null;
    }

    public ComputeCheckValue check(String name, String formula) {
        return null;
    }

    public int saveSettings(String name, String formula) {
        return -1;
    }

    public void InitializeRunning() {
    }
}
