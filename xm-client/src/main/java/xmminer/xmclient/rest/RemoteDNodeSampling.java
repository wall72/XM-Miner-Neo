package xmminer.xmclient.rest;

// XMBDNodeSampling과 같은 이름·시그니처의 REST 프록시 골격입니다(SPEC-20261224-rest-dnode-split Plan 2).
public final class RemoteDNodeSampling {

    public int setFileStatus(String projectName, String previousArc, String nextArc, String job) {
        return 0;
    }

    public String[] getColumnList() {
        return null;
    }

    public void close() {
    }

    public int calNumToPer(int number) {
        return 0;
    }

    public int calPerToNum(int percent) {
        return 0;
    }

    public int calKValue(int samplingNumber) {
        return 0;
    }

    public int getTotalRows() {
        return 0;
    }

    public void setSamplingNumber(int number) {
    }

    public void setSelectedIndex(int index) {
    }

    public void setCheckBoxValue(int value) {
    }

    public void setClusteringNumber(int number) {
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

    public int Run() {
        return 0;
    }

    public void StopRunning() {
    }

    public boolean IsRunning() {
        return false;
    }
}
