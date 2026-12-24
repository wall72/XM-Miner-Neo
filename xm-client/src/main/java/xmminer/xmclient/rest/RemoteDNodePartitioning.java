package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.PartitioningStatusRequest;
import xmminer.xmapi.StringTableValue;

// XMBDNodePartitioning과 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-dnode-split REQ-1, REQ-11, REQ-12).
// 노드와 대화상자가 인스턴스 하나를 함께 씁니다.
public final class RemoteDNodePartitioning extends RemoteDNode {

    public RemoteDNodePartitioning() {
        super(ApiPaths.PARTITIONINGS);
    }

    public int setFileStatus(String projectName, String previousArc, String trainingArc, String validationArc,
            String job) {
        return intCall(ApiPaths.FILE_STATUS,
                new PartitioningStatusRequest(projectName, previousArc, trainingArc, validationArc, job),
                XmRemote.LONG_CALL);
    }

    public void setTrainingNumber(int number) {
        send(ApiPaths.TRAINING_NUMBER, new IntValue(number));
    }

    public void setValidationNumber(int number) {
        send(ApiPaths.VALIDATION_NUMBER, new IntValue(number));
    }

    public void setTrainingValue(String[][] value) {
        send(ApiPaths.TRAINING_VALUE, new StringTableValue(value));
    }

    public void setValidationValue(String[][] value) {
        send(ApiPaths.VALIDATION_VALUE, new StringTableValue(value));
    }
}
