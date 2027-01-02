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
import xmminer.xmapi.ComputeCheckValue;
import xmminer.xmapi.ComputeCodes;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmserver.xmgraph.xmdnode.xmdnodecolumncompute.XMBDNodeColumnCompute;

// SPEC-20270102-column-compute AC-6 (REQ-2, REQ-3, REQ-4, REQ-6, REQ-7)
// 같은 샘플을 추출한 프로젝트 둘에서 같은 시나리오를 서버 직접 호출(prjA)과 REST 프록시(prjB)로 돌려 반환 값과 프로젝트의
// 모든 파일을 비교합니다.
class RemoteColumnComputeEquivalenceTest {

    private static final Map<String, String> TYPES = Map.of("ID", "INTEGER", "age", "INTEGER");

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
        assertEquals(20, home.extract("prjA", "cosmetic.csv", TYPES));
        assertEquals(20, home.extract("prjB", "cosmetic.csv", TYPES));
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

    private static List<String> direct(String name, String formula) {
        XMBDNodeColumnCompute n = new XMBDNodeColumnCompute();
        List<String> d = new ArrayList<>();
        d.add("edit " + n.setFileStatus("prjA", "arc1", "arc2", "edit"));
        d.add("columns " + Arrays.toString(n.getColumnList()));
        d.add("types " + Arrays.toString(n.getColumnType()));
        d.add("settings " + n.getComputeName() + "|" + n.getComputeFormula());
        d.add("check " + n.check(name, formula));
        d.add("save " + n.saveSettings(name, formula));
        d.add("reopen " + n.setFileStatus("prjA", "arc1", "arc2", "edit"));
        d.add("settings " + n.getComputeName() + "|" + n.getComputeFormula());
        d.add("ready " + n.setFileStatus("prjA", "arc1", "arc2", "run"));
        d.add("progress " + n.GetPBMin() + "," + n.GetPBMax());
        n.InitializeRunning();
        d.add("run " + n.Run());
        d.add("running " + n.IsRunning());
        d.add("value " + n.GetPBValue());
        return d;
    }

    private static List<String> remote(String name, String formula) {
        RemoteDNodeColumnCompute n = new RemoteDNodeColumnCompute();
        List<String> d = new ArrayList<>();
        d.add("edit " + n.setFileStatus("prjB", "arc1", "arc2", "edit"));
        d.add("columns " + Arrays.toString(n.getColumnList()));
        d.add("types " + Arrays.toString(n.getColumnType()));
        d.add("settings " + n.getComputeName() + "|" + n.getComputeFormula());
        d.add("check " + n.check(name, formula));
        d.add("save " + n.saveSettings(name, formula));
        d.add("reopen " + n.setFileStatus("prjB", "arc1", "arc2", "edit"));
        d.add("settings " + n.getComputeName() + "|" + n.getComputeFormula());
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

            List<String> local = direct("new_age", "(age*3)");
            List<String> remote = remote("new_age", "(age*3)");

            assertEquals(local, remote);
            assertTrue(remote.containsAll(List.of("save 0", "settings new_age|(age*3)", "ready 0", "run 0")),
                    remote.toString());
            assertEquals(files(home, "prjA"), files(home, "prjB"));
            assertTrue(files(home, "prjB").containsKey("data/arc2.data"));
        }
    }

    @Test
    void theReasonAndThePositionComeFromTheServer(@TempDir Path dir) {
        startEmbedded();
        try (TestHome home = new TestHome(dir)) {
            prepare(home);
            XMBDNodeColumnCompute direct = new XMBDNodeColumnCompute();
            assertEquals(0, direct.setFileStatus("prjA", "arc1", "arc2", "edit"));
            RemoteDNodeColumnCompute remote = new RemoteDNodeColumnCompute();
            assertEquals(0, remote.setFileStatus("prjB", "arc1", "arc2", "edit"));
            for (String[] s : new String[][] {{"age", "1"}, {"", "1"}, {"n", ""}, {"n", "age+nope"}, {"n", "abs(1,2)"},
                    {"n", "age age"}, {"n", "[age]*C0"}}) {
                assertEquals(direct.check(s[0], s[1]), remote.check(s[0], s[1]), s[0] + " = " + s[1]);
            }
            assertEquals(new ComputeCheckValue(ComputeCodes.FORMULA_UNKNOWN_COLUMN, 4), remote.check("n", "age+nope"));
            // 규칙에 맞지 않는 저장은 거절이고 아무것도 쓰지 않습니다.
            Map<String, String> before = files(home, "prjB");
            assertThrows(XmApiException.class, () -> remote.saveSettings("n", "age+nope"));
            assertEquals(before, files(home, "prjB"));
        }
    }

    @Test
    void oneHandleIsOpenedAtTheFirstCall() throws IOException {
        fake = new FakeColumnComputeServer();
        fake.start();
        RemoteDNodeColumnCompute n = new RemoteDNodeColumnCompute();
        assertEquals(List.of(), fake.methods);
        assertEquals(20, n.GetPBMax());
        assertArrayEquals(new String[] {"INTEGER", "STRING"}, n.getColumnType());
        assertEquals(1, fake.count(ApiPaths.COLUMNCOMPUTES));
    }

    @Test
    void refusedCallsThrowInsteadOfMakingUpValues() throws IOException {
        fake = new FakeColumnComputeServer();
        for (String method : List.of(ApiPaths.FILE_STATUS, ApiPaths.COLUMN_TYPE, ApiPaths.SETTINGS,
                ApiPaths.CHECK_SETTINGS, ApiPaths.SAVE_SETTINGS, ApiPaths.RUN)) {
            fake.refuse(method);
        }
        fake.start();
        RemoteDNodeColumnCompute n = new RemoteDNodeColumnCompute();
        XmApiException e = assertThrows(XmApiException.class, () -> n.setFileStatus("p", "arc1", "arc2", "edit"));
        assertEquals(ErrorCodes.BUSY, e.code());
        assertThrows(XmApiException.class, n::getColumnType);
        assertThrows(XmApiException.class, n::getComputeName);
        assertThrows(XmApiException.class, n::getComputeFormula);
        assertThrows(XmApiException.class, () -> n.check("n", "1"));
        assertThrows(XmApiException.class, () -> n.saveSettings("n", "1"));
        assertThrows(XmApiException.class, n::Run);
    }

    // 서버는 실행 요청을 받을 때 지난 중지 표시를 지웁니다. 그 전에 누른 중지는 접수 뒤에 다시 보냅니다(REQ-7).
    @Test
    void aStopBeforeTheRunIsAcceptedIsSentAgain() throws IOException {
        fake = new FakeColumnComputeServer();
        fake.start();
        RemoteDNodeColumnCompute n = new RemoteDNodeColumnCompute();
        n.InitializeRunning();
        fake.beforeRunReply = n::StopRunning;
        n.Run();
        assertEquals(List.of(ApiPaths.COLUMNCOMPUTES, ApiPaths.RUN, ApiPaths.STOP_RUNNING, ApiPaths.STOP_RUNNING),
                fake.methods);

        fake.beforeRunReply = () -> { };
        n.InitializeRunning();
        n.Run();
        assertEquals(2, fake.count(ApiPaths.STOP_RUNNING), "a new run forgets the old stop");
    }
}
