package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.File;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.lang.reflect.Field;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Vector;

import javax.swing.UIDefaults;
import javax.swing.undo.UndoManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.rest.RemoteDNodeColumnCompute;
import xmminer.xmclient.rest.RemoteMNodeEpisodeRule;
import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmclient.xmgraph.xmdnode.xmdnodecolumncompute.XMDNodeColumnCompute;
import xmminer.xmclient.xmgraph.xmmnode.xmmnodeepisoderule.XMMNodeEpisodeRule;

// SPEC-20261225-open-project-guard AC-1, AC-3 (REQ-1, REQ-3)
class ProjectStreamFilterTest {

    @TempDir
    Path tmp;

    private final List<Exception> failures = new ArrayList<>();

    // 노드 목록에 payload를 끼워 넣은 프로젝트 파일입니다.
    @SuppressWarnings("unchecked")
    private File projectWith(Object payload) throws Exception {
        XMGraph graph = new XMGraph();
        Field nodes = XMGraph.class.getDeclaredField("m_allNodes");
        nodes.setAccessible(true);
        ((Vector<Object>) nodes.get(graph)).add(payload);
        File file = tmp.resolve("payload.xmf").toFile();
        XMMinerFrame.writeProject(graph, file);
        return file;
    }

    private void assertRefused(Object payload) throws Exception {
        File file = projectWith(payload);
        XMGraph current = new XMGraph();
        XMGraph after = XMMinerFrame.openProject(current, file, (f, cause) -> failures.add(cause));
        assertSame(current, after, "the file must be refused");
        assertEquals(1, failures.size());
    }

    private void assertOpens(Object payload) throws Exception {
        File file = projectWith(payload);
        XMGraph current = new XMGraph();
        XMGraph after = XMMinerFrame.openProject(current, file, (f, cause) -> failures.add(cause));
        assertEquals(List.of(), failures);
        assertNotSame(current, after);
    }

