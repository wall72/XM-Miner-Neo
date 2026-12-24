package xmminer.xmclient.rest;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.MetaEntry;
import xmminer.xmapi.MetaFile;
import xmminer.xmapi.MetaFileRequest;
import xmminer.xmapi.MetaWriteRequest;
import xmminer.xmapi.ModelRequest;
import xmminer.xmapi.StringTableValue;
import xmminer.xmapi.TreeValue;

// XMBMNodeC45와 같은 이름·시그니처의 REST 프록시(SPEC-20261224-rest-mnode-c45 REQ-1, REQ-12).
// 핸들은 첫 서버 호출에서 열고 닫지 않습니다. 거절·연결 실패는 XmApiException이며 값을 지어내지 않습니다.
// 레거시의 메타 읽기·쓰기는 파일 하나를 여닫는 순서이므로, 읽기는 열 때 파일 전체를 받고 쓰기는 닫을 때 한 번에 보냅니다.
// 속성 창의 저장은 beginWrites~commitWrites로 묶어 요청 하나가 됩니다. 서버가 모든 값을 검사한 뒤에 쓰기 때문입니다.
// 트리 보기 테스트가 하위 클래스를 쓰므로 final이 아닙니다.
public class RemoteMNodeC45 {

    private final RemoteHandle handle = new RemoteHandle(ApiPaths.C45S);
    private final RemoteRun run = new RemoteRun(handle);

    private String projectName;
    private String modelName;
    // Read_setFileStatus로 받은 메타입니다.
    private Map<String, String> read;
    // 아직 닫지 않은 쓰기 파일입니다.
    private String writeProject;
    private String writeFile;
    private List<MetaEntry> entries;
    // beginWrites 뒤에 닫은 파일들입니다. null이면 닫을 때 바로 보냅니다.
    private List<MetaFile> batch;
    private String batchProject;
    private TreeValue tree;

    // 진행 스레드와 실행 스레드가 함께 부르므로 한 번만 엽니다.
    private synchronized void ensureOpen() {
        if (!handle.isOpen()) {
            handle.open(null);
        }
    }

    private <T> T call(String method, Object body, Class<T> type, Duration timeout) {
        ensureOpen();
        return handle.call(method, body, type, timeout);
    }

    private int intCall(String method) {
        return call(method, null, IntValue.class, XmRemote.SHORT_CALL).value();
    }

    public void Setm_sProjectName(String projectName) {
        this.projectName = projectName;
    }

    public void Setms_modelname(String modelName) {
        this.modelName = modelName;
    }

    public int Getm_iMethodStatus(String projectName, String modelName) {
        return call(ApiPaths.METHOD_STATUS, new ModelRequest(projectName, modelName), IntValue.class,
                XmRemote.LONG_CALL).value();
    }

    public void Read_setFileStatus(String projectName, String metaFile) {
        read = null;
        StringTableValue rows = call(ApiPaths.META_READ, new MetaFileRequest(projectName, metaFile),
                StringTableValue.class, XmRemote.LONG_CALL);
        Map<String, String> values = new LinkedHashMap<>();
        for (String[] row : rows.value()) {
            values.put(row[0], row[1]);
        }
        read = values;
    }

    // 레거시처럼 없는 키는 "null"입니다.
    public String Read_getProfile(String key) {
        return read.getOrDefault(key, "null");
    }

    // 레거시 CXMMetaDataReader.getProfiles와 같습니다. COLUMN_LIST는 NEW_COLUMN_LIST를 이어 붙이고, 없으면 null입니다.
    public String[] Read_getProfiles(String key) {
        if (!"COLUMN_LIST".equals(key)) {
            return split(key);
        }
        String[] old = split(key);
        String[] added = split("NEW_COLUMN_LIST");
        if (old == null || old.length == 0) {
            return added == null || added.length == 0 ? null : added;
        }
        if (added == null || added.length == 0) {
            return old;
        }
        String[] all = java.util.Arrays.copyOf(old, old.length + added.length);
        System.arraycopy(added, 0, all, old.length, added.length);
        return all;
    }

    private String[] split(String key) {
        String value = read.get(key);
        if (value == null) {
            return null;
        }
        StringTokenizer tokens = new StringTokenizer(value, "^");
        String[] result = new String[tokens.countTokens()];
        for (int i = 0; i < result.length; i++) {
            result[i] = tokens.nextToken();
        }
        return result;
    }

    public void Read_close() {
        read = null;
    }

    public void Write_setFileStatus(String projectName, String metaFile) {
        writeProject = projectName;
        writeFile = metaFile;
        entries = new ArrayList<>();
    }

    // 레거시처럼 연 파일이 없으면 아무것도 하지 않습니다.
    public void Write_setProfile(String key, String value) {
        if (entries != null) {
            entries.add(new MetaEntry(key, value, null));
        }
    }

    public void Write_setProfiles(String key, String[] values) {
        if (entries != null) {
            entries.add(new MetaEntry(key, null, values.clone()));
        }
    }

    public void Write_close() {
        if (entries == null) {
            return;
        }
        MetaFile file = new MetaFile(writeFile, entries.toArray(MetaEntry[]::new));
        entries = null;
        if (batch != null) {
            batch.add(file);
            batchProject = writeProject;
        } else {
            send(writeProject, new MetaFile[] {file});
        }
    }

    // 저장 하나를 묶습니다. beginWrites 뒤의 Write_close는 모아 두고 commitWrites가 요청 하나로 보냅니다.
    public void beginWrites() {
        batch = new ArrayList<>();
    }

    public void commitWrites() {
        List<MetaFile> files = batch;
        batch = null;
        if (files != null && !files.isEmpty()) {
            send(batchProject, files.toArray(MetaFile[]::new));
        }
    }

    // 보내기 전에 실패한 저장을 버립니다.
    public void abortWrites() {
        batch = null;
        entries = null;
        read = null;
    }

    private void send(String project, MetaFile[] files) {
        call(ApiPaths.META_WRITE, new MetaWriteRequest(project, files), null, XmRemote.LONG_CALL);
    }

    // 레거시처럼 부를 때마다 트리를 다시 읽고, 줄은 그 결과를 씁니다.
    public int GetTreeSize() {
        tree = null;
        return tree().lines().length;
    }

    public int GetIndentNum(int index) {
        return tree().indents()[index];
    }

    public String GetTreeString(int index) {
        return tree().lines()[index];
    }

    private TreeValue tree() {
        if (tree == null) {
            tree = call(ApiPaths.TREE, new ModelRequest(projectName, modelName), TreeValue.class,
                    XmRemote.LONG_CALL);
        }
        return tree;
    }

    public int GetPBMin() {
        return intCall(ApiPaths.PB_MIN);
    }

    public int GetPBMax() {
        return intCall(ApiPaths.PB_MAX);
    }

    public int GetPBValue() {
        return intCall(ApiPaths.PB_VALUE);
    }

    public int Run() {
        ensureOpen();
        return run.run(new ModelRequest(projectName, modelName));
    }

    public void StopRunning() {
        call(ApiPaths.STOP_RUNNING, null, null, XmRemote.SHORT_CALL);
    }

    public boolean IsRunning() {
        ensureOpen();
        return run.isRunning();
    }
}
