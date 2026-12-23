package xmminer.xmserver.rest;

import java.nio.file.Path;

// 프로젝트 이름과 메타(표) 이름의 검증(SPEC-20261223-rest-table-vnode REQ-4, D-10).
final class ProjectNamePolicy {

    private ProjectNamePolicy() {
    }

    // <minerdir>/xmminer/user입니다.
    static Path userRoot() {
        return null;
    }

    // 레거시 코드가 projectPath로 쓰는 문자열 <minerdir>/xmminer/user/입니다(REQ-12).
    static String userPath() {
        return null;
    }

    static void check(String projectName, String metaFilename) {
        check(userRoot(), projectName, metaFilename);
    }

    static void check(Path userRoot, String projectName, String metaFilename) {
    }
}
