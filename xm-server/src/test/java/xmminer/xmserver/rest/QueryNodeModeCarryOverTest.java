package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.CalOptionRequest;
import xmminer.xmapi.CalculateStatusRequest;
import xmminer.xmapi.NameRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.StringArrayValue;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// SPEC-20261224-rest-dnode-query D-5: 최빈값을 끈 문자열 열에는 앞서 계산한 열의 최빈값이 남지 않습니다.
class QueryNodeModeCarryOverTest extends QueryNodeTestBase {

    private static final String WORKCLASS = "\"Col002\"";
    private static final String EDUCATION = "\"Col004\"";
    private static final int MODE = 3;

    private String calculate;

    private void send(String method, Object body) throws IOException {
        RawHttp.Response r = post(path(ApiPaths.CALCULATES, calculate, method), body);
        assertEquals(204, r.status(), method + " " + r.body());
    }

    private String[] result(String column) throws IOException {
        RawHttp.Response r = post(path(ApiPaths.CALCULATES, calculate, ApiPaths.RESULT_VALUE),
                new NameRequest(column));
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), StringArrayValue.class).value();
    }

    @Test
    void aColumnWithoutTheModeOptionDoesNotKeepThePreviousMode() throws Exception {
        try (XmTestProject project = new XmTestProject(home, PROJECT)) {
            project.extractCsv("adult.csv", 1, Map.of(), true, "yyyy-MM-dd");
            calculate = open(ApiPaths.CALCULATES);
            send(ApiPaths.FILE_STATUS, new CalculateStatusRequest(PROJECT, "arc1"));
            send(ApiPaths.CAL_COLUMN_LIST, new StringArrayValue(new String[] {WORKCLASS, EDUCATION}));
            send(ApiPaths.CAL_COLUMN_TYPE, new StringArrayValue(new String[] {"STRING", "STRING"}));
            send(ApiPaths.CAL_OPTION_LIST, new CalOptionRequest(WORKCLASS, new int[] {0, 0, 0, 1, 0}));
            send(ApiPaths.CAL_OPTION_LIST, new CalOptionRequest(EDUCATION, new int[] {0, 0, 0, 0, 1}));
            assertEquals(202, post(path(ApiPaths.CALCULATES, calculate, ApiPaths.RUN), null).status());
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (RunStates.RUNNING.equals(runStatus(ApiPaths.CALCULATES, calculate).state())
                    && System.nanoTime() < deadline) {
                Thread.sleep(20);
            }
            assertEquals(RunStates.DONE, runStatus(ApiPaths.CALCULATES, calculate).state());

            String mode = result(WORKCLASS)[MODE];
            assertNotNull(mode);
            assertNull(result(EDUCATION)[MODE], "mode of the column without the option");

            send(ApiPaths.CLOSE, null);
            List<String> lines = Files.readAllLines(project.meta("arc1_filtering"), StandardCharsets.UTF_8);
            List<String> second = lines.stream().filter(l -> l.startsWith("[" + EDUCATION + "_cal_result]")).toList();
            assertEquals(1, second.size(), lines.toString());
            assertFalse(second.get(0).contains(mode), second.get(0));
        }
    }
}
