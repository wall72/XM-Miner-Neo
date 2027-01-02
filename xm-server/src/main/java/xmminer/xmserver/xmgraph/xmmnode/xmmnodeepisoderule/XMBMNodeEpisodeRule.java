package xmminer.xmserver.xmgraph.xmmnode.xmmnodeepisoderule;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.NoSuchFileException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import xmminer.xmapi.EpisodeCheckValue;
import xmminer.xmapi.EpisodeCodes;
import xmminer.xmapi.EpisodeSettingRequest;
import xmminer.xmlib.xmtable.CXMTableSaver;
import xmminer.xmserver.xmgraph.arcfile.ArcFiles;
import xmminer.xmserver.xmgraph.arcfile.ArcTable;
import xmminer.xmserver.xmgraph.arcfile.ArcTableReader;
import xmminer.xmserver.xmgraph.arcfile.ArcTableWriter;

// Episode Rule 모델 노드의 서버 객체(SPEC-20270102-episode-rule REQ-2~REQ-9).
// 입력(previous_arc)에서 찾은 규칙을 일반 표로 출력(next_arc)에 만듭니다. 계산은 EpisodeMiner, 파일을 읽고 바꾸는 일과
// 안전 검사는 ArcFiles가 합니다. 프로젝트·arc 이름은 호출자가 검사합니다. 반환 값은 EpisodeCodes의 RESULT_*입니다.
public class XMBMNodeEpisodeRule {

    private static final String CURRENT_NAME = "XMMNodeEpisodeRule";
    private static final String TIME_KEY = "episode_time_field";
    private static final String EVENT_KEY = "episode_event_field";
    private static final String WINDOW_KEY = "episode_window";
    private static final String UNIT_KEY = "episode_window_unit";
    private static final String FREQUENCY_KEY = "episode_min_frequency";
    private static final String CONFIDENCE_KEY = "episode_min_confidence";
    private static final String LENGTH_KEY = "episode_max_length";
    // 저장할 때의 입력 컬럼과 타입입니다. 출력의 컬럼은 입력과 달라 따로 둡니다.
    private static final String INPUT_COLUMNS_KEY = "episode_input_columns";
    private static final String INPUT_TYPES_KEY = "episode_input_types";

    // 결과 표의 컬럼과 속성입니다(D-8).
    private static final String[][] COLUMNS = {{"premise", "STRING^INFINITE^DISCRETE^NOMINAL"},
        {"consequent", "STRING^INFINITE^DISCRETE^NOMINAL"}, {"support_num", "INTEGER^INFINITE^DISCRETE^CARDINAL"},
        {"support_per", "REAL^INFINITE^CONTINUOUS^CARDINAL"}, {"confidence", "REAL^INFINITE^CONTINUOUS^CARDINAL"}};
    private static final String PROPERTY_END = "^not_sorted^not_filtered^not_transformed^not_computed";

    private static final EpisodeSettingRequest DEFAULTS = new EpisodeSettingRequest("", "", "10", EpisodeCodes.MINUTE,
            "1", "60", 5);
    private static final Map<String, Long> UNITS = Map.of(EpisodeCodes.SECOND, 1L, EpisodeCodes.MINUTE, 60L,
            EpisodeCodes.HOUR, 3600L, EpisodeCodes.DAY, 86400L);

    // 진행 값은 읽기 20, 계산 90, 쓰기 100에서 끝납니다.
    private static final int READ_END = 20;
    private static final int MINE_END = 90;
    private static final int WRITE_END = 100;

    // 이 노드가 저장한 설정과 그때의 입력 컬럼입니다.
    private record Settings(EpisodeSettingRequest values, String columns, String types) {
        boolean sameInput(ArcTable input) {
            return columns.equals(String.join("^", input.columns())) && types.equals(String.join("^", input.types()));
        }
    }

    private String p_arc;
    private String n_arc;
    private ArcFiles arcs;
    private ArcTable input;
    private Settings saved;
    private int rows;
    private volatile int m_pbValue;
    private volatile boolean m_bStop;
    private volatile boolean m_bAlive;

