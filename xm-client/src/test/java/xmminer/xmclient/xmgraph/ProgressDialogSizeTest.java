package xmminer.xmclient.xmgraph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

// SPEC-20261224-legacy-progress-tree-ui AC-1 (REQ-1)
// 진행 창은 모두 jbInit()에서 setResizable(false)를 부르고, 생성자는 jbInit() 뒤에 pack()합니다.
// 소스에 있는 진행 창(JProgressBar를 가진 JDialog)은 12개입니다: 크기가 고정된 8개, 이 SPEC이 고정하는 3개,
// Column Compute의 진행 창(SPEC-20270102-column-compute).
// JDialog는 headless JVM에서 만들 수 없으므로 소스(xm.client.src.dir)를 훑습니다. 주석 줄은 셈하지 않습니다.
class ProgressDialogSizeTest {

    private static final String RESIZABLE_OFF = "setResizable(false);";
    private static final String FIT_INSTALL = "XMDialogFit.install(this);";

    static Path srcDir() {
        String dir = System.getProperty("xm.client.src.dir");
        assertTrue(dir != null && !dir.isEmpty(), "xm.client.src.dir 속성이 없습니다(xm-client/build.gradle.kts tasks.test)");
        return Paths.get(dir);
    }

    /** 줄 주석(//)과 그 뒤를 지웁니다. 진행 창 소스에는 문자열 안의 //가 없습니다. */
    static String withoutLineComments(String text) {
        StringBuilder out = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            int at = line.indexOf("//");
            out.append(at < 0 ? line : line.substring(0, at)).append('\n');
        }
        return out.toString();
    }

    /** void jbInit() 선언의 본문을 중괄호 짝으로 잘라 돌려줍니다. */
    static String jbInitBody(String code) {
        int decl = code.indexOf("void jbInit()");
        assertTrue(decl >= 0, "jbInit() 선언이 없습니다");
        int open = code.indexOf('{', decl);
        int depth = 0;
        for (int i = open; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == '{') {
                depth++;
            } else if (c == '}' && --depth == 0) {
                return code.substring(open, i + 1);
            }
        }
        throw new AssertionError("jbInit() 본문이 닫히지 않았습니다");
    }

    static final String[] PROGRESS_DIALOGS = {
        "xmminer/xmclient/xmgraph/XMDialogGraphElement.java",
        "xmminer/xmclient/xmgraph/XMDialogDialogVNode.java",
        "xmminer/xmclient/xmlib/XMDialogProgress.java",
        "xmminer/xmclient/xmgraph/xmmnode/xmmnodeneuralnetwork/NeuralProBar.java",
        "xmminer/xmclient/xmgraph/xmmnode/xmmnoderegression/XMDialogMNodeRegression.java",
        "xmminer/xmclient/xmgraph/xmxnode/xmxnodedb/XNodeDBDialogPrgBar.java",
        "xmminer/xmclient/xmgraph/xmxnode/xmxnodefile/XMDialogXNodeFile.java",
        "xmminer/xmclient/xmgraph/xmdnode/xmdnodesampling/DNodeDialogPrgBar.java",
        "xmminer/xmclient/xmgraph/xmdnode/xmdnodecalculate/DNodeDialogPrgBar.java",
        "xmminer/xmclient/xmgraph/xmdnode/xmdnodepartitioning/DNodeDialogPrgBar.java",
        "xmminer/xmclient/xmgraph/xmdnode/xmdnodedataquery/DNodeDialogPrgBar.java",
        "xmminer/xmclient/xmgraph/xmdnode/xmdnodecolumncompute/DNodeDialogPrgBar.java"
    };

    static Stream<String> progressDialogs() {
        return Arrays.stream(PROGRESS_DIALOGS);
    }

    @Test
    void listsTwelveProgressDialogs() {
        assertEquals(12, PROGRESS_DIALOGS.length);
    }

    @ParameterizedTest
    @MethodSource("progressDialogs")
    void progressDialogIsFixedSizeBeforePack(String relative) throws IOException {
        Path file = srcDir().resolve(relative);
        assertTrue(Files.isRegularFile(file), "진행 창 소스가 없습니다: " + relative);
        String code = withoutLineComments(Files.readString(file, StandardCharsets.UTF_8));
        assertTrue(jbInitBody(code).contains(RESIZABLE_OFF), relative + ": jbInit()에 " + RESIZABLE_OFF + "가 없습니다");
        int firstJbInitCall = code.indexOf("jbInit();");
        int firstPack = code.indexOf("pack();");
        assertTrue(firstJbInitCall >= 0 && firstPack > firstJbInitCall,
                relative + ": 생성자가 jbInit() 뒤에 pack()하지 않습니다");
    }

    // SPEC-20261224-legacy-progress-tree-ui AC-7 (REQ-7, D-6)
    // 진행 창 12개는 모두 jbInit()에서 열린 뒤 크기 보정 도우미를 설치합니다.
    @ParameterizedTest
    @MethodSource("progressDialogs")
    void progressDialogInstallsFitHelper(String relative) throws IOException {
        Path file = srcDir().resolve(relative);
        assertTrue(Files.isRegularFile(file), "진행 창 소스가 없습니다: " + relative);
        String code = withoutLineComments(Files.readString(file, StandardCharsets.UTF_8));
        assertTrue(jbInitBody(code).contains(FIT_INSTALL), relative + ": jbInit()에 " + FIT_INSTALL + "가 없습니다");
    }
}
