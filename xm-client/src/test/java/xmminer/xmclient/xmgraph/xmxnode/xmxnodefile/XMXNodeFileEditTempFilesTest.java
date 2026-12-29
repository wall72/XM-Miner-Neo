package xmminer.xmclient.xmgraph.xmxnode.xmxnodefile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import xmminer.xmclient.XMAppHome;

// 편집 창이 어떻게 닫히든(OK, 취소, X, 예외) 앱 홈의 xmminer/user에 임시 파일이 남지 않아야 합니다.
// 창 대신 결과 목록을 돌려주는 함수를 넣습니다. 앱 홈은 늘 @TempDir 아래입니다.
class XMXNodeFileEditTempFilesTest {

    @TempDir
    Path home;

    private Path user;
    private String previousMinerdir;
    private XMXNodeFile node;

    @BeforeEach
    void setUp() throws IOException {
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", home.toString());
        user = Files.createDirectories(home.resolve(XMAppHome.USER_DIR));
        node = new XMXNodeFile(0);
    }

    @AfterEach
    void restoreMinerdir() {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }

    // 편집 창 안의 패널들이 쓰는 임시 파일을 만들고, info를 창처럼 그 자리에서 고칩니다.
    private void editInDialog() {
        try {
            Files.writeString(user.resolve("xmxnodefile2.tmp"), "x");
            Files.writeString(user.resolve("xnodefilehsp.tmp"), "x");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        node.info.delimiter = ";";
    }

    // finishEdit은 private입니다(저장 형식의 serialVersionUID를 바꾸지 않으려고).
    private int finishEdit(Supplier<List<?>> dialog, Runnable setSchema) {
        try {
            Method m = XMXNodeFile.class.getDeclaredMethod("finishEdit", Supplier.class, Runnable.class);
            m.setAccessible(true);
            return (int) m.invoke(node, dialog, setSchema);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException r) {
                throw r;
            }
            throw new AssertionError(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private List<String> left()throws IOException {
        try (Stream<Path> s = Files.list(user)) {
            return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".tmp")).sorted().toList();
        }
    }

    @Test
    void okKeepsTheEditAndLeavesNoTempFile() throws IOException {
        List<Integer> schema = new ArrayList<>();

        int result = finishEdit(() -> {
            editInDialog();
            return List.of("OK", node.info);
        }, () -> schema.add(1));

        assertEquals(XMXNodeFile.XMGESTAT_EDIT_CRITICALCHANGE, result);
        assertEquals(";", node.info.delimiter);
        assertEquals(1, schema.size());
        assertEquals(List.of(), left());
    }

    @Test
    void cancelRestoresTheInfoAndLeavesNoTempFile() throws IOException {
        int result = finishEdit(() -> {
            editInDialog();
            return List.of("CANCEL");
        }, () -> { });

        assertEquals(XMXNodeFile.XMGESTAT_EDIT_NOCHANGE, result);
        assertEquals(",", node.info.delimiter);
        assertEquals(List.of(), left());
    }

    // X로 닫으면 결과 목록이 비어 있습니다. 취소처럼 되돌립니다.
    @Test
    void closingTheWindowRestoresTheInfoAndLeavesNoTempFile() throws IOException {
        int result = finishEdit(() -> {
            editInDialog();
            return List.of();
        }, () -> { });

        assertEquals(XMXNodeFile.XMGESTAT_EDIT_NOCHANGE, result);
        assertEquals(",", node.info.delimiter);
        assertEquals(List.of(), left());
    }

    @Test
    void anExceptionInTheDialogLeavesNoTempFile() throws IOException {
        assertThrows(IllegalStateException.class, () -> finishEdit(() -> {
            editInDialog();
            throw new IllegalStateException("dialog");
        }, () -> { }));

        assertEquals(List.of(), left());
    }

    @Test
    void anExceptionAfterOkLeavesNoTempFile() throws IOException {
        assertThrows(IllegalStateException.class, () -> finishEdit(() -> {
            editInDialog();
            return List.of("OK", node.info);
        }, () -> {
            throw new IllegalStateException("schema");
        }));

        assertEquals(List.of(), left());
    }
}
