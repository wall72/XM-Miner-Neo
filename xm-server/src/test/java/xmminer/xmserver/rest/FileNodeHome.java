package xmminer.xmserver.rest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

// 파일 X노드 REST 테스트의 임시 앱 홈(SPEC-20261224-rest-file-xnode AC-1~AC-4). 실제 앱 홈(~/.xmminer)을 쓰지 않습니다.
// 클라이언트 XMAppHome과 같은 모양: <root>/xmfiles(DIR0), <root>/xmminer/user(DIR1), environment.properties
// (ISO-8859-1, ASCII 밖 문자는 \\uXXXX). minerdir를 이 폴더로 바꾸고 close가 되돌립니다.
final class FileNodeHome implements AutoCloseable {

    final Path root;
    final Path files;
    final Path user;
    private final String previousMinerdir;

    FileNodeHome(Path dir) {
        this(dir, dir.toAbsolutePath().resolve("xmfiles"));
    }

    // DIR0을 files로 둡니다(이름에 한글이 든 루트 확인용).
    FileNodeHome(Path dir, Path files) {
        this.root = dir.toAbsolutePath();
        this.files = files.toAbsolutePath();
        this.user = root.resolve("xmminer/user");
        try {
            Files.createDirectories(this.files);
            Files.createDirectories(user);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        writeEnvironment("DIRECTORY_DELIMITER=/\nNUMBER_OF_DIRECTORIES=2\nDIR0=" + escaped(this.files) + "\nDIR1="
                + escaped(user) + "\n");
        previousMinerdir = System.getProperty("minerdir");
        System.setProperty("minerdir", root.toString());
    }

    Path environment() {
        return root.resolve("environment.properties");
    }

    void writeEnvironment(String text) {
        try {
            Files.write(environment(), text.getBytes(StandardCharsets.ISO_8859_1));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String escaped(Path p) {
        String s = p.toString();
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c > 0x7e) {
                out.append(String.format("\\u%04X", (int) c));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    // 저장소 샘플(xm.samples.dir)을 DIR0에 복사합니다.
    Path copySample(String name) {
        String dir = System.getProperty("xm.samples.dir");
        if (dir == null || dir.isEmpty()) {
            throw new IllegalStateException("system property xm.samples.dir is not set (tasks.test)");
        }
        try {
            return Files.copy(Paths.get(dir).resolve(name), files.resolve(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    Path project(String name) {
        return user.resolve(name);
    }

    static List<Path> tree(Path dir) {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void close() {
        if (previousMinerdir == null) {
            System.clearProperty("minerdir");
        } else {
            System.setProperty("minerdir", previousMinerdir);
        }
    }
}
