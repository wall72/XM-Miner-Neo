package xmminer.xmserver.rest;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio.SourceCharset;

// parse 전에 레거시 parcing이 읽을 줄을 같은 규칙으로 미리 읽어 열 수와 칸 수를 묶습니다
// (SPEC-20261224-rest-file-xnode D-10, 보안 리뷰 2). parcing의 열 수는 요청이 아니라 파일 줄에서 세므로
// (CXMDataFileReader.calNumberOfColumns) 요청 값만 묶어서는 readRows(머리 줄 + 1)의 new String[행][열]이 묶이지 않습니다.
// 레거시와 같게:
// - 원본은 SourceCharset.open으로 엽니다(UTF-8 또는 CP949, 첫 BOM 건너뜀). 줄 끝은 BufferedReader.readLine처럼 \n, \r, \r\n.
// - 머리 줄이 없으면(-1) 건너뛸 줄 포인터가 0 이상일 때 그만큼(포인터 + 1줄) 건너뛴 다음 줄을, 머리 줄이 있으면 첫 줄을 셉니다.
// - 열 수는 구분자(여러 글자 가능)를 앞에서부터 겹치지 않게 찾은 수 + 1입니다(CXMDataFileReader.calculateColumnCount).
// - 머리 줄이 있으면 readRows처럼 첫 줄부터 열 수가 같은 줄을 (머리 줄 + 1)개 찾을 때까지(한 줄 더 읽음) 읽습니다.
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
        int columns;
        try (BufferedReader in = SourceCharset.open(source.toString())) {
            if (nameLine == -1 && ignoreLine >= 0) {
                for (int i = 0; i <= ignoreLine; i++) {
                    readLine(in);
                }
            }
            String first = readLine(in);
            if (first == null) {
                return;
            }
            columns = columnCount(first, delimiter);
        } catch (IOException e) {
            return;
        }
        if (columns > FilePathPolicy.MAX_COUNT) {
            throw reject();
        }
        if (nameLine == -1) {
            return;
        }
        long rows = nameLine + 1L;
        FilePathPolicy.checkCells(rows, columns);
        try (BufferedReader in = SourceCharset.open(source.toString())) {
            long found = 0;
            String line;
            while ((line = readLine(in)) != null && found < rows) {
                if (columnCount(line, delimiter) == columns) {
                    found++;
                }
            }
        } catch (IOException e) {
            // 레거시 getRows처럼 읽기 실패는 레거시에 맡깁니다.
        }
    }

    // CXMDataFileReader.calculateColumnCount와 같은 규칙입니다.
    static int columnCount(String line, String delimiter) {
        int count = 1;
        int found = line.indexOf(delimiter);
        while (found >= 0) {
            count++;
            found = line.indexOf(delimiter, found + delimiter.length());
        }
        return count;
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
