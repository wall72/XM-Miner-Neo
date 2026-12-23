package xmminer.xmserver.rest;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

import org.apache.catalina.Host;
import org.apache.catalina.Lifecycle;
import org.apache.catalina.Valve;
import org.apache.catalina.connector.Connector;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.core.StandardHost;
import org.apache.catalina.valves.ErrorReportValve;
import org.apache.coyote.ActionCode;
import org.apache.coyote.Adapter;
import org.apache.coyote.ProtocolHandler;
import org.apache.tomcat.util.net.SocketEvent;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.core.Ordered;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;
import xmminer.xmapi.ApiHeaders;

// LocalAccessFilter에 닿지 않던 Tomcat 경로를 막습니다(SPEC-20261223-rest-foundation 개정 3판, REQ-5, REQ-10).
// - TRACE: Tomcat이 서블릿 전에 405로 끝내던 것을 필터까지 보내 토큰 검사와 ErrorResponse를 거치게 합니다.
// - 요청 대상 *(OPTIONS * 등): Tomcat이 필터 없이 200·400으로 답하므로 coyote 어댑터 앞에서 Host·토큰을 검사하고
//   ErrorResponse로 끝냅니다.
// - Tomcat 수준 오류(잘못된 요청 줄·헤더·URI, sendError): HTML 오류 페이지 대신 요청 값과 서버 정보가 없는
//   고정 ErrorResponse JSON을 씁니다.
@Component
public class TomcatHardening implements WebServerFactoryCustomizer<TomcatServletWebServerFactory>, Ordered {

    private final LaunchToken token;
    private final JsonMapper json;

    public TomcatHardening(LaunchToken token, JsonMapper json) {
        this.token = token;
        this.json = json;
    }

    // Boot의 Tomcat 설정(오류 보고 밸브 포함) 뒤에 돌아야 그 밸브를 바꿀 수 있습니다.
    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void customize(TomcatServletWebServerFactory factory) {
        factory.addConnectorCustomizers(connector -> {
            connector.setAllowTrace(true);
            // 어댑터는 커넥터 초기화 때 만들어지므로 그 뒤에 감쌉니다.
            connector.addLifecycleListener(event -> {
                if (Lifecycle.AFTER_INIT_EVENT.equals(event.getType())) {
                    ProtocolHandler handler = connector.getProtocolHandler();
                    handler.setAdapter(new AsteriskGuard(handler.getAdapter(), connector));
                }
            });
        });
        factory.addContextCustomizers(context -> {
            Host host = (Host) context.getParent();
            for (Valve valve : host.getPipeline().getValves()) {
                if (valve instanceof ErrorReportValve) {
                    host.getPipeline().removeValve(valve);
                }
            }
            host.getPipeline().addValve(new JsonErrorReportValve());
            // 같은 클래스 이름의 밸브가 있으면 Tomcat이 기본 ErrorReportValve를 더하지 않습니다.
            ((StandardHost) host).setErrorReportValveClass(JsonErrorReportValve.class.getName());
        });
    }

    private byte[] bodyOf(ApiError error) {
        return json.writeValueAsBytes(error.body);
    }

    // 요청 대상이 *인 요청은 Host(403)·토큰(401)을 검사하고, 통과해도 400으로 끝냅니다. 그 밖은 그대로 넘깁니다.
    private final class AsteriskGuard implements Adapter {

        private final Adapter delegate;
        private final Connector connector;

        AsteriskGuard(Adapter delegate, Connector connector) {
            this.delegate = delegate;
            this.connector = connector;
        }

        @Override
        public void service(org.apache.coyote.Request req, org.apache.coyote.Response res) throws Exception {
            if (!"*".equals(req.requestURI().toString())) {
                delegate.service(req, res);
                return;
            }
            ApiError denied = LocalAccessFilter.accessError(token, req.getHeader("Host"), connector.getLocalPort(),
                    req.getHeader(ApiHeaders.TOKEN));
            ApiError error = denied != null ? denied : ApiError.BAD_REQUEST;
            byte[] body = bodyOf(error);
            res.setStatus(error.status);
            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
            res.setContentLength(body.length);
            res.setHeader("Connection", "close");
            res.doWrite(ByteBuffer.wrap(body));
        }

        @Override
        public boolean prepare(org.apache.coyote.Request req, org.apache.coyote.Response res) throws Exception {
            return delegate.prepare(req, res);
        }

        @Override
        public boolean asyncDispatch(org.apache.coyote.Request req, org.apache.coyote.Response res,
                SocketEvent status) throws Exception {
            return delegate.asyncDispatch(req, res, status);
        }

        @Override
        public void log(org.apache.coyote.Request req, org.apache.coyote.Response res, long time) {
            delegate.log(req, res, time);
        }

        @Override
        public void checkRecycled(org.apache.coyote.Request req, org.apache.coyote.Response res) {
            delegate.checkRecycled(req, res);
        }

        @Override
        public String getDomain() {
            return delegate.getDomain();
        }
    }

    // ErrorReportValve.report와 같은 조건에서 HTML 대신 고정 ErrorResponse JSON을 씁니다.
    // 예외·요청 값·서버 정보는 싣지 않습니다.
    public static final class JsonErrorReportValve extends ErrorReportValve {

        private static final JsonMapper JSON = JsonMapper.builder().build();

        @Override
        protected void report(Request request, Response response, Throwable throwable) {
            int status = response.getStatus();
            if (status < 400 || response.getContentWritten() > 0 || !response.setErrorReported()) {
                return;
            }
            AtomicBoolean ioAllowed = new AtomicBoolean(false);
            response.getCoyoteResponse().action(ActionCode.IS_IO_ALLOWED, ioAllowed);
            if (!ioAllowed.get()) {
                return;
            }
            try {
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                PrintWriter writer = response.getReporter();
                if (writer != null) {
                    writer.write(JSON.writeValueAsString(ApiError.forStatus(status).body));
                    response.finishResponse();
                }
            } catch (IOException | IllegalStateException e) {
                // 응답을 쓸 수 없으면 연결이 끊긴 것입니다. 남길 것이 없습니다.
            }
        }
    }
}
