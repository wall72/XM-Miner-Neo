package xmminer.xmserver.rest;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Path;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.CsvLine;
import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.SourceCharset;

// parse 전에 레거시 parcing이 읽을 줄을 같은 규칙으로 미리 읽어 열 수와 칸 수를 묶습니다
// (SPEC-20261224-rest-file-xnode D-10, 보안 리뷰 2). parcing의 열 수는 요청이 아니라 파일 줄에서 세므로
// (CXMDataFileReader) 요청 값만 묶어서는 열 수가 묶이지 않습니다.
// 레거시와 같게:
// - 원본은 SourceCharset.open으로 엽니다(UTF-8 또는 CP949, 첫 BOM 건너뜀). 줄 끝은 BufferedReader.readLine처럼 \n, \r, \r\n.
// - 머리 줄이 있으면 원본의 그 줄을, 없으면(-1) 건너뛸 줄 다음 줄(포인터 + 1)을 셉니다. 그 줄이 없으면 첫 줄을 셉니다.
// - 열 수는 CsvLine.split이 나눈 필드 수입니다(CXMDataFileReader.calculateColumnCount).
// - 머리 줄이 있으면 (머리 줄 + 1) × 열 수를 칸 예산에 맞춥니다.
// 읽는 모든 줄은 FilePathPolicy.MAX_LINE_CHARS까지만 메모리에 둡니다. 레거시가 아무것도 할당하지 않고 끝나는 경우
// (빈·null 구분자, 읽기 실패, 빈 파일)는 막지 않고 레거시에 맡깁니다. 거절은 400 BAD_REQUEST입니다.
// @cc:careful 이 검사와 레거시 읽기 사이에 파일이 바뀌는 경우(TOCTOU)는 막지 않습니다(FilePathPolicy와 같음).
final class ParsePrecount {

    private ParsePrecount() {
    }

    static void check(Path source, String delimiter, int nameLine, int ignoreLine) {
        if (delimiter == null || delimiter.isEmpty()) {
            return;
        }
        int target = nameLine >= 0 ? nameLine : Math.max(ignoreLine + 1, 0);
        int columns;
        try (BufferedReader in = SourceCharset.open(source.toString())) {
            String first = readLine(in);
            if (first == null) {
                return;
            }
            String line = first;
            for (int i = 0; i < target && line != null; i++) {
                line = readLine(in);
            }
            columns = columnCount(line != null ? line : first, delimiter);
        } catch (IOException e) {
            // 읽기 실패는 레거시에 맡깁니다.
            return;
        }
        if (columns > FilePathPolicy.MAX_COUNT) {
            throw reject();
        }
        if (nameLine >= 0) {
            FilePathPolicy.checkCells(nameLine + 1L, columns);
        }
    }

    // 헤더 파일의 NUMBER_OF_COLUMNS를 MAX_COUNT로 묶습니다. 레거시 readColumnInfo가 new ColumnInfoType[수]로
    // 선할당하기 때문입니다(SPEC-20261230-file-extractor-fixes Plan 6). 키와 문자 집합은 CXMMetaDataReader처럼 읽고, 읽기
    // 실패나 수가 아닌 값은 레거시에 맡깁니다. 줄 길이 상한은 check와 같습니다.
    static void checkHeader(Path header) {
        try (BufferedReader in = new BufferedReader(new FileReader(header.toFile()))) {
            String line;
            while ((line = readLine(in)) != null) {
                int a = line.indexOf('[');
                int b = line.indexOf(']');
                // 레거시는 [가 없으면(a = -1) 줄 처음부터 ] 앞까지를 키로 읽습니다.
                if (b < a + 1 || !line.substring(a + 1, b).equals("NUMBER_OF_COLUMNS")) {
                    continue;
                }
                try {
                    if (Integer.parseInt(line.substring(b + 1)) > FilePathPolicy.MAX_COUNT) {
                        throw reject();
                    }
                } catch (NumberFormatException e) {
                    // 레거시가 헤더 오류로 끝냅니다.
                }
            }
        } catch (IOException e) {
            // 레거시가 헤더 오류로 끝냅니다.
        }
    }

    // CXMDataFileReader.calculateColumnCount와 같은 규칙입니다.
    static int columnCount(String line, String delimiter) {
        return CsvLine.split(line, delimiter).length;
    }

    // BufferedReader.readLine과 같은 줄 끝 규칙으로 한 줄을 읽되 MAX_LINE_CHARS를 넘으면 거절합니다. 파일 끝이면 null입니다.
    static String readLine(BufferedReader in) throws IOException {
        StringBuilder line = new StringBuilder();
        int c = in.read();
        if (c < 0) {
            return null;
        }
        while (c >= 0 && c != '\n' && c != '\r') {
            if (line.length() >= FilePathPolicy.MAX_LINE_CHARS) {
                throw reject();
            }
            line.append((char) c);
            c = in.read();
        }
        if (c == '\r') {
            in.mark(1);
            if (in.read() != '\n') {
                in.reset();
            }
        }
        return line.toString();
    }

    private static ResponseStatusException reject() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST);
    }
}
