package xmminer.xmserver.testsupport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import xmminer.xmlib.xmtable.CXMMetaDataReader;
import xmminer.xmlib.xmtable.CXMTableQuerier;

/**
 * 노드 출력을 골든과 비교할 텍스트로 덤프합니다(SPEC-20261222-server-characterization REQ-5, D-3).
 *
 * <p>메타 파일 줄은 해시 순서로 저장되므로 정렬합니다. 원시 바이너리 파일은 {@code sha256 <이름> <hex>} 한 줄로 남깁니다.
 */
public final class TableDump {

    private final StringBuilder out = new StringBuilder();

    public TableDump section(String title) {
        out.append("## ").append(title).append('\n');
        return this;
    }

    public TableDump line(String text) {
        out.append(text).append('\n');
        return this;
    }

    /** 메타 파일의 줄을 정렬해 붙입니다. */
    public TableDump meta(Path metaFile) {
        section("meta " + metaFile.getFileName());
        for (String l : sorted(readLines(metaFile))) {
            line(l);
        }
        return this;
    }

    /** 표의 모든 행을 메타의 COLUMN_LIST 순서로 붙입니다. sortRows가 true면 행을 정렬합니다. */
    public TableDump rows(String project, String arc, boolean sortRows) {
        List<String> rows = readRows(project, arc);
        section("rows " + arc + " (" + rows.size() + ")");
        for (String r : sortRows ? sorted(rows) : rows) {
            line(r);
        }
        return this;
    }

    public TableDump sha256(Path file) {
        line("sha256 " + file.getFileName() + " " + sha256Hex(file));
        return this;
    }

    /** 텍스트 파일의 줄을 붙입니다. sortLines가 true면 정렬합니다. */
    public TableDump textFile(Path file, boolean sortLines) {
        List<String> lines = readLines(file);
        section("file " + file.getFileName() + " (" + lines.size() + ")");
        for (String l : sortLines ? sorted(lines) : lines) {
            line(l);
        }
        return this;
    }

    /**
     * 폴더 아래 모든 파일을 상대 경로 순서로 붙입니다. {@code .meta}는 정렬한 줄, {@code .txt}는 정렬한 줄,
     * 그 밖은 sha256 한 줄입니다. noHash에 든 파일 이름은 해시 순서로 쓰여 바이트가 고정되지 않으므로 크기만 남깁니다.
     * 텍스트 줄 속 임시 minerdir 경로(노드가 PROJECT_PATH 등에 다시 쓰는 값)는 {@code <minerdir>}로 바꿉니다.
     */
    public TableDump tree(Path base, java.util.Set<String> noHash) {
        String minerdir = System.getProperty("minerdir");
        List<Path> files;
        try (var s = Files.walk(base)) {
            files = s.filter(Files::isRegularFile).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        section("tree " + base.getFileName() + " (" + files.size() + ")");
        for (Path f : files) {
            String rel = base.relativize(f).toString().replace('\\', '/');
            String name = f.getFileName().toString();
            if (name.endsWith(".meta") || name.endsWith(".txt")) {
                List<String> lines = sorted(readLines(f));
                line("file " + rel + " (" + lines.size() + ")");
                for (String l : lines) {
                    line("  " + (minerdir == null || minerdir.isEmpty() ? l : l.replace(minerdir, "<minerdir>")));
                }
            } else if (noHash.contains(name)) {
                line("size " + rel + " " + size(f));
            } else {
                line("sha256 " + rel + " " + sha256Hex(f));
            }
        }
        return this;
    }

    private static long size(Path f) {
        try {
            return Files.size(f);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public String toString() {
        return out.toString();
    }

    public static List<String> readRows(String project, String arc) {
        CXMMetaDataReader reader = new CXMMetaDataReader();
        reader.setFileStatus(project, arc);
        String[] columns = reader.getProfiles("COLUMN_LIST");
        int n = Integer.parseInt(reader.getProfile("NUMBER_OF_ROWS"));
        reader.close();
        CXMTableQuerier q = new CXMTableQuerier();
        q.setFileStatus(project, arc, null, columns);
        List<String> rows = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            rows.add(String.join("|", q.getStringArrayInColArray(i)));
        }
        q.close();
        return rows;
    }

    public static List<String> sorted(List<String> lines) {
        List<String> copy = new ArrayList<>(lines);
        copy.sort(null);
        return copy;
    }

    public static List<String> readLines(Path file) {
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n");
            List<String> lines = new ArrayList<>(List.of(text.split("\n", -1)));
            if (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
                lines.remove(lines.size() - 1);
            }
            return lines;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String sha256Hex(Path file) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(Files.readAllBytes(file)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
