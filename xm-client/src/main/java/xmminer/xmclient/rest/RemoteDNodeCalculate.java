package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.CalOptionRequest;
import xmminer.xmapi.CalculateStatusRequest;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.StringArrayValue;

// XMBDNodeCalculate와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-dnode-query REQ-1, REQ-11, REQ-12).
// 노드와 대화상자가 인스턴스 하나를 함께 씁니다.
// @cc:careful setCalOptionList는 그때의 값을 보냅니다. 같은 배열을 열마다 고쳐 쓰는 호출자도 열마다 그때 값이 갑니다.
public final class RemoteDNodeCalculate extends RemoteDNode {

    public RemoteDNodeCalculate() {
        super(ApiPaths.CALCULATES);
    }

    public void setFileStatus(String projectName, String previousArc) {
        call(ApiPaths.FILE_STATUS, new CalculateStatusRequest(projectName, previousArc), null, XmRemote.LONG_CALL);
    }

    public void setCalColumnList(String[] columns) {
        send(ApiPaths.CAL_COLUMN_LIST, new StringArrayValue(columns));
    }

    public void setCalColumnType(String[] types) {
        send(ApiPaths.CAL_COLUMN_TYPE, new StringArrayValue(types));
    }

    public void setCalOptionList(String column, int[] option) {
        send(ApiPaths.CAL_OPTION_LIST, new CalOptionRequest(column, option));
    }

    public String[] getResultValue(String column) {
        return call(ApiPaths.RESULT_VALUE, new NameRequest(column), StringArrayValue.class, XmRemote.SHORT_CALL)
                .value();
    }
}
