package xmminer.xmclient.rest;

// XMBMNodeNeuralNetwork와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-mnode-neural REQ-1, REQ-12).
public final class RemoteMNodeNeuralNetwork {

    public String getProfile(String projectName, String metaFile, String key) {
        throw new UnsupportedOperationException();
    }

    public void setProfile(String projectName, String metaFile, String key, String value) {
        throw new UnsupportedOperationException();
    }

    public void setProfiles(String projectName, String metaFile, String key, String[] value) {
        throw new UnsupportedOperationException();
    }

    public void setSchema(String projectName, String parameterFile) {
        throw new UnsupportedOperationException();
    }

    public void setParameterFileName(String parameterFileName) {
        throw new UnsupportedOperationException();
    }

    public void setProjectName(String projectName, String nextArcFile) {
        throw new UnsupportedOperationException();
    }

    public int GetPBMin() {
        throw new UnsupportedOperationException();
    }

    public int GetPBMax() {
        throw new UnsupportedOperationException();
    }

    public int GetPBValue() {
        throw new UnsupportedOperationException();
    }

    public float GetTSSValue() {
        throw new UnsupportedOperationException();
    }

    public int Run() {
        throw new UnsupportedOperationException();
    }

    public void StopRunning() {
        throw new UnsupportedOperationException();
    }

    public boolean IsRunning() {
        throw new UnsupportedOperationException();
    }

    // 지난 clearStopRequested 뒤에 StopRunning을 불렀습니다. 진행 창의 중지 버튼은 프록시를 직접 부릅니다.
    public boolean stopRequested() {
        return false;
    }

    public void clearStopRequested() {
    }
}
