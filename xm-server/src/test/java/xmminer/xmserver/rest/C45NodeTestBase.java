package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.MetaEntry;
import xmminer.xmapi.MetaFile;
import xmminer.xmapi.MetaFileRequest;
import xmminer.xmapi.MetaWriteRequest;
import xmminer.xmapi.ModelRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodec45.XMBMNodeC45;

// C4.5 REST 테스트의 공통 기반(SPEC-20261224-rest-mnode-c45 AC-1~AC-3). 임시 앱 홈은 QueryNodeTestBase가 둡니다.
abstract class C45NodeTestBase extends QueryNodeTestBase {

    static final String MODEL = "c45m";
    static final String PAR = "c45m_par";

    // 레거시 호출을 세고, 파일은 읽지도 쓰지도 않습니다.
    static class RecordingC45 extends XMBMNodeC45 {
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public void Setm_sProjectName(String project) {
            calls.incrementAndGet();
        }

        @Override
        public void Setms_modelname(String model) {
            calls.incrementAndGet();
        }

        @Override
        public int Getm_iMethodStatus(String project, String model) {
            calls.incrementAndGet();
            return 17;
        }

        @Override
        public void Read_setFileStatus(String project, String meta) {
            calls.incrementAndGet();
        }

        @Override
        public String Read_getProfile(String key) {
            calls.incrementAndGet();
            return "v";
        }

        @Override
        public void Read_close() {
            calls.incrementAndGet();
        }

        @Override
        public void Write_setFileStatus(String project, String meta) {
            calls.incrementAndGet();
        }

        @Override
        public void Write_setProfile(String key, String value) {
            calls.incrementAndGet();
        }

        @Override
        public void Write_setProfiles(String key, String[] values) {
            calls.incrementAndGet();
        }

        @Override
        public void Write_close() {
            calls.incrementAndGet();
        }

        @Override
        public int GetTreeSize() {
            calls.incrementAndGet();
            return 0;
        }
    }

    String openC45() throws IOException {
        return open(ApiPaths.C45S);
    }

    String c45(String handle, String method) {
        return path(ApiPaths.C45S, handle, method);
    }

    RawHttp.Response read(String handle, String project, String meta) throws IOException {
        return post(c45(handle, ApiPaths.META_READ), new MetaFileRequest(project, meta));
    }

    RawHttp.Response write(String handle, String project, MetaFile... files) throws IOException {
        return post(c45(handle, ApiPaths.META_WRITE), new MetaWriteRequest(project, files));
    }

    static MetaFile file(String name, MetaEntry... entries) {
        return new MetaFile(name, entries);
    }

    static MetaEntry value(String key, String value) {
        return new MetaEntry(key, value, null);
    }

    static MetaEntry values(String key, String... values) {
        return new MetaEntry(key, null, values);
    }

    RawHttp.Response run(String handle) throws IOException {
        return post(c45(handle, ApiPaths.RUN), new ModelRequest(PROJECT, MODEL));
    }

    Path dataDir() {
        return metaDir().resolveSibling("data");
    }

    // 속성 창이 새 노드에서 저장하는 값과 같은 기본값입니다(트리, 학습만).
    Map<String, String> goodValues() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("PROJECT_PASS", home + "/xmminer/user/");
        m.put("TREEGEN", "true");
        m.put("METHODLEARN", "true");
        m.put("METHODTEST", "false");
        m.put("LEARNDATA", "arc1");
        m.put("TESTDATA", "arc1");
        m.put("LEARNRESULT", "arc2");
        m.put("TESTRESULT", "arc3");
        m.put("METHODSTATUS", "0");
        m.put("MINOBS", "2");
        m.put("CF", "0.25");
        m.put("SUBSET", "false");
        m.put("GAINRATIO", "true");
        m.put("REDUNDANCY", "1");
        m.put("SIGTHRESH", "0.05");
        m.put("SIGTEST", "false");
        m.put("COLUMN_LIST", "age^class");
        m.put("COLUMN_TYPE", "INTEGER^STRING");
        return m;
    }

    // 레거시 메타 형식([키]값)으로 직접 씁니다. null 값의 키는 넣지 않습니다.
    void writeMeta(String name, Map<String, String> values) {
        StringBuilder b = new StringBuilder();
        values.forEach((k, v) -> {
            if (v != null) {
                b.append('[').append(k).append(']').append(v).append('\n');
            }
        });
        try {
            Files.write(metaDir().resolve(name + ".meta"), b.toString().getBytes(Charset.defaultCharset()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    byte[] bytes(Path file) {
        try {
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void assertError(RawHttp.Response r, int status, String code, String what) {
        assertEquals(status, r.status(), what + " " + r.body());
        assertEquals(code, r.error().code(), what);
    }

    void assertInvalidPath(RawHttp.Response r, String what) {
        assertError(r, 400, ErrorCodes.INVALID_PATH, what);
    }

    void assertBadRequest(RawHttp.Response r, String what) {
        assertError(r, 400, ErrorCodes.BAD_REQUEST, what);
    }

    RunStatus awaitEnd(String handle) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        RunStatus s = runStatus(ApiPaths.C45S, handle);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = runStatus(ApiPaths.C45S, handle);
        }
        return s;
    }
}
