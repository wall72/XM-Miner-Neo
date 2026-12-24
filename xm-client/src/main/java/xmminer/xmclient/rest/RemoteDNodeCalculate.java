package xmminer.xmclient.rest;

import xmminer.xmapi.ApiPaths;

// XMBDNodeCalculate와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-dnode-query REQ-1, REQ-11, REQ-12).
public final class RemoteDNodeCalculate extends RemoteDNode {

    public RemoteDNodeCalculate() {
        super(ApiPaths.CALCULATES);
    }

    public void setFileStatus(String projectName, String previousArc) {
        throw new UnsupportedOperationException();
    }

    public void setCalColumnList(String[] columns) {
        throw new UnsupportedOperationException();
    }

    public void setCalColumnType(String[] types) {
        throw new UnsupportedOperationException();
    }

    public void setCalOptionList(String column, int[] option) {
        throw new UnsupportedOperationException();
    }

    public String[] getResultValue(String column) {
        throw new UnsupportedOperationException();
    }
}
