package xmminer.xmclient;

import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JComponent;
import javax.swing.UIManager;

/**
 * 화면 문구의 현재 언어입니다(SPEC-20261230-ui-language REQ-4, REQ-5, D-6). 0은 영문, 1은 한글이고, 정하기 전에는
 * 영문입니다.
 */
public final class XMText {

    private static ResourceBundle bundle = new XMText_En();

    private XMText() {
    }

    /**
     * 문구 언어와 Swing 기본 대화상자의 언어를 정합니다. 화면 객체를 만들기 전에 부릅니다.
     */
    // @cc:careful Locale.setDefault는 쓰지 않습니다. 데이터의 숫자·날짜 해석까지 바뀝니다.
    public static void setLanguage(int language) {
        bundle = language == 1 ? new XMText_Ko() : new XMText_En();
        // @cc:careful 영문은 Locale.ENGLISH가 아니라 ROOT입니다. JDK에는 영문 전용 묶음이 없어 ENGLISH로 찾으면
        // JVM 기본 언어(한글 OS면 ko)의 묶음으로 넘어갑니다. ROOT는 기본 영문 묶음을 바로 씁니다.
        Locale locale = language == 1 ? Locale.KOREAN : Locale.ROOT;
        JComponent.setDefaultLocale(locale);
        UIManager.getDefaults().setDefaultLocale(locale);
    }

    public static String get(String key) {
        return bundle.getString(key);
    }

    /** 서버에 보내는 지금 언어("ko" 또는 "en")입니다(SPEC-20261231-ui-language-server D-1). */
    public static String languageTag() {
        return bundle instanceof XMText_Ko ? "ko" : "en";
    }

    /** 어느 언어로든 데이터 노드의 기본 이름인지입니다. 저장된 선택 이름을 다른 언어에서 맞출 때 씁니다. */
    public static boolean isDefaultDataName(String name) {
        return new XMText_En().getString("node.data").equals(name)
                || new XMText_Ko().getString("node.data").equals(name);
    }

    /** get(key)의 문구를 {@link String#format} 양식으로 씁니다. */
    public static String format(String key, Object... args) {
        return String.format(get(key), args);
    }

    /** 노드 이름처럼 프로젝트 파일에서 온 글자가 든 안내를 한 줄로 만듭니다. 제어 문자와 줄 구분 문자는 공백이 됩니다. */
    // @cc:careful JOptionPane은 <html>로 시작하는 줄을 HTML로 그려 원격 이미지까지 읽습니다. 이름이 줄 맨 앞에 오지 못하게
    // 하는 것이므로, 문구도 이름이 아닌 고정 글자로 시작해야 합니다.
    public static String singleLine(String message) {
        return message.replaceAll("[\\p{IsControl}\\u2028\\u2029]+", " ");
    }
}
