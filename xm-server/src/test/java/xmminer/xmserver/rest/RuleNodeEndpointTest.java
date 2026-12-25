package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.MetaFileRequest;
import xmminer.xmapi.StringTableValue;

// SPEC-20261225-rest-mnode-rules AC-1 (REQ-2~REQ-5)
// 이름·열·값은 레거시를 부르기 전에 검사하고, 거절하면 파일이 바뀌지 않습니다. 저장에서 받은 이름은 상태·실행에서도 받습니다.
class RuleNodeEndpointTest extends RuleNodeTestBase {

    // "<model>_asso_trans.data"가 255바이트를 넘는 길이입니다.
    private static final String LONG = "m".repeat(245);
    private static final List<String> BAD_NAMES = List.of(".", "..", "a/b", LONG);

    // 이름 거절은 기존 규칙대로 INVALID_PATH, 값 거절은 BAD_REQUEST입니다. 둘 다 400입니다.
    private void assertBadRequest(RawHttp.Response r, String what) {
        assertEquals(400, r.status(), what + " " + r.body());
        assertTrue(Set.of(ErrorCodes.BAD_REQUEST, ErrorCodes.INVALID_PATH).contains(r.error().code()),
                what + " " + r.body());
    }

    private void rejected(Kind kind, String h, List<Path> before, Object body, String method, String what)
            throws Exception {
        assertBadRequest(post(rules(kind, h, method), body), what);
        assertEquals(before, tree(), what);
    }

    @Test
    void badModelNamesAreRejectedBeforeLegacy() throws Exception {
        CountingAssociation asso = countingAssociation();
        CountingSequence seq = countingSequence();
        writeInput("TID^Items^cid^pid^date");
        for (Kind kind : Kind.values()) {
            String h = open(kind.path);
            List<Path> before = tree();
            for (String name : BAD_NAMES) {
                Map<String, String> values =
                        kind == Kind.ASSOCIATION ? associationValues(name) : sequenceValues(name);
                String what = kind + " " + name.length() + " " + name.substring(0, Math.min(4, name.length()));
                rejected(kind, h, before, write(kind, name, values), ApiPaths.META_WRITE, what + " save");
                rejected(kind, h, before, model(name), ApiPaths.RULE_STATUS, what + " status");
                rejected(kind, h, before, model(name), ApiPaths.RUN, what + " run");
            }
            rejected(kind, h, before, new MetaFileRequest(PROJECT, "../arc1"), ApiPaths.META_READ, kind + " read");
        }
        assertEquals(0, asso.calls.get(), "association legacy calls");
        assertEquals(0, seq.calls.get(), "sequence legacy calls");
    }

    @Test
    void columnsMissingFromTheInputAreRejected() throws Exception {
        CountingAssociation asso = countingAssociation();
        CountingSequence seq = countingSequence();
        writeInput("TID^Items^cid^pid^date");
        String a = open(Kind.ASSOCIATION.path);
        String s = open(Kind.SEQUENCE.path);
        List<Path> before = tree();

        for (String key : new String[] {"TRANSID_FLD", "TARGET_FLD"}) {
            assertBadRequest(save(Kind.ASSOCIATION, a, "m", with(associationValues("m"), key, "none")), key);
        }
        Map<String, String> columns = with(with(with(associationValues("m"), "DB_TYPE", "1"), "TRANSID_FLD", null),
                "TARGET_FLD", null);
        assertBadRequest(save(Kind.ASSOCIATION, a, "m", with(columns, "SELECTED_ATTRIBUTES", "TID^none")),
                "selected");
        assertBadRequest(save(Kind.ASSOCIATION, a, "m", columns), "selected missing");
        for (String key : new String[] {"TRANSID_FLD", "TARGET_FLD", "TIME_FLD"}) {
            assertBadRequest(save(Kind.SEQUENCE, s, "m", with(sequenceValues("m"), key, "none")), key);
        }

        assertEquals(before, tree());
        assertEquals(0, asso.calls.get());
        assertEquals(0, seq.calls.get());
    }

    @Test
    void valuesOutOfRangeAreRejectedWithoutWriting() throws Exception {
        CountingAssociation asso = countingAssociation();
        writeInput("TID^Items");
        String h = open(Kind.ASSOCIATION.path);
        List<Path> before = tree();
        String[][] bad = {
            {"MIN_SUP", "0"}, {"MIN_SUP", "-1"}, {"MIN_SUP", "x"}, {"MIN_SUP", "1.5"}, {"MIN_SUP", null},
            {"MIN_SUP_TYPE", "2"}, {"MIN_CONF", "0.0"}, {"MIN_CONF", "1.5"}, {"MIN_CONF", "NaN"},
            {"DB_TYPE", "3"}, {"NUMBER_OF_TRANS", "x"}, {"METAFILE_NAME", ".."}, {"MODEL_NAME", "other"},
            {"PROJECT_NAME", "other"}, {"RULE", "true"}};
        for (String[] b : bad) {
            assertBadRequest(save(Kind.ASSOCIATION, h, "m", with(associationValues("m"), b[0], b[1])),
                    b[0] + "=" + b[1]);
        }
        for (String ratio : new String[] {"0.0", "1.5", "-0.1"}) {
            assertBadRequest(save(Kind.ASSOCIATION, h, "m",
                    with(with(associationValues("m"), "MIN_SUP_TYPE", "1"), "MIN_SUP", ratio)), "ratio " + ratio);
        }
        assertEquals(before, tree());
        assertEquals(0, asso.calls.get());
    }

