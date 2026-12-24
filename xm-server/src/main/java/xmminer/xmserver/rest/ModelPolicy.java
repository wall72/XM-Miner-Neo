package xmminer.xmserver.rest;

import java.nio.file.Files;
import java.nio.file.Path;

import xmminer.xmlib.xmtable.CXMMetaDataReader;

// 신경망 모델 노드의 이름·키·값 검사와 저장 메타 사전 검사(SPEC-20261224-rest-mnode-neural REQ-3~REQ-8, D-3, D-5).
// 이름은 ProjectNamePolicy, 메타 키는 DNodePolicy의 열 이름 규칙을 씁니다. 거절할 때 요청 값을 싣지 않습니다.
// @cc:careful checkRun의 키와 범위는 레거시 XMNNData.setParameter, XMBMNodeNeuralNetwork.getMaxValue,
// XMNeuralNetwork의 초기화가 읽는 값을 따릅니다. 그 코드를 바꾸면 여기도 함께 봅니다.
final class ModelPolicy {

    static final String PROJECT_PATH = "PROJECT_PATH";

    private static final String PROJECT_NAME = "PROJECT_NAME";
    private static final String NETWORK_NAME = "NETWORK_NAME";

    private static final int MAX_HIDDEN_LAYERS = 3;
    private static final int MAX_HIDDEN_NODES = 1000;

    private ModelPolicy() {
    }

    static void checkKey(String key) {
        DNodePolicy.checkColumnName(key);
    }

    // 값은 null과 제어 문자만 막습니다. 값이 이름인 키는 그 이름도 검사합니다.
    static void checkValue(String project, String key, String value) {
        DNodePolicy.require(value != null && value.chars().noneMatch(Character::isISOControl));
        switch (key) {
            // 학습 코드는 이 값을 프로젝트 이름으로 씁니다.
            case PROJECT_NAME -> {
                if (!value.equals(project)) {
                    throw new InvalidNameException();
                }
            }
            case NETWORK_NAME, "LEARNDATA", "TESTDATA", "LEARNRESULT", "TESTRESULT" ->
                ProjectNamePolicy.check(project, value);
            default -> {
            }
        }
    }

    // setSchema가 읽는 값이 모두 있고 arc 이름이 올바른지 봅니다. 호출자는 exclusive 잠금 안에서 부릅니다.
    static void checkSchema(String project, String parameterFile) {
        CXMMetaDataReader meta = open(project, parameterFile);
        try {
            required(meta, "INPUT_COLUMN_LIST");
            required(meta, "OUTPUT_COLUMN_LIST");
            if ("true".equals(required(meta, "METHODLEARN"))) {
                arc(meta, project, "LEARNDATA");
                arc(meta, project, "LEARNRESULT");
                required(meta, "NUMBER_OF_LEARN_DATA_SET");
            }
            if ("true".equals(required(meta, "METHODTEST"))) {
                arc(meta, project, "TESTDATA");
                arc(meta, project, "TESTRESULT");
                required(meta, "NUMBER_OF_TEST_DATA_SET");
            }
        } finally {
            meta.close();
        }
    }

    // 끝나지 않거나 범위를 벗어나는 저장 값이면 400입니다. 실행 작업 스레드에서 부르면 실행이 FAILED가 됩니다.
    static void checkRun(String project, String parameterFile) {
        DNodePolicy.require(project != null && parameterFile != null);
        CXMMetaDataReader meta = open(project, parameterFile);
        try {
            DNodePolicy.require(project.equals(required(meta, PROJECT_NAME)));
            DNodePolicy.require(ProjectNamePolicy.userPath().equals(required(meta, PROJECT_PATH)));
            String network = arc(meta, project, NETWORK_NAME);
            for (String key : new String[] {"LEARNDATA", "TESTDATA", "LEARNRESULT", "TESTRESULT"}) {
                arc(meta, project, key);
            }
            for (String key : new String[] {"INPUT_COLUMN_LIST", "OUTPUT_COLUMN_LIST", "INPUT_COLUMN_TYPE",
                "OUTPUT_COLUMN_TYPE", "INPUT_TRANS_METHOD", "OUTPUT_TRANS_METHOD"}) {
                required(meta, key);
            }
            boolean learn = "true".equals(required(meta, "METHODLEARN"));
            boolean test = "true".equals(required(meta, "METHODTEST"));
            for (String key : new String[] {"ERRORCRITERIA", "LEARNINGRATE", "MOMENTUMRATE"}) {
                rate(required(meta, key));
            }
            int epoch = number(required(meta, "ENDINGEPOCH"), 1, Integer.MAX_VALUE);
            int learnRows = number(required(meta, "NUMBER_OF_LEARN_DATA_SET"), 0, Integer.MAX_VALUE);
            int testRows = number(required(meta, "NUMBER_OF_TEST_DATA_SET"), 0, Integer.MAX_VALUE);
            // 진행 범위(getMaxValue)와 같은 식입니다.
            long iterations = (learn ? (epoch + 1L) * learnRows : 0) + (test ? testRows : 0);
            DNodePolicy.require(iterations <= Integer.MAX_VALUE);
            hiddenLayers(meta);
            // 테스트만 하면 학습해 둔 가중치 파일을 읽습니다(D-3).
            if (test && !learn) {
                DNodePolicy.require(Files.isRegularFile(
                        ProjectNamePolicy.userRoot().resolve(project).resolve("data").resolve(network + "_nn.wqt")));
            }
        } finally {
            meta.close();
        }
    }

    private static void hiddenLayers(CXMMetaDataReader meta) {
        int layers = number(required(meta, "HIDDENLAYERNUM"), 1, MAX_HIDDEN_LAYERS);
        String[] nodes = meta.getProfiles("HIDDENNODE");
        DNodePolicy.require(nodes != null && nodes.length >= layers);
        for (int i = 0; i < layers; i++) {
            number(nodes[i], 1, MAX_HIDDEN_NODES);
        }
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

    private static String required(CXMMetaDataReader meta, String key) {
        String value = meta.getProfile(key);
        DNodePolicy.require(value != null);
        return value;
    }

    private static String arc(CXMMetaDataReader meta, String project, String key) {
        String value = required(meta, key);
        ProjectNamePolicy.check(project, value);
        return value;
    }

    private static int number(String text, int min, int max) {
        try {
            int n = Integer.parseInt(text);
            DNodePolicy.require(n >= min && n <= max);
            return n;
        } catch (NumberFormatException e) {
            DNodePolicy.require(false);
            return 0;
        }
    }

    private static void rate(String text) {
        try {
            double d = Double.parseDouble(text);
            DNodePolicy.require(Double.isFinite(d) && d >= 0);
        } catch (NumberFormatException e) {
            DNodePolicy.require(false);
        }
    }
}
