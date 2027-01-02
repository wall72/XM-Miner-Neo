package xmminer.xmserver.rest;

import java.util.HashSet;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import xmminer.xmapi.EpisodeSettingRequest;

// 분할·샘플링 노드의 이름·값 검사(SPEC-20261224-rest-dnode-split REQ-3~REQ-6). 레거시를 부르기 전에 검사하고,
// 거절할 때 요청 값을 싣지 않습니다. 이름 규칙은 ProjectNamePolicy를 그대로 씁니다.
final class DNodePolicy {

    static final String EDIT = "edit";
    static final String RUN = "run";

    // 순차 분할 한쪽의 구간 수 상한(REQ-6).
    static final int MAX_RANGES = 10_000;

    private DNodePolicy() {
    }

    // 프로젝트 이름과 모든 arc 이름이 앱 홈의 사용자 폴더 안 한 경로 조각이어야 하고, job은 edit·run입니다.
    static void checkStatus(String projectName, String job, String... arcs) {
        checkNames(projectName, arcs);
        require(EDIT.equals(job) || RUN.equals(job));
    }

    static void checkNames(String projectName, String... arcs) {
        for (String arc : arcs) {
            ProjectNamePolicy.check(projectName, arc);
        }
    }

    // 0은 허용합니다: 대화상자의 Cancel이 아직 정하지 않은 값 0을 그대로 저장합니다(D-3).
    static void checkCount(int count) {
        require(count >= 0);
    }

    // 탭 번호와 복원 여부: 0부터 last까지입니다.
    static void checkChoice(int value, int last) {
        require(value >= 0 && value <= last);
    }

    // 10000쌍 이하이고 쌍마다 정수 문자열 두 개입니다.
    static void checkRanges(String[][] ranges) {
        require(ranges != null && ranges.length <= MAX_RANGES);
        for (String[] pair : ranges) {
            require(pair != null && pair.length == 2 && isInteger(pair[0]) && isInteger(pair[1]));
        }
    }

    // 열 선택·계산·질의 노드의 값 검사(SPEC-20261224-rest-dnode-query REQ-5, REQ-6, D-3).
    static final int MAX_COLUMNS = 10_000;
    static final int MAX_CONDITION_CHARS = 1024;
    static final int OPTIONS = 5;

    // 열 이름은 메타 줄 [이름]값의 키가 됩니다. 제어 문자와 ]가 없어야 합니다.
    static void checkColumnName(String name) {
        require(name != null && name.indexOf(']') < 0 && name.chars().noneMatch(Character::isISOControl));
    }

    // 10000개 이하의 서로 다른 열 이름입니다.
    static void checkColumnNames(String[] names) {
        require(names != null && names.length <= MAX_COLUMNS);
        Set<String> seen = new HashSet<>();
        for (String name : names) {
            checkColumnName(name);
            require(seen.add(name));
        }
    }

    // 열마다 유형 하나입니다. 열 목록을 아직 받지 않았으면(columns -1) 거절합니다.
    static void checkColumnTypes(String[] types, int columns) {
        require(types != null && types.length == columns);
        for (String type : types) {
            require(type != null);
        }
    }

    static void checkOptions(int[] option) {
        require(option != null && option.length == OPTIONS);
        for (int flag : option) {
            checkChoice(flag, 1);
        }
    }

    // 배열 네 개의 길이가 같고 열 수 이하이며 열 번호가 범위 안입니다. null 원소는 그대로 둡니다: 레거시 파서는 같은
    // 열에 조건을 두 번 넣으면 뒤쪽 자리를 비워 둡니다(그 자리의 열 번호는 0).
    static void checkQuery(String[] parse, int[] index, String[] opt, String[] ser, int columns) {
        require(parse != null && index != null && opt != null && ser != null);
        int length = index.length;
        require(parse.length == length && opt.length == length && ser.length == length && length <= columns);
        for (int i = 0; i < length; i++) {
            require(index[i] >= 0 && index[i] < columns);
            require(fits(parse[i]) && fits(opt[i]) && fits(ser[i]));
        }
    }

    // Column Compute의 새 컬럼 이름과 수식입니다. 내용은 노드가 검사합니다(SPEC-20270102-column-compute REQ-3).
    static void checkSetting(String name, String formula) {
        require(name != null && formula != null);
    }

    // Episode Rule의 설정입니다. 내용은 노드가 검사합니다(SPEC-20270102-episode-rule REQ-3).
    static void checkSetting(EpisodeSettingRequest s) {
        require(s.timeField() != null && s.eventField() != null && s.window() != null && s.unit() != null
                && s.minFrequency() != null && s.minConfidence() != null);
    }

    private static boolean fits(String s) {
        return s == null || s.length() <= MAX_CONDITION_CHARS;
    }

    private static boolean isInteger(String s) {
        if (s == null) {
            return false;
        }
        try {
            Integer.parseInt(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    static void require(boolean ok) {
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
