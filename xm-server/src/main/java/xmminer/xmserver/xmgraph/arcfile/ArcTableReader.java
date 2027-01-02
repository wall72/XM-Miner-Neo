package xmminer.xmserver.xmgraph.arcfile;

import java.io.Closeable;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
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
    // anyWidth가 false이면 행 색인은 지금 데이터의 자릿수로 적은 번호 rows개여야 합니다. true이면 CXMDataQuerier로 읽던
    // 색인도 읽습니다. 체계적 표본추출과 분할이 rows개 뒤에 더 남긴 번호는 무시하고, 데이터를 다시 추출하기 전에 만든
    // 색인은 그때의 자릿수로 읽습니다(findWidth). 번호가 모자라면 어느 쪽이든 실패입니다.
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
            dataRows = dataRows(lengths.length(), dataColumns);
            // 파일 노드의 .ridx는 뒤에 쓰지 않는 칸이 더 있을 수 있습니다.
            check(offsets.length() >= (long) dataRows * OFFSET_BYTES);
            if (anyWidth) {
                numberBytes = rows == 0 ? digits(dataRows) : findWidth(numbers, rows, dataRows);
            } else {
                numberBytes = digits(dataRows);
                check(numbers.length() == (long) rows * numberBytes);
            }
            ready = true;
        } finally {
            if (!ready) {
                close();
            }
        }
    }

    // 데이터 파일의 행 수입니다. size는 .cidx의 크기입니다.
    static int dataRows(long size, int dataColumns) throws IOException {
        check(dataColumns >= 1 && size % (LENGTH_BYTES * dataColumns) == 0);
        long rows = size / (LENGTH_BYTES * dataColumns);
        check(rows <= Integer.MAX_VALUE);
        return (int) rows;
    }

    // 행 번호 하나의 바이트 수입니다. 색인에는 폭이 적혀 있지 않아 파일 크기와 내용으로 정합니다.
    // 1. CXMDataQuerier처럼 파일 크기를 행 수로 나눈 폭으로, 쓸 번호가 모두 지금 데이터의 행이면 그 폭입니다.
    // 2. 남은 번호가 행마다 번호 하나를 넘으면 1의 폭이 너무 큽니다. 지금 데이터의 자릿수를 먼저 보고, 맞지 않으면
    //    다시 추출하기 전의 폭을 찾습니다. 이때는 남은 번호까지 모두 맞고 겹치지 않아야 하며, 둘 이상이면 실패입니다.
    // @cc:careful 1을 2보다 먼저 봐야 예전에 맞게 읽던 색인의 결과가 바뀌지 않습니다.
    static int findWidth(RandomAccessFile numbers, int rows, int dataRows) throws IOException {
        check(rows >= 1);
        long bySize = numbers.length() / rows;
        if (bySize <= OFFSET_BYTES && fits(numbers, (int) bySize, rows, dataRows, false)) {
            return (int) bySize;
        }
        int now = digits(dataRows);
        if (fits(numbers, now, rows, dataRows, true)) {
            return now;
        }
        int found = 0;
        for (int width = 1; width <= OFFSET_BYTES; width++) {
            if (width != now && fits(numbers, width, rows, dataRows, true)) {
                check(found == 0);
                found = width;
            }
        }
        check(found != 0);
        return found;
    }

    // 파일이 폭 width의 번호 rows개 이상으로 나누어떨어지고, 앞의 rows개(all이면 겹치지 않는 번호 모두)가 데이터의
    // 행인지입니다.
    private static boolean fits(RandomAccessFile numbers, int width, int rows, int dataRows, boolean all)
            throws IOException {
        long length = numbers.length();
        if (width < 1 || length % width != 0 || length / width < rows) {
            return false;
        }
        BitSet seen = new BitSet();
        byte[] block = new byte[width * 8192];
        long left = all ? length : (long) rows * width;
        numbers.seek(0);
        while (left > 0) {
            int size = (int) Math.min(block.length, left);
            numbers.readFully(block, 0, size);
            left -= size;
            for (int start = 0; start < size; start += width) {
                long number = 0;
                for (int i = start + width - 1; i >= start; i--) {
                    if (block[i] < 0) {
                        return false;
                    }
                    number = number * 128 + block[i];
                }
                if (number < 1 || number > dataRows || all && seen.get((int) number)) {
                    return false;
                }
                if (all) {
                    seen.set((int) number);
                }
            }
        }
        return true;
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

    static void check(boolean ok) throws IOException {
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

    // 행 색인의 row번째(1부터) 번호를 적힌 그대로 읽습니다. 데이터의 행이 아니면 실패입니다.
    static byte[] readNumber(RandomAccessFile numbers, int row, int width, int dataRows) throws IOException {
        byte[] bytes = read(numbers, (long) (row - 1) * width, new byte[width]);
        long number = number(bytes, 0, width);
        check(number >= 1 && number <= dataRows);
        return bytes;
    }

    // row는 1부터입니다.
    public byte[][] row(int row) throws IOException {
        rowNumber = readNumber(numbers, row, numberBytes, dataRows);
        long number = number(rowNumber, 0, numberBytes);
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
