package xmminer.xmserver.xmgraph.arcfile;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;

// arc 하나의 메타와 일반 컬럼(COLUMN_LIST)입니다. 레거시 NEW_* 컬럼은 보지 않습니다.
public record ArcTable(Map<String, String> meta, String[] columns, String[] types) {

    public boolean sameColumns(ArcTable other) {
        return Arrays.equals(columns, other.columns) && Arrays.equals(types, other.types);
    }

    public static ArcTable of(Map<String, String> meta) throws IOException {
        String[] columns = ArcFiles.split(meta.get("COLUMN_LIST"));
        if (columns.length == 0) {
            throw new IOException("COLUMN_LIST");
        }
        String[] types = new String[columns.length];
        for (int i = 0; i < columns.length; i++) {
            String[] property = ArcFiles.split(meta.get(columns[i]));
            types[i] = property.length == 0 ? "" : property[0];
        }
        return new ArcTable(meta, columns, types);
    }
}
