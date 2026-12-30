package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.testsupport.TableDump;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.Keeper;

// SPEC-20261230-file-extractor-fixes AC-10 (REQ-17)
// 사용 안 함 컬럼이 있는 추출 결과도 사용 컬럼 값이 그대로 읽혀야 합니다.
class ColumnSelectUnusedColumnTest {

    @TempDir
    Path tmp;

    private XmTestProject project;

    @BeforeEach
    void open() {
        project = new XmTestProject(tmp, "prj");
    }

    @AfterEach
    void close() {
        project.close();
    }

    // 3열 CSV를 unused 열만 끄고 arc1로 추출해 모든 행을 읽습니다.
    private List<String> extractWithout(int unused) throws IOException {
        Files.writeString(project.sourceDir().resolve("t.csv"), "a,bbbbbbbb,cc\n1,22222222,3\nfour,5,sixsix\n",
                StandardCharsets.UTF_8);
        Path env = tmp.resolve("environment.properties");
        Files.writeString(env, "DIRECTORY_DELIMITER=/\nNUMBER_OF_DIRECTORIES=2\nDIR0=" + project.sourceDir()
                + "\nDIR1=" + project.userDir() + "\n");
        XMBXNodeFile node = new XMBXNodeFile();
        node._workfilepath = project.projectDir() + "/";
        node._projectname = project.name();
        node.dir_init(env.toString());
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "t.csv");
        info.hdrdata = new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "");
        info.nullvalue = "";
        info.datePattern = "yyyy-MM-dd";
        node.setAllInfo(info);
        node.parcing(",", -1, -1);
        XMXNodeFileInfo parsed = node.getAllInfo();
        parsed.columnInfo[unused].use = false;
        parsed.enumList = new EnumerationType[0];
        node.keeper = new Keeper();
        node.createMetafile(1);
        node.extract(1);
        return TableDump.readRows(project.name(), "arc1");
    }

    @Test
    void anUnusedMiddleColumn() throws IOException {
        assertEquals(List.of("a|cc", "1|3", "four|sixsix"), extractWithout(1));
    }

    @Test
    void anUnusedFirstColumn() throws IOException {
        assertEquals(List.of("bbbbbbbb|cc", "22222222|3", "5|sixsix"), extractWithout(0));
    }

    @Test
    void anUnusedLastColumn() throws IOException {
        assertEquals(List.of("a|bbbbbbbb", "1|22222222", "four|5"), extractWithout(2));
    }
}