    // 입력 컬럼과 저장한 설정을 읽기만 하고 아무것도 쓰지 않습니다. job이 run이면 실행할 수 있는지도 봅니다.
    public int setFileStatus(String project, String previousArc, String nextArc, String job) {
        p_arc = previousArc;
        n_arc = nextArc;
        arcs = new ArcFiles(project);
        input = null;
        saved = null;
        return read(job.equals("run"));
    }

    private int read(boolean run) {
        try {
            input = readInput();
            saved = readSettings();
            return run ? prepare() : EpisodeCodes.RESULT_OK;
        } catch (IOException | RuntimeException e) {
            return EpisodeCodes.RESULT_FAILED;
        }
    }

    // 출력은 새 표라 입력 메타의 키와 다투지 않습니다. 입력 메타에는 NEXT_NODE만 씁니다.
    private ArcTable readInput() throws IOException {
        return arcs.readInput(p_arc, n_arc, Set.of());
    }

    private int prepare() {
        if (saved == null) {
            return EpisodeCodes.RESULT_FAILED;
        }
        if (!saved.sameInput(input)) {
            return EpisodeCodes.RESULT_CHANGED;
        }
        rows = Integer.parseInt(input.meta().get("NUMBER_OF_ROWS"));
        // 저장할 때 검사했지만 메타는 파일이므로 다시 봅니다.
        if (rows < 0 || !check(saved.values).code().equals(EpisodeCodes.OK)) {
            return EpisodeCodes.RESULT_FAILED;
        }
        return rows > EpisodeMiner.MAX_ROWS ? EpisodeCodes.RESULT_LIMIT_ROWS : EpisodeCodes.RESULT_OK;
    }

    // 저장한 적이 없거나 다른 노드의 메타이면 null입니다.
    private Settings readSettings() throws IOException {
        Map<String, String> meta;
        try {
            meta = arcs.readMeta(n_arc);
        } catch (NoSuchFileException e) {
            return null;
        }
        if (!CURRENT_NAME.equals(meta.get("PREVIOUS_NODE")) || !meta.keySet().containsAll(List.of(TIME_KEY, EVENT_KEY,
                WINDOW_KEY, UNIT_KEY, FREQUENCY_KEY, CONFIDENCE_KEY, LENGTH_KEY, INPUT_COLUMNS_KEY, INPUT_TYPES_KEY))
                || !meta.get(LENGTH_KEY).matches("[0-9]")) {
            return null;
        }
        return new Settings(new EpisodeSettingRequest(meta.get(TIME_KEY), meta.get(EVENT_KEY), meta.get(WINDOW_KEY),
                meta.get(UNIT_KEY), meta.get(FREQUENCY_KEY), meta.get(CONFIDENCE_KEY),
                Integer.parseInt(meta.get(LENGTH_KEY))), meta.get(INPUT_COLUMNS_KEY), meta.get(INPUT_TYPES_KEY));
    }

    public String[] getColumnList() {
        return input == null ? null : input.columns();
    }

    public String[] getColumnType() {
        return input == null ? null : input.types();
    }

    // 저장한 설정입니다. 아직 없으면 두 필드가 비어 있는 기본값입니다(D-7).
    public EpisodeSettingRequest getSettings() {
        return saved == null ? DEFAULTS : saved.values;
    }

    // 설정의 순서대로 보고 첫 오류를 돌려줍니다(REQ-3). setFileStatus가 입력을 읽은 뒤에 부릅니다.
    public EpisodeCheckValue check(EpisodeSettingRequest s) {
        return new EpisodeCheckValue(checkCode(s));
    }

