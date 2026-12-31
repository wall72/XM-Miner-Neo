package xmminer.xmserver;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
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

    // 한글 스레드에만 있습니다. 이 스레드에서 만든 한글 문구와 그 영문 짝을 담아, 콘솔 로그를 영문으로 찍습니다.
    private static final ThreadLocal<Map<String, String>> KOREAN = new ThreadLocal<>();

    private ServerText() {
    }

    /** "ko"면 한글, null을 포함한 그 밖의 값은 영문입니다. */
    public static void setLanguage(String language) {
        if ("ko".equals(language)) {
            KOREAN.set(new HashMap<>());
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
        Map<String, String> korean = KOREAN.get();
        if (korean == null) {
            return EN.getString(key);
        }
        String text = KO.getString(key);
        korean.put(text, EN.getString(key));
        return text;
    }

    /** get(key)의 문구를 {@link String#format} 양식으로 씁니다. */
    public static String format(String key, Object... args) {
        Map<String, String> korean = KOREAN.get();
        if (korean == null) {
            return String.format(Locale.ROOT, EN.getString(key), args);
        }
        String text = String.format(Locale.ROOT, KO.getString(key), args);
        korean.put(text, String.format(Locale.ROOT, EN.getString(key), args));
        return text;
    }

    /**
     * 콘솔 로그에 쓸 영문입니다(REQ-7). 이 스레드에서 get·format으로 만든 문구는 영문 짝을, 그 밖의 값은 그대로
     * 돌려줍니다.
     */
    // @cc:careful 화면 문구를 콘솔에도 찍는 곳은 이 값을 씁니다. 문구를 만든 스레드에서 불러야 합니다.
    public static String english(String text) {
        Map<String, String> korean = KOREAN.get();
        return korean == null ? text : korean.getOrDefault(text, text);
    }
}
