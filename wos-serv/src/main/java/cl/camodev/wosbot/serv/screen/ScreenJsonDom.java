package cl.camodev.wosbot.serv.screen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal JSON object/array/number/string/boolean/null DOM used by the screen
 * structure loaders (LeftMenu keeps its own historical copy; the shared one is
 * this class - mobilization screen models and any future screen loader should
 * use it). Values are plain JDK types: {@code Map} for objects, {@code List}
 * for arrays, {@code Integer}/{@code Double}/{@code Boolean}/{@code String}/
 * {@code null} for scalars.
 *
 * <p>Deliberately dependency-free: there is no Jackson/Gson guarantee on the
 * classpath, and the left-menu loader has relied on the same hand-rolled parser
 * for a long time.</p>
 */
public final class ScreenJsonDom {

    private final String s;
    private int i;

    private ScreenJsonDom(String s) {
        this.s = s;
    }

    /** Parse a JSON string into a Map/List/scalar DOM. */
    public static Object parse(String s) {
        return new ScreenJsonDom(s).value();
    }

    private Object value() {
        skip();
        char c = peek();
        if (c == '{') return object();
        if (c == '[') return array();
        if (c == '"') return string();
        if (c == 't' || c == 'f') return bool();
        if (c == 'n') return nul();
        return number();
    }

    private Map<String, Object> object() {
        Map<String, Object> m = new LinkedHashMap<>();
        i++;
        skip();
        if (consume('}')) return m;
        while (true) {
            skip();
            String k = string();
            skip();
            expect(':');
            Object v = value();
            m.put(k, v);
            skip();
            if (consume(',')) continue;
            if (consume('}')) break;
        }
        return m;
    }

    private List<Object> array() {
        List<Object> l = new ArrayList<>();
        i++;
        skip();
        if (consume(']')) return l;
        while (true) {
            l.add(value());
            skip();
            if (consume(',')) continue;
            if (consume(']')) break;
        }
        return l;
    }

    private String string() {
        i++;
        StringBuilder b = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c == '\\' && i < s.length()) {
                b.append(s.charAt(i++));
                continue;
            }
            b.append(c);
        }
        throw new IllegalStateException("Unterminated JSON string");
    }

    private Object number() {
        int start = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        String t = s.substring(start, i);
        try {
            return Integer.valueOf(t);
        } catch (NumberFormatException e) {
            return Double.valueOf(t);
        }
    }

    private Boolean bool() {
        if (s.startsWith("true", i)) {
            i += 4;
            return Boolean.TRUE;
        }
        i += 5;
        return Boolean.FALSE;
    }

    private Object nul() {
        i += 4;
        return null;
    }

    private boolean consume(char e) {
        if (i < s.length() && s.charAt(i) == e) {
            i++;
            return true;
        }
        return false;
    }

    private void expect(char e) {
        skip();
        if (!consume(e)) throw new IllegalStateException("Expected '" + e + "' at " + i);
    }

    private char peek() {
        return i < s.length() ? s.charAt(i) : 0;
    }

    private void skip() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }
}