    private String checkCode(EpisodeSettingRequest s) {
        List<String> columns = List.of(input.columns());
        if (s.timeField() == null || s.timeField().isEmpty()) {
            return EpisodeCodes.TIME_EMPTY;
        }
        int time = columns.indexOf(s.timeField());
        if (time < 0) {
            return EpisodeCodes.TIME_UNKNOWN;
        }
        if (!List.of("INTEGER", "DATE").contains(input.types()[time])) {
            return EpisodeCodes.TIME_TYPE;
        }
        if (s.eventField() == null || s.eventField().isEmpty()) {
            return EpisodeCodes.EVENT_EMPTY;
        }
        if (!columns.contains(s.eventField())) {
            return EpisodeCodes.EVENT_UNKNOWN;
        }
        if (s.window() == null || !s.window().matches("[0-9]+") || s.window().matches("0+")) {
            return EpisodeCodes.WINDOW_INVALID;
        }
        if (s.unit() == null || !UNITS.containsKey(s.unit())) {
            return EpisodeCodes.UNIT_INVALID;
        }
        // 창의 수는 폭보다 작지 않으므로 창의 한도를 넘는 폭은 늘 실패합니다.
        if (s.window().length() > 10 || width(s) > EpisodeMiner.MAX_WINDOWS) {
            return EpisodeCodes.WINDOW_TOO_LARGE;
        }
        if (!isPercent(s.minFrequency())) {
            return EpisodeCodes.FREQUENCY_INVALID;
        }
        if (!isPercent(s.minConfidence())) {
            return EpisodeCodes.CONFIDENCE_INVALID;
        }
        return s.maxLength() < 2 || s.maxLength() > 8 ? EpisodeCodes.LENGTH_INVALID : EpisodeCodes.OK;
    }

    private static boolean isPercent(String text) {
        return text != null && text.matches("[0-9]{1,3}(\\.[0-9]{1,6})?")
                && new BigDecimal(text).compareTo(BigDecimal.valueOf(100)) <= 0;
    }

    private static long width(EpisodeSettingRequest s) {
        return Long.parseLong(s.window()) * UNITS.get(s.unit());
    }

    // 설정을 출력 메타에 저장합니다. 바뀐 것이 없으면 결과를 그대로 두고, 바뀌었으면 옛 결과를 지웁니다
    // (ArcFiles.saveSettings). 실패하면 이전 결과와 설정이 그대로입니다.
    public int saveSettings(EpisodeSettingRequest settings) {
        try {
            if (input == null || !check(settings).code().equals(EpisodeCodes.OK)) {
                return EpisodeCodes.RESULT_FAILED;
            }
            ArcTable now = readInput();
            if (!now.sameColumns(input)) {
                return EpisodeCodes.RESULT_FAILED;
            }
            input = now;
            saved = readSettings();
            boolean unchanged = saved != null && saved.values.equals(settings) && saved.sameInput(now)
                    && arcs.hasTable(n_arc);
            arcs.saveSettings(now, p_arc, n_arc, CURRENT_NAME, unchanged ? null : outputMeta(settings, 0));
            saved = readSettings();
            return EpisodeCodes.RESULT_OK;
        } catch (IOException | RuntimeException e) {
            return EpisodeCodes.RESULT_FAILED;
        }
    }

    // 결과는 새 표이므로 입력 메타를 물려받지 않습니다.
    private Map<String, String> outputMeta(EpisodeSettingRequest s, int ruleCount) {
        Map<String, String> meta = new LinkedHashMap<>();
        meta.put("PREVIOUS_NODE", CURRENT_NAME);
        meta.put("DATA_FILE", n_arc);
        meta.put("ROW_INDEX", n_arc);
        meta.put("NUMBER_OF_ROWS", String.valueOf(ruleCount));
        meta.put("NUMBER_OF_COLUMNS", String.valueOf(COLUMNS.length));
        StringBuilder names = new StringBuilder();
        for (String[] column : COLUMNS) {
            names.append(names.isEmpty() ? "" : "^").append(column[0]);
            meta.put(column[0], column[1] + PROPERTY_END);
        }
        meta.put("COLUMN_LIST", names.toString());
        meta.put("COLUMN_INDEX", ArcFiles.columnIndex(COLUMNS.length));
        meta.put(TIME_KEY, s.timeField());
        meta.put(EVENT_KEY, s.eventField());
        meta.put(WINDOW_KEY, s.window());
        meta.put(UNIT_KEY, s.unit());
        meta.put(FREQUENCY_KEY, s.minFrequency());
        meta.put(CONFIDENCE_KEY, s.minConfidence());
        meta.put(LENGTH_KEY, String.valueOf(s.maxLength()));
        meta.put(INPUT_COLUMNS_KEY, String.join("^", input.columns()));
        meta.put(INPUT_TYPES_KEY, String.join("^", input.types()));
        return meta;
    }

    public int GetPBMin() {
        return 0;
    }

