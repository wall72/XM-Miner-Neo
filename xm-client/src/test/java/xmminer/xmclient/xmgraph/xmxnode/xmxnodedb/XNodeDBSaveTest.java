package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Vector;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.XMGraphElement;
import xmminer.xmlib.xmtable.CXMMetaDataSaver;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XMBXNodeDB;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodedb.XNodeDBException;

// SPEC-20261225-db-server-sql AC-8 (REQ-12)
// 메타 생성이 실패하면 영문 오류를 돌려주고 설정을 저장하지 않으며 "변경됨"으로 처리하지 않는지 봅니다.
class XNodeDBSaveTest {

    static final String PROJECT = "dbsave";
    static final String BEFORE = "[colList]EMP.OLD\n[tabList]EMP\n";

    @TempDir
    Path home;

    private String previousMinerdir;

    @BeforeEach
    void setUp() throws Exception {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        Files.createDirectories(meta().getParent());
        Files.writeString(meta(), BEFORE);
    }

    @AfterEach
    void restore() {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private Path meta() {
        return home.resolve("xmminer/user").resolve(PROJECT).resolve("meta/xnodedb.meta");
    }

    static final class Server extends XMBXNodeDB {
        final String failure;
        final List<List<String>> creates = new ArrayList<>();

        Server(String failure) {
            this.failure = failure;
        }

        @Override
        public boolean MetaDataCreate(String[] colList, String[] tabList, String[] typeList, int index,
                String projectname) throws XNodeDBException {
            creates.add(Arrays.asList(colList));
            if (failure != null) {
                throw new XNodeDBException(failure);
            }
            return true;
        }
    }

    private static XMXNodeDB node() {
        XMXNodeDB node = new XMXNodeDB(XMGraphElement.XMGESTAT_XNODE_DB);
        node.m_projectname = PROJECT;
        node.m_index = 3;
        return node;
    }

    private static Vector<String> vector(String... values) {
        return new Vector<>(Arrays.asList(values));
    }

    @Test
    void aFailedMetaDataCreateSavesNothing() throws Exception {
        Server server = new Server("Unsupported column type: XMLTYPE");
        XMXNodeDB node = node();

        String error = XMDialogXNodeDB.save(new DBExt_Client_Module(null, server), node,
                vector("EMP.ENAME"), vector("EMP"), vector("XMLTYPE"), 3);

        assertTrue(error != null && error.contains("Unsupported column type"), String.valueOf(error));
        assertTrue(error.chars().allMatch(c -> c >= 0x20 && c <= 0x7E), error);
        assertEquals(BEFORE, Files.readString(meta(), StandardCharsets.UTF_8));
        assertFalse(node.GetChanged());
    }

    @Test
    void aSuccessfulSaveWritesTheListsAndNoSql() throws Exception {
        Server server = new Server(null);
        XMXNodeDB node = node();

        assertNull(XMDialogXNodeDB.save(new DBExt_Client_Module(null, server), node,
                vector("EMP.ENAME", "EMP.SAL"), vector("EMP"), vector("VARCHAR2", "NUMBER"), 3));

        List<String> lines = Files.readAllLines(meta(), StandardCharsets.UTF_8);
        for (String expected : new String[] {"[colList]EMP.ENAME^EMP.SAL", "[colnum]2", "[colType]VARCHAR2^NUMBER",
            "[tabList]EMP", "[treeNode]3"}) {
            assertTrue(lines.contains(expected), expected + " / " + lines);
        }
        assertTrue(lines.stream().noneMatch(l -> l.startsWith("[sql]")), lines.toString());
        assertEquals(List.of(List.of("EMP.ENAME", "EMP.SAL")), server.creates);
        assertTrue(node.GetChanged());
    }

    @Test
    void anEmptySelectionClearsTheSettingsWithoutCreatingMetaData() throws Exception {
        Server server = new Server("must not be called");
        XMXNodeDB node = node();

        assertNull(XMDialogXNodeDB.save(new DBExt_Client_Module(null, server), node,
                vector(), vector(), vector(), 2));

        List<String> lines = Files.readAllLines(meta(), StandardCharsets.UTF_8);
        assertTrue(lines.contains("[colList]nonenull") && lines.contains("[tabList]nonenull"), lines.toString());
        assertEquals(List.of(), server.creates);
        assertTrue(node.GetChanged());
    }
}
