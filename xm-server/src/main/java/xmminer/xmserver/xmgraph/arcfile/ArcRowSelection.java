package xmminer.xmserver.xmgraph.arcfile;

import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

// 입력에서 고른 행의 번호로 출력 arc의 행 색인을 만듭니다. 데이터는 입력의 것을 그대로 가리키는 노드(샘플링, 분할)가
// 씁니다. 임시 파일에 쓰고 commit에서 출력 자리로 옮기므로, commit까지 가지 않은 실행은 이전 결과를 바꾸지 않습니다.
// 입력을 읽거나 출력을 쓰다 실패하면 IOException입니다.
public final class ArcRowSelection implements Closeable {

    private final RandomAccessFile numbers;
    private final int rows;
    private final int dataRows;
    private final int width;
    private final List<Path> targets;
    private final List<Path> temps;
    private final List<OutputStream> outputs = new ArrayList<>();
    private final int[] counts;

    ArcRowSelection(Path source, int rows, int dataRows, List<Path> temps, List<Path> targets) throws IOException {
        this.rows = rows;
        this.dataRows = dataRows;
        this.temps = temps;
        this.targets = targets;
        this.counts = new int[targets.size()];
        this.numbers = new RandomAccessFile(source.toFile(), "r");
        boolean ready = false;
        try {
            width = ArcTableReader.findWidth(numbers, rows, dataRows);
            // 임시 파일의 자리에 링크가 있으면 링크를 치우고 새 파일을 만듭니다.
            for (Path temp : temps) {
                Files.deleteIfExists(temp);
                outputs.add(new BufferedOutputStream(
                        Files.newOutputStream(temp, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)));
            }
            ready = true;
        } finally {
            if (!ready) {
                close();
            }
        }
    }

    // 입력의 row번째(1부터) 행을 output번째(0부터) 출력에 더합니다.
    public void add(int output, int row) throws IOException {
        ArcTableReader.check(row >= 1 && row <= rows);
        outputs.get(output).write(ArcTableReader.readNumber(numbers, row, width, dataRows));
        counts[output]++;
    }

    // 다 쓴 색인을 모두 제자리에 놓습니다. expected는 출력마다 메타에 적힌 행 수입니다. 하나라도 행 수가 다르거나
    // 놓지 못하면 이전 결과를 모두 되돌립니다.
    public void commit(int... expected) throws IOException {
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] != expected[i]) {
                throw new IOException("output");
            }
        }
        // 버퍼에 남은 번호는 여기서 씁니다. 모두 닫은 뒤에만 옮깁니다.
        for (OutputStream output : outputs) {
            output.close();
        }
        ArcFiles.replace(temps, targets, null, null);
    }

    @Override
    public void close() throws IOException {
        try {
            numbers.close();
        } finally {
            for (OutputStream output : outputs) {
                try {
                    output.close();
                } catch (IOException e) {
                    // commit이 성공했으면 이미 닫았고, 아니면 버릴 파일입니다.
                }
            }
            // 쓰기 시작한 임시 파일만 치웁니다.
            for (Path temp : temps.subList(0, outputs.size())) {
                temp.toFile().delete();
            }
        }
    }
}
