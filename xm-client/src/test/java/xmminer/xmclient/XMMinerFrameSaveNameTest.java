package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;

import org.junit.jupiter.api.Test;

// SPEC-20261222-client-resources-run AC-12 (6)
// 저장 이름에 .xmf가 없으면 붙여서, 같은 이름의 프로젝트 폴더(xmminer/user/<이름>)와 부딪치지 않게 합니다.
class XMMinerFrameSaveNameTest {

    private static final File DIR = new File("/projects");

    private static String saved(String name) {
        return XMMinerFrame.withXmfExtension(new File(DIR, name)).getPath();
    }

    @Test
    void appendsXmfWhenMissing() {
        assertEquals(new File(DIR, "test.xmf").getPath(), saved("test"));
    }

    @Test
    void keepsAnExistingXmfInAnyCase() {
        assertEquals(new File(DIR, "a.xmf").getPath(), saved("a.xmf"));
        assertEquals(new File(DIR, "a.XMF").getPath(), saved("a.XMF"));
        assertEquals(new File(DIR, ".xmf").getPath(), saved(".xmf"));
    }

    @Test
    void appendsWhenXmfIsNotTheExtension() {
        assertEquals(new File(DIR, "xmf.xmf").getPath(), saved("xmf"));
        assertEquals(new File(DIR, "a.xm.xmf").getPath(), saved("a.xm"));
        assertEquals(new File(DIR, "a.xmf.bak.xmf").getPath(), saved("a.xmf.bak"));
    }
}
