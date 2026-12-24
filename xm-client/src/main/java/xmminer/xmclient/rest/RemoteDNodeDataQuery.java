package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;

// XMBDNodeDataQuery와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-dnode-query REQ-1, REQ-11, REQ-12).
public final class RemoteDNodeDataQuery extends RemoteDNode {

    public RemoteDNodeDataQuery() {
        super(ApiPaths.DATAQUERIES);
    }

    public int setFileStatus(String projectName, String previousArc, String nextArc) {
        throw new UnsupportedOperationException();
    }

    public void saveMetaData() {
        throw new UnsupportedOperationException();
    }

    public void setReadStatus(int status, int queryOption) {
        throw new UnsupportedOperationException();
    }

    public int setFilterValueQueryInitStatus(String name) {
        throw new UnsupportedOperationException();
    }

    public void setFilterValueReadStatus(int status) {
        throw new UnsupportedOperationException();
    }

    public void setFilterValue() {
        throw new UnsupportedOperationException();
    }

    public void filterValueQueryStatusClose() {
        throw new UnsupportedOperationException();
    }

    public void setQueryArray(String[] parse, int[] index, String[] opt, String[] ser) {
        throw new UnsupportedOperationException();
    }

    public void newRowSet(boolean newRowSet) {
        throw new UnsupportedOperationException();
    }

    public String[][] getData() {
        throw new UnsupportedOperationException();
    }

    public String[] getColumnType() {
        throw new UnsupportedOperationException();
    }

    public String[] getAverageValue() {
        throw new UnsupportedOperationException();
    }

    public String[] getMaxValue() {
        throw new UnsupportedOperationException();
    }

    public String[] getMinValue() {
        throw new UnsupportedOperationException();
    }

    public String[] getMaxFreqValue() {
        throw new UnsupportedOperationException();
    }

    public String[] getMissPercent() {
        throw new UnsupportedOperationException();
    }

    public String[] getFilterValue() {
        throw new UnsupportedOperationException();
    }

    public String[] getFrequencyValue() {
        throw new UnsupportedOperationException();
    }

    public String[] getPercentValue() {
        throw new UnsupportedOperationException();
    }

    public void setTransStatus(int status) {
        throw new UnsupportedOperationException();
    }
}
