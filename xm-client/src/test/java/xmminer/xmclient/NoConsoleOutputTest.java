package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import xmminer.xmserver.rest.XmServer;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.FilePath;

// 로그는 SLF4J로만 남깁니다. 세 모듈의 컴파일된 메인 클래스가 System.out·System.err를 읽거나 printStackTrace를
// 부르면 실패합니다. 소스가 아니라 상수 풀을 보므로 주석은 걸리지 않습니다.
class NoConsoleOutputTest {

    private static final int UTF8 = 1;
    private static final int CLASS = 7;
    private static final int FIELD = 9;
    private static final int METHOD = 10;
    private static final int INTERFACE_METHOD = 11;
    private static final int NAME_AND_TYPE = 12;

    // 모듈마다 그 모듈의 클래스 하나로 클래스 폴더나 jar의 위치를 찾습니다.
    private static final Map<String, Class<?>> MODULES = Map.of(
            "xm-core", FilePath.class, "xm-server", XmServer.class, "xm-client", XMMiner.class);

    @Test
    void mainClassesDoNotWriteToTheConsoleDirectly() throws Exception {
        List<String> offenders = new ArrayList<>();
        for (Map.Entry<String, Class<?>> module : MODULES.entrySet()) {
            Path source = Path.of(module.getValue().getProtectionDomain().getCodeSource().getLocation().toURI());
            assertTrue(source.toString().contains(module.getKey()), module.getKey() + " is at " + source);
            int scanned;
            if (Files.isDirectory(source)) {
                scanned = scan(module.getKey(), source, offenders);
            } else {
                try (FileSystem jar = FileSystems.newFileSystem(URI.create("jar:" + source.toUri()), Map.of())) {
                    scanned = scan(module.getKey(), jar.getPath("/"), offenders);
                }
            }
            assertTrue(scanned > 10, module.getKey() + " classes scanned: " + scanned);
        }
        offenders.sort(null);
        assertEquals("", String.join("\n", offenders), offenders.size() + " references to the console");
    }

    private static int scan(String module, Path root, List<String> offenders) throws IOException {
        List<Path> classes;
        try (Stream<Path> files = Files.walk(root)) {
            classes = files.filter(p -> p.toString().endsWith(".class")).toList();
        }
        for (Path file : classes) {
            for (String reference : consoleReferences(Files.readAllBytes(file))) {
                offenders.add(module + " " + root.relativize(file) + ": " + reference);
            }
        }
        return classes.size();
    }

    // 검사기가 세 가지 위반을 모두 찾고, 다른 스트림에 쓰는 코드는 걸지 않는지 확인합니다.
    @Test
    void scannerFindsEachOffenderAndNothingElse() throws IOException {
        assertEquals(List.of("java/lang/System.out"), consoleReferences(bytesOf(UsesOut.class)));
        assertEquals(List.of("java/lang/System.err"), consoleReferences(bytesOf(UsesErr.class)));
        assertEquals(List.of("java/lang/Exception.printStackTrace"), consoleReferences(bytesOf(UsesTrace.class)));
        assertEquals(List.of(), consoleReferences(bytesOf(UsesNone.class)));
    }

    static class UsesOut {
        void run() {
            System.out.println("x");
        }
    }

    static class UsesErr {
        void run() {
            System.err.println("x");
        }
    }

    static class UsesTrace {
        void run(Exception e) {
            e.printStackTrace();
        }
    }

    static class UsesNone {
        void run(java.io.PrintStream out) {
            out.println("System.out printStackTrace " + System.in);
        }
    }

    private static byte[] bytesOf(Class<?> type) throws IOException {
        try (InputStream in = type.getResourceAsStream("/" + type.getName().replace('.', '/') + ".class")) {
            return in.readAllBytes();
        }
    }

    // 상수 풀의 필드·메서드 참조 가운데 콘솔에 바로 쓰는 것을 "소유자.이름"으로 돌려줍니다.
    private static List<String> consoleReferences(byte[] classFile) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(classFile));
        in.skipNBytes(8);
        int count = in.readUnsignedShort();
        int[] tags = new int[count];
        int[] first = new int[count];
        int[] second = new int[count];
        String[] text = new String[count];
        for (int i = 1; i < count; i++) {
            tags[i] = in.readUnsignedByte();
            switch (tags[i]) {
                case UTF8 -> text[i] = in.readUTF();
                case CLASS, 8, 16, 19, 20 -> first[i] = in.readUnsignedShort();
                case FIELD, METHOD, INTERFACE_METHOD, NAME_AND_TYPE, 17, 18 -> {
                    first[i] = in.readUnsignedShort();
                    second[i] = in.readUnsignedShort();
                }
                case 3, 4 -> in.skipNBytes(4);
                case 5, 6 -> {
                    in.skipNBytes(8);
                    i++; // long과 double은 두 칸을 씁니다.
                }
                case 15 -> in.skipNBytes(3);
                default -> throw new IOException("unknown constant pool tag " + tags[i]);
            }
        }
        List<String> found = new ArrayList<>();
        for (int i = 1; i < count; i++) {
            if (tags[i] != FIELD && tags[i] != METHOD && tags[i] != INTERFACE_METHOD) {
                continue;
            }
            String owner = text[first[first[i]]];
            String name = text[first[second[i]]];
            boolean console = tags[i] == FIELD
                    ? owner.equals("java/lang/System") && (name.equals("out") || name.equals("err"))
                    : name.equals("printStackTrace");
            if (console) {
                found.add(owner + "." + name);
            }
        }
        return found;
    }
}
