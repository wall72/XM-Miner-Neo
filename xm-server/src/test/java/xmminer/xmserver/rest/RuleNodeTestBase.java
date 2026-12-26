package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import xmminer.xmapi.ApiPaths;
import xmminer.xmapi.BooleanValue;
import xmminer.xmapi.MetaEntry;
import xmminer.xmapi.MetaFile;
import xmminer.xmapi.MetaWriteRequest;
import xmminer.xmapi.ModelRequest;
import xmminer.xmapi.RunStates;
import xmminer.xmapi.RunStatus;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodeassociationrule.XMBMNodeAssociationRule;
import xmminer.xmserver.xmgraph.xmmnode.xmmnodesequencerule.XMBMNodeSequenceRule;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.XmTestProject;

// 연관·순차 규칙 REST 테스트의 공통 기반(SPEC-20261225-rest-mnode-rules AC-1~AC-3). 임시 앱 홈은 QueryNodeTestBase가 둡니다.
abstract class RuleNodeTestBase extends QueryNodeTestBase {

    enum Kind {
        ASSOCIATION(ApiPaths.ASSOCIATIONRULES, "_asso"),
        SEQUENCE(ApiPaths.SEQUENCERULES, "_seq");

        final String path;
        final String infix;

        Kind(String path, String infix) {
            this.path = path;
            this.infix = infix;
        }

        String par(String model) {
            return model + infix + "_par";
        }

        String rule(String model) {
            return model + infix + "_rule";
        }
    }

    // 레거시 호출을 적고 그대로 넘깁니다. body가 있으면 Run 대신 그것을 돕니다.
    static class CountingAssociation extends XMBMNodeAssociationRule {
        final AtomicInteger calls = new AtomicInteger();
        final AtomicInteger runs = new AtomicInteger();
        volatile Runnable beforePrepare;
        volatile Runnable body;
        volatile String project;

        @Override
        public void setParameterFileName(String name) {
            calls.incrementAndGet();
            if (beforePrepare != null) {
                beforePrepare.run();
            }
            super.setParameterFileName(name);
        }

        @Override
        public void setProjectName(String projectName, String nextArc) {
            calls.incrementAndGet();
            project = projectName;
            super.setProjectName(projectName, nextArc);
        }

        @Override
        public String getProfile(String p, String meta, String key) {
            calls.incrementAndGet();
            return super.getProfile(p, meta, key);
        }

        @Override
        public void setProfile(String p, String meta, String key, String value) {
            calls.incrementAndGet();
            super.setProfile(p, meta, key, value);
        }

        @Override
        public void setSchema(String p, String arc) {
            calls.incrementAndGet();
            super.setSchema(p, arc);
        }

        @Override
        public String getIsRuleComplete(String p, String par) {
            calls.incrementAndGet();
            return super.getIsRuleComplete(p, par);
        }

        @Override
        public int Run() {
            calls.incrementAndGet();
            runs.incrementAndGet();
            if (body != null) {
                body.run();
                return 0;
            }
            return super.Run();
        }
    }

    static class CountingSequence extends XMBMNodeSequenceRule {
        final AtomicInteger calls = new AtomicInteger();
        final AtomicInteger runs = new AtomicInteger();
        volatile Runnable beforePrepare;
        volatile Runnable body;

        @Override
        public void setParameterFileName(String name) {
            calls.incrementAndGet();
            if (beforePrepare != null) {
                beforePrepare.run();
            }
            super.setParameterFileName(name);
        }

        @Override
        public void setProjectName(String projectName, String nextArc) {
            calls.incrementAndGet();
            super.setProjectName(projectName, nextArc);
        }

        @Override
        public String getProfile(String p, String meta, String key) {
            calls.incrementAndGet();
            return super.getProfile(p, meta, key);
        }

        @Override
        public void setProfile(String p, String meta, String key, String value) {
            calls.incrementAndGet();
            super.setProfile(p, meta, key, value);
        }

        @Override
        public void setSchema(String p, String arc) {
            calls.incrementAndGet();
            super.setSchema(p, arc);
        }

        @Override
        public String getIsRuleComplete(String p, String par) {
            calls.incrementAndGet();
            return super.getIsRuleComplete(p, par);
        }

        @Override
        public int Run() {
            calls.incrementAndGet();
            runs.incrementAndGet();
            if (body != null) {
                body.run();
                return 0;
            }
            return super.Run();
        }
    }

    CountingAssociation countingAssociation() {
        CountingAssociation legacy = new CountingAssociation();
        TestLegacyFactory.associationRules = () -> legacy;
        return legacy;
    }

    CountingSequence countingSequence() {
        CountingSequence legacy = new CountingSequence();
        TestLegacyFactory.sequenceRules = () -> legacy;
        return legacy;
    }

    String rules(Kind kind, String handle, String method) {
        return path(kind.path, handle, method);
    }

    // 대화상자가 쓰는 값과 같은 순서의 저장 값입니다. 행 단위 연관(DB_TYPE 2)의 TID·Items 설정입니다.
    static Map<String, String> associationValues(String model) {
        Map<String, String> m = common(model);
        m.put("DB_TYPE", "2");
        m.put("TRANSID_FLD", "TID");
        m.put("TARGET_FLD", "Items");
        return m;
    }

    static Map<String, String> sequenceValues(String model) {
        Map<String, String> m = common(model);
        m.put("TRANSID_FLD", "cid");
        m.put("TARGET_FLD", "pid");
        m.put("TIME_FLD", "date");
        return m;
    }

