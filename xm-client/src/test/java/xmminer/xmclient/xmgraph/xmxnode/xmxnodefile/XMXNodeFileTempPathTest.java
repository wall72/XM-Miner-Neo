package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;

// SPEC-20261222-client-resources-run AC-12
// 편집 취소용 임시 파일은 작업 디렉터리가 아니라 앱 홈의 사용자 폴더 아래에 둡니다.
class XMXNodeFileTempPathTest {

    private String previousMinerdir;

    @BeforeEach
    void saveMinerdir() {
        previousMinerdir = System.getProperty("minerdir");
    }

    @AfterEach
    void restoreMinerdir() {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    @Test
    void tempFileLivesUnderTheAppHomeUserDir(@TempDir Path home) {
        System.setProperty("minerdir", home.toString());

        assertEquals(home.resolve(XMAppHome.USER_DIR).resolve(XMXNodeFile.TEMP_FILE), Paths.get(XMXNodeFile.tempFilePath()));
    }
}
