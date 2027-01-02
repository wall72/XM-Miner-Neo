package xmminer.xmserver.xmgraph.arcfile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import xmminer.xmlib.xmtable.CXMTableSaver;

// 표 하나의 데이터·색인 파일 네 개를 씁니다. CXMTableSaver는 쓰기 오류를 출력만 하고 넘어가므로, 쓴 바이트 수와 행 수로
// 파일 크기를 확인합니다. ArcFiles.writeTable이 임시 이름으로 만듭니다.
public final class ArcTableWriter {

    // .cidx는 행 안의 위치를 128진수 두 자리로 적습니다.
    public static final int MAX_ROW_BYTES = 128 * 128 - 1;

    private final CXMTableSaver saver;
    private final List<Path> files;
    private final int columns;
    private long bytes;
    private int rows;

    ArcTableWriter(CXMTableSaver saver, List<Path> files, int columns) throws IOException {
        this.saver = saver;
        this.files = files;
        this.columns = columns;
        // 열지 못한 파일을 여기서 잡지 않으면 행마다 오류가 출력됩니다.
        checkSize();
    }

    // 셀의 바이트를 그대로 한 행으로 씁니다. 저장 형식의 한계를 넘으면 IOException입니다.
    public void row(byte[]... cells) throws IOException {
        int[] sizes = new int[cells.length];
        int total = 0;
        for (int i = 0; i < cells.length; i++) {
            sizes[i] = cells[i].length;
            total = Math.addExact(total, sizes[i]);
        }
        if (cells.length != columns || total > MAX_ROW_BYTES) {
            throw new IOException("row");
        }
        byte[] row = new byte[total];
        int at = 0;
        for (byte[] cell : cells) {
            System.arraycopy(cell, 0, row, at, cell.length);
            at += cell.length;
        }
        saver.createRowData(row, sizes);
        bytes += total;
        rows++;
    }

    // 행이 0개일 때 .nidx는 saver를 닫기 전이나 뒤나 비어 있습니다.
    void checkSize() throws IOException {
        if (Files.size(files.get(0)) != bytes || Files.size(files.get(1)) != (long) rows * 5
                || Files.size(files.get(2)) != (long) rows * 2 * columns
                || Files.size(files.get(3)) != (long) rows * ArcTableReader.digits(rows)) {
            throw new IOException("output");
        }
    }
}