    private static Map<String, String> common(String model) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("PROJECT_NAME", PROJECT);
        m.put("PROJECT_PATH", "ignored-by-server");
        m.put("METAFILE_NAME", "arc1");
        m.put("MODEL_NAME", model);
        m.put("MIN_SUP_TYPE", "0");
        m.put("MIN_SUP", "2");
        m.put("NUMBER_OF_TRANS", "-1");
        m.put("MIN_CONF", "0.3");
        return m;
    }

    static Map<String, String> with(Map<String, String> values, String key, String value) {
        Map<String, String> m = new LinkedHashMap<>(values);
        if (value == null) {
            m.remove(key);
        } else {
            m.put(key, value);
        }
        return m;
    }

    static MetaWriteRequest write(Kind kind, String model, Map<String, String> values) {
        MetaEntry[] entries = values.entrySet().stream()
                .map(e -> new MetaEntry(e.getKey(), e.getValue(), null))
                .toArray(MetaEntry[]::new);
        return new MetaWriteRequest(PROJECT, new MetaFile[] {new MetaFile(kind.par(model), entries)});
    }

    static ModelRequest model(String name) {
        return new ModelRequest(PROJECT, name);
    }

    RawHttp.Response save(Kind kind, String handle, String model, Map<String, String> values) throws IOException {
        return post(rules(kind, handle, ApiPaths.META_WRITE), write(kind, model, values));
    }

    boolean ruleStatus(Kind kind, String handle, String model) throws IOException {
        RawHttp.Response r = post(rules(kind, handle, ApiPaths.RULE_STATUS), model(model));
        assertEquals(200, r.status(), r.body());
        return JSON.readValue(r.body(), BooleanValue.class).value();
    }

    void writeMeta(String name, Map<String, String> values) {
        StringBuilder text = new StringBuilder();
        values.forEach((k, v) -> text.append('[').append(k).append(']').append(v).append('\n'));
        try {
            Files.write(metaDir().resolve(name + ".meta"), text.toString().getBytes(Charset.defaultCharset()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // 열 목록만 있는 입력 메타입니다(실행하지 않는 검사용).
    void writeInput(String columns) {
        writeMeta("arc1", Map.of("COLUMN_LIST", columns, "NUMBER_OF_ROWS", "3"));
    }

    // 저장 요청을 거치지 않고 매개변수 메타를 직접 씁니다(예전에 저장해 둔 값).
    void writeStored(Kind kind, String model, Map<String, String> values) {
        writeMeta(kind.par(model),
                with(values, "PROJECT_PATH", home.toString() + "/xmminer/user/"));
    }

    String stored(Kind kind, String model, String key) {
        Path file = metaDir().resolve(kind.par(model) + ".meta");
        return Files.isRegularFile(file) ? XmTestProject.readMetaValue(file, key) : null;
    }

    Path projectDir() {
        return metaDir().getParent();
    }

    // asso.csv를 arc1로 뽑습니다(TID·Items, 거래 6건).
    void extractAssociation() {
        try (XmTestProject p = new XmTestProject(home, PROJECT)) {
            assertEquals(true, p.extractCsv("asso.csv", 1, XmTestProject.types("TID", "INTEGER"), true,
                    "yyyy-MM-dd") > 0);
        }
    }

    // sequence.csv를 arc1로 뽑습니다(date·cid·pid, 고객 5명).
    void extractSequence() {
        try (XmTestProject p = new XmTestProject(home, PROJECT)) {
            assertEquals(true, p.extractCsv("sequence.csv", 1, XmTestProject.types("date", "DATE"), true,
                    "yyyy-MM-dd HH:mm") > 0);
        }
    }

    // 서로 다른 품목 8개입니다. 순차는 품목의 순서와 관계없이 늘어나므로 순서에 뜻은 없습니다.
    static final String[] LONG_ITEMS = {"i7", "i6", "i5", "i1", "i3", "i2", "i4", "i8"};

    // 한 고객이 서로 다른 시각에 서로 다른 품목 8개를 산 표입니다. 지지도 1건이면 길이 7을 넘어갑니다.
    void extractLongSequence() {
        try (XmTestProject p = new XmTestProject(home, PROJECT)) {
            List<String> lines = new ArrayList<>();
            lines.add("date,cid,pid");
            for (int i = 0; i < LONG_ITEMS.length; i++) {
                lines.add("2000-01-0" + (i + 1) + " 10:00,Kim," + LONG_ITEMS[i]);
            }
            try {
                Files.write(p.sourceDir().resolve("long.csv"), lines);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            assertEquals(8, p.extractCsv("long.csv", 1, XmTestProject.types("date", "DATE"), true,
                    "yyyy-MM-dd HH:mm"));
        }
    }

    // 한 고객이 서로 다른 시각에 같은 품목을 count번 산 표를 arc1로 뽑습니다.
    void extractRepeats(int count) {
        try (XmTestProject p = new XmTestProject(home, PROJECT)) {
            List<String> lines = new ArrayList<>();
            lines.add("date,cid,pid");
            for (int i = 0; i < count; i++) {
                lines.add("2000-01-0" + (i + 1) + " 10:00,Kim,Beer");
            }
            try {
                Files.write(p.sourceDir().resolve("repeats" + count + ".csv"), lines);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            assertEquals(count, p.extractCsv("repeats" + count + ".csv", 1, XmTestProject.types("date", "DATE"),
                    true, "yyyy-MM-dd HH:mm"));
        }
    }

    RunStatus run(Kind kind, String handle, String model) throws Exception {
        RawHttp.Response r = post(rules(kind, handle, ApiPaths.RUN), model(model));
        assertEquals(202, r.status(), r.body());
        return awaitEnd(kind, handle);
    }

    RunStatus awaitEnd(Kind kind, String handle) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        RunStatus s = runStatus(kind.path, handle);
        while (RunStates.RUNNING.equals(s.state()) && System.nanoTime() < deadline) {
            Thread.sleep(20);
            s = runStatus(kind.path, handle);
        }
        return s;
    }
}
