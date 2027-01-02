package xmminer.xmserver.xmgraph.arcfile;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.function.BooleanSupplier;

import xmminer.xmlib.xmtable.CXMTableSaver;

// 프로젝트 하나의 arc 파일(메타, 데이터, 색인)을 읽고 바꿉니다. Column Compute와 Episode Rule이 함께 씁니다
// (SPEC-20270102-episode-rule D-13). 안전 검사를 두 벌 두지 않으려는 것이므로 노드마다 복사하지 마세요.
// 메타는 다른 노드의 CXMMetaDataReader·CXMMetaDataSaver와 같은 형식과 문자 집합으로 읽고 쓰되, 임시 파일에 다 쓴 뒤
// 이름을 바꿉니다. 프로젝트·arc 이름은 호출자가 검사합니다. 예외에는 메타의 값을 싣지 않습니다.
public final class ArcFiles {

    // 노드가 저장하면서 쓰거나 지우는 키입니다. 이름이 같은 입력 컬럼이 있으면 그 컬럼의 속성을 잃으므로 열지 않습니다.
    private static final Set<String> REWRITTEN = Set.of("PREVIOUS_NODE", "NEXT_NODE", "DATA_FILE", "ROW_INDEX",
            "COLUMN_LIST", "COLUMN_INDEX", "NUMBER_OF_COLUMNS", "NEW_COLUMN_LIST", "NEW_COLUMN_INDEX",
            "NEW_DATA_FILE", "NEW_ROW_INDEX", "NUMBER_OF_NEW_COLUMNS");

    // 행을 씁니다. 중지했으면 false입니다.
    public interface Rows {
        boolean write(ArcTableWriter writer) throws IOException;
    }

    private final String project;
    private final Path folder;

    public ArcFiles(String project) {
        this.project = project;
        this.folder = Paths.get(System.getProperty("minerdir") + "/xmminer/user/", project);
    }

    // 열기, 저장, 실행이 모두 여기서 입력을 새로 읽고 검사합니다. 맞지 않으면 아무것도 쓰기 전에 IOException입니다.
    // 입력 메타에서 경로가 되는 값은 DATA_FILE과 ROW_INDEX뿐입니다. 파일 이름 하나가 아니면 설정 창도 열지 않습니다.
    // 파일이 제자리에 있는지는 열 때 ArcTableReader.source가 봅니다(실행 전에는 아직 없을 수 있습니다).
    // keys는 노드가 REWRITTEN 밖에 더 쓰는 키입니다.
    public ArcTable readInput(String input, String output, Set<String> keys) throws IOException {
        Map<String, String> meta = readMeta(input);
        for (String arc : new String[] {input, meta.getOrDefault("DATA_FILE", input),
            meta.getOrDefault("ROW_INDEX", input)}) {
            ArcTableReader.checkName(arc);
            if (overwrites(arc, input, output)) {
                throw new IOException("output");
            }
        }
        ArcTable table = ArcTable.of(meta);
        // 이름이 같은 컬럼의 속성과 키의 값은 메타의 한 줄을 다툽니다. 키가 컬럼을 덮었으면 컬럼 목록에서, 컬럼이
        // COLUMN_LIST나 COLUMN_INDEX를 덮었으면 둘의 길이에서 드러납니다.
        if (Arrays.stream(table.columns()).anyMatch(c -> REWRITTEN.contains(c) || keys.contains(c))
                || split(meta.get("COLUMN_INDEX")).length != table.columns().length) {
            throw new IOException("input");
        }
        return table;
    }

    // 컬럼 선택과 샘플링의 출력은 앞쪽 arc의 데이터 파일을 그대로 가리킵니다. 저장과 실행은 output의 파일을 지우거나
    // 바꾸므로, 입력이 읽는 arc가 output이면 원본 데이터를 잃습니다. 링크와 대소문자를 가리지 않는 파일 시스템 때문에
    // 이름뿐 아니라 같은 파일인지도 봅니다. 쓰는 도중의 임시 이름도 함께 봅니다.
    private boolean overwrites(String arc, String input, String output) throws IOException {
        for (String written : new String[] {output, tempName(output), tempName(input)}) {
            if (arc.equals(written)) {
                return true;
            }
            List<Path> target = files(written);
            List<Path> source = files(arc);
            for (int i = 0; i < target.size(); i++) {
                if (Files.exists(target.get(i)) && Files.exists(source.get(i))
                        && Files.isSameFile(target.get(i), source.get(i))) {
                    return true;
                }
            }
        }
        return false;
    }

