package xmminer.xmserver.rest;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import xmminer.xmapi.ApiHeaders;
import xmminer.xmapi.ErrorResponse;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

// 루프백 소켓으로 보내는 원시 HTTP/1.1 요청(SPEC-20261223-rest-foundation AC-3, AC-4, AC-5, AC-7).
// java.net.http는 Host 헤더를 바꿀 수 없어서 Host·chunked·본문 없는 Content-Length 요청은 소켓으로 보냅니다.
final class RawHttp {

    // 테스트 전용 센티널 토큰(실제 토큰이 아님). 32바이트 이상을 Base64url로 씁니다.
    static final String TOKEN = sentinel("XM_SENTINEL_TOKEN_A_0123456789abcdef");
    static final String WRONG_TOKEN = sentinel("XM_SENTINEL_TOKEN_B_0123456789abcdef");

    // 서버가 응답하지 않을 때 테스트가 멈추지 않도록 읽기를 끊는 시간입니다. 끊기면 status -1입니다.
    private static final int READ_TIMEOUT_MILLIS = 5000;

    private static final JsonMapper JSON = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    record Response(int status, Map<String, String> headers, String body) {
        String header(String name) {
            return headers.get(name.toLowerCase(Locale.ROOT));
        }

        ErrorResponse error() {
            return JSON.readValue(body, ErrorResponse.class);
        }
    }

    @FunctionalInterface
    interface BodyWriter {
        void write(OutputStream out) throws IOException;
    }

    private RawHttp() {
    }

    static String sentinel(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.US_ASCII));
    }

    static int port(String baseUrl) {
        return Integer.parseInt(baseUrl.substring(baseUrl.lastIndexOf(':') + 1));
    }

    static String host(int port) {
        return "127.0.0.1:" + port;
    }

    // 요청 머리(요청 줄과 헤더, 빈 줄 전까지)를 만듭니다. null 값의 헤더는 넣지 않습니다.
    static String head(String method, String path, String host, String token, String... extraHeaders) {
        StringBuilder b = new StringBuilder();
        b.append(method).append(' ').append(path).append(" HTTP/1.1\r\n");
        if (host != null) {
            b.append("Host: ").append(host).append("\r\n");
        }
        if (token != null) {
            b.append(ApiHeaders.TOKEN).append(": ").append(token).append("\r\n");
        }
        for (String h : extraHeaders) {
            b.append(h).append("\r\n");
        }
        b.append("Connection: close\r\n\r\n");
        return b.toString();
    }

    static Response get(int port, String path) throws IOException {
        return exchange(port, head("GET", path, host(port), TOKEN), null);
    }

    static Response postJson(int port, String path, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        return exchange(port, head("POST", path, host(port), TOKEN,
                "Content-Type: application/json", "Content-Length: " + body.length), out -> out.write(body));
    }

    static Response delete(int port, String path) throws IOException {
        return exchange(port, head("DELETE", path, host(port), TOKEN), null);
    }

    // 본문은 다른 스레드에서 씁니다. 서버가 본문을 다 읽기 전에 응답해도 읽기가 막히지 않습니다.
    static Response exchange(int port, String head, BodyWriter body) throws IOException {
        try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
            s.setSoTimeout(READ_TIMEOUT_MILLIS);
            OutputStream out = s.getOutputStream();
            out.write(head.getBytes(StandardCharsets.US_ASCII));
            out.flush();
            Thread writer = null;
            if (body != null) {
                writer = Thread.ofPlatform().daemon().start(() -> {
                    try {
                        body.write(out);
                        out.flush();
                    } catch (IOException ignored) {
                        // 서버가 먼저 응답하고 연결을 닫으면 쓰기가 실패할 수 있습니다.
                    }
                });
            }
            try {
                return read(s.getInputStream());
            } catch (SocketTimeoutException e) {
                return new Response(-1, Map.of(), "");
            } finally {
                if (writer != null) {
                    writer.interrupt();
                }
            }
        }
    }

    // 고정 크기 chunk로 n바이트 본문을 chunked 인코딩으로 씁니다.
    static BodyWriter chunked(byte[] data) {
        return out -> {
            int chunk = 64 * 1024;
            for (int off = 0; off < data.length; off += chunk) {
                int len = Math.min(chunk, data.length - off);
                out.write((Integer.toHexString(len) + "\r\n").getBytes(StandardCharsets.US_ASCII));
                out.write(data, off, len);
                out.write("\r\n".getBytes(StandardCharsets.US_ASCII));
            }
            out.write("0\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
        };
    }

    private static Response read(InputStream in) throws IOException {
        String statusLine = line(in);
        if (statusLine == null) {
            return new Response(-1, Map.of(), "");
        }
        int status = Integer.parseInt(statusLine.split(" ")[1]);
        Map<String, String> headers = new LinkedHashMap<>();
        for (String l = line(in); l != null && !l.isEmpty(); l = line(in)) {
            int c = l.indexOf(':');
            headers.put(l.substring(0, c).trim().toLowerCase(Locale.ROOT), l.substring(c + 1).trim());
        }
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        String length = headers.get("content-length");
        if (length != null) {
            body.write(in.readNBytes(Integer.parseInt(length)));
        } else if ("chunked".equalsIgnoreCase(headers.get("transfer-encoding"))) {
            for (int n = Integer.parseInt(line(in).split(";")[0].trim(), 16); n > 0;
                    n = Integer.parseInt(line(in).split(";")[0].trim(), 16)) {
                body.write(in.readNBytes(n));
                line(in);
            }
        } else {
            body.write(in.readAllBytes());
        }
        return new Response(status, headers, body.toString(StandardCharsets.UTF_8));
    }

    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                break;
            }
            if (c != '\r') {
                b.write(c);
            }
        }
        if (c == -1 && b.size() == 0) {
            return null;
        }
        return b.toString(StandardCharsets.ISO_8859_1);
    }
}
