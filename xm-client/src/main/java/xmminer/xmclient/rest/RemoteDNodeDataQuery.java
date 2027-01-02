package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.NextArcStatusRequest;
import xmminer.xmapi.QueryArrayRequest;
import xmminer.xmapi.ReadStatusRequest;
import xmminer.xmapi.StringTableValue;

// XMBDNodeDataQuery와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-dnode-query REQ-1, REQ-11, REQ-12).
// 노드와 대화상자가 인스턴스 하나를 함께 씁니다. 파일을 읽고 쓰는 호출은 긴 타임아웃입니다.
public final class RemoteDNodeDataQuery extends RemoteDNode {

    public RemoteDNodeDataQuery() {
        super(ApiPaths.DATAQUERIES);
    }

    public int setFileStatus(String projectName, String previousArc, String nextArc) {
        return intCall(ApiPaths.FILE_STATUS, new NextArcStatusRequest(projectName, previousArc, nextArc),
                XmRemote.LONG_CALL);
    }

    public void saveMetaData() {
        call(ApiPaths.SAVE_META_DATA, null, null, XmRemote.LONG_CALL);
    }

    public void saveRunMetaData() {
        call(ApiPaths.SAVE_RUN_META_DATA, null, null, XmRemote.LONG_CALL);
    }

    public void setReadStatus(int status, int queryOption) {
        call(ApiPaths.READ_STATUS, new ReadStatusRequest(status, queryOption), null, XmRemote.LONG_CALL);
    }

    public int setFilterValueQueryInitStatus(String name) {
        return intCall(ApiPaths.FILTER_VALUE_QUERY_INIT, new NameRequest(name), XmRemote.LONG_CALL);
    }

    public void setFilterValueReadStatus(int status) {
        send(ApiPaths.FILTER_VALUE_READ_STATUS, new IntValue(status));
    }

    public void setFilterValue() {
        call(ApiPaths.SET_FILTER_VALUE, null, null, XmRemote.LONG_CALL);
    }

    public void filterValueQueryStatusClose() {
        send(ApiPaths.FILTER_VALUE_QUERY_CLOSE, null);
    }

    public void setQueryArray(String[] parse, int[] index, String[] opt, String[] ser) {
        send(ApiPaths.QUERY_ARRAY, new QueryArrayRequest(parse, index, opt, ser));
    }

    public void newRowSet(boolean newRowSet) {
        send(ApiPaths.NEW_ROW_SET, new BooleanValue(newRowSet));
    }

    public String[][] getData() {
        return call(ApiPaths.DATA, null, StringTableValue.class, XmRemote.LONG_CALL).value();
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

    public String[] getFilterValue() {
        return strings(ApiPaths.FILTER_VALUE);
    }

    public String[] getFrequencyValue() {
        return strings(ApiPaths.FREQUENCY_VALUE);
    }

    public String[] getPercentValue() {
        return strings(ApiPaths.PERCENT_VALUE);
    }

    public void setTransStatus(int status) {
        send(ApiPaths.TRANS_STATUS, new IntValue(status));
    }
}
