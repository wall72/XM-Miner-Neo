package xmminer.xmserver.rest;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;

import xmminer.xmapi.MetaEntry;
import xmminer.xmapi.MetaFile;
import xmminer.xmapi.MetaWriteRequest;
import xmminer.xmlib.xmtable.CXMMetaDataReader;
import xmminer.xmlib.xmtable.CXMTableQuerier;

// 연관·순차 규칙 노드의 이름·키·값·열 검사(SPEC-20261225-rest-mnode-rules REQ-3~REQ-7). 레거시를 부르기 전에 검사하고,
// 거절할 때 요청 값을 싣지 않습니다. 저장 요청의 값과 실행 때 읽는 저장 값에 같은 검사를 씁니다.
// @cc:careful 키와 범위는 레거시 XMBMNodeAssociationRule.setParameter, XMBMNodeSequenceRule.setParameter가 읽는 값을
// 따릅니다. 그 코드를 바꾸면 여기도 함께 봅니다.
final class RulePolicy {

    // 파일 이름 한 조각의 UTF-8 바이트 상한입니다.
    private static final int MAX_FILE_NAME_BYTES = 255;

    private static final List<String> COMMON_KEYS = List.of("PROJECT_NAME", "PROJECT_PATH", "METAFILE_NAME",
            "MODEL_NAME", "MIN_SUP_TYPE", "MIN_SUP", "NUMBER_OF_TRANS", "MIN_CONF");

    enum Kind {
        // suffixes는 모델 이름 뒤에 레거시가 붙여 만드는 파일 가운데 긴 것들입니다.
        ASSOCIATION("_asso", "_asso_trans.data"),
        SEQUENCE("_seq", "_seq_trans.data", "_nctrans.txt");

        private final String infix;
        private final String[] suffixes;

        Kind(String infix, String... suffixes) {
            this.infix = infix;
            this.suffixes = suffixes;
        }

        String parameterFile(String model) {
            return model + infix + "_par";
        }

        String ruleArc(String model) {
            return model + infix + "_rule";
        }

        String transTable(String model) {
            return model + infix + "_trans";
        }

        // 레거시가 자르지 않고 덮어써 지난 실행의 나머지가 남는 파일입니다. _nctrans.txt는 레거시가 통째로 다시 읽고,
        // _maxLS.txt는 읽는 코드가 없습니다.
        // @cc:careful 레거시 순차(SeqPattern)가 실행 사이에 남기는 파일이 늘면 여기에 더합니다.
        List<String> leftovers(String model) {
            return this == SEQUENCE ? List.of(model + "_nctrans.txt", model + "_maxLS.txt") : List.of();
        }
    }

    private RulePolicy() {
    }

    // 저장·상태·실행이 같은 규칙입니다. 모델 이름은 한 경로 조각이고, 파생 파일 이름이 파일 시스템 상한 안입니다.
    static void checkModel(Kind kind, String project, String model) {
        if (!ProjectNamePolicy.isSegment(model)) {
            throw new InvalidNameException();
        }
        for (String suffix : kind.suffixes) {
            if ((model + suffix).getBytes(StandardCharsets.UTF_8).length > MAX_FILE_NAME_BYTES) {
                throw new InvalidNameException();
            }
        }
        ProjectNamePolicy.check(project, kind.parameterFile(model));
        ProjectNamePolicy.check(project, kind.ruleArc(model));
    }

    // 저장 요청의 모든 이름·키·값·열을 봅니다. 돌려주는 것은 쓸 순서대로의 값입니다.
    static Map<String, String> checkWrite(Kind kind, MetaWriteRequest req) {
        DNodePolicy.require(req.files() != null && req.files().length == 1 && req.files()[0] != null);
        MetaFile file = req.files()[0];
        String suffix = kind.parameterFile("");
        DNodePolicy.require(file.metaFile() != null && file.metaFile().endsWith(suffix) && file.entries() != null);
        String model = file.metaFile().substring(0, file.metaFile().length() - suffix.length());
        checkModel(kind, req.projectName(), model);
        Map<String, String> values = new LinkedHashMap<>();
        for (MetaEntry e : file.entries()) {
            DNodePolicy.require(e != null && e.key() != null && e.values() == null);
            DNodePolicy.require(e.value() != null && e.value().chars().noneMatch(Character::isISOControl));
            DNodePolicy.require(values.put(e.key(), e.value()) == null);
        }
        Set<String> keys = new HashSet<>(COMMON_KEYS);
        if (kind == Kind.ASSOCIATION) {
            keys.add("DB_TYPE");
            if ("1".equals(values.get("DB_TYPE"))) {
                keys.add("SELECTED_ATTRIBUTES");
            } else {
                keys.addAll(List.of("TRANSID_FLD", "TARGET_FLD"));
            }
        } else {
            keys.addAll(List.of("TRANSID_FLD", "TARGET_FLD", "TIME_FLD"));
        }
        DNodePolicy.require(keys.equals(values.keySet()));
        checkValues(kind, req.projectName(), model, values);
        return values;
    }

