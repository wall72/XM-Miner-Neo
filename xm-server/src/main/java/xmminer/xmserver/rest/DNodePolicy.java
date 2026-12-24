package xmminer.xmserver.rest;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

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
        for (String arc : arcs) {
            ProjectNamePolicy.check(projectName, arc);
        }
        require(EDIT.equals(job) || RUN.equals(job));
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