    // readInput이 읽은 표의 행을 읽습니다. columns는 읽을 컬럼의 COLUMN_LIST 안 위치(0부터)입니다.
    public ArcTableReader openReader(ArcTable input, String arc, int rows, int... columns) throws IOException {
        String dataFile = input.meta().get("DATA_FILE");
        String[] index = split(input.meta().get("COLUMN_INDEX"));
        if (dataFile == null || index.length != input.columns().length) {
            throw new IOException("input");
        }
        return open(dataFile, input.meta().getOrDefault("ROW_INDEX", arc), rows,
                Arrays.stream(columns).map(c -> Integer.parseInt(index[c])).toArray(), false);
    }

    private ArcTableReader open(String dataFile, String rowIndex, int rows, int[] columns, boolean anyWidth)
            throws IOException {
        return new ArcTableReader(folder, dataFile, rowIndex, rows, dataColumns(dataFile), columns, anyWidth);
    }

    // 데이터 파일의 컬럼 수는 그 파일과 이름이 같은 메타에 있습니다(CXMTableReader와 같음).
    private int dataColumns(String dataFile) throws IOException {
        Path dataMeta = ArcTableReader.source(folder.resolve("meta"), dataFile, ".meta");
        return Integer.parseInt(readMeta(dataMeta).get("NUMBER_OF_COLUMNS"));
    }

    // CXMTableQuerier가 읽는 컬럼을 그 순서대로 읽습니다. COLUMN_LIST의 컬럼 다음에, 예전 판의 Column Compute가 다른
    // 파일에 둔 NEW_COLUMN_LIST의 컬럼이 옵니다. 둘 가운데 있는 것만 돌려주고, 닫는 일은 호출자가 합니다. 키는 출력에서
    // 그 컬럼의 행 색인 이름 앞에 붙는 말입니다.
    // @cc:careful 메타가 가리키는 파일은 open이 이름과 실제 경로를 검사해 엽니다. 색인을 호출자가 따로 열지 마세요.
    public Map<String, ArcTableReader> openQueryReaders(String arc, int rows) throws IOException {
        Map<String, String> meta = readMeta(arc);
        Map<String, ArcTableReader> readers = new LinkedHashMap<>();
        boolean ready = false;
        try {
            for (String prefix : new String[] {"", "NEW_"}) {
                List<String> columns = List.of(split(meta.get(prefix + "COLUMN_LIST")));
                String[] index = split(meta.get(prefix + "COLUMN_INDEX"));
                String dataFile = meta.get(prefix + "DATA_FILE");
                String rowIndex = meta.get(prefix + "ROW_INDEX");
                if (columns.isEmpty()) {
                    continue;
                }
                if (dataFile == null || rowIndex == null || index.length < columns.size()) {
                    throw new IOException("input");
                }
                // 이름이 같은 컬럼은 CXMDataQuerier처럼 첫 컬럼을 읽습니다.
                readers.put(prefix.isEmpty() ? "" : "new_", open(dataFile, rowIndex, rows,
                        columns.stream().mapToInt(c -> Integer.parseInt(index[columns.indexOf(c)])).toArray(), true));
            }
            ready = true;
            return readers;
        } finally {
            if (!ready) {
                for (ArcTableReader reader : readers.values()) {
                    reader.close();
                }
            }
        }
    }

