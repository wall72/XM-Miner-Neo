package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.SamplingStatusRequest;

// XMBDNodeSampling과 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-dnode-split REQ-1, REQ-11, REQ-12).
// 노드와 대화상자가 인스턴스 하나를 함께 씁니다.
public final class RemoteDNodeSampling extends RemoteDNode {

    public RemoteDNodeSampling() {
        super(ApiPaths.SAMPLINGS);
    }

    public int setFileStatus(String projectName, String previousArc, String nextArc, String job) {
        return intCall(ApiPaths.FILE_STATUS, new SamplingStatusRequest(projectName, previousArc, nextArc, job),
                XmRemote.LONG_CALL);
    }

    public int calKValue(int samplingNumber) {
        return intCall(ApiPaths.K_VALUE, new IntValue(samplingNumber), XmRemote.SHORT_CALL);
    }

    public void setSamplingNumber(int number) {
        send(ApiPaths.SAMPLING_NUMBER, new IntValue(number));
    }

    public void setCheckBoxValue(int value) {
        send(ApiPaths.CHECK_BOX_VALUE, new IntValue(value));
    }

    public void setClusteringNumber(int number) {
        send(ApiPaths.CLUSTERING_NUMBER, new IntValue(number));
    }
}
