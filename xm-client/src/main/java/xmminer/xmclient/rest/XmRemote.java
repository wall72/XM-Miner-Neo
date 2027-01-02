package xmminer.xmclient.rest;

import java.awt.GraphicsEnvironment;
import java.time.Duration;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import javax.swing.JOptionPane;

import xmminer.xmapi.ErrorCodes;
import xmminer.xmapi.LocalServer;
import xmminer.xmclient.XMText;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// 앱 시작 때 내장 서버를 띄우고 세션 하나를 엽니다(SPEC-20261223-rest-table-vnode REQ-1, REQ-2, D-7, D-9).
// 토큰은 메모리로만 넘기고 출력하지 않습니다. 실패하면 토큰·예외 원문 없이 창에는 선택한 언어의 고정 메시지만 보입니다.
// 프록시는 connection()으로 클라이언트와 세션 ID를 얻습니다. JVM이 끝날 때 셧다운 훅이 서버를 멈춥니다.
public final class XmRemote {
    private static final Logger logger = LoggerFactory.getLogger(XmRemote.class);

    public static final String START_FAILED_MESSAGE = "XM-Miner could not start its local server.";

    // 호출별 요청 타임아웃(D-6): 긴 호출(GetAllRows, SaveAllRows, Initialize)과 나머지.
    public static final Duration LONG_CALL = Duration.ofMinutes(10);
    public static final Duration SHORT_CALL = Duration.ofSeconds(30);

    // 토큰 생성, 서버 시작(토큰 → 기본 URL), 서버 정지입니다. 테스트가 시작 실패를 넣을 때 바꿉니다.
    record Backend(Supplier<String> newToken, Function<String, String> start, Runnable stop) {

        static Backend embedded() {
            return embedded(XmRemote.class.getClassLoader());
        }

        // @cc:careful 구현 조회는 각 함수 안에서 합니다. 그래야 못 찾거나 못 만든 실패가 connect의 catch로 가서
        // 안내와 종료 코드 1이 됩니다(SPEC-20261225-rest-cutover REQ-4).
        static Backend embedded(ClassLoader loader) {
            Supplier<LocalServer> server = new Supplier<>() {
                private LocalServer found;

                @Override
                public LocalServer get() {
                    if (found == null) {
                        found = ServiceLoader.load(LocalServer.class, loader).findFirst()
                                .orElseThrow(() -> new IllegalStateException("no local server"));
                    }
                    return found;
                }
            };
            return new Backend(() -> server.get().newToken(), token -> server.get().start(token),
                    () -> server.get().stop());
        }
    }

    public record Connection(XmApiClient client, String sessionId) {
    }

    private static volatile Connection current;
    private static Runnable stopper;
    private static boolean hookAdded;

    private XmRemote() {
    }

    // 서버를 띄우고 세션을 연 뒤 openFrame을 부릅니다. 실패하면 프레임을 만들지 않고 종료 코드 1로 끝냅니다.
    public static void startThen(Runnable openFrame) {
        startThen(Backend.embedded(), System::exit, openFrame);
    }

    // 서버를 띄운 뒤 프레임 단계(언어 인자, 프레임 생성자)에서 예외가 나도 서버를 멈추고 같은 메시지로 끝냅니다(REQ-2).
    // 그러지 않으면 Tomcat의 데몬이 아닌 스레드가 남아 프로세스가 끝나지 않고 인증 리스너가 남습니다(감사 N1).
    static void startThen(Backend backend, IntConsumer exit, Runnable openFrame) {
        if (!connect(backend)) {
            failStart(exit);
            return;
        }
        try {
            openFrame.run();
        } catch (RuntimeException | Error e) {
            // 원인에는 인자나 설정 값이 실릴 수 있어 쓰지 않습니다(REQ-2).
            shutdown();
            failStart(exit);
        }
    }

    // 창에 보이는 문구입니다. 콘솔에는 START_FAILED_MESSAGE를 그대로 씁니다(SPEC-20261230-ui-language REQ-4).
    static String startFailedNotice() {
        return XMText.get("start.failed");
    }

    private static void failStart(IntConsumer exit) {
        logger.error(START_FAILED_MESSAGE);
        if (!GraphicsEnvironment.isHeadless()) {
            JOptionPane.showMessageDialog(null, startFailedNotice(), "XM-Miner", JOptionPane.ERROR_MESSAGE);
        }
        exit.accept(1);
    }

    private static synchronized boolean connect(Backend backend) {
        if (current != null) {
            return true;
        }
        String baseUrl = null;
        XmApiClient client = null;
        try {
            String token = backend.newToken().get();
            baseUrl = backend.start().apply(token);
            client = new XmApiClient(baseUrl, token);
            String sessionId = client.createSession().id();
            if (sessionId == null) {
                throw new IllegalStateException("no session id");
            }
            current = new Connection(client, sessionId);
            stopper = backend.stop();
            if (!hookAdded) {
                Runtime.getRuntime().addShutdownHook(new Thread(XmRemote::shutdown, "xm-server-stop"));
                hookAdded = true;
            }
            return true;
        } catch (RuntimeException | LinkageError | ServiceConfigurationError e) {
            // 원인에는 토큰이나 설정 값이 실릴 수 있어 쓰지 않습니다(REQ-2).
            if (client != null) {
                client.close();
            }
            if (baseUrl != null) {
                try {
                    backend.stop().run();
                } catch (RuntimeException ignored) {
                    // 시작 실패 보고가 먼저입니다.
                }
            }
            return false;
        }
    }

    public static Connection connection() {
        Connection c = current;
        if (c == null) {
            throw new XmApiException(0, ErrorCodes.UNAVAILABLE, "Server unavailable", XMText.get("api.unavailable"));
        }
        return c;
    }

    // 서버를 먼저 멈추고 그다음 클라이언트를 닫습니다(D-13, 감사 N3). 여러 번 불러도 됩니다(셧다운 훅과 테스트).
    // 서버 정지가 던져도 클라이언트는 닫습니다.
    public static synchronized void shutdown() {
        Connection c = current;
        Runnable stop = stopper;
        current = null;
        stopper = null;
        try {
            if (stop != null) {
                stop.run();
            }
        } finally {
            if (c != null) {
                c.client().close();
            }
        }
    }
}
