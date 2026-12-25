package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.RegressionRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmserver.xmgraph.xmmnode.xmmnoderegression.XMBMNodeRegression;

// 회귀 REST 테스트의 공통 기반(SPEC-20261224-rest-mnode-regression AC-1, AC-2). 임시 앱 홈은 QueryNodeTestBase가 둡니다.
abstract class RegressionNodeTestBase extends QueryNodeTestBase {

    // 레거시 호출을 순서대로 적고, 파일은 읽지도 쓰지도 않습니다.
    static class RecordingRegression extends XMBMNodeRegression {
        final AtomicInteger calls = new AtomicInteger();
        final List<String> order = new ArrayList<>();

        synchronized void record(String name) {
            calls.incrementAndGet();
            order.add(name);
        }

        synchronized List<String> order() {
            return List.copyOf(order);
        }

        @Override
        public int Initialize(String project, String meta) {
            record("Initialize");
            return 0;
        }

        @Override
        public void Finalize() {
            record("Finalize");
        }

        @Override
        public int SetSchema(String next, String y, String[] x, boolean intercept) {
            record("SetSchema");
            return 0;
        }

        @Override
        public int InitializeRunning() {
            record("InitializeRunning");
            return 0;
        }

        @Override
        public int Run(String next, String y, String[] x, boolean intercept) {
            record("Run");
            return 0;
        }
    }

    String openRegression() throws IOException {
        return open(ApiPaths.REGRESSIONS);
    }

    String regression(String handle, String method) {
        return path(ApiPaths.REGRESSIONS, handle, method);
    }

    static RegressionRequest good() {
        return request("y", "x");
    }

    static RegressionRequest request(String y, String... x) {
        return new RegressionRequest(PROJECT, "arc1", "arc2", y, x, true);
    }

    // 입력 메타를 레거시 형식([키]값)으로 직접 씁니다. rows가 null이면 행 수 키를 넣지 않습니다.
    void writeInput(String rows) {
        String text = "[COLUMN_LIST]x^y^z\n" + (rows == null ? "" : "[NUMBER_OF_ROWS]" + rows + "\n");
        try {
            Files.write(metaDir().resolve("arc1.meta"), text.getBytes(Charset.defaultCharset()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void assertError(RawHttp.Response r, int status, String code, String what) {
        assertEquals(status, r.status(), what + " " + r.body());
        assertEquals(code, r.error().code(), what);
    }

    void assertBadRequest(RawHttp.Response r, String what) {
        assertError(r, 400, ErrorCodes.BAD_REQUEST, what);
    }

    RunStatus awaitEnd(String handle) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        RunStatus s = runStatus(ApiPaths.REGRESSIONS, handle);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = runStatus(ApiPaths.REGRESSIONS, handle);
        }
        return s;
    }
}
