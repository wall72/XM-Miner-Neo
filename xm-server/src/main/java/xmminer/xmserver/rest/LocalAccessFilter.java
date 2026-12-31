package xmminer.xmserver.rest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiHeaders;
import xmminer.xmserver.ServerText;

// Spring MVC보다 먼저 도는 접근 검사(SPEC-20261223-rest-foundation REQ-5, REQ-6, D-5, D-9).
// 순서: Host(403) → 토큰(401) → TRACE(405) → Content-Length 한도(413) → Content-Type(415) → chunked 본문 한도(413).
// 거절하면 체인을 부르지 않으므로 컨트롤러와 역직렬화가 돌지 않습니다. 요청 값과 토큰은 기록하지 않습니다.
@Component
public class LocalAccessFilter extends OncePerRequestFilter implements Ordered {

    private final LaunchToken token;
    private final JsonMapper json;
    private final long maxBodyBytes;

    public LocalAccessFilter(LaunchToken token, JsonMapper json,
            @Value("${xm.server.max-body-bytes:8388608}") long maxBodyBytes) {
        this.token = token;
        this.json = json;
        this.maxBodyBytes = maxBodyBytes;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // 요청 스레드는 재사용되므로 요청마다 언어를 정하고, 예외로 끝나도 지웁니다
        // (SPEC-20261231-ui-language-server REQ-5). 헤더 값은 되돌려 쓰지도 기록하지도 않습니다(D-1).
        ServerText.setLanguage(request.getHeader(ApiHeaders.LANGUAGE));
        try {
            checkAndForward(request, response, chain);
        } finally {
            ServerText.clear();
        }
    }

    private void checkAndForward(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        ApiError denied = accessError(token, request.getHeader("Host"), request.getLocalPort(),
                request.getHeader(ApiHeaders.TOKEN));
        if (denied != null) {
            reject(response, denied);
            return;
        }
        if ("TRACE".equals(request.getMethod())) {
            // TomcatHardening이 TRACE를 이 필터까지 보냅니다. 서블릿의 doTrace는 요청 헤더(토큰)를 되돌려 보내므로
            // 여기서 끝냅니다(개정 3판, REQ-5).
            reject(response, ApiError.METHOD_NOT_ALLOWED);
            return;
        }
        long length = request.getContentLengthLong();
        boolean chunked = length < 0 && request.getHeader("Transfer-Encoding") != null;
        if (length > maxBodyBytes) {
            // 본문을 읽기 전에 거절합니다.
            reject(response, ApiError.PAYLOAD_TOO_LARGE);
            return;
        }
        if ((length > 0 || chunked) && !isJson(request.getContentType())) {
            reject(response, ApiError.UNSUPPORTED_MEDIA_TYPE);
            return;
        }
        HttpServletRequest forwarded = request;
        if (chunked) {
            // 길이를 모르는 본문은 한도+1바이트까지만 읽어 두고, 넘으면 역직렬화 전에 거절합니다.
            byte[] body = readAtMost(request.getInputStream(), maxBodyBytes);
            if (body == null) {
                reject(response, ApiError.PAYLOAD_TOO_LARGE);
                return;
            }
            forwarded = new BufferedBodyRequest(request, body);
        }
        chain.doFilter(forwarded, response);
    }

    // Host(403) → 토큰(401) 검사입니다. 통과하면 null입니다. TomcatHardening의 * 요청 처리도 이 검사를 씁니다.
    static ApiError accessError(LaunchToken token, String host, int localPort, String presentedToken) {
        if (!hostAllowed(host, localPort)) {
            return ApiError.FORBIDDEN_HOST;
        }
        if (!token.matches(presentedToken)) {
            return ApiError.UNAUTHORIZED;
        }
        return null;
    }

    // Host는 루프백 이름과 이 연결이 들어온 서버 포트만 받습니다(DNS 리바인딩 방지).
    private static boolean hostAllowed(String host, int localPort) {
        if (host == null) {
            return false;
        }
        String h = host.toLowerCase(Locale.ROOT);
        String port = ":" + localPort;
        return h.equals(XmServer.LOOPBACK + port) || h.equals("localhost" + port);
    }

    private static boolean isJson(String contentType) {
        if (contentType == null) {
            return false;
        }
        try {
            return MediaType.APPLICATION_JSON.equalsTypeAndSubtype(MediaType.parseMediaType(contentType));
        } catch (InvalidMediaTypeException e) {
            return false;
        }
    }

    // 한도를 넘으면 null입니다.
    private static byte[] readAtMost(InputStream in, long max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[64 * 1024];
        long total = 0;
        for (int n = in.read(buf); n != -1; n = in.read(buf)) {
            total += n;
            if (total > max) {
                return null;
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private void reject(HttpServletResponse response, ApiError error) throws IOException {
        response.setStatus(error.status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        if (error == ApiError.PAYLOAD_TOO_LARGE) {
            // 남은 본문을 받지 않고 연결을 닫습니다.
            response.setHeader("Connection", "close");
        }
        byte[] body = json.writeValueAsBytes(error.body);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
        response.flushBuffer();
    }

    // 미리 읽은 chunked 본문을 다시 내주는 요청입니다.
    private static final class BufferedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        BufferedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public int getContentLength() {
            return body.length;
        }

        @Override
        public long getContentLengthLong() {
            return body.length;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream in = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public int read() {
                    return in.read();
                }

                @Override
                public int read(byte[] b, int off, int len) {
                    return in.read(b, off, len);
                }

                @Override
                public boolean isFinished() {
                    return in.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException();
                }
            };
        }
    }
}
