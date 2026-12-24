package xmminer.xmclient.rest;

// XMBDNodePartitioning과 같은 이름·시그니처의 REST 프록시 골격입니다(SPEC-20261224-rest-dnode-split Plan 2).
public final class RemoteDNodePartitioning {

    public int setFileStatus(String projectName, String previousArc, String trainingArc, String validationArc,
            String job) {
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

    public int getTotalRows() {
        return 0;
    }

    public void setSelectedIndex(int index) {
    }

    public void setTrainingNumber(int number) {
    }

    public void setValidationNumber(int number) {
    }

    public void setTrainingValue(String[][] value) {
    }

    public void setValidationValue(String[][] value) {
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
