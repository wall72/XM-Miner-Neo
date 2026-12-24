package xmminer.xmclient.rest;

// XMBMNodeC45와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-mnode-c45 REQ-1, REQ-12).
// 트리 보기 테스트가 하위 클래스를 쓰므로 final이 아닙니다.
public class RemoteMNodeC45 {

    public void Setm_sProjectName(String projectName) {
        throw new UnsupportedOperationException();
    }

    public void Setms_modelname(String modelName) {
        throw new UnsupportedOperationException();
    }

    public int Getm_iMethodStatus(String projectName, String modelName) {
        throw new UnsupportedOperationException();
    }

    public void Read_setFileStatus(String projectName, String metaFile) {
        throw new UnsupportedOperationException();
    }

    public String Read_getProfile(String key) {
        throw new UnsupportedOperationException();
    }

    public String[] Read_getProfiles(String key) {
        throw new UnsupportedOperationException();
    }

    public void Read_close() {
        throw new UnsupportedOperationException();
    }

    public void Write_setFileStatus(String projectName, String metaFile) {
        throw new UnsupportedOperationException();
    }

    public void Write_setProfile(String key, String value) {
        throw new UnsupportedOperationException();
    }

    public void Write_setProfiles(String key, String[] values) {
        throw new UnsupportedOperationException();
    }

    public void Write_close() {
        throw new UnsupportedOperationException();
    }

    // 저장 하나를 묶습니다. beginWrites 뒤의 Write_close는 모아 두고 commitWrites가 요청 하나로 보냅니다.
    public void beginWrites() {
    }

    public void commitWrites() {
    }

    public void abortWrites() {
    }

    public int GetTreeSize() {
        throw new UnsupportedOperationException();
    }

    public int GetIndentNum(int index) {
        throw new UnsupportedOperationException();
    }

    public String GetTreeString(int index) {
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

    public int Run() {
        throw new UnsupportedOperationException();
    }

    public void StopRunning() {
        throw new UnsupportedOperationException();
    }

    public boolean IsRunning() {
        throw new UnsupportedOperationException();
    }
}