    // input에서 고른 행으로 outputs의 행 색인을 만듭니다. rows는 input의 행 수입니다. 닫는 일은 호출자가 합니다.
    // 입력의 색인은 다른 노드가 읽는 것처럼 메타의 ROW_INDEX가 가리키는 파일입니다. 번호가 지금 데이터의 행인지 보려고
    // 데이터의 행 수도 읽습니다. 메타에 DATA_FILE이 없는 표는 그 수를 알 수 없어 행 수로 대신합니다.
    public ArcRowSelection selectRows(String input, int rows, String... outputs) throws IOException {
        Map<String, String> meta = readMeta(input);
        String rowIndex = meta.getOrDefault("ROW_INDEX", input);
        String dataFile = meta.get("DATA_FILE");
        Path index = folder.resolve("index");
        int dataRows = rows;
        if (dataFile != null) {
            dataRows = ArcTableReader.dataRows(Files.size(ArcTableReader.source(index, dataFile, ".cidx")),
                    dataColumns(dataFile));
        }
        // 출력을 입력으로 읽으면 실행할 때마다 원본 색인을 잃습니다.
        if (Arrays.asList(outputs).contains(rowIndex)) {
            throw new IOException("output");
        }
        return new ArcRowSelection(ArcTableReader.source(index, rowIndex, ".nidx"), rows, dataRows,
                Arrays.stream(outputs).map(arc -> files(tempName(arc)).get(3)).toList(),
                Arrays.stream(outputs).map(arc -> files(arc).get(3)).toList());
    }

    // 메타 하나를 새 내용으로 바꿉니다. 임시 파일에 다 쓴 뒤 옮기므로 실패하면 이전 메타가 그대로입니다.
    public void replaceMeta(String arc, Map<String, String> meta) throws IOException {
        Path temp = files(tempName(arc)).get(4);
        Path target = files(arc).get(4);
        try {
            writeMeta(temp, meta);
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            temp.toFile().delete();
        }
    }

    // 결과 파일이 모두 있는지입니다.
    public boolean hasTable(String arc) {
        return files(arc).stream().allMatch(Files::exists);
    }

    // 입력 메타의 NEXT_NODE를 node로 하고 출력 메타를 바꿉니다. 새 메타와 맞지 않는 옛 데이터 파일은 지워, 뒤의 노드가
    // 새 메타로 옛 데이터를 읽지 못하게 합니다(아직 실행하지 않은 상태). outputMeta가 null이면 설정이 그대로라는 뜻이고
    // 결과를 건드리지 않습니다. 실패하면 이전 결과와 두 메타가 그대로입니다.
    public void saveSettings(ArcTable table, String input, String output, String node, Map<String, String> outputMeta)
            throws IOException {
        boolean linked = node.equals(table.meta().get("NEXT_NODE"));
        Path next = files(tempName(output)).get(4);
        Path previous = files(tempName(input)).get(4);
        try {
            if (outputMeta != null) {
                writeMeta(next, outputMeta);
            }
            if (!linked) {
                Map<String, String> meta = new LinkedHashMap<>(table.meta());
                meta.put("NEXT_NODE", node);
                writeMeta(previous, meta);
            }
            // 데이터·색인 파일의 자리에는 놓을 것이 없어 치우기만 합니다.
            replace(outputMeta == null ? List.of() : Arrays.asList(null, null, null, null, next), files(output),
                    linked ? null : previous, files(input).get(4));
        } finally {
            next.toFile().delete();
            previous.toFile().delete();
        }
    }

    // 표를 임시 이름으로 다 쓰고 크기를 확인한 뒤 arc의 자리에 놓습니다. 중지했으면 false이고, 그때와 실패했을 때 이전
    // 결과는 그대로입니다.
    public boolean writeTable(String arc, CXMTableSaver saver, int columns, Rows rows, Map<String, String> meta,
            BooleanSupplier stopped) throws IOException {
        List<Path> temp = files(tempName(arc));
        try {
            for (Path file : temp) {
                Files.deleteIfExists(file);
            }
            saver.setFileStatus(project, tempName(arc));
            ArcTableWriter writer;
            try {
                writer = new ArcTableWriter(saver, temp, columns);
                if (!rows.write(writer)) {
                    return false;
                }
            } finally {
                saver.close();
            }
            writer.checkSize();
            writeMeta(temp.get(4), meta);
            if (stopped.getAsBoolean()) {
                return false;
            }
            replace(temp, files(arc), null, null);
            return true;
        } finally {
            for (Path file : temp) {
                file.toFile().delete();
            }
        }
    }

