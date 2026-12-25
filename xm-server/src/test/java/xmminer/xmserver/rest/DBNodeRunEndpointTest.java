package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.IntValue;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmapi.StringValue;
import xmminer.xmlib.XMGEStatus;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.FakeDb;

// SPEC-20261225-rest-db-node AC-6 (REQ-10, REQ-11)
// 저장 정보 접속, 실행 초기화, 비동기 실행, 상태 폴링 순으로 부릅니다. 중지는 실행 안 함이고 arc 파일은 그대로입니다.
class DBNodeRunEndpointTest extends DbNodeTestBase {

    // 설정을 저장하고 저장 정보로 접속해 실행 초기화까지 한 핸들입니다.
    private String prepared() throws IOException {
        String h = connected();
        assertNoContent(call(h, ApiPaths.SAVE_SETTINGS, goodSave()));
        assertNoContent(call(h, ApiPaths.CONNECT_SAVED, named(PROJECT)));
        assertNoContent(call(h, ApiPaths.INITIALIZE_RUNNING, null));
        db.clearSqls();
        return h;
    }

    private Path arcData() {
        return projectDir().resolve("data/arc" + ARC + ".data");
    }

    private Path oldArc() throws IOException {
        Files.writeString(arcData(), "OLD");
        return arcData();
    }

    private String runError(String h) throws IOException {
        return ok(call(h, ApiPaths.RUN_ERROR, null), StringValue.class).value();
    }

    @Test
    void aRunExtractsTheRowsAndClosesTheConnection() throws Exception {
        String h = prepared();
        int closes = db.closes();
        RawHttp.Response r = startRun(h);
        assertEquals(202, r.status(), r.body());
        RunStatus s = awaitEnd(h);
        assertEquals(RunStates.DONE, s.state());
        assertEquals(XMGEStatus.RUN_SUCCESS, s.result());
        assertTrue(Files.readString(arcData(), StandardCharsets.UTF_8).startsWith("KIM"));
        assertTrue(Files.readAllLines(projectDir().resolve("meta/arc" + ARC + ".meta"), StandardCharsets.UTF_8)
                .contains("[NUMBER_OF_ROWS]2"));
        assertEquals(closes + 1, db.closes());
        assertDbFailed(call(h, ApiPaths.TABLE_NAMES, null), "closed after the run");
        assertDbFailed(startRun(h), "not connected");
        assertEquals(1, ok(call(h, ApiPaths.PB_MIN, null), IntValue.class).value());
        assertEquals(2, ok(call(h, ApiPaths.PB_MAX, null), IntValue.class).value());
        assertEquals(1, ok(call(h, ApiPaths.PB_VALUE, null), IntValue.class).value());
    }

    @Test
    void aStopPressedBeforeTheRunIsRemembered() throws Exception {
        String h = prepared();
        Path arc = oldArc();
        assertTrue(stop(h));
        assertEquals(202, startRun(h).status());
        assertEquals(XMGEStatus.RUN_NORUN, awaitEnd(h).result());
        assertEquals("OLD", Files.readString(arc));
        assertEquals(List.of(), db.sqls());
    }

    private void assertStopDuring(Predicate<String> query) throws Exception {
        String h = prepared();
        Path arc = oldArc();
        db.block(query);
        assertEquals(202, startRun(h).status());
        assertTrue(db.blocked.await(5, TimeUnit.SECONDS));
        assertTrue(stop(h));
        RunStatus s = awaitEnd(h);
        assertEquals(RunStates.DONE, s.state());
        assertEquals(XMGEStatus.RUN_NORUN, s.result());
        assertEquals(1, db.cancels());
        assertEquals("OLD", Files.readString(arc));
    }

    @Test
    void aStopDuringTheRowCountIsNotRun() throws Exception {
        assertStopDuring(FakeDb::isCount);
    }

    @Test
    void aStopDuringTheExtractionQueryIsNotRun() throws Exception {
        assertStopDuring(FakeDb::isData);
    }

    @Test
    void aStopBetweenRowsIsNotRun() throws Exception {
        String h = prepared();
        Path arc = oldArc();
        // 첫 행의 값을 읽을 때 중지를 누릅니다.
        Object stopWhenRead = new Object() {
            @Override
            public String toString() {
                try {
                    stop(h);
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
                return "v";
            }
        };
        db.rows(new Object[] {stopWhenRead, "a", "1"}, new Object[] {"b", "c", "2"});
        assertEquals(202, startRun(h).status());
        assertEquals(XMGEStatus.RUN_NORUN, awaitEnd(h).result());
        assertEquals("OLD", Files.readString(arc));
    }

    @Test
    void initializingForgetsTheOldStop() throws Exception {
        String h = prepared();
        assertTrue(stop(h));
        assertNoContent(call(h, ApiPaths.INITIALIZE_RUNNING, null));
        assertEquals(202, startRun(h).status());
        assertEquals(XMGEStatus.RUN_SUCCESS, awaitEnd(h).result());
    }

    @Test
    void aSecondRunAndAnInitializationWhileRunningAreRefused() throws Exception {
        String h = prepared();
        db.block(FakeDb::isCount);
        assertEquals(202, startRun(h).status());
        assertTrue(db.blocked.await(5, TimeUnit.SECONDS));
        for (RawHttp.Response r : new RawHttp.Response[] {startRun(h),
            call(h, ApiPaths.INITIALIZE_RUNNING, null)}) {
            assertEquals(409, r.status(), r.body());
            assertEquals(ErrorCodes.RUN_ACTIVE, r.error().code());
        }
        db.unblock();
        assertEquals(XMGEStatus.RUN_SUCCESS, awaitEnd(h).result());
    }

    @Test
    void aFailedExtractionReportsItsReasonAndKeepsTheArc() throws Exception {
        String h = prepared();
        Path arc = oldArc();
        int closes = db.closes();
        db.failQueries(FakeDb::isData, new SQLException("SENTINEL-DRIVER", "42000", 942));
        assertEquals(202, startRun(h).status());
        RunStatus s = awaitEnd(h);
        assertEquals(XMGEStatus.RUN_ERROR, s.result());
        String reason = runError(h);
        assertTrue(reason.contains("942") && !reason.contains("SENTINEL"), reason);
        assertEquals("OLD", Files.readString(arc));
        assertEquals(closes + 1, db.closes());
    }

    @Test
    void aRunOfANodeWithoutSettingsFails() throws Exception {
        String h = connected();
        assertEquals(202, startRun(h).status());
        assertEquals(XMGEStatus.RUN_ERROR, awaitEnd(h).result());
        String reason = runError(h);
        assertEquals("DB Extract is not configured.", reason);
        assertFalse(Files.exists(arcData()));
    }
}
