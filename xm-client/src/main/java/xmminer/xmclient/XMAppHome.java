package xmminer.xmclient;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.List;

/**
 * 앱 홈(사용자 데이터 폴더)을 정하고 준비합니다(SPEC-20261222-client-resources-run REQ-3, REQ-4, D-1, D-6).
 *
 * <p>위치는 시스템 속성 {@code minerdir}, 없으면 사용자 홈 아래 {@code .xmminer}입니다. 그 아래
 * {@code xmminer/user}, {@code xmminer/xmlib/xmlibmeta}(번들 사본), {@code xmfiles},
 * {@code environment.properties} 중 없는 것만 만들고, 있는 파일은 덮어쓰지 않습니다.
 * 레거시 코드가 {@code System.getProperty("minerdir")}로 경로를 만들므로 {@link #prepare()}가 그 속성을 정합니다.
 */
public final class XMAppHome {

    public static final String PROPERTY = "minerdir";
    public static final String DEFAULT_DIR = ".xmminer";
    public static final String USER_DIR = "xmminer/user";
    public static final String LIBMETA_DIR = "xmminer/xmlib/xmlibmeta";
    public static final String LIBMETA_RESOURCE = "/xmminer/xmlib/xmlibmeta/";
    public static final List<String> LIBMETA_FILES = List.of("datatype.meta", "function.meta");
    public static final String FILES_DIR = "xmfiles";
    public static final String ENV_FILE = "environment.properties";

    private XMAppHome() {
    }

    /** minerdir가 비어 있지 않으면 그 경로, 아니면 userHome 아래 .xmminer를 절대 경로로 돌려줍니다. 아무것도 만들지 않습니다. */
    public static Path resolveHome(String minerdir, String userHome) {
        if (minerdir != null && !minerdir.isEmpty()) {
            return Paths.get(minerdir).toAbsolutePath();
        }
        return Paths.get(userHome, DEFAULT_DIR).toAbsolutePath();
    }

    /** 시스템 속성으로 앱 홈을 정해 준비하고, 그 경로를 {@code minerdir} 속성에 넣습니다. */
    public static Path prepare() {
        Path home = prepare(resolveHome(System.getProperty(PROPERTY), System.getProperty("user.home")));
        System.setProperty(PROPERTY, home.toString());
        return home;
    }

    /**
     * 주어진 앱 홈에 없는 폴더와 파일만 만듭니다.
     *
     * @throws IllegalStateException 만들거나 쓰지 못한 경로와 원인을 담습니다
     */
    public static Path prepare(Path given) {
        Path home = given.toAbsolutePath();
        directory(home);
        directory(home.resolve(USER_DIR));
        directory(home.resolve(FILES_DIR));
        Path libmeta = directory(home.resolve(LIBMETA_DIR));
        for (String name : LIBMETA_FILES) {
            copyIfMissing(LIBMETA_RESOURCE + name, libmeta.resolve(name));
        }
        writeIfMissing(home.resolve(ENV_FILE), environment(home));
        return home;
    }

    static String environment(Path home) {
        return "DIRECTORY_DELIMITER=/\n"
                + "NUMBER_OF_DIRECTORIES=2\n"
                + "DIR0=" + slashed(home.resolve(FILES_DIR)) + "\n"
                + "DIR1=" + slashed(home.resolve(USER_DIR)) + "\n";
    }

    // @cc:careful 레거시 판독기(xm-server XMBXNodeFile)는 Properties.load(InputStream), 곧 ISO-8859-1로 읽습니다.
    // ASCII 밖의 문자는 \\uXXXX로 적어야 한글 경로도 그대로 읽힙니다.
    // \는 Windows에서만 구분자라 /로 바꾸고, POSIX에서는 폴더 이름의 글자이므로 \\로 적어 그대로 읽히게 합니다
    // (SPEC-20261223-client-ui-english-dialogs REQ-10).
    private static String slashed(Path p) {
        String s = p.toString();
        if (File.separatorChar == '\\') {
            s = s.replace('\\', '/');
        }
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                out.append("\\\\");
            } else if (c < 0x20 || c > 0x7e) {
                out.append(String.format("\\u%04X", (int) c));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static Path directory(Path dir) {
        try {
            return Files.createDirectories(dir);
        } catch (IOException | RuntimeException e) {
            throw failure(dir, e);
        }
    }

    private static void copyIfMissing(String resource, Path target) {
        if (Files.exists(target)) {
            return;
        }
        try (InputStream in = XMAppHome.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new PrepareFailure("bundled resource not found: " + resource, null,
                        "appHome.missingResource", resource);
            }
            Files.copy(in, target);
        } catch (IOException e) {
            throw failure(target, e);
        }
    }

    private static void writeIfMissing(Path target, String text) {
        try {
            Files.write(target, text.getBytes(StandardCharsets.ISO_8859_1), StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE);
        } catch (FileAlreadyExistsException e) {
            return;
        } catch (IOException e) {
            throw failure(target, e);
        }
    }

    private static IllegalStateException failure(Path path, Exception cause) {
        return new PrepareFailure("cannot prepare app home at " + path + ": " + cause, cause,
                "appHome.failed", path, cause);
    }

    // getMessage는 콘솔용 영문이고 getLocalizedMessage는 창에 보이는 문구입니다(SPEC-20261230-ui-language REQ-4).
    private static final class PrepareFailure extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        private final String key;
        private final transient Object[] args;

        PrepareFailure(String message, Throwable cause, String key, Object... args) {
            super(message, cause);
            this.key = key;
            this.args = args;
        }

        @Override
        public String getLocalizedMessage() {
            return XMText.format(key, args);
        }
    }
}
