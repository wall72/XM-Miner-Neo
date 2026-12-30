package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio;

import java.util.ArrayList;
import java.util.List;

// CSV 한 줄의 분리와 감싸기 규칙(SPEC-20261230-file-extractor-fixes REQ-1~REQ-4). 파일 노드의 열 수·컬럼명·미리보기·
// 추출과 CSV 내보내기가 모두 이 규칙을 씁니다. 여러 줄에 걸친 따옴표 필드는 다루지 않습니다.
public final class CsvLine {

    private static final char QUOTE = '"';

    private CsvLine() {
    }

    // 필드 전체를 감싼 "만 벗깁니다. 그 안의 구분 문자에서는 자르지 않고 ""는 " 한 글자입니다. 짝이 맞지 않거나 필드
    // 일부만 감싸면 글자를 그대로 둡니다. 구분자에 "가 있으면 따옴표를 처리하지 않습니다.
    public static String[] split(String line, String delimiter) {
        if (delimiter.isEmpty()) {
            throw new IllegalArgumentException("Column delimiter is empty.");
        }
        boolean quoting = delimiter.indexOf(QUOTE) < 0;
        List<String> fields = new ArrayList<>();
        int start = 0;
        while (true) {
            int close = quoting ? closingQuote(line, start, delimiter) : -1;
            int end = close >= 0 ? close + 1 : line.indexOf(delimiter, start);
            if (end < 0) {
                end = line.length();
            }
            String field = line.substring(start, end);
            fields.add(close >= 0 ? unquote(field) : field);
            if (end == line.length()) {
                return fields.toArray(new String[0]);
            }
            start = end + delimiter.length();
        }
    }

    // start에서 여는 "의 짝이 필드 끝(줄 끝 또는 구분자 바로 앞)에 있으면 그 위치, 아니면 -1입니다.
    private static int closingQuote(String line, int start, String delimiter) {
        if (start >= line.length() || line.charAt(start) != QUOTE) {
            return -1;
        }
        for (int i = start + 1; i < line.length(); i++) {
            if (line.charAt(i) != QUOTE) {
                continue;
            }
            if (i + 1 < line.length() && line.charAt(i + 1) == QUOTE) {
                i++;
                continue;
            }
            return i + 1 == line.length() || line.startsWith(delimiter, i + 1) ? i : -1;
        }
        return -1;
    }

    // 필드 하나 전체를 감싼 "를 벗깁니다. 감싼 것이 아니면 그대로입니다.
    public static String unquote(String field) {
        if (field.isEmpty() || closingQuote(field, 0, "\n") != field.length() - 1) {
            return field;
        }
        return field.substring(1, field.length() - 1).replace("\"\"", "\"");
    }

    // 구분 문자, ", 개행이 든 값만 "로 감쌉니다.
    public static String quote(String field, String delimiter) {
        if (!field.contains(delimiter) && field.indexOf(QUOTE) < 0 && field.indexOf('\n') < 0
                && field.indexOf('\r') < 0) {
            return field;
        }
        return QUOTE + field.replace("\"", "\"\"") + QUOTE;
    }
}
