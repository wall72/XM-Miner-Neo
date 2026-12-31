package xmminer.xmserver.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListResourceBundle;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import xmminer.xmserver.ServerText_En;
import xmminer.xmserver.ServerText_Ko;

// SPEC-20261231-ui-language-server AC-1 (REQ-2, REQ-3)
class ServerTextTest {

    private static Map<String, String> entries(ListResourceBundle bundle) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String key : bundle.keySet()) {
            map.put(key, bundle.getString(key));
        }
        return map;
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL);
    }

    private static List<String> specifiers(String text) {
        Matcher m = Pattern.compile("%[a-z]").matcher(text);
        return m.results().map(r -> r.group()).toList();
    }

    @Test
    void bundlesHaveTheSameKeysAndTheSameSpecifiers() {
        Map<String, String> en = entries(new ServerText_En());
        Map<String, String> ko = entries(new ServerText_Ko());
        assertEquals(new TreeSet<>(en.keySet()), new TreeSet<>(ko.keySet()));
        en.forEach((key, value) -> assertEquals(specifiers(value), specifiers(ko.get(key)), key));
    }

    @Test
    void englishHasNoHangulAndNoTextStartsWithASubstitution() {
        Map<String, String> en = entries(new ServerText_En());
        en.forEach((key, value) -> assertFalse(hasHangul(value), key + "=" + value));
        for (Map<String, String> bundle : List.of(en, entries(new ServerText_Ko()))) {
            bundle.forEach((key, value) -> assertTrue(!value.isBlank() && !value.startsWith("%")
                    && !value.startsWith("{"), key + "=" + value));
        }
    }

    @Test
    void englishTextsEqualTheControllerConstants() {
        Map<String, String> en = entries(new ServerText_En());
        assertEquals(DbNodeController.NOT_CONNECTED, en.get("db.notConnected"));
        assertEquals(DbNodeController.NOT_CONFIGURED, en.get("db.notConfigured"));
        assertEquals(DbNodeController.BAD_LOGIN_TEXT, en.get("db.badLoginText"));
        assertEquals(DbNodeController.LOGIN_NOT_SAVED, en.get("db.loginNotSaved"));
        assertEquals(DbNodeController.SETTINGS_NOT_SAVED, en.get("db.settingsNotSaved"));
        assertEquals(DbNodeController.EMPTY_LOGIN, en.get("db.emptyLogin"));
        assertEquals(DbNodeController.UNREADABLE_LOGIN, en.get("db.unreadableLogin"));
    }
}
