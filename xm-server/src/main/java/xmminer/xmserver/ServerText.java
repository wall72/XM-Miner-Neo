package xmminer.xmserver;

import java.util.Locale;
import java.util.ResourceBundle;

/**
 * 서버가 만드는 화면 문구의 언어입니다(SPEC-20261231-ui-language-server REQ-2~REQ-5, D-2). 언어는 스레드마다 두고,
 * 정하지 않은 스레드는 영문입니다. 요청 스레드는 LocalAccessFilter가, 실행 스레드는 HandleCalls가 정합니다.
 */
// @cc:careful 묶음은 직접 만듭니다. ResourceBundle.getBundle은 JVM 기본 언어에 기댑니다.
// static 필드에 get의 결과를 두면 언어가 고정됩니다.
public final class ServerText {

    private static final ResourceBundle EN = new ServerText_En();
    private static final ResourceBundle KO = new ServerText_Ko();

    private static final ThreadLocal<Boolean> KOREAN = new ThreadLocal<>();

    private ServerText() {
    }

    /** "ko"면 한글, null을 포함한 그 밖의 값은 영문입니다. */
    public static void setLanguage(String language) {
        if ("ko".equals(language)) {
            KOREAN.set(Boolean.TRUE);
        } else {
            KOREAN.remove();
        }
    }

    /** 이 스레드의 언어("ko" 또는 "en")입니다. */
    public static String language() {
        return KOREAN.get() == null ? "en" : "ko";
    }

    public static void clear() {
        KOREAN.remove();
    }

    public static String get(String key) {
        return (KOREAN.get() == null ? EN : KO).getString(key);
    }

    /** get(key)의 문구를 {@link String#format} 양식으로 씁니다. */
    public static String format(String key, Object... args) {
        return String.format(Locale.ROOT, get(key), args);
    }
}
