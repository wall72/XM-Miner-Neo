package xmminer.xmclient.rest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.xmgraph.XMGraph;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeassociationrule.XMBMNodeAssociationRule;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodesequencerule.XMBMNodeSequenceRule;

// SPEC-20261225-rest-mnode-rules AC-5 (REQ-1, REQ-12)
// 샘플에서 규칙 행(정렬)과 메타가 같은 프로세스에서 레거시를 부른 것과 같습니다.
class RemoteRuleNodeEquivalenceTest {

    private TestHome home;
    private FakeRuleServer fake;
    private Path dir;

    @AfterEach
    void shutdown() {
        XmRemote.shutdown();
        if (fake != null) {
            fake.close();
        }
        if (home != null) {
            home.close();
        }
    }

    private void realServer(Path tmp) {
        dir = tmp;
        XmRemote.startThen(XmRemote.Backend.embedded(), code -> {
            throw new AssertionError("start failed with exit " + code);
        }, () -> { });
        home = new TestHome(tmp);
    }

    @Test
    void nothingIsSentBeforeTheFirstServerCall() throws IOException {
        fake = new FakeRuleServer(FakeRuleServer.Outcome.DONE);
        fake.start();
        for (RemoteRuleNode node : new RemoteRuleNode[] {new RemoteMNodeAssociationRule(),
                new RemoteMNodeSequenceRule()}) {
            node.setParameterFileName("m_par");
            node.setProjectName("prj", "m_rule");
            node.initializeRunning();
            node.StopRunning();
            node.beginWrites();
            node.setProfile("prj", "m_par", "k", "v");
            node.setSchema("prj", "m_rule");
            node.abortWrites();
        }
        assertEquals(List.of(), fake.paths);
        new RemoteMNodeAssociationRule().GetPBMin();
        assertEquals(2, fake.paths.size(), fake.paths.toString());
    }

    private Path project() {
        return home.projectDir("prj");
    }

