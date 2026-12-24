package cl.camodev.wosbot.serv.screen;

import cl.camodev.wosbot.ot.DTOArea;
import cl.camodev.wosbot.ot.DTOPoint;
import cl.camodev.wosbot.console.enumerable.EnumTemplates;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Repo-wide shared file plumbing for screen structure resources: ONE JSON
 * RESOURCE PER SCREEN (e.g. screen/events/mobilization/overview.json), each
 * parsed once and cached here by resource path for the process lifetime.
 *
 * <p>Owned by no screen and no event. Per-screen classes (OverviewScreen,
 * TaskDetailsScreen, ... in screen/events/mobilization, and any future screen
 * set) own their structure themselves: each screen class parses ITS OWN json
 * section from the shared parsed file view ({@link #parsedView(Class)}) in its
 * constructor into its own instance fields. Per-event loader classes are NOT
 * created: one file cache serves all screens of all tasks (LeftMenuLoader in
 * screen/leftmenu is the documented historical exception, not a third
 * mechanism). The screen classes stay plain instance classes (final, public
 * constructor, instance accessors) - no static facade bags, so per-screen
 * state (open delay, validation, navigation edges, later) can live on the
 * screen instance where it belongs.</p>
 *
 * <p>Resource location and file name follow the screen-class convention and
 * are derived here - no screen passes a resource path or file name string and
 * no per-event directory is hard-coded anywhere (the old RESOURCE_DIR constant
 * was deleted, this is the only file mechanism besides LeftMenuLoader's
 * historical nested copy):</p>
 * <ul>
 * <li>directory = the screen class package with the repo screen-package prefix
 * {@code cl.camodev.wosbot.serv.screen.} replaced by the resource root
 * {@code /screen/} (dots become path separators; a screen directly in
 * serv.screen resolves to /screen/);</li>
 * <li>file name = the class simple name with a trailing "Screen" or "Dialog"
 * suffix dropped, converted to kebab-case, plus ".json" - OverviewScreen -
 * overview.json, TaskDetailsScreen - task-details.json, MonumentsScreen -
 * monuments.json, RefreshConfirmDialog - refresh-confirm.json.</li>
 * </ul>
 * Any screen class under the screen package resolves its own resource from
 * nothing but its class (and the documented naming rule); future screen sets
 * (screen/pet-skills, screen/training, ...) work without touching this class.
 * A package outside the convention prefix resolves under /screen/&lt;full package&gt;/ instead (still a valid resource path, never crashes). The package is always read from the class FQN, not Class.getPackage(), so a ClassLoader returning null packages cannot break the derivation.
 * the directory (still a valid resource path), so the derivation never
 * crashes on an unconventional package.
 *
 * <p>Each resource is self-contained: a {@code coords} registry of point/area
 * mnemonics (absolute numbers live in the JSON, not in code) plus the owning
 * screen section that references those mnemonics. Area-shaped entries
 * (topLeft/bottomRight pairs, e.g. OCR regions) are stored as single
 * {@code type:"area"} objects and resolved to one {@link DTOArea} each.
 * Mnemonics are resolved at load time via {@link EnumTemplates#valueOf}, same
 * rule the left-menu JSON uses for shortcut mnemonics. Coords-less
 * template-search descriptors live in the owning screen's {@code templateSearches}
 * section and are exposed through {@link #singleSearchSpec(Map, String)} /
 * {@link #listSearchSpec(Map, String)} value-record builders.</p>
 *
 * <p>Nothing outside this package parses the resources directly; the screen
 * classes expose the instance accessors the task calls. parsedView(Class) is
 * the only resource path - the string file-name overload was removed when the
 * convention landed.</p>
 *
 * @author WoS Bot
 * @see ScreenJsonDom
 */
public final class ScreenModels {

    /** Repo screen package prefix: the directory part of a screen resource is the package after this prefix. */
    static final String SCREEN_PACKAGE = "cl.camodev.wosbot.serv.screen";

    private static final Map<String, Parsed> PARSED_FILES = new LinkedHashMap<>();

    private ScreenModels() {
        // file cache - pure static access
    }

    /** A parsed per-screen resource: its section map (the JSON root) plus the resolved point/area mnemonics. */
    public record Parsed(Map<String, Object> root, Map<String, DTOPoint> points, Map<String, DTOArea> areas) {
    }

    /** Single-template search descriptor (coords-less element found by template matching). */
    public record TemplateSearchSpec(EnumTemplates template, int searchThreshold, int maxSearchAttempts, int maxSearchResults, long searchDelayMs) {
    }

    /** Multi-template search descriptor (task-type detection list). */
    public record TemplateListSearchSpec(List<EnumTemplates> templates, int searchThreshold, int maxSearchAttempts, int maxSearchResults, long searchDelayMs) {
    }

    /**
     * Shared parsed-file cache read: resolves a screen class to its once-parsed
     * resource view using the naming convention (directory from the class
     * package, kebab file name from the class simple name). No path/name string
     * is passed by the caller.
     */
    public static Parsed parsedView(Class<?> screenClass) {
        return parseFile(resourcePath(screenClass));
    }

    static String resourcePath(Class<?> screenClass) {
        // Package comes from the class FQN (never from getPackage(), which a
        // non-module ClassLoader can return null for) so the derivation never
        // crashes on an unusual class-loading setup.
        String fqn = screenClass.getName();
        int dot = fqn.lastIndexOf('.');
        String pkg = dot < 0 ? "" : fqn.substring(0, dot);
        String suffix = pkg.startsWith(SCREEN_PACKAGE + ".")
                ? pkg.substring(SCREEN_PACKAGE.length() + 1)
                : (pkg.equals(SCREEN_PACKAGE) ? "" : pkg);
        return "/screen/" + (suffix.isEmpty() ? "" : suffix.replace('.', '/') + "/")
                + resourceFileName(screenClass.getSimpleName()) + ".json";
    }

    /** Kebab file name for a screen class: trailing "Screen"/"Dialog" suffix dropped, camelCase to kebab-case. */
    static String resourceFileName(String simpleName) {
        String name = simpleName;
        if (name.endsWith("Screen") && name.length() > "Screen".length()) {
            name = name.substring(0, name.length() - "Screen".length());
        } else if (name.endsWith("Dialog") && name.length() > "Dialog".length()) {
            name = name.substring(0, name.length() - "Dialog".length());
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isUpperCase(c) && i > 0 && Character.isLowerCase(name.charAt(i - 1))) {
                sb.append('-');
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static Parsed parseFile(String resource) {
        Parsed cached = PARSED_FILES.get(resource);
        if (cached != null) {
            return cached;
        }
        try (InputStream in = ScreenModels.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("Screen structure resource not found: " + resource);
            }
            Map<String, Object> root = (Map<String, Object>) ScreenJsonDom.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            Map<String, Object> coords = (Map<String, Object>) root.get("coords");
            Map<String, DTOPoint> points = new LinkedHashMap<>();
            Map<String, DTOArea> areas = new LinkedHashMap<>();
            for (String code : coords.keySet()) {
                Map<String, Object> c = (Map<String, Object>) coords.get(code);
                if ("area".equals(c.get("type"))) {
                    List<Object> tl = (List<Object>) c.get("topLeft");
                    List<Object> br = (List<Object>) c.get("bottomRight");
                    areas.put(code, new DTOArea(p(tl.get(0), tl.get(1)), p(br.get(0), br.get(1))));
                } else if ("point".equals(c.get("type"))) {
                    points.put(code, new DTOPoint(((Number) c.get("x")).intValue(), ((Number) c.get("y")).intValue()));
                }
            }
            Parsed parsed = new Parsed(root, Collections.unmodifiableMap(points), Collections.unmodifiableMap(areas));
            PARSED_FILES.put(resource, parsed);
            return parsed;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load screen structure from " + resource, e);
        } catch (RuntimeException e) {
            throw e;
        }
    }

    public static Map<String, Object> map(Map<String, Object> parent, String key) {
        return (Map<String, Object>) parent.get(key);
    }

    public static int num(Map<String, Object> parent, String key) {
        return ((Number) parent.get(key)).intValue();
    }

    public static int numOrDefault(Map<String, Object> parent, String key, int fallback) {
        Object value = parent.get(key);
        return value == null ? fallback : ((Number) value).intValue();
    }

    public static long delayMs(Map<String, Object> parent, String key) {
        Object value = parent.get(key);
        return value == null ? 0L : ((Number) value).longValue();
    }

    public static DTOPoint pt(Parsed file, String code) {
        DTOPoint point = file.points().get(code);
        if (point == null) {
            throw new IllegalStateException("Missing screen coord point mnemonic: " + code);
        }
        return point;
    }

    public static DTOArea area(Parsed file, String code) {
        DTOArea a = file.areas().get(code);
        if (a == null) {
            throw new IllegalStateException("Missing screen coord area mnemonic: " + code);
        }
        return a;
    }

    private static EnumTemplates templateOf(Map<String, Object> node) {
        return EnumTemplates.valueOf((String) node.get("template"));
    }

    public static TemplateSearchSpec singleSearchSpec(Map<String, Object> section, String key) {
        Map<String, Object> node = map(section, key);
        return new TemplateSearchSpec(
                templateOf(node),
                num(node, "threshold"),
                num(node, "maxAttempts"),
                numOrDefault(node, "maxResults", 1),
                delayMs(node, "delayMs"));
    }

    public static TemplateListSearchSpec listSearchSpec(Map<String, Object> section, String key) {
        Map<String, Object> node = map(section, key);
        List<Object> codes = (List<Object>) node.get("templates");
        List<EnumTemplates> templates = new ArrayList<>();
        for (Object code : codes) {
            templates.add(EnumTemplates.valueOf((String) code));
        }
        return new TemplateListSearchSpec(
                Collections.unmodifiableList(templates),
                num(node, "threshold"),
                num(node, "maxAttempts"),
                numOrDefault(node, "maxResults", 1),
                delayMs(node, "delayMs"));
    }

    private static DTOPoint p(Object x, Object y) {
        return new DTOPoint(((Number) x).intValue(), ((Number) y).intValue());
    }

    /** @return a resolved coord by code across all parsed per-screen resources (diagnostics). */
    public static DTOPoint coordByCode(String code) {
        for (Parsed parsed : PARSED_FILES.values()) {
            DTOPoint point = parsed.points().get(code);
            if (point != null) {
                return point;
            }
        }
        return null;
    }
}