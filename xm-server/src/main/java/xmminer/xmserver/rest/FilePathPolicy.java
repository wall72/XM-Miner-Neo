package xmminer.xmserver.rest;

import java.nio.file.Path;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;

// 파일 X노드의 프로젝트 이름·FilePath·업로드 이름 검증(SPEC-20261224-rest-file-xnode REQ-2, REQ-4, REQ-10, D-6, D-10).
// 골격: 아직 아무것도 거절하지 않습니다(Plan 4에서 채움).
final class FilePathPolicy {

    static final int MIN_COUNT = 1;
    static final int MAX_COUNT = 10000;

    private FilePathPolicy() {
    }

    static Path checkProject(String projectName) {
        return null;
    }

    static void checkFile(FilePath file) {
    }

    static void checkCount(int count) {
    }

    static Path uploadTarget(String projectName, String name) {
        return null;
    }
}
