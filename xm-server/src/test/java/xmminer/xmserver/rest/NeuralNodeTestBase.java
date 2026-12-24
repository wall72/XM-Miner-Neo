package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeneuralnetwork.XMBMNodeNeuralNetwork;

// 신경망 REST 테스트의 공통 기반(SPEC-20261224-rest-mnode-neural AC-1~AC-3). 임시 앱 홈은 QueryNodeTestBase가 둡니다.
abstract class NeuralNodeTestBase extends QueryNodeTestBase {

    static final String PAR = "net_par";

    // 메타를 만지는 호출을 세고, 파일은 읽지도 쓰지도 않습니다.
    static class RecordingNeural extends XMBMNodeNeuralNetwork {
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public String getProfile(String project, String meta, String key) {
            calls.incrementAndGet();
            return "v";
        }

        @Override
        public void setProfile(String project, String meta, String key, String value) {
            calls.incrementAndGet();
        }

        @Override
        public void setProfiles(String project, String meta, String key, String[] value) {
            calls.incrementAndGet();
        }

        @Override
        public void setSchema(String project, String parameterFile) {
            calls.incrementAndGet();
        }

        @Override
        public void setParameterFileName(String name) {
            calls.incrementAndGet();
        }

        @Override
        public void setProjectName(String project, String next) {
            calls.incrementAndGet();
        }
    }

    String openNeural() throws IOException {
        return open(ApiPaths.NEURALNETWORKS);
    }

    String neural(String handle, String method) {
        return path(ApiPaths.NEURALNETWORKS, handle, method);
    }

    // 학습 한 번에 필요한 저장 값 전부입니다. 값마다 바꿔 거절을 확인합니다.
    Map<String, String> goodValues() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("PROJECT_NAME", PROJECT);
        m.put("PROJECT_PATH", home + "/xmminer/user/");
        m.put("NETWORK_NAME", "net");
        m.put("METHODLEARN", "true");
        m.put("METHODTEST", "false");
        m.put("LEARNDATA", "arc1");
        m.put("TESTDATA", "arc1");
        m.put("LEARNRESULT", "arc2");
        m.put("TESTRESULT", "arc3");
        m.put("ERRORCRITERIA", "0.1");
        m.put("ENDINGEPOCH", "20");
        m.put("LEARNINGRATE", "0.5");
        m.put("MOMENTUMRATE", "0.9");
        m.put("HIDDENLAYERNUM", "1");
        m.put("HIDDENNODE", "3^2^2");
        m.put("INPUT_COLUMN_LIST", "x1^x2");
        m.put("OUTPUT_COLUMN_LIST", "x3");
        m.put("INPUT_COLUMN_TYPE", "INTEGER^INTEGER");
        m.put("OUTPUT_COLUMN_TYPE", "INTEGER");
        m.put("INPUT_TRANS_METHOD", "Normalize^Normalize");
        m.put("OUTPUT_TRANS_METHOD", "Normalize");
        m.put("NUMBER_OF_LEARN_DATA_SET", "4");
        m.put("NUMBER_OF_TEST_DATA_SET", "4");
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
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(60);
        RunStatus s = runStatus(ApiPaths.NEURALNETWORKS, handle);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = runStatus(ApiPaths.NEURALNETWORKS, handle);
        }
        return s;
    }
}
