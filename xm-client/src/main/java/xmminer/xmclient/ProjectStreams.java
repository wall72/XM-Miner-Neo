package xmminer.xmclient;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 클라이언트가 파일에서 객체를 읽는 유일한 곳입니다. 스트림마다 {@link ObjectInputFilter}를 걸어, 이름으로 나열한
 * 클래스만 읽습니다(SPEC-20261225-open-project-guard REQ-1, REQ-3, REQ-7). JVM 전역 필터는 쓰지 않습니다.
 */
public final class ProjectStreams {
    private static final Logger logger = LoggerFactory.getLogger(ProjectStreams.class);

    static final long MAX_DEPTH = 100;
    static final long MAX_REFERENCES = 1_000_000;
    static final long MAX_ARRAY_LENGTH = 100_000;
    static final long MAX_BYTES = 64L * 1024 * 1024;

    /** 프로젝트 파일의 허용 목록 리소스입니다. 데이터와 옛 화면 클래스를 나눠 적습니다. */
    static final String[] PROJECT_LISTS = {"project-classes-data.txt", "project-classes-legacy-ui.txt"};

    // 임시 info 파일: info 타입과 그 배열, String[]만 읽습니다(REQ-7). String은 필터를 거치지 않습니다.
    private static final String INFO = "xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.";
    private static final Set<String> TEMP_INFO_CLASSES = Set.of(
            INFO + "XMXNodeFileInfo", "[L" + INFO + "XMXNodeFileInfo;",
            INFO + "FilePath", "[L" + INFO + "FilePath;",
            INFO + "ColumnInfoType", "[L" + INFO + "ColumnInfoType;",
            INFO + "EnumerationType", "[L" + INFO + "EnumerationType;",
            "[Ljava.lang.String;");

    private ProjectStreams() {
    }

    /** 프로젝트 파일을 읽는 스트림입니다. */
    static ObjectInputStream project(InputStream in) throws IOException {
        return open(in, projectFilter());
    }

    /** 편집 취소용 임시 info 파일을 읽는 스트림입니다. */
    public static ObjectInputStream tempInfo(InputStream in) throws IOException {
        return open(in, filter(TEMP_INFO_CLASSES));
    }

    static ObjectInputFilter projectFilter() {
        Set<String> names = new HashSet<>();
        for (String list : PROJECT_LISTS) {
            names.addAll(classNames(list));
        }
        return filter(names);
    }

    static Set<String> classNames(String resource) {
        try (InputStream in = ProjectStreams.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("missing class list: " + resource);
            }
            Set<String> names = new HashSet<>();
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String line; (line = reader.readLine()) != null;) {
                String name = line.strip();
                if (!name.isEmpty() && !name.startsWith("#")) {
                    names.add(name);
                }
            }
            return names;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ObjectInputStream open(InputStream in, ObjectInputFilter filter) throws IOException {
        ObjectInputStream objects = new ObjectInputStream(in);
        objects.setObjectInputFilter(filter);
        return objects;
    }

    private static ObjectInputFilter filter(Set<String> allowed) {
        return info -> {
            if (info.depth() > MAX_DEPTH || info.references() > MAX_REFERENCES
                    || info.arrayLength() > MAX_ARRAY_LENGTH || info.streamBytes() > MAX_BYTES) {
                logger.warn("Refused stream over a limit: depth={} references={} arrayLength={} bytes={}",
                        info.depth(), info.references(), info.arrayLength(), info.streamBytes());
                return ObjectInputFilter.Status.REJECTED;
            }
            Class<?> type = info.serialClass();
            if (type == null) {
                return ObjectInputFilter.Status.UNDECIDED;
            }
            if (isPrimitiveArray(type) || allowed.contains(type.getName())) {
                return ObjectInputFilter.Status.ALLOWED;
            }
            logger.warn("Refused class: {}", type.getName());
            return ObjectInputFilter.Status.REJECTED;
        };
    }

    private static boolean isPrimitiveArray(Class<?> type) {
        if (!type.isArray()) {
            return false;
        }
        Class<?> element = type;
        while (element.isArray()) {
            element = element.getComponentType();
        }
        return element.isPrimitive();
    }
}