    private void restore(Map<String, byte[]> files) {
        try (Stream<Path> s = Files.walk(project())) {
            for (Path f : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                if (!files.containsKey(project().relativize(f).toString())) {
                    Files.delete(f);
                }
            }
            for (Map.Entry<String, byte[]> e : files.entrySet()) {
                Files.write(project().resolve(e.getKey()), e.getValue());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // 메타 파일 전체와 정렬한 규칙 행입니다.
    private Map<String, String> result(String rule) {
        Map<String, String> m = new TreeMap<>();
        NeuralNodeFields.snapshot(project()).forEach((name, bytes) -> {
            if (name.startsWith("meta/")) {
                m.put(name, new String(bytes, StandardCharsets.UTF_8));
            }
        });
        assertDoesNotThrow(() -> {
            var table = new xmminer.xmclient.xmlib.XMCORBATable(home.userPath(), "prj", rule, 7);
            table.Initialize(new String[] {"premise", "consequent", "support_num", "support_per", "confidence"}, 50);
            List<String> rows = new ArrayList<>();
            for (String[] row : table.GetAllRows()) {
                rows.add(Arrays.toString(row));
            }
            table.Finalize();
            rows.sort(null);
            m.put("rows", String.join("\n", rows));
        });
        return m;
    }

    private void assertSame(String rule, Runnable inProcess, Supplier<Integer> rest) {
        Map<String, byte[]> start = NeuralNodeFields.snapshot(project());
        inProcess.run();
        Map<String, String> expected = result(rule);
        assertTrue(expected.get("rows").length() > 0, "no rules in process");
        restore(start);
        assertEquals(0, rest.get());
        assertEquals(expected, result(rule));
        restore(start);
    }

    // 대화상자가 같은 프로세스에서 하던 호출 순서입니다.
    private void association(Map<String, String> values) {
        XMBMNodeAssociationRule local = new XMBMNodeAssociationRule();
        values.forEach((k, v) -> local.setProfile("prj", "model01_asso_par", k, v));
        local.setSchema("prj", "model01_asso_rule");
        local.setParameterFileName("model01_asso_par");
        local.setProjectName("prj", "model01_asso_rule");
        local.Run();
    }

    private void sequence(Map<String, String> values) {
        XMBMNodeSequenceRule local = new XMBMNodeSequenceRule();
        values.forEach((k, v) -> local.setProfile("prj", "model01_seq_par", k, v));
        local.setSchema("prj", "model01_seq_rule");
        local.setParameterFileName("model01_seq_par");
        local.setProjectName("prj", "model01_seq_rule");
        local.Run();
    }

    private Map<String, String> common(String type, String support, String trans, String confidence) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("PROJECT_NAME", "prj");
        m.put("PROJECT_PATH", home.userPath());
        m.put("METAFILE_NAME", "arc1");
        m.put("MODEL_NAME", "model01");
        m.put("MIN_SUP_TYPE", type);
        m.put("MIN_SUP", support);
        m.put("NUMBER_OF_TRANS", trans);
        m.put("MIN_CONF", confidence);
        return m;
    }

    private int saveAndRun(RuleNodeFields.AssoNode node, XMGraph graph, Consumer<Object> script) {
        node.screen.script = script;
        int[] r = new int[1];
        assertDoesNotThrow(() -> {
            node.Edit(null, graph);
            r[0] = node.Run(null, graph);
        });
        return r[0];
    }

    @Test
    void rowBasedAssociationRulesAreTheSame(@TempDir Path tmp) {
        realServer(tmp);
        RuleNodeFields.extractAssociation(home);
        Map<String, String> values = common("0", "2", "-1", "0.6");
        values.put("DB_TYPE", "2");
        values.put("TRANSID_FLD", "TID");
        values.put("TARGET_FLD", "Items");
        RuleNodeFields.AssoNode node = new RuleNodeFields.AssoNode();
        XMGraph graph = RuleNodeFields.graph(node, dir);
        assertSame("model01_asso_rule", () -> association(values), () -> saveAndRun(node, graph, d -> {
            RuleNodeFields.chooseTransactions(d, "TID", "Items");
            RuleNodeFields.support(d, 0, "2");
            RuleNodeFields.ok(d);
        }));
    }

    @Test
    void columnBasedAssociationRulesAreTheSame(@TempDir Path tmp) {
        realServer(tmp);
        RuleNodeFields.extractAssociation(home);
        // 1번 라디오를 누르면 대화상자는 입력 행 수를 거래 수로 씁니다.
        long rows = Long.parseLong(value("meta/arc1.meta", "NUMBER_OF_ROWS"));
        Map<String, String> values = common("0", "1", "" + rows, "0.1");
        values.put("DB_TYPE", "1");
        values.put("SELECTED_ATTRIBUTES", "TID^Items");
        RuleNodeFields.AssoNode node = new RuleNodeFields.AssoNode();
        XMGraph graph = RuleNodeFields.graph(node, dir);
        assertSame("model01_asso_rule", () -> association(values), () -> saveAndRun(node, graph, d -> {
            RuleNodeFields.chooseColumns(d, "TID", "Items");
            RuleNodeFields.support(d, 0, "1");
            RuleNodeFields.text(d, "jTextField3", "10");
            RuleNodeFields.ok(d);
        }));
    }

    @Test
    void sequenceRulesAreTheSame(@TempDir Path tmp) {
        realServer(tmp);
        RuleNodeFields.extractSequence(home);
        Map<String, String> values = common("0", "2", "-1", "0.3");
        values.put("TRANSID_FLD", "cid");
        values.put("TARGET_FLD", "pid");
        values.put("TIME_FLD", "date");
        RuleNodeFields.SeqNode node = new RuleNodeFields.SeqNode();
        XMGraph graph = RuleNodeFields.graph(node, dir);
        node.screen.script = d -> {
            RuleNodeFields.chooseSequence(d, "cid", "pid", "date");
            RuleNodeFields.support(d, 0, "2");
            RuleNodeFields.text(d, "jTextField3", "30");
            RuleNodeFields.ok(d);
        };
        assertSame("model01_seq_rule", () -> sequence(values), () -> {
            int[] r = new int[1];
            assertDoesNotThrow(() -> {
                node.Edit(null, graph);
                r[0] = node.Run(null, graph);
            });
            return r[0];
        });
    }

    private String value(String file, String key) {
        try {
            for (String line : Files.readAllLines(project().resolve(file), StandardCharsets.UTF_8)) {
                if (line.startsWith("[" + key + "]")) {
                    return line.substring(key.length() + 2);
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        throw new AssertionError(key + " missing in " + file);
    }
}
