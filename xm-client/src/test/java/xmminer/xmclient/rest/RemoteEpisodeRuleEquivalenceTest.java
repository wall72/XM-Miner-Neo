package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.EpisodeCheckValue;
import xmminer.xmapi.EpisodeCodes;
import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule.XMBMNodeEpisodeRule;

// SPEC-20270102-episode-rule AC-7 (REQ-2, REQ-3, REQ-4, REQ-6, REQ-7)
// 같은 샘플을 추출한 프로젝트 둘에서 같은 시나리오를 서버 직접 호출(prjA)과 REST 프록시(prjB)로 돌려 반환 값과 프로젝트의
// 모든 파일을 비교합니다.
class RemoteEpisodeRuleEquivalenceTest {

    private static final EpisodeSettingRequest SETTINGS = new EpisodeSettingRequest("data", "site", "10",
            EpisodeCodes.MINUTE, "1", "60", 3);

    private FakeColumnComputeServer fake;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
    }

    private static void startEmbedded() {
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
    }

    private static void prepare(TestHome home) {
        for (String project : List.of("prjA", "prjB")) {
            assertTrue(home.extract(project, "log.csv", Map.of("data", "DATE"), "yyyy-MM-dd HH:mm") > 90);
        }
    }

    private static Map<String, String> files(TestHome home, String project) {
        Map<String, String> out = new TreeMap<>();
        Path dir = home.projectDir(project);
        try (var walk = Files.walk(dir)) {
            for (Path f : (Iterable<Path>) walk.filter(Files::isRegularFile)::iterator) {
                out.put(dir.relativize(f).toString(), HexFormat.of().formatHex(Files.readAllBytes(f)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    private static List<String> direct(EpisodeSettingRequest s) {
        XMBMNodeEpisodeRule n = new XMBMNodeEpisodeRule();
        List<String> d = new ArrayList<>();
        d.add("edit " + n.setFileStatus("prjA", "arc1", "arc2", "edit"));
        d.add("columns " + Arrays.toString(n.getColumnList()));
        d.add("types " + Arrays.toString(n.getColumnType()));
        d.add("settings " + n.getSettings());
        d.add("check " + n.check(s));
        d.add("save " + n.saveSettings(s));
        d.add("reopen " + n.setFileStatus("prjA", "arc1", "arc2", "edit"));
        d.add("settings " + n.getSettings());
        d.add("ready " + n.setFileStatus("prjA", "arc1", "arc2", "run"));
        d.add("progress " + n.GetPBMin() + "," + n.GetPBMax());
        n.InitializeRunning();
        d.add("run " + n.Run());
        d.add("running " + n.IsRunning());
        d.add("value " + n.GetPBValue());
        return d;
    }

    private static List<String> remote(EpisodeSettingRequest s) {
        RemoteMNodeEpisodeRule n = new RemoteMNodeEpisodeRule();
        List<String> d = new ArrayList<>();
        d.add("edit " + n.setFileStatus("prjB", "arc1", "arc2", "edit"));
        d.add("columns " + Arrays.toString(n.getColumnList()));
        d.add("types " + Arrays.toString(n.getColumnType()));
        d.add("settings " + n.getSettings());
        d.add("check " + n.check(s));
        d.add("save " + n.saveSettings(s));
        d.add("reopen " + n.setFileStatus("prjB", "arc1", "arc2", "edit"));
        d.add("settings " + n.getSettings());
        d.add("ready " + n.setFileStatus("prjB", "arc1", "arc2", "run"));
        d.add("progress " + n.GetPBMin() + "," + n.GetPBMax());
        n.InitializeRunning();
        d.add("run " + n.Run());
        d.add("running " + n.IsRunning());
        d.add("value " + n.GetPBValue());
        return d;
    }

    @Test
    void theResultIsTheSameAsADirectServerCall(@TempDir Path dir) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            prepare(home);

            List<String> local = direct(SETTINGS);
            List<String> remote = remote(SETTINGS);

            assertEquals(local, remote);
            assertTrue(remote.containsAll(List.of("save 0", "settings " + SETTINGS, "ready 0", "run 0")),
                    remote.toString());
            assertEquals(files(home, "prjA"), files(home, "prjB"));
            assertTrue(files(home, "prjB").containsKey("data/arc2.data"));
        }
    }

    @Test
    void theReasonComesFromTheServer(@TempDir Path dir) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            XMBMNodeEpisodeRule direct = new XMBMNodeEpisodeRule();
            assertEquals(0, direct.setFileStatus("prjA", "arc1", "arc2", "edit"));
            RemoteMNodeEpisodeRule remote = new RemoteMNodeEpisodeRule();
            assertEquals(0, remote.setFileStatus("prjB", "arc1", "arc2", "edit"));
            EpisodeSettingRequest wrong = new EpisodeSettingRequest("site", "site", "10", "MINUTE", "1", "60", 3);
            for (EpisodeSettingRequest s : List.of(SETTINGS, wrong,
                    new EpisodeSettingRequest("data", "", "10", "MINUTE", "1", "60", 3),
                    new EpisodeSettingRequest("data", "site", "0", "MINUTE", "1", "60", 3),
                    new EpisodeSettingRequest("data", "site", "10", "MINUTE", "101", "60", 3),
                    new EpisodeSettingRequest("data", "site", "10", "MINUTE", "1", "60", 9))) {
                assertEquals(direct.check(s), remote.check(s), s.toString());
            }
            assertEquals(new EpisodeCheckValue(EpisodeCodes.TIME_TYPE), remote.check(wrong));
            // 규칙에 맞지 않는 저장은 거절이고 아무것도 쓰지 않습니다.
            Map<String, String> before = files(home, "prjB");
            assertThrows(XmApiException.class, () -> remote.saveSettings(wrong));
            assertEquals(before, files(home, "prjB"));
        }
    }

    @Test
    void oneHandleIsOpenedAtTheFirstCall() throws IOException {
        fake = new FakeColumnComputeServer();
        fake.start();
        RemoteMNodeEpisodeRule n = new RemoteMNodeEpisodeRule();
        assertEquals(List.of(), fake.methods);
        assertEquals(20, n.GetPBMax());
        assertArrayEquals(new String[] {"INTEGER", "STRING"}, n.getColumnType());
        assertEquals(1, fake.count(ApiPaths.EPISODERULES));
    }

    @Test
    void refusedCallsThrowInsteadOfMakingUpValues() throws IOException {
        fake = new FakeColumnComputeServer();
        for (String method : List.of(ApiPaths.FILE_STATUS, ApiPaths.COLUMN_TYPE, ApiPaths.SETTINGS,
                ApiPaths.CHECK_SETTINGS, ApiPaths.SAVE_SETTINGS, ApiPaths.RUN)) {
            fake.refuse(method);
        }
        fake.start();
        RemoteMNodeEpisodeRule n = new RemoteMNodeEpisodeRule();
        XmApiException e = assertThrows(XmApiException.class, () -> n.setFileStatus("p", "arc1", "arc2", "edit"));
        assertEquals(ErrorCodes.BUSY, e.code());
        assertThrows(XmApiException.class, n::getColumnType);
        assertThrows(XmApiException.class, n::getSettings);
        assertThrows(XmApiException.class, () -> n.check(SETTINGS));
        assertThrows(XmApiException.class, () -> n.saveSettings(SETTINGS));
        assertThrows(XmApiException.class, n::Run);
    }

    // 서버는 실행 요청을 받을 때 지난 중지 표시를 지웁니다. 그 전에 누른 중지는 접수 뒤에 다시 보냅니다(REQ-7).
    @Test
    void aStopBeforeTheRunIsAcceptedIsSentAgain() throws IOException {
        fake = new FakeColumnComputeServer();
        fake.start();
        RemoteMNodeEpisodeRule n = new RemoteMNodeEpisodeRule();
        n.InitializeRunning();
        fake.beforeRunReply = n::StopRunning;
        n.Run();
        assertEquals(List.of(ApiPaths.EPISODERULES, ApiPaths.RUN, ApiPaths.STOP_RUNNING, ApiPaths.STOP_RUNNING),
                fake.methods);

        fake.beforeRunReply = () -> { };
        n.InitializeRunning();
        n.Run();
        assertEquals(2, fake.count(ApiPaths.STOP_RUNNING), "a new run forgets the old stop");
    }
}
