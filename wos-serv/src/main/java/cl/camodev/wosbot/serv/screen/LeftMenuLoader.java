package cl.camodev.wosbot.serv.screen;
import cl.camodev.wosbot.ot.DTOArea;
import cl.camodev.wosbot.ot.DTOPoint;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class LeftMenuLoader {
    private static final String RESOURCE = "/screen/left-menu.json";
    public static LeftMenu load() {
        try (InputStream in = LeftMenuLoader.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException("Left menu structure resource not found: " + RESOURCE);
            return build((Map<String, Object>) JsonDom.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
        } catch (RuntimeException e) { throw e; }
        catch (Exception e) { throw new IllegalStateException("Failed to load left menu structure from " + RESOURCE, e); }
    }
    @SuppressWarnings("unchecked")
    private static LeftMenu build(Map<String, Object> root) {
        Map<String, Object> menuNode = (Map<String, Object>) root.get("menu");
        Map<String, Object> coords = (Map<String, Object>) root.get("coords");
        Map<String, DTOArea> areas = new LinkedHashMap<>();
        Map<String, DTOPoint> points = new LinkedHashMap<>();
        for (String code : coords.keySet()) {
            Map<String, Object> c = (Map<String, Object>) coords.get(code);
            if ("area".equals(c.get("type"))) {
                List<Object> tl = (List<Object>) c.get("topLeft");
                List<Object> br = (List<Object>) c.get("bottomRight");
                areas.put(code, new DTOArea(point((Number) tl.get(0), (Number) tl.get(1)), point((Number) br.get(0), (Number) br.get(1))));
            } else if ("point".equals(c.get("type"))) points.put(code, new DTOPoint(((Number) c.get("x")).intValue(), ((Number) c.get("y")).intValue()));
        }
        Map<String, Object> closeNode = (Map<String, Object>) menuNode.get("close");
        List<LeftMenu.MenuTab> tabs = new ArrayList<>();
        for (Object t : (List<Object>) menuNode.get("tabs")) {
            Map<String, Object> tabNode = (Map<String, Object>) t;
            LeftMenu.Tab tabEnum = switch ((String) tabNode.get("code")) {
                case "wildernessTab" -> LeftMenu.Tab.WILDERNESS;
                case "dailyTab" -> LeftMenu.Tab.DAILY;
                default -> LeftMenu.Tab.CITY;
            };
            Map<String, Object> itemsAreaNode = (Map<String, Object>) tabNode.get("itemsArea");
            Optional<LeftMenu.ItemsArea> itemsArea = itemsAreaNode == null ? Optional.empty()
                    : Optional.of(parseItemsArea(itemsAreaNode, tabEnum));
            Optional<LeftMenu.HideToggle> hideToggle = parseHideToggle(tabNode);
            tabs.add(new LeftMenu.MenuTab((String) tabNode.get("code"), (String) tabNode.get("name"), (String) tabNode.get("area"), itemsArea, hideToggle));
        }
        return new LeftMenu(areas, points, (String) menuNode.get("trigger"), (String) closeNode.get("tab"), (String) closeNode.get("outside"), tabs);
    }
    private static DTOPoint point(Number x, Number y) { return new DTOPoint(x.intValue(), y.intValue()); }

    @SuppressWarnings("unchecked")
    private static LeftMenu.AreaScroll parseAreaScroll(Map<String, Object> s) {
        if (s == null) return null;
        Number max = (Number) s.get("maxScrolls");
        Number delay = (Number) s.get("delayMs");
        int maxScrolls = max == null ? 5 : max.intValue();
        int delayMs = delay == null ? 1000 : delay.intValue();
        return new LeftMenu.AreaScroll(maxScrolls, delayMs);
    }

    @SuppressWarnings("unchecked")
    private static LeftMenu.ItemsArea parseItemsArea(Map<String, Object> ia, LeftMenu.Tab tabEnum) {
        String areaCode = (String) ia.get("area");
        LeftMenu.AreaScroll scroll = parseAreaScroll((Map<String, Object>) ia.get("scroll"));
        if (scroll == null) scroll = new LeftMenu.AreaScroll(5, 1000);
        List<LeftMenu.MenuItem> items = new ArrayList<>();
        for (Object it : (List<Object>) ia.get("items")) {
            items.add(parseMenuItem((Map<String, Object>) it, tabEnum));
        }
        return new LeftMenu.ItemsArea(areaCode, scroll, items);
    }

    private static LeftMenu.MenuItem parseMenuItem(Map<String, Object> itemNode, LeftMenu.Tab tabEnum) {
        Object occObj = itemNode.get("occurrence");
        int occurrence = (occObj instanceof Number) ? ((Number) occObj).intValue() : 1;
        if (occurrence < 1) occurrence = 1;
        return new LeftMenu.MenuItem((String) itemNode.get("code"), (String) itemNode.get("name"), (String) itemNode.get("template"), tabEnum, occurrence);
    }

    private static Optional<LeftMenu.HideToggle> parseHideToggle(Map<String, Object> tabNode) {
        Map<String, Object> node = (Map<String, Object>) tabNode.get("hideToggle");
        if (node == null) return Optional.empty();
        String areaCode = (String) node.get("area");
        if (areaCode == null) return Optional.empty();
        return Optional.of(new LeftMenu.HideToggle(areaCode, (String) node.get("onTemplate"), (String) node.get("offTemplate")));
    }
    private static final class JsonDom {
        private final String s; private int i;
        private JsonDom(String s) { this.s = s; }
        static Object parse(String s) { return new JsonDom(s).value(); }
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
            Map<String, Object> m = new LinkedHashMap<>(); i++; skip();
            if (consume('}')) return m;
            while (true) { skip(); String k = string(); skip(); expect(':'); Object v = value(); m.put(k, v); skip(); if (consume(',')) continue; if (consume('}')) break; }
            return m;
        }
        private List<Object> array() {
            List<Object> l = new ArrayList<>(); i++; skip();
            if (consume(']')) return l;
            while (true) { l.add(value()); skip(); if (consume(',')) continue; if (consume(']')) break; }
            return l;
        }
        private String string() {
            i++; StringBuilder b = new StringBuilder();
            while (i < s.length()) { char c = s.charAt(i++); if (c == '"') return b.toString(); if (c == '\\' && i < s.length()) { b.append(s.charAt(i++)); continue; } b.append(c); }
            throw new IllegalStateException("Unterminated JSON string");
        }
        private Object number() {
            int start = i;
            while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
            String t = s.substring(start, i);
            try { return Integer.valueOf(t); } catch (NumberFormatException e) { return Double.valueOf(t); }
        }
        private Boolean bool() { if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; } i += 5; return Boolean.FALSE; }
        private Object nul() { i += 4; return null; }
        private boolean consume(char e) { if (i < s.length() && s.charAt(i) == e) { i++; return true; } return false; }
        private void expect(char e) { skip(); if (!consume(e)) throw new IllegalStateException("Expected '" + e + "' at " + i); }
        private char peek() { return i < s.length() ? s.charAt(i) : 0; }
        private void skip() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }
    }
}