    // 실행이 읽는 저장 값을 보고, 비율 지지도가 거래 0건이 되지 않는지 확인합니다. 행 단위 연관과 순차는 실행 뒤에 거래
    // 표와 견줄 거래 수를 돌려주고, 열 단위 연관은 0입니다(REQ-7, REQ-8). 실행 작업 스레드에서 던지면 FAILED입니다.
    static int checkRun(Kind kind, String project, String model) {
        Map<String, String> values = new LinkedHashMap<>();
        CXMMetaDataReader meta = open(project, kind.parameterFile(model));
        try {
            Set<String> keys = new HashSet<>(COMMON_KEYS);
            keys.addAll(List.of("DB_TYPE", "SELECTED_ATTRIBUTES", "TRANSID_FLD", "TARGET_FLD", "TIME_FLD"));
            for (String key : keys) {
                String value = meta.getProfile(key);
                if (value != null) {
                    values.put(key, value);
                }
            }
        } finally {
            meta.close();
        }
        DNodePolicy.require(ProjectNamePolicy.userPath().equals(values.get("PROJECT_PATH")));
        int inputRows = checkValues(kind, project, model, values);
        boolean rows = kind == Kind.ASSOCIATION && "1".equals(values.get("DB_TYPE"));
        int transactions = rows ? inputRows
                : distinct(project, values.get("METAFILE_NAME"), values.get("TRANSID_FLD"));
        DNodePolicy.require(transactions >= 1);
        if ("1".equals(values.get("MIN_SUP_TYPE"))) {
            // 레거시와 같은 식입니다.
            DNodePolicy.require((int) (Float.parseFloat(values.get("MIN_SUP")) * (float) transactions) >= 1);
        }
        return rows ? 0 : transactions;
    }

    // 값과 열을 보고 입력 행 수를 돌려줍니다.
    private static int checkValues(Kind kind, String project, String model, Map<String, String> values) {
        DNodePolicy.require(project.equals(values.get("PROJECT_NAME")));
        DNodePolicy.require(model.equals(values.get("MODEL_NAME")));
        String type = values.get("MIN_SUP_TYPE");
        DNodePolicy.require("0".equals(type) || "1".equals(type));
        if ("0".equals(type)) {
            integer(values.get("MIN_SUP"), 1);
        } else {
            ratio(values.get("MIN_SUP"));
        }
        integer(values.get("NUMBER_OF_TRANS"), Integer.MIN_VALUE);
        ratio(values.get("MIN_CONF"));

        String input = values.get("METAFILE_NAME");
        CXMMetaDataReader meta = open(project, input);
        try {
            Set<String> columns = new HashSet<>();
            add(columns, meta.getProfiles("COLUMN_LIST"));
            add(columns, meta.getProfiles("NEW_COLUMN_LIST"));
            if (kind == Kind.SEQUENCE) {
                column(columns, values.get("TRANSID_FLD"));
                column(columns, values.get("TARGET_FLD"));
                column(columns, values.get("TIME_FLD"));
            } else if ("1".equals(values.get("DB_TYPE"))) {
                String selected = values.get("SELECTED_ATTRIBUTES");
                DNodePolicy.require(selected != null);
                StringTokenizer names = new StringTokenizer(selected, "^");
                DNodePolicy.require(names.hasMoreTokens());
                while (names.hasMoreTokens()) {
                    column(columns, names.nextToken());
                }
            } else {
                DNodePolicy.require("2".equals(values.get("DB_TYPE")));
                column(columns, values.get("TRANSID_FLD"));
                column(columns, values.get("TARGET_FLD"));
            }
            String rows = meta.getProfile("NUMBER_OF_ROWS");
            return rows == null ? 0 : integer(rows, 0);
        } finally {
            meta.close();
        }
    }

    // 레거시 CXMGetUniqueColumnValue와 같은 값을 같은 질의기로 세되, 색인 파일은 만들지 않습니다.
    private static int distinct(String project, String input, String column) {
        CXMMetaDataReader meta = open(project, input);
        int rows;
        try {
            rows = integer(meta.getProfile("NUMBER_OF_ROWS"), 0);
        } finally {
            meta.close();
        }
        CXMTableQuerier table = new CXMTableQuerier();
        table.setFileStatus(project, input, column, null);
        try {
            Set<String> values = new HashSet<>();
            for (int i = 1; i <= rows; i++) {
                values.add(table.getStringInColumn(i));
            }
            return values.size();
        } finally {
            table.close();
        }
    }

    private static void add(Set<String> columns, String[] names) {
        if (names != null) {
            columns.addAll(Arrays.asList(names));
        }
    }

    private static void column(Set<String> columns, String name) {
        DNodePolicy.require(name != null && columns.contains(name));
    }

    private static int integer(String text, int min) {
        try {
            int n = Integer.parseInt(text);
            DNodePolicy.require(n >= min);
            return n;
        } catch (NumberFormatException e) {
            DNodePolicy.require(false);
            return 0;
        }
    }

    // (0, 1]입니다. NaN은 두 비교가 모두 거짓이라 거절됩니다.
    private static void ratio(String text) {
        boolean ok = false;
        if (text != null) {
            try {
                float f = Float.parseFloat(text);
                ok = f > 0 && f <= 1;
            } catch (NumberFormatException e) {
                ok = false;
            }
        }
        DNodePolicy.require(ok);
    }

    // 리더는 파일이 없으면 뒤에서 NullPointerException이 나므로 먼저 봅니다.
    private static CXMMetaDataReader open(String project, String name) {
        ProjectNamePolicy.check(project, name);
        Path file = ProjectNamePolicy.userRoot().resolve(project).resolve("meta").resolve(name + ".meta");
        DNodePolicy.require(Files.isRegularFile(file));
        CXMMetaDataReader meta = new CXMMetaDataReader();
        meta.setFileStatus(project, name);
        return meta;
    }
}