    // 이전 결과를 .bak으로 옮겨 두고 새 파일을 제자리에 놓습니다. 중간에 실패하면 이전 결과를 되돌립니다.
    // @cc:careful 여러 파일을 한 번에 바꿀 수는 없습니다. 바꾸는 도중 앱이 죽으면 섞일 수 있고, 다시 실행하면 복구됩니다.
    // temp의 null은 놓을 파일이 없다는 뜻입니다. last가 있으면 마지막에 lastTarget으로 옮깁니다. 이 파일은 한 번에
    // 바뀌므로 .bak으로 옮기지 않습니다(입력의 메타가 잠시라도 없어지지 않게 합니다).
    static void replace(List<Path> temp, List<Path> target, Path last, Path lastTarget) throws IOException {
        List<Path> kept = new ArrayList<>();
        List<Path> placed = new ArrayList<>();
        try {
            for (int i = 0; i < temp.size(); i++) {
                Path file = target.get(i);
                if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException("output");
                }
                if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
                    Files.move(file, backup(file), StandardCopyOption.ATOMIC_MOVE);
                    kept.add(file);
                }
                if (temp.get(i) != null) {
                    Files.move(temp.get(i), file, StandardCopyOption.ATOMIC_MOVE);
                    placed.add(file);
                }
            }
            if (last != null) {
                Files.move(last, lastTarget, StandardCopyOption.ATOMIC_MOVE);
            }
        } catch (IOException e) {
            for (Path file : placed) {
                file.toFile().delete();
            }
            for (Path file : kept) {
                try {
                    Files.move(backup(file), file, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException restore) {
                    e.addSuppressed(restore);
                }
            }
            throw e;
        }
        for (Path file : kept) {
            backup(file).toFile().delete();
        }
    }

    private static Path backup(Path file) {
        return file.resolveSibling(file.getFileName() + ".bak");
    }

    private static String tempName(String arc) {
        return arc + ".tmp";
    }

    // .data, .ridx, .cidx, .nidx, .meta 순서입니다.
    private List<Path> files(String arc) {
        Path index = folder.resolve("index");
        return List.of(folder.resolve("data").resolve(arc + ".data"), index.resolve(arc + ".ridx"),
                index.resolve(arc + ".cidx"), index.resolve(arc + ".nidx"),
                folder.resolve("meta").resolve(arc + ".meta"));
    }

    // 메타가 없으면 NoSuchFileException입니다.
    public Map<String, String> readMeta(String arc) throws IOException {
        return readMeta(files(arc).get(4));
    }

    private static Map<String, String> readMeta(Path file) throws IOException {
        Map<String, String> meta = new LinkedHashMap<>();
        String text = new String(Files.readAllBytes(file), Charset.defaultCharset());
        text.lines().forEach(line -> {
            int open = line.indexOf("[");
            int close = line.indexOf("]");
            if (open >= 0 && close > open) {
                meta.put(line.substring(open + 1, close), line.substring(close + 1));
            }
        });
        return meta;
    }

    private static void writeMeta(Path file, Map<String, String> meta) throws IOException {
        StringBuilder text = new StringBuilder();
        meta.forEach((key, value) -> text.append("[").append(key).append("]").append(value).append("\n"));
        Files.deleteIfExists(file);
        Files.write(file, text.toString().getBytes(Charset.defaultCharset()), StandardOpenOption.CREATE_NEW);
    }

    // 메타의 목록 값을 나눕니다. null이면 빈 배열입니다.
    public static String[] split(String value) {
        List<String> out = new ArrayList<>();
        StringTokenizer st = new StringTokenizer(value == null ? "" : value, "^");
        while (st.hasMoreTokens()) {
            out.add(st.nextToken());
        }
        return out.toArray(new String[0]);
    }

    // 1부터 count까지의 COLUMN_INDEX입니다.
    public static String columnIndex(int count) {
        StringBuilder index = new StringBuilder("1");
        for (int i = 2; i <= count; i++) {
            index.append('^').append(i);
        }
        return index.toString();
    }
}
