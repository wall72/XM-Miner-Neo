package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.HandleResponse;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.PartitioningStatusRequest;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.SamplingStatusRequest;
import xmminer.xmapi.SessionResponse;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodepartitioning.XMBDNodePartitioning;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodesampling.XMBDNodeSampling;

// 분할·샘플링 REST 테스트의 공통 기반(SPEC-20261224-rest-dnode-split AC-1~AC-3).
// 임시 앱 홈에 프로젝트 p의 arc1~arc3 메타를 직접 씁니다. 실제 앱 홈(~/.xmminer)을 쓰지 않습니다.
abstract class SplitNodeTestBase {

    static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    static final String PROJECT = "p";

    // 레거시 호출을 세는 분할 노드. 동작은 레거시 그대로입니다.
    static class RecordingPartitioning extends XMBDNodePartitioning {
        final AtomicInteger statuses = new AtomicInteger();
        final AtomicInteger setters = new AtomicInteger();
        final AtomicInteger runs = new AtomicInteger();

        @Override
        public int setFileStatus(String project, String previous, String training, String validation, String job) {
            statuses.incrementAndGet();
            return super.setFileStatus(project, previous, training, validation, job);
        }

        @Override
        public void setSelectedIndex(int i) {
            setters.incrementAndGet();
            super.setSelectedIndex(i);
        }

        @Override
        public void setTrainingNumber(int i) {
            setters.incrementAndGet();
            super.setTrainingNumber(i);
        }

        @Override
        public void setValidationNumber(int i) {
            setters.incrementAndGet();
            super.setValidationNumber(i);
        }

        @Override
        public void setTrainingValue(String[][] v) {
            setters.incrementAndGet();
            super.setTrainingValue(v);
        }

        @Override
        public void setValidationValue(String[][] v) {
            setters.incrementAndGet();
            super.setValidationValue(v);
        }

        @Override
        public int Run() {
            runs.incrementAndGet();
            return super.Run();
        }
    }

    static class RecordingSampling extends XMBDNodeSampling {
        final AtomicInteger statuses = new AtomicInteger();
        final AtomicInteger setters = new AtomicInteger();
        final AtomicInteger runs = new AtomicInteger();

        @Override
        public int setFileStatus(String project, String previous, String next, String job) {
            statuses.incrementAndGet();
            return super.setFileStatus(project, previous, next, job);
        }

        @Override
        public void setSamplingNumber(int i) {
            setters.incrementAndGet();
            super.setSamplingNumber(i);
        }

        @Override
        public void setSelectedIndex(int i) {
            setters.incrementAndGet();
            super.setSelectedIndex(i);
        }

        @Override
        public void setCheckBoxValue(int i) {
            setters.incrementAndGet();
            super.setCheckBoxValue(i);
        }

        @Override
        public void setClusteringNumber(int i) {
            setters.incrementAndGet();
            super.setClusteringNumber(i);
        }

        @Override
        public int Run() {
            runs.incrementAndGet();
            return super.Run();
        }
    }

    static int port;
    String sessionId;
    final List<String> bodies = new ArrayList<>();
    private String previousMinerdir;

    @TempDir
    Path home;

    @TempDir
    Path outside;

    @BeforeAll
    static void startServer() {
        port = RawHttp.port(XmServer.start(RawHttp.TOKEN, TestLegacyFactory.class));
    }

    @AfterAll
    static void stopServer() {
        XmServer.stop();
    }

    @BeforeEach
    void openSession() throws Exception {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        Files.createDirectories(metaDir());
        Files.createDirectories(metaDir().resolveSibling("data"));
        Files.createDirectories(metaDir().resolveSibling("index"));
        TestLegacyFactory.reset();
        RawHttp.Response r = post(ApiPaths.SESSIONS, null);
        assertEquals(201, r.status(), r.body());
        sessionId = JSON.readValue(r.body(), SessionResponse.class).id();
    }

    @AfterEach
    void closeSession() throws Exception {
        RawHttp.delete(port, ApiPaths.session(sessionId));
        TestLegacyFactory.reset();
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    Path metaDir() {
        return home.resolve("xmminer/user").resolve(PROJECT).resolve("meta");
    }

    void writeMeta(String arc, String... profiles) {
        try {
            Files.write(metaDir().resolve(arc + ".meta"), List.of(profiles), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // arc1(전체 total행)만 둡니다.
    void writeInput(int total, int partitionIndex) {
        writeMeta("arc1", "[NUMBER_OF_ROWS]" + total, "[COLUMN_LIST]a^b", "[partition_index]" + partitionIndex);
    }

    List<Path> tree() {
        try (Stream<Path> a = Files.walk(home); Stream<Path> b = Files.walk(outside)) {
            return Stream.concat(a, b).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    RawHttp.Response post(String path, Object body) throws IOException {
        RawHttp.Response r = body == null
                ? RawHttp.exchange(port,
                        RawHttp.head("POST", path, RawHttp.host(port), RawHttp.TOKEN, "Content-Length: 0"), null)
                : RawHttp.postJson(port, path, JSON.writeValueAsString(body));
        bodies.add(r.body());
        return r;
    }

    String open(String kind) throws IOException {
        RawHttp.Response r = post(ApiPaths.handles(sessionId, kind), null);
        assertEquals(201, r.status(), r.body());
        return JSON.readValue(r.body(), HandleResponse.class).handle();
    }

    String path(String kind, String handle, String method) {
        return ApiPaths.call(sessionId, kind, handle, method);
    }

    static PartitioningStatusRequest partitioningStatus(String job) {
        return new PartitioningStatusRequest(PROJECT, "arc1", "arc2", "arc3", job);
    }

    static SamplingStatusRequest samplingStatus(String job) {
        return new SamplingStatusRequest(PROJECT, "arc1", "arc2", job);
    }

    // 200과 IntValue를 확인하고 값을 돌려줍니다.
    int value(RawHttp.Response r) {
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), IntValue.class).value();
    }

    RunStatus runStatus(String kind, String handle) throws IOException {
        RawHttp.Response r = post(path(kind, handle, ApiPaths.RUN_STATUS), null);
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), RunStatus.class);
    }
}