    @Test
    void unknownHandlesAndOtherKindsAre404() throws Exception {
        CountingAssociation asso = countingAssociation();
        writeInput("TID^Items");
        String a = open(Kind.ASSOCIATION.path);
        for (String path : new String[] {rules(Kind.ASSOCIATION, "nope", ApiPaths.RULE_STATUS),
                rules(Kind.SEQUENCE, a, ApiPaths.RULE_STATUS), rules(Kind.ASSOCIATION, "nope", ApiPaths.RUN),
                rules(Kind.SEQUENCE, a, ApiPaths.RUN)}) {
            RawHttp.Response r = post(path, model("m"));
            assertEquals(404, r.status(), path + " " + r.body());
            assertEquals(ErrorCodes.NOT_FOUND, r.error().code(), path);
        }
        assertEquals(0, asso.calls.get());
    }

    @Test
    void callsWhileARunHoldsTheLockAreBusy() throws Exception {
        CountingAssociation asso = countingAssociation();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        asso.body = () -> {
            entered.countDown();
            try {
                release.await(30, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };
        extractAssociation();
        String h = open(Kind.ASSOCIATION.path);
        try {
            assertEquals(204, save(Kind.ASSOCIATION, h, "m", associationValues("m")).status());
            assertEquals(202, post(rules(Kind.ASSOCIATION, h, ApiPaths.RUN), model("m")).status());
            assertEquals(true, entered.await(10, TimeUnit.SECONDS));
            int calls = asso.calls.get();
            for (RawHttp.Response r : new RawHttp.Response[] {
                    post(rules(Kind.ASSOCIATION, h, ApiPaths.RULE_STATUS), model("m")),
                    save(Kind.ASSOCIATION, h, "m", associationValues("m"))}) {
                assertEquals(409, r.status(), r.body());
                assertEquals(ErrorCodes.BUSY, r.error().code());
            }
            // 지난 실행이 도는 중의 실행 요청입니다(REQ-8).
            RawHttp.Response again = post(rules(Kind.ASSOCIATION, h, ApiPaths.RUN), model("m"));
            assertEquals(409, again.status(), again.body());
            assertEquals(ErrorCodes.RUN_ACTIVE, again.error().code());
            assertEquals(calls, asso.calls.get());
        } finally {
            release.countDown();
        }
        awaitEnd(Kind.ASSOCIATION, h);
    }

    @Test
    void savedNamesAreAcceptedByStatusAndRunAndRead() throws Exception {
        writeInput("TID^Items^cid^pid^date");
        // "<model>_asso_trans.data"가 꼭 255바이트인 한글 이름입니다.
        String longest = "가".repeat(79) + "ab";
        assertEquals(255, (longest + "_asso_trans.data").getBytes(StandardCharsets.UTF_8).length);
        for (String name : new String[] {"model01", "a b.c", longest}) {
            String h = open(Kind.ASSOCIATION.path);
            assertEquals(204, save(Kind.ASSOCIATION, h, name, associationValues(name)).status(), name);
            assertEquals(false, ruleStatus(Kind.ASSOCIATION, h, name));
            RawHttp.Response read = post(rules(Kind.ASSOCIATION, h, ApiPaths.META_READ),
                    new MetaFileRequest(PROJECT, Kind.ASSOCIATION.par(name)));
            assertEquals(200, read.status(), read.body());
            String[][] rows = JSON.readValue(read.body(), StringTableValue.class).value();
            assertArrayEquals(new String[] {"MODEL_NAME", name},
                    java.util.Arrays.stream(rows).filter(x -> x[0].equals("MODEL_NAME")).findFirst().orElseThrow());
            assertEquals(202, post(rules(Kind.ASSOCIATION, h, ApiPaths.RUN), model(name)).status(), name);
            awaitEnd(Kind.ASSOCIATION, h);
        }
    }

    @Test
    void transactionNumberAndProgressAreReadable() throws Exception {
        for (Kind kind : Kind.values()) {
            String h = open(kind.path);
            value(post(rules(kind, h, ApiPaths.TRANS_NUMBER), null));
            value(post(rules(kind, h, ApiPaths.PB_MIN), null));
            value(post(rules(kind, h, ApiPaths.PB_MAX), null));
            value(post(rules(kind, h, ApiPaths.PB_VALUE), null));
            assertEquals(false, ruleStatus(kind, h, "nothing"));
        }
    }
}
