package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio;

import java.util.ArrayList;
import java.util.List;

// CSV 한 줄의 분리와 감싸기 규칙(SPEC-20261230-file-extractor-fixes REQ-1~REQ-4). 아직 따옴표를 처리하지 않습니다.
public final class CsvLine {

    private CsvLine() {
    }

    public static String[] split(String line, String delimiter) {
        if (delimiter.isEmpty()) {
            throw new IllegalArgumentException("Column delimiter is empty.");
        }
        List<String> fields = new ArrayList<>();
        int start = 0;
        int found;
        while ((found = line.indexOf(delimiter, start)) >= 0) {
            fields.add(line.substring(start, found));
            start = found + delimiter.length();
        }
        fields.add(line.substring(start));
        return fields.toArray(new String[0]);
    }

    public static String unquote(String field) {
        return field;
    }

    public static String quote(String field, String delimiter) {
        return field;
    }
}
