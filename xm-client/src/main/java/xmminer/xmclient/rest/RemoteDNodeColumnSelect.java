package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;

// XMBDNodeColumnSelect와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-dnode-query REQ-1, REQ-11, REQ-12).
public final class RemoteDNodeColumnSelect extends RemoteDNode {

    public RemoteDNodeColumnSelect() {
        super(ApiPaths.COLUMNSELECTS);
    }

    public int setFileStatus(String projectName, String previousArc, String nextArc) {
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

    public void setNewColumnList(String[] columns) {
        throw new UnsupportedOperationException();
    }

    public boolean getCalDialogOpen() {
        throw new UnsupportedOperationException();
    }
}