    // SPEC-20270102-column-compute AC-7 (REQ-10). 이름과 수식은 프로젝트 폴더의 메타 파일에 있습니다.
    // 한 번 쓴 노드는 프록시를 쥐고 있습니다. 프록시는 저장하지 않습니다.
    @Test
    void columnComputeNodeIsSavedAndOpened() throws Exception {
        XMDNodeColumnCompute node = new XMDNodeColumnCompute(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE);
        node.FillInitialContent(new XMGraph());
        node.SetName("new age");
        node.SetStatRun(XMGraphElement.XMGESTAT_RUN_SUCCESS);
        Field proxy = XMDNodeColumnCompute.class.getDeclaredField("m_sDNodeColumnCompute");
        proxy.setAccessible(true);
        proxy.set(node, new RemoteDNodeColumnCompute());
        File file = projectWith(node);

        XMGraph opened = XMMinerFrame.openProject(new XMGraph(), file, (f, cause) -> failures.add(cause));

        assertEquals(List.of(), failures);
        assertEquals(1, opened.GetNodeSize());
        XMDNodeColumnCompute read = assertInstanceOf(XMDNodeColumnCompute.class, opened.GetNodeAt(0));
        assertEquals("new age", read.GetName());
        assertEquals(XMGraphElement.XMGESTAT_DNODE_COLUMNCOMPUTE, read.GetStat());
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, read.GetStatRun());
        assertEquals(node.GetUniqueId(), read.GetUniqueId());
        assertNull(proxy.get(read));
    }

    // SPEC-20270102-episode-rule AC-8 (REQ-10). 설정은 프로젝트 폴더의 메타 파일에 있습니다.
    // 한 번 쓴 노드는 프록시와 끝난 실행 스레드를 쥐고 있습니다. 둘 다 저장하지 않습니다.
    @Test
    void episodeRuleNodeIsSavedAndOpened() throws Exception {
        XMMNodeEpisodeRule node = new XMMNodeEpisodeRule(XMGraphElement.XMGESTAT_MNODE_EPISODERULE);
        node.FillInitialContent(new XMGraph());
        node.SetName("site rules");
        node.SetStatRun(XMGraphElement.XMGESTAT_RUN_SUCCESS);
        Field proxy = XMMNodeEpisodeRule.class.getDeclaredField("m_sMNodeEpisode");
        Field thread = XMMNodeEpisodeRule.class.getDeclaredField("m_threadRun");
        proxy.setAccessible(true);
        thread.setAccessible(true);
        proxy.set(node, new RemoteMNodeEpisodeRule());
        thread.set(node, new Thread());
        File file = projectWith(node);

        XMGraph opened = XMMinerFrame.openProject(new XMGraph(), file, (f, cause) -> failures.add(cause));

        assertEquals(List.of(), failures);
        assertEquals(1, opened.GetNodeSize());
        XMMNodeEpisodeRule read = assertInstanceOf(XMMNodeEpisodeRule.class, opened.GetNodeAt(0));
        assertEquals("site rules", read.GetName());
        assertEquals(XMGraphElement.XMGESTAT_MNODE_EPISODERULE, read.GetStat());
        assertEquals(XMGraphElement.XMGESTAT_RUN_SUCCESS, read.GetStatRun());
        assertEquals(node.GetUniqueId(), read.GetUniqueId());
        assertNull(proxy.get(read));
        assertNull(thread.get(read));
    }

    @Test
    void urlIsRefused() throws Exception {
        assertRefused(URI.create("http://localhost/").toURL());
    }

    @Test
    void hashMapIsRefused() throws Exception {
        assertRefused(new HashMap<String, String>());
    }

    @Test
    void uiDefaultsIsRefused() throws Exception {
        assertRefused(new UIDefaults());
    }

    @Test
    void undoManagerIsRefused() throws Exception {
        assertRefused(new UndoManager());
    }

    @Test
    void primitiveArraysOpen() throws Exception {
        assertOpens(new Object[] {new byte[3], new int[2][2], new char[] {'a'}});
    }

    // 실제 화면에서 저장한 옛 진행 창의 색입니다. readResolve는 색 번호로 JDK의 상수를 돌려줍니다.
    @Test
    void systemColorOpens() throws Exception {
        assertOpens(java.awt.SystemColor.window);
    }

    private static Object[] nested(int levels) {
        Object[] top = new Object[0];
        for (int i = 1; i < levels; i++) {
            top = new Object[] {top};
        }
        return top;
    }

    @Test
    void streamDeeperThanTheLimitIsRefused() throws Exception {
        assertRefused(nested(120));
    }

    @Test
    void shallowNestingOpens() throws Exception {
        assertOpens(nested(50));
    }

    @Test
    void arrayOfTheLimitLengthOpens() throws Exception {
        assertOpens(new byte[100_000]);
    }

    @Test
    void arrayLongerThanTheLimitIsRefused() throws Exception {
        assertRefused(new byte[100_001]);
    }

    @Test
    void streamWithMoreReferencesThanTheLimitIsRefused() throws Exception {
        Object[] groups = new Object[11];
        int value = 1000;
        for (int g = 0; g < groups.length; g++) {
            // 배열 타입은 목록에 있는 Object[]여야 합니다. 아니면 참조 수가 아니라 이름 때문에 거절됩니다.
            Object[] numbers = new Object[100_000];
            for (int i = 0; i < numbers.length; i++) {
                numbers[i] = value++;
            }
            groups[g] = numbers;
        }
        assertRefused(groups);
    }

    @Test
    void streamLargerThan64MebibytesIsRefused() throws Exception {
        Object[] blocks = new Object[680];
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = new byte[100_000];
        }
        assertRefused(blocks);
    }

    // 필터에 값만 넣어 경계를 봅니다.
    private record Info(Class<?> serialClass, long arrayLength, long depth, long references, long streamBytes)
            implements ObjectInputFilter.FilterInfo {
    }

    private static ObjectInputFilter.Status check(Class<?> type, long arrayLength, long depth, long references,
            long streamBytes) {
        return ProjectStreams.projectFilter()
                .checkInput(new Info(type, arrayLength, depth, references, streamBytes));
    }

    @Test
    void everyListedNameIsAllowed() throws Exception {
        List<String> names = new ArrayList<>();
        for (String list : ProjectStreams.PROJECT_LISTS) {
            names.addAll(ProjectStreams.classNames(list));
        }
        // 조사한 132개와 java.awt.LightweightDispatcher, java.awt.SystemColor, XMDNodeColumnCompute,
        // XMMNodeEpisodeRule입니다.
        assertEquals(136, names.size(), "duplicated or lost names");
        for (String name : names) {
            Class<?> type = Class.forName(name, false, getClass().getClassLoader());
            assertEquals(ObjectInputFilter.Status.ALLOWED, check(type, -1, 1, 1, 1), name);
        }
    }

    @Test
    void onlyPrimitiveArraysAreAllowedWithoutBeingListed() {
        assertEquals(ObjectInputFilter.Status.ALLOWED, check(long[][].class, 1, 1, 1, 1));
        assertEquals(ObjectInputFilter.Status.REJECTED, check(java.net.URL[].class, 1, 1, 1, 1));
        assertEquals(ObjectInputFilter.Status.REJECTED, check(java.net.URL.class, -1, 1, 1, 1));
    }

    @Test
    void eachLimitAllowsItsValueAndRefusesOneMore() {
        ObjectInputFilter.Status undecided = ObjectInputFilter.Status.UNDECIDED;
        ObjectInputFilter.Status rejected = ObjectInputFilter.Status.REJECTED;
        long bytes = 64L * 1024 * 1024;
        assertEquals(undecided, check(null, -1, 0, 0, 0));
        assertEquals(undecided, check(null, -1, 100, 0, 0));
        assertEquals(rejected, check(null, -1, 101, 0, 0));
        assertEquals(undecided, check(null, -1, 1, 1_000_000, 0));
        assertEquals(rejected, check(null, -1, 1, 1_000_001, 0));
        assertEquals(ObjectInputFilter.Status.ALLOWED, check(byte[].class, 100_000, 1, 1, 0));
        assertEquals(rejected, check(byte[].class, 100_001, 1, 1, 0));
        assertEquals(undecided, check(null, -1, 1, 1, bytes));
        assertEquals(rejected, check(null, -1, 1, 1, bytes + 1));
    }

    @Test
    void missingFileStillOpensAsNewProject() throws IOException {
        File file = tmp.resolve("none.xmf").toFile();
        XMGraph after = XMMinerFrame.openProject(new XMGraph(), file, (f, cause) -> failures.add(cause));
        assertEquals(file, after.m_file);
        assertEquals(List.of(), failures);
    }
}
