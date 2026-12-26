package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import org.junit.jupiter.api.Test;

import xmminer.xmclient.xmgraph.XMGraphElement;

// SPEC-20261226-visible-defects AC-3 (REQ-7)
// Run의 창 배선은 headless에서 돌 수 없어 AC-9에서 확인합니다. 여기서는 진행 루프와 그 결과 판정을 직접 부릅니다.
class XMXNodeFileRunResultTest {

    private final XMXNodeFile node = new XMXNodeFile(XMGraphElement.XMGESTAT_XNODE_FILE);

    private List<Integer> watch(IntSupplier rate) throws Exception {
        Method watch = XMXNodeFile.class.getDeclaredMethod("watchProgress", IntSupplier.class, IntConsumer.class);
        watch.setAccessible(true);
        List<Integer> shown = new ArrayList<>();
        IntConsumer progress = shown::add;
        watch.invoke(node, rate, progress);
        return shown;
    }

    private int runResult() throws Exception {
        Method result = XMXNodeFile.class.getDeclaredMethod("runResult");
        result.setAccessible(true);
        return (int) result.invoke(node);
    }

    // 진행 창이 루프보다 먼저 닫히면(X) 완료 표시가 없습니다.
    @Test
    void unfinishedExtractionIsNotSuccess() throws Exception {
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, runResult());
    }

    @Test
    void finishedExtractionIsSuccess() throws Exception {
        watch(() -> 95);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, runResult());
    }

    @Test
    void stoppedExtractionIsNotSuccess() throws Exception {
        List<Integer> shown = watch(() -> {
            node.requestStop();
            return 10;
        });

        assertEquals(List.of(), shown);
        assertEquals(XMGraphElement.XMGESTAT_RUN_NORUN, runResult());
    }

    @Test
    void aStopIsNotRememberedByTheNextRun() throws Exception {
        node.requestStop();
        watch(() -> 100);

        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, runResult());
    }
}
