package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.NextArcStatusRequest;
import xmminer.xmapi.StringArrayValue;

// XMBDNodeColumnSelect와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-dnode-query REQ-1, REQ-11, REQ-12).
// 노드와 대화상자가 인스턴스 하나를 함께 씁니다.
public final class RemoteDNodeColumnSelect extends RemoteDNode {

    public RemoteDNodeColumnSelect() {
        super(ApiPaths.COLUMNSELECTS);
    }

    public int setFileStatus(String projectName, String previousArc, String nextArc) {
        return intCall(ApiPaths.FILE_STATUS, new NextArcStatusRequest(projectName, previousArc, nextArc),
                XmRemote.LONG_CALL);
    }

    // 0 성공, 1 실패(SPEC-20261225-file-node-row-count REQ-9).
    public int refreshRowIndex(String projectName, String previousArc, String nextArc) {
        return intCall(ApiPaths.REFRESH_ROW_INDEX, new NextArcStatusRequest(projectName, previousArc, nextArc),
                XmRemote.LONG_CALL);
    }

    public String[] getColumnType() {
        return strings(ApiPaths.COLUMN_TYPE);
    }

    public String[] getAverageValue() {
        return strings(ApiPaths.AVERAGE_VALUE);
    }

    public String[] getMaxValue() {
        return strings(ApiPaths.MAX_VALUE);
    }

    public String[] getMinValue() {
        return strings(ApiPaths.MIN_VALUE);
    }

    public String[] getMaxFreqValue() {
        return strings(ApiPaths.MAX_FREQ_VALUE);
    }

    public String[] getMissPercent() {
        return strings(ApiPaths.MISS_PERCENT);
    }

    public void setNewColumnList(String[] columns) {
        send(ApiPaths.NEW_COLUMN_LIST, new StringArrayValue(columns));
    }

    public boolean getCalDialogOpen() {
        return call(ApiPaths.CAL_DIALOG_OPEN, null, BooleanValue.class, XmRemote.SHORT_CALL).value();
    }
}