    public int GetPBMax() {
        return WRITE_END;
    }

    public int GetPBValue() {
        return m_pbValue;
    }

    // 실행 요청을 받을 때 부릅니다. Run은 중지 표시를 지우지 않으므로, 요청 뒤 Run이 시작되기 전에 온 중지도 지킵니다.
    public int InitializeRunning() {
        m_bStop = false;
        m_pbValue = 0;
        return EpisodeCodes.RESULT_OK;
    }

    // 메타를 다시 읽고 계산합니다. RESULT_OK가 아니면 이전 결과는 그대로입니다(REQ-5~REQ-7).
    public int Run() {
        m_bAlive = true;
        try {
            if (arcs == null) {
                return EpisodeCodes.RESULT_FAILED;
            }
            int ready = read(true);
            if (ready != EpisodeCodes.RESULT_OK) {
                return ready;
            }
            List<EpisodeMiner.Rule> rules = mine();
            if (!arcs.writeTable(n_arc, newSaver(), COLUMNS.length, writer -> writeRows(writer, rules),
                    outputMeta(saved.values, rules.size()), () -> m_bStop)) {
                return EpisodeCodes.RESULT_STOPPED;
            }
            m_pbValue = WRITE_END;
            return EpisodeCodes.RESULT_OK;
        } catch (EpisodeException e) {
            return e.result;
        } catch (IOException | RuntimeException e) {
            return EpisodeCodes.RESULT_FAILED;
        } finally {
            m_bAlive = false;
        }
    }

    public boolean IsRunning() {
        return m_bAlive;
    }

    public void StopRunning() {
        m_bStop = true;
    }

    // 테스트가 쓰기 실패와 중지 시점을 만들 때 바꿉니다.
    CXMTableSaver newSaver() {
        return new CXMTableSaver();
    }

    private List<EpisodeMiner.Rule> mine() throws IOException, EpisodeException {
        EpisodeSettingRequest s = saved.values;
        List<String> columns = List.of(input.columns());
        EpisodeMiner miner = new EpisodeMiner(() -> m_bStop);
        try (ArcTableReader reader = arcs.openReader(input, p_arc, rows, columns.indexOf(s.timeField()),
                columns.indexOf(s.eventField()))) {
            for (int row = 1; row <= rows; row++) {
                byte[][] cells = reader.row(row);
                long time = time(new String(cells[0]));
                String event = new String(cells[1]);
                if (event.isBlank()) {
                    throw new EpisodeException(EpisodeCodes.RESULT_EMPTY_EVENT);
                }
                miner.add(time, event);
                m_pbValue = (int) ((long) READ_END * row / rows);
            }
        }
        return miner.mine(width(s), new BigDecimal(s.minFrequency()), new BigDecimal(s.minConfidence()),
                s.maxLength(), percent -> m_pbValue = READ_END + percent * (MINE_END - READ_END) / 100);
    }

    private static long time(String cell) throws EpisodeException {
        String text = cell.trim();
        // parseLong은 다른 문자 체계의 숫자도 받으므로 글자를 먼저 봅니다.
        boolean digits = !text.isEmpty();
        for (int i = 0; i < text.length() && digits; i++) {
            char c = text.charAt(i);
            digits = c >= '0' && c <= '9' || i == 0 && (c == '-' || c == '+');
        }
        try {
            if (digits) {
                return Long.parseLong(text);
            }
        } catch (NumberFormatException e) {
            // 부호뿐이거나 long을 넘는 값입니다. 아래에서 알립니다.
        }
        throw new EpisodeException(EpisodeCodes.RESULT_BAD_TIME);
    }

    private boolean writeRows(ArcTableWriter writer, List<EpisodeMiner.Rule> rules) throws IOException {
        int count = 0;
        for (EpisodeMiner.Rule rule : rules) {
            if (m_bStop) {
                return false;
            }
            writer.row(rule.premise().getBytes(), rule.consequent().getBytes(), String.valueOf(rule.count()).getBytes(),
                    rule.support().getBytes(), rule.confidence().getBytes());
            m_pbValue = MINE_END + (int) ((long) (WRITE_END - MINE_END) * ++count / rules.size());
        }
        return true;
    }
}
