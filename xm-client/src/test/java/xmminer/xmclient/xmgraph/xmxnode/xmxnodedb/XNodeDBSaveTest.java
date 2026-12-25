package xmminer.xmclient.xmgraph.xmxnode.xmxnodedb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Vector;

import javax.swing.JFrame;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.DbSettings;
import xmminer.xmclient.rest.FakeClientJdbc;
import xmminer.xmclient.rest.FakeDbServer;
import xmminer.xmclient.rest.RemoteXNodeDB;
import xmminer.xmclient.xmgraph.XMGraphElement;

// SPEC-20261225-db-server-sql AC-8 (REQ-12), SPEC-20261225-rest-db-node AC-5 (REQ-8, REQ-9)
// 메타 생성이나 저장이 실패하면 영문 오류를 돌려주고 설정을 저장하지 않으며 "변경됨"으로 처리하지 않는지 봅니다.
class XNodeDBSaveTest {

    static final String PROJECT = "dbsave";
    static final String BEFORE = "[colList]EMP.OLD\n[tabList]EMP\n";

    @TempDir
    Path home;

    private String previousMinerdir;
    private FakeClientJdbc jdbc;
    private DBExt_Client_Module dcm;

    @BeforeEach
    void setUp() throws Exception {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        Files.createDirectories(meta().getParent());
        Files.writeString(meta(), BEFORE);
        Path lib = Files.createDirectories(home.resolve("xmminer/xmlib/xmlibmeta"));
        Files.copy(Paths.get(System.getProperty("xm.libmeta.dir"), "datatype.meta"), lib.resolve("datatype.meta"));
        jdbc = new FakeClientJdbc();
        FakeDbServer.startEmbedded();
        dcm = new DBExt_Client_Module(null, new RemoteXNodeDB());
        dcm.dbConnect(PROJECT, "jdbc:oracle:thin:@//h:1521/s", "id", "pw", false);
    }

    @AfterEach
    void restore() {
        FakeDbServer.stopEmbedded();
        jdbc.close();
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    private Path meta() {
        return home.resolve("xmminer/user").resolve(PROJECT).resolve("meta/xnodedb.meta");
    }

    private Path arcMeta() {
        return meta().resolveSibling("arc3.meta");
    }

    private List<String> metaLines() throws IOException {
        return Files.readAllLines(meta(), StandardCharsets.UTF_8);
    }

    static class Node extends XMXNodeDB {
        final List<String> notices = new ArrayList<>();

        Node() {
            super(XMGraphElement.XMGESTAT_XNODE_DB);
            m_projectname = PROJECT;
            m_index = 3;
        }

        @Override
        protected void showNotice(JFrame frame, String message) {
            notices.add(message);
        }
    }

    private static Vector<String> vector(String... values) {
        return new Vector<>(Arrays.asList(values));
    }

    private static void assertEnglish(String error) {
        assertNotNull(error);
        assertTrue(error.chars().allMatch(c -> c >= 0x20 && c <= 0x7E), error);
    }

    @Test
    void aFailedMetaDataCreateSavesNothing() throws Exception {
        List<String> before = metaLines();
        Node node = new Node();

        String error = XMDialogXNodeDB.save(dcm, node, vector("EMP.ENAME"), vector("EMP"), vector("XMLTYPE"), 3);

        assertEnglish(error);
        assertTrue(error.contains("Unsupported column type"), error);
        assertEquals(before, metaLines());
        assertFalse(node.GetChanged());
    }

    @Test
    void aFailedWriteIsNotAChange() throws Exception {
        List<String> before = metaLines();
        Files.createDirectories(arcMeta());
        Node node = new Node();

        assertEnglish(XMDialogXNodeDB.save(dcm, node, vector("EMP.ENAME"), vector("EMP"), vector("STRING"), 3));

        assertEquals(before, metaLines());
        assertFalse(node.GetChanged());
    }

    @Test
    void anUnreachableServerIsNotAChange() throws Exception {
        List<String> before = metaLines();
        FakeDbServer.stopEmbedded();
        Node node = new Node();

        assertEnglish(XMDialogXNodeDB.save(dcm, node, vector("EMP.ENAME"), vector("EMP"), vector("STRING"), 3));

        assertEquals(before, metaLines());
        assertFalse(node.GetChanged());
    }

    @Test
    void aSuccessfulSaveWritesTheListsAndNoSql() throws Exception {
        Node node = new Node();

        assertNull(XMDialogXNodeDB.save(dcm, node,
                vector("EMP.ENAME", "EMP.SAL"), vector("EMP"), vector("STRING", "INTEGER"), 3));

        List<String> lines = metaLines();
        for (String expected : new String[] {"[colList]EMP.ENAME^EMP.SAL", "[colnum]2", "[colType]STRING^INTEGER",
            "[tabList]EMP", "[treeNode]3"}) {
            assertTrue(lines.contains(expected), expected);
        }
        assertTrue(lines.stream().noneMatch(l -> l.startsWith("[sql]")));
        assertTrue(Files.isRegularFile(arcMeta()));
        assertTrue(node.GetChanged());
        DbSettings settings = node.readSettings(null, dcm);
        assertEquals(List.of("EMP.ENAME", "EMP.SAL"), List.of(settings.columns()));
        assertEquals(List.of("STRING", "INTEGER"), List.of(settings.types()));
        assertEquals(List.of("EMP"), List.of(settings.tables()));
        assertEquals(List.of(), node.notices);
    }

    @Test
    void anEmptySelectionClearsTheSettingsWithoutCreatingMetaData() throws Exception {
        Node node = new Node();

        assertNull(XMDialogXNodeDB.save(dcm, node, vector(), vector(), vector(), 2));

        List<String> lines = metaLines();
        assertTrue(lines.contains("[colList]nonenull") && lines.contains("[tabList]nonenull"));
        assertFalse(Files.exists(arcMeta()));
        assertTrue(node.GetChanged());
    }

    // 읽지 못하면 창을 열지 않고 알립니다(저장 값을 빈 값으로 덮지 않음).
    @Test
    void unreadableSettingsAreNoticed() throws Exception {
        FakeDbServer.stopEmbedded();
        try (FakeDbServer fake = new FakeDbServer()) {
            fake.dbFailed(ApiPaths.SETTINGS, "Could not read the settings file.");
            fake.start();
            Node node = new Node();

            assertNull(node.readSettings(null, new DBExt_Client_Module(null, new RemoteXNodeDB())));

            assertEquals(List.of("Could not read the saved settings. Could not read the settings file."),
                    node.notices);
            assertFalse(node.GetChanged());
        }
    }
}
