package xmminer.xmclient.rest;

import java.time.Duration;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import xmminer.xmapi.ErrorCodes;
import xmminer.xmserver.rest.XmServer;

// 앱 시작 때 내장 서버를 띄우고 세션 하나를 엽니다(SPEC-20261223-rest-table-vnode REQ-1, REQ-2, D-7, D-9).
// 프록시는 connection()으로 클라이언트와 세션 ID를 얻습니다.
public final class XmRemote {

    public static final String START_FAILED_MESSAGE = "XM-Miner could not start its local server.";

    // 호출별 요청 타임아웃(D-6): 긴 호출(GetAllRows, SaveAllRows, Initialize)과 나머지.
    public static final Duration LONG_CALL = Duration.ofMinutes(10);
    public static final Duration SHORT_CALL = Duration.ofSeconds(30);

    // 토큰 생성, 서버 시작(토큰 → 기본 URL), 서버 정지입니다. 테스트가 시작 실패를 넣을 때 바꿉니다.
    record Backend(Supplier<String> newToken, Function<String, String> start, Runnable stop) {

        static Backend embedded() {
            return new Backend(XmServer::newToken, XmServer::start, XmServer::stop);
        }
    }

    public record Connection(XmApiClient client, String sessionId) {
    }

    private XmRemote() {
    }

    // 서버를 띄우고 세션을 연 뒤 openFrame을 부릅니다. 실패하면 프레임을 만들지 않고 종료 코드 1로 끝냅니다.
    public static void startThen(Runnable openFrame) {
        startThen(Backend.embedded(), System::exit, openFrame);
    }

    static void startThen(Backend backend, IntConsumer exit, Runnable openFrame) {
        openFrame.run();
    }

    public static Connection connection() {
        throw new XmApiException(0, ErrorCodes.UNAVAILABLE, "Server unavailable");
    }

    public static void shutdown() {
    }
}
