package xmminer.xmclient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListResourceBundle;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

// SPEC-20261230-ui-language AC-2, AC-3 (REQ-4, REQ-5, REQ-6)
class XMTextTest {

    private Locale jvmLocale;

    @BeforeEach
    void koreanJvm() {
        jvmLocale = Locale.getDefault();
        Locale.setDefault(Locale.KOREA);
    }

    @AfterEach
    void restore() {
        Locale.setDefault(jvmLocale);
        XMText.setLanguage(0);
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    // 화면에 실제로 만들어지는 버튼 문구입니다.
    private static List<String> yesNoButtons() {
        List<String> texts = new ArrayList<>();
        collect(new JOptionPane("?", JOptionPane.QUESTION_MESSAGE, JOptionPane.YES_NO_OPTION), texts);
        return texts;
    }

    private static void collect(Component c, List<String> texts) {
        if (c instanceof JButton button) {
            texts.add(button.getText());
        }
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                collect(child, texts);
            }
        }
    }

    @Test
    void englishModeShowsEnglishButtonsOnAKoreanJvm() {
        XMText.setLanguage(0);

        assertEquals("Yes", swingText("OptionPane.yesButtonText"));
        assertEquals(List.of("Yes", "No"), yesNoButtons());
        assertEquals("Cancel", swingText("FileChooser.cancelButtonText"));
    }

    // Swing 컴포넌트가 문구를 찾는 방식(자기 locale을 넘깁니다)입니다.
    private static String swingText(String key) {
        return UIManager.getString(key, JComponent.getDefaultLocale());
    }

    @Test
    void koreanModeShowsKoreanButtonsOnAnEnglishJvm() {
        Locale.setDefault(Locale.US);
        XMText.setLanguage(1);

        assertTrue(hasHangul(swingText("OptionPane.yesButtonText")), swingText("OptionPane.yesButtonText"));
        assertTrue(hasHangul(swingText("FileChooser.cancelButtonText")));
        assertEquals(2, yesNoButtons().size());
        assertTrue(yesNoButtons().stream().allMatch(XMTextTest::hasHangul), yesNoButtons().toString());
    }

    @Test
    void theLanguageStaysAfterTheLookAndFeelIsSetAgain() throws Exception {
        XMText.setLanguage(0);
        UIManager.setLookAndFeel(new MetalLookAndFeel());
        assertEquals(List.of("Yes", "No"), yesNoButtons());

        XMText.setLanguage(1);
        UIManager.setLookAndFeel(new MetalLookAndFeel());
        assertTrue(yesNoButtons().stream().allMatch(XMTextTest::hasHangul), yesNoButtons().toString());
    }

    @Test
    void settingTheLanguageDoesNotChangeTheJvmLocale() {
        XMText.setLanguage(0);

        assertEquals(Locale.KOREA, Locale.getDefault());
    }

    private static Map<String, String> entries(ListResourceBundle bundle) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String key : bundle.keySet()) {
            map.put(key, bundle.getString(key));
        }
        return map;
    }

    // Ko에 영문만 있어도 되는 키입니다. 약어·고유명입니다(Interview Q2).
    private static final Set<String> ENGLISH_IN_KOREAN = Set.of("node.c45", "chart.PNG...", "chart.PDF...",
            "chart.SVG...");

    private static void checkPair(ListResourceBundle en, ListResourceBundle ko, Set<String> englishAllowed) {
        Map<String, String> english = entries(en);
        Map<String, String> korean = entries(ko);
        assertEquals(new TreeSet<>(english.keySet()), new TreeSet<>(korean.keySet()));
        english.forEach((key, value) -> assertFalse(hasHangul(value), key + "=" + value));
        Set<String> englishOnly = new TreeSet<>();
        korean.forEach((key, value) -> {
            if (!hasHangul(value)) {
                englishOnly.add(key);
            }
        });
        assertEquals(new TreeSet<>(englishAllowed), englishOnly);
    }

    @Test
    void textBundlesMatch() {
        checkPair(new XMText_En(), new XMText_Ko(), ENGLISH_IN_KOREAN);
    }

    @Test
    void frameBundlesMatch() {
        checkPair(new XMMinerFrame_Res_En(), new XMMinerFrame_Res_Ko(), Set.of("C4_5"));
    }

    // 한글 문구 안에 남는 영문은 약어·고유명뿐입니다(Interview Q2). %s는 String.format 자리입니다.
    @Test
    void koreanTextsKeepOnlyAbbreviationsAndProperNamesInEnglish() {
        List<ListResourceBundle> bundles = List.of(new XMText_Ko(), new XMMinerFrame_Res_Ko());
        List<String> mixed = new ArrayList<>();
        for (ListResourceBundle bundle : bundles) {
            entries(bundle).forEach((key, value) -> {
                String rest = value.replaceAll(
                        "%s|%d|XM-Tool/Miner|XM-Miner|C4\\.5|V1\\.0|DB|SQL|CSV|Oracle|URL|ID|KB|X|Y|PNG|SVG|PDF|B|N", "");
                if (rest.matches("(?s).*[A-Za-z].*")) {
                    mixed.add(key + "=" + value);
                }
            });
        }
        assertEquals(List.of(), mixed);
    }

    // 사용자·파일에서 온 문자열(노드 이름 등)이 문장 맨 앞에 오면 <html>로 시작하는 값을 JOptionPane이 HTML로
    // 해석합니다. 치환 자리 앞에는 항상 고정 글자를 둡니다.
    @Test
    void noTextStartsWithASubstitution() {
        Pattern leading = Pattern.compile("(?s)\\s*(%(\\d+\\$)?-?\\d*s|\\{\\d).*");
        List<String> found = new ArrayList<>();
        for (ListResourceBundle bundle : List.of(new XMText_En(), new XMText_Ko(), new XMMinerFrame_Res_En(),
                new XMMinerFrame_Res_Ko())) {
            entries(bundle).forEach((key, value) -> {
                if (leading.matcher(value).matches()) {
                    found.add(bundle.getClass().getSimpleName() + " " + key + "=" + value);
                }
            });
        }
        assertEquals(List.of(), found);
    }

    @Test
    void theAboutBoxTakesItsTitleAndButtonFromTheBundle() throws Exception {
        String source = Files.readString(Path.of(System.getProperty("xm.client.src.dir"),
                "xmminer/xmclient/XMMinerFrame_AboutBox.java"));

        assertTrue(source.contains("setTitle(XMText.get(\"about.title\"))"));
        assertTrue(source.contains("button1.setText(XMText.get(\"about.ok\"))"));
        XMText.setLanguage(1);
        assertTrue(hasHangul(XMText.get("about.title")));
        assertTrue(hasHangul(XMText.get("about.ok")));
    }

    @Test
    void getAndFormatFollowTheCurrentLanguage() {
        ResourceBundle english = new XMText_En();
        ResourceBundle korean = new XMText_Ko();
        for (String key : english.keySet()) {
            XMText.setLanguage(0);
            assertEquals(english.getString(key), XMText.get(key));
            XMText.setLanguage(1);
            assertEquals(korean.getString(key), XMText.get(key));
        }
    }
}
