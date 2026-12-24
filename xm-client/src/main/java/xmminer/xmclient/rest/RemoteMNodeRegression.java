package xmminer.xmclient.rest;

// XMBMNodeRegression과 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-mnode-regression).
// 골격: 서버를 부르지 않습니다.
public final class RemoteMNodeRegression {

    public int Initialize(String projectName, String metaFilename) {
        return 0;
    }

    public void Finalize() {
    }

    public int SetSchema(String nextMetaFilename, String y, String[] x, boolean intercept) {
        return 0;
    }

    public int InitializeRunning() {
        return 0;
    }

    public int Run(String nextMetaFilename, String y, String[] x, boolean intercept) {
        return 0;
    }

    public boolean IsRunning() {
        return false;
    }

    public void StopRunning() {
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

    public String GetPBDescription() {
        return "";
    }

    public void FinalizeRunning() {
    }

    public double[] GetResultB() {
        return new double[0];
    }

    public double[] GetResultSS() {
        return new double[3];
    }
}
