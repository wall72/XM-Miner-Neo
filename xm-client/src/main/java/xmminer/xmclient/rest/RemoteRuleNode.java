package xmminer.xmclient.rest;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.MetaEntry;
import xmminer.xmapi.MetaFile;
import xmminer.xmapi.MetaFileRequest;
import xmminer.xmapi.MetaWriteRequest;
import xmminer.xmapi.ModelRequest;
import xmminer.xmapi.StringTableValue;

// 연관·순차 규칙 노드 REST 프록시의 공통 부분(SPEC-20261225-rest-mnode-rules REQ-1, REQ-9, REQ-12). 메서드 이름은
// 레거시 객체를 따릅니다. 핸들은 첫 서버 호출에서 열고 닫지 않습니다. 거절·연결 실패는 XmApiException이며 값을 지어내지
// 않습니다.
public abstract class RemoteRuleNode {

    private final RemoteHandle handle;
    private final RemoteRun run;
    private final String parameterSuffix;
    private volatile boolean stopRequested;

    private String projectName;
    private String parameterFile;

    // 속성 창의 저장 하나로 모으는 값입니다(REQ-5). 창은 UI 스레드 하나에서만 부릅니다.
    private final List<MetaEntry> entries = new ArrayList<>();
    private String writeProject;
    private String writeFile;

    RemoteRuleNode(String kind, String parameterSuffix) {
        this.handle = new RemoteHandle(kind);
        this.run = new RemoteRun(handle);
        this.parameterSuffix = parameterSuffix;
        // 일찍 누른 Stop은 서버의 새 실행이 지우므로, 실행 요청이 접수된 뒤에 다시 보냅니다(REQ-9).
        this.run.started = this::resendStop;
    }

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

    public void setParameterFileName(String parameterFile) {
        this.parameterFile = parameterFile;
    }

    // 규칙 표 이름(nextArc)은 서버가 모델 이름에서 만듭니다.
    public void setProjectName(String projectName, String nextArc) {
        this.projectName = projectName;
    }

    private ModelRequest model(String project, String file) {
        return new ModelRequest(project, file.endsWith(parameterSuffix)
                ? file.substring(0, file.length() - parameterSuffix.length()) : file);
    }

    // 새 실행의 준비입니다. 실행 스레드를 시작하기 전에 부릅니다.
    public void initializeRunning() {
        stopRequested = false;
    }

    // 원격 실행이 끝날 때까지 기다립니다. 0 성공, 1 실행 안 함, -1 실패입니다.
    public int Run() {
        ensureOpen();
        int result = run.run(model(projectName, parameterFile));
        // 끝난 뒤에 닿은 Stop은 서버가 지난 결과를 버리게 다시 보냅니다(REQ-9).
        resendStop();
        return result;
    }

    private void resendStop() {
        if (!stopRequested) {
            return;
        }
        try {
            call(ApiPaths.STOP_RUNNING, null, null, XmRemote.SHORT_CALL);
        } catch (XmApiException e) {
            // 중지를 눌렀다는 표시는 남아 노드가 "실행 안 함"으로 끝냅니다.
        }
    }

    // 요청이 실패해도 중지를 누른 사실은 남도록 먼저 적습니다. 아직 핸들이 없으면 실행이 시작될 때 보냅니다.
    public void StopRunning() {
        stopRequested = true;
        if (handle.isOpen()) {
            call(ApiPaths.STOP_RUNNING, null, null, XmRemote.SHORT_CALL);
        }
    }

    // 지난 initializeRunning 뒤에 StopRunning을 불렀습니다.
    public boolean stopRequested() {
        return stopRequested;
    }

    public boolean IsRunning() {
        return handle.isOpen() && run.isRunning();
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

    public int getTransNumber() {
        return intCall(ApiPaths.TRANS_NUMBER);
    }

    public String getIsRuleComplete(String projectName, String parameterFile) {
        return String.valueOf(call(ApiPaths.RULE_STATUS, model(projectName, parameterFile), BooleanValue.class,
                XmRemote.SHORT_CALL).value());
    }

    // 메타 파일의 키와 값 전체입니다.
    public Map<String, String> readMeta(String projectName, String metaFile) {
        String[][] rows = call(ApiPaths.META_READ, new MetaFileRequest(projectName, metaFile), StringTableValue.class,
                XmRemote.LONG_CALL).value();
        Map<String, String> values = new LinkedHashMap<>();
        for (String[] row : rows) {
            values.put(row[0], row[1]);
        }
        return values;
    }

    // setProfile은 모아 두었다가 commitWrites에서 요청 하나로 보냅니다.
    public void beginWrites() {
        entries.clear();
        writeProject = null;
        writeFile = null;
    }

    public void setProfile(String projectName, String metaFile, String key, String value) {
        writeProject = projectName;
        writeFile = metaFile;
        entries.add(new MetaEntry(key, value, null));
    }

    // 규칙 표 스키마는 서버가 저장 요청 안에서 씁니다.
    public void setSchema(String projectName, String ruleArc) {
    }

    public void commitWrites() {
        MetaFile file = new MetaFile(writeFile, entries.toArray(MetaEntry[]::new));
        call(ApiPaths.META_WRITE, new MetaWriteRequest(writeProject, new MetaFile[] {file}), null,
                XmRemote.LONG_CALL);
    }

    public void abortWrites() {
        beginWrites();
    }
}
