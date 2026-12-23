package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile.filexscr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;

// SPEC-20261223-client-ui-english-dialogs AC-5
// ModifyPanel과 HeaderSetPanel의 임시 파일은 작업 디렉터리가 아니라 앱 홈의 xmminer/user 아래에 둡니다(D-5).
// 이름은 레거시와 같습니다. 앱 홈은 늘 @TempDir 아래입니다.
class ModifyPanelTempPathTest {

    @TempDir
    Path home;

    private String previousMinerdir;

    @BeforeEach
    void setMinerdir() {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
    }

    @AfterEach
    void restoreMinerdir() {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private Path userDir(String name) {
        return home.resolve(XMAppHome.USER_DIR).resolve(name);
    }

    @Test
    void modifyPanelTempFilesLiveUnderTheAppHomeUserDir() {
        ModifyPanel p = new ModifyPanel(null, null, null, null);

        assertEquals(userDir("xmxnodefile.tmp"), Paths.get(p.tmpfilename1));
        assertEquals(userDir("xmxnodefile2.tmp"), Paths.get(p.tmpfilename2));
    }

    @Test
    void headerSetPanelWritesItsTempFileUnderTheAppHomeUserDir() throws Exception {
        Files.createDirectories(home.resolve(XMAppHome.USER_DIR));

        HeaderSetPanel p = new HeaderSetPanel(null, null);

        assertEquals(userDir("xnodefilehsp.tmp"), Paths.get(p.tmpfilename));
        assertTrue(Files.exists(userDir("xnodefilehsp.tmp")), "생성자가 임시 파일을 앱 홈 아래에 써야 합니다");
    }
}
