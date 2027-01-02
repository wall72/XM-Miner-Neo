package xmminer.xmserver.xmgraph.arcfile;

import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// 입력 표를 행마다 컬럼별 바이트로 읽습니다(SPEC-20270102-column-compute REQ-4, REQ-6).
// CXMDataQuerier와 CXMTableReader는 읽기 오류를 출력만 하고 빈 값이나 앞 행의 값을 돌려주어 틀린 결과를 쓰게 되므로,
// 같은 파일 형식을 여기서 엄격히 읽습니다. 파일이 없거나 짧거나 행 수와 맞지 않으면 IOException입니다.
public final class ArcTableReader implements Closeable {

    private static final int OFFSET_BYTES = 5;
    private static final int LENGTH_BYTES = 2;

    private final List<RandomAccessFile> open = new ArrayList<>();
    private final RandomAccessFile numbers;
    private final RandomAccessFile offsets;
    private final RandomAccessFile lengths;
    private final RandomAccessFile data;
    private final int[] columns;
    private final int dataRows;
    private final int numberBytes;
    private final byte[] ends;
    private byte[] rowNumber;

    // dataColumns는 데이터 파일의 컬럼 수, columns는 그 가운데 읽을 컬럼(1부터), rows는 행 색인의 행 수입니다.
    // 데이터를 다시 추출한 뒤 그 앞의 색인을 그대로 쓰면 행 번호의 자릿수가 지금 데이터의 행 수와 다를 수 있습니다.
    // anyWidth는 이런 색인도 CXMDataQuerier처럼 파일 크기로 자릿수를 정해 읽습니다.
    ArcTableReader(Path project, String dataFile, String rowIndex, int rows, int dataColumns, int[] columns,
            boolean anyWidth) throws IOException {
        Path index = project.resolve("index");
        check(dataColumns >= 1);
        for (int column : columns) {
            check(column >= 1 && column <= dataColumns);
        }
        this.columns = columns;
        this.ends = new byte[LENGTH_BYTES * dataColumns];
        boolean ready = false;
        try {
            numbers = open(index, rowIndex, ".nidx");
            offsets = open(index, dataFile, ".ridx");
            lengths = open(index, dataFile, ".cidx");
            data = open(project.resolve("data"), dataFile, ".data");
            check(lengths.length() % ends.length == 0);
            dataRows = Math.toIntExact(lengths.length() / ends.length);
            // 파일 노드의 .ridx는 뒤에 쓰지 않는 칸이 더 있을 수 있습니다.
            check(offsets.length() >= (long) dataRows * OFFSET_BYTES);
            numberBytes = anyWidth && rows > 0 ? Math.toIntExact(numbers.length() / rows) : digits(dataRows);
            check(numberBytes >= 1 && numberBytes <= OFFSET_BYTES);
            check(numbers.length() == (long) rows * numberBytes);
            ready = true;
        } catch (ArithmeticException e) {
            throw new IOException("input");
        } finally {
            if (!ready) {
                close();
            }
        }
    }

    private RandomAccessFile open(Path folder, String name, String extension) throws IOException {
        RandomAccessFile f = new RandomAccessFile(source(folder, name, extension).toFile(), "r");
        open.add(f);
        return f;
    }

    // 메타의 값(DATA_FILE, ROW_INDEX)으로 여는 파일은 모두 여기서 찾습니다. 메타는 믿을 수 없는 입력이므로, 이름이 파일
    // 이름 하나이고 링크를 따라간 실제 파일이 그 폴더 바로 안에 있을 때만 실제 경로를 돌려줍니다. 규칙은
    // CXMColumnSelectMetaDataManager.rowIndexSource와 같고, 예외에는 값을 싣지 않습니다.
    static Path source(Path folder, String name, String extension) throws IOException {
        checkName(name);
        Path file = folder.resolve(name + extension);
        check(Files.isRegularFile(file));
        Path real = file.toRealPath();
        check(real.getParent().equals(folder.toRealPath()));
        return real;
    }

    static void checkName(String name) throws IOException {
        check(!name.isEmpty() && !name.equals(".") && !name.equals("..")
                && name.chars().noneMatch(c -> c == '/' || c == '\\' || c == ':' || Character.isISOControl(c)));
    }

    private static void check(boolean ok) throws IOException {
        if (!ok) {
            throw new IOException("input");
        }
    }

    // CXMTableSaver가 행 번호 하나에 쓰는 바이트 수입니다(128진수 자릿수).
    static int digits(int rows) {
        int count = 1;
        for (int rest = rows / 128; rest > 0; rest /= 128) {
            count++;
        }
        return count;
    }

    private static long number(byte[] digits, int start, int count) throws IOException {
        long value = 0;
        for (int i = start + count - 1; i >= start; i--) {
            check(digits[i] >= 0);
            value = value * 128 + digits[i];
        }
        return value;
    }

    private static byte[] read(RandomAccessFile file, long position, byte[] buffer) throws IOException {
        file.seek(position);
        file.readFully(buffer);
        return buffer;
    }

    // row는 1부터입니다.
    public byte[][] row(int row) throws IOException {
        rowNumber = read(numbers, (long) (row - 1) * numberBytes, new byte[numberBytes]);
        long number = number(rowNumber, 0, numberBytes);
        check(number >= 1 && number <= dataRows);
        long offset = number(read(offsets, (number - 1) * OFFSET_BYTES, new byte[OFFSET_BYTES]), 0, OFFSET_BYTES);
        read(lengths, (number - 1) * ends.length, ends);
        int size = 0;
        for (int column = 1; column <= ends.length / LENGTH_BYTES; column++) {
            check(end(column) >= size);
            size = end(column);
        }
        byte[] bytes = read(data, offset, new byte[size]);
        byte[][] cells = new byte[columns.length][];
        for (int i = 0; i < columns.length; i++) {
            cells[i] = java.util.Arrays.copyOfRange(bytes, end(columns[i] - 1), end(columns[i]));
        }
        return cells;
    }

    // row가 마지막으로 읽은 행의 번호를 행 색인에 적힌 그대로 돌려줍니다. 고른 행으로 새 색인을 만들 때 씁니다.
    public byte[] rowNumber() {
        return rowNumber;
    }

    // 행 안에서 이 컬럼이 끝나는 위치입니다.
    private int end(int column) throws IOException {
        return column == 0 ? 0 : (int) number(ends, (column - 1) * LENGTH_BYTES, LENGTH_BYTES);
    }

    @Override
    public void close() throws IOException {
        for (RandomAccessFile f : open) {
            f.close();
        }
    }
}
