package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.filex.Keeper;

// SPEC-20261230-file-extractor-fixes AC-7 (REQ-12)
// 값 목록이 빈 ENUMERATION 컬럼은 설정이 없는 것으로 보고 추출하면서 데이터에서 값을 모읍니다.
class FileNodeEnumerationTest {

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

    private void source(String body) throws IOException {
        Files.writeString(project.sourceDir().resolve("t.csv"), body, StandardCharsets.UTF_8);
    }

    // 첫 줄이 컬럼명이고 b 컬럼이 ENUMERATION인 노드입니다.
    private XMBXNodeFile node(String body, EnumerationType... enumList) throws IOException {
        source(body);
        Path env = tmp.resolve("environment.properties");
        Files.writeString(env, "DIRECTORY_DELIMITER=/\nNUMBER_OF_DIRECTORIES=2\nDIR0=" + project.sourceDir()
                + "\nDIR1=" + project.userDir() + "\n");
        XMBXNodeFile n = new XMBXNodeFile();
        n._workfilepath = project.projectDir() + "/";
        n._projectname = project.name();
        n.dir_init(env.toString());
        XMXNodeFileInfo info = new XMXNodeFileInfo();
        info.srcdata = new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "t.csv");
        info.hdrdata = new FilePath(new String[] {XmTestProject.DIR_SOURCE}, "");
        info.nullvalue = "";
        info.datePattern = "yyyy-MM-dd";
        n.setAllInfo(info);
        n.parcing(",", 0, 0);
        n.getAllInfo().columnInfo[1].type = "ENUMERATION";
        n.getAllInfo().enumList = enumList;
        n.keeper = new Keeper();
        return n;
    }

    private static EnumerationType list(String key, String... values) {
        EnumerationType e = new EnumerationType();
        e.key = key;
        e.values = values;
        return e;
    }

    // createMetafile의 임시 행 수와 추출한 행 수가 모두 rows이고, 모은 목록이 values여야 합니다.
    private void assertExtracts(long rows, String values, XMBXNodeFile n) throws IOException {
        Files.deleteIfExists(project.meta("arc1"));
        n.createMetafile(1);
        assertEquals(String.valueOf(rows), XmTestProject.readMetaValue(project.meta("arc1"), "NUMBER_OF_ROWS"),
                "temporary rows");
        n.keeper = new Keeper(); // 추출이 끝난 keeper는 멈춘 상태로 남습니다.
        n.extract(1);
        assertEquals(String.valueOf(rows), XmTestProject.readMetaValue(project.meta("arc1"), "NUMBER_OF_ROWS"),
                "extracted rows");
        assertEquals(values, XmTestProject.readMetaValue(project.meta("arc1"), "b_FILTERING_VALUE"), "values");
    }

    @Test
    void anEmptyListIsCollectedFromTheData() throws IOException {
        assertExtracts(3, "x^y", node("a,b\n1,x\n2,y\n3,x\n", list("b")));
    }

    @Test
    void aMissingListIsCollectedFromTheData() throws IOException {
        assertExtracts(2, "x^y", node("a,b\n1,x\n2,y\n", list("b", (String[]) null)));
        assertExtracts(2, "x^y", node("a,b\n1,x\n2,y\n", (EnumerationType[]) null));
    }

    @Test
    void aGivenListStillFilters() throws IOException {
        assertExtracts(2, "x", node("a,b\n1,x\n2,y\n3,x\n", list("b", "x")));
    }

    // 모을 값이 없어도 행을 버리지 않습니다.
    @Test
    void rowsAreKeptWhenEveryValueIsEmpty() throws IOException {
        assertExtracts(2, "", node("a,b\n1,\n2,\n", list("b")));
    }

    @Test
    void anUnusedColumnWithoutAListKeepsTheRows() throws IOException {
        XMBXNodeFile n = node("a,b\n1,x\n2,y\n");
        n.getAllInfo().columnInfo[1].use = false;
        assertExtracts(2, "", n);
    }

    @Test
    void theNextRunDoesNotKeepThePreviousList() throws IOException {
        XMBXNodeFile n = node("a,b\n1,x\n2,y\n", list("b"));
        assertExtracts(2, "x^y", n);
        source("a,b\n1,z\n2,w\n");
        assertExtracts(2, "w^z", n);
        n.getAllInfo().enumList = new EnumerationType[] {list("b", "z")};
        assertExtracts(1, "z", n);
        n.getAllInfo().enumList = new EnumerationType[0];
        assertExtracts(2, "w^z", n);
    }
}
