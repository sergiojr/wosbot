package cl.camodev.wosbot.serv.screen;

import cl.camodev.wosbot.ot.DTOArea;
import cl.camodev.wosbot.ot.DTOPoint;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Content model of the in-game left menu and the authoritative reference for its data structure
 * (kept in code, not in AGENTS.md, so an agent planning menu-structure changes reads the code that
 * defines the shape instead of a stale prose copy).
 *
 * <p>Data source: {@code wos-serv/src/main/resources/screen/left-menu.json}. Root shape:
 * {@code menu{code,trigger,close{tab,outside},tabs[]}} + a {@code coords} registry of areas
 * ({@code type:"area", topLeft[2], bottomRight[2]}) and points ({@code type:"point", x, y}); each
 * entry is addressed by a mnemonic code and resolved from the registry at load time
 * ({@link LeftMenuLoader}). Structural elements (trigger, tabs, close points, item-list areas, the
 * toggle area) are referenced by those mnemonic codes only.</p>
 *
 * <p>Tab shape ({@code menu.tabs[]}): {@code code}, {@code name}, {@code area} (coord code of the
 * tab click area) and an {@code itemsArea} object holding the scrollable item-list region:
 * {@code itemsArea = { area: "<coord code>", scroll: { maxScrolls, delayMs }, items: [ ... ] }}.
 * The ordered {@code items} array lives INSIDE {@code itemsArea} (not on the tab). Each item is
 * {@code { code, name, template, occurrence? }} with the 1-based {@code occurrence} defaulting to
 * 1; {@code warAcademy} shares the Research Center template with {@code occurrence: 2} (tap the
 * second/bottommost match) - intent lives in data, not code. Scrolling is always vertical: the JSON
 * {@code scroll} object carries no direction field and neither the model ({@link AreaScroll}) nor
 * the loader parses one - the direction capability lives only in the emulator layer
 * ({@link cl.camodev.wosbot.emulator.EmulatorManager.ScrollDirection}; menu search always passes
 * {@code VERTICAL}).</p>
 *
 * <p>Per-tab "hide items" toggle (currently Daily only) is declared TAB-LEVEL, not inside
 * {@code itemsArea}: {@code hideToggle = { area: "<coord code>", onTemplate: "<EnumTemplates mnemonic>",
 * offTemplate: "<mnemonic>" }}. The on/off template mnemonics are declared in this structure entry
 * (they are NOT hard-coded in the helper). The feature is data-driven per tab: a tab has it iff
 * {@code hideToggle} is declared; the helper never checks the tab code. Resolvers:
 * {@link #hideToggleFor(String)} / {@link #hideToggleArea(String)}. The hide template images live in
 * {@code wos-serv/src/main/resources/templates/leftmenu/hide_on.png} / {@code hide_off.png}.</p>
 *
 * <p>Resolvers: {@link #itemsAreaFor(String)}, {@link #itemsScrollArea(String)} (resolved DTOArea or
 * null), {@link #itemsMaxScrolls(String)}, {@link #itemsScrollDelayMs(String)},
 * {@link #hideToggleFor(String)} / {@link #hideToggleArea(String)}. Item lookup
 * {@link #itemByCode(String)} / {@link #itemByTemplate(String)} iterate the tabs'
 * {@code itemsArea.items}. The old tab-level {@code scroll {start,end}} ({@code ScrollConfig}) and
 * the {@code dailyHideToggleArea()} accessor are gone.</p>
 *
 * @author WoS Bot
 * @see LeftMenuLoader
 * @see LeftMenuHelper
 */
public class LeftMenu {

    private final Map<String, DTOArea> areasByCode;
    private final Map<String, DTOPoint> pointsByCode;
    private final Map<String, MenuItem> itemsByCode;
    private final String triggerCode;
    private final String closeTabCode;
    private final String closeOutsideCode;
    private final List<MenuTab> tabs;

    LeftMenu(Map<String, DTOArea> areasByCode, Map<String, DTOPoint> pointsByCode,
             String triggerCode, String closeTabCode, String closeOutsideCode,
             List<MenuTab> tabs) {
        this.areasByCode = areasByCode;
        this.pointsByCode = pointsByCode;
        this.triggerCode = triggerCode;
        this.closeTabCode = closeTabCode;
        this.closeOutsideCode = closeOutsideCode;
        this.tabs = tabs;
        Map<String, MenuItem> byCode = new java.util.LinkedHashMap<>();
        for (MenuTab tab : tabs) {
            for (MenuItem item : tab.itemsArea().stream().flatMap(a -> a.items().stream()).toList()) {
                if (item.code() != null) byCode.put(item.code(), item);
            }
        }
        this.itemsByCode = java.util.Collections.unmodifiableMap(byCode);
    }

    /** Resolved trigger area used to open the menu. */
    public DTOArea triggerArea() {
        return areasByCode.get(triggerCode);
    }

    /** Area of the tab identified by its mnemonic code (e.g. "cityTab"). */
    public DTOArea tabArea(String tabCode) {
        return areasByCode.get(tab(tabCode).map(MenuTab::areaCode).orElse(null));
    }

    /** Point used to deselect the current tab (first step of closing). */
    public DTOPoint closeTabPoint() {
        return pointsByCode.get(closeTabCode);
    }

    /** Point used to close the menu by tapping outside of it. */
    public DTOPoint closeOutsidePoint() {
        return pointsByCode.get(closeOutsideCode);
    }

    /** The menu tabs, in display order. */
    public List<MenuTab> tabs() {
        return tabs;
    }

    /** Tab by its mnemonic code. */
    public Optional<MenuTab> tab(String code) {
        for (MenuTab tab : tabs) {
            if (tab.code().equals(code)) {
                return Optional.of(tab);
            }
        }
        return Optional.empty();
    }

    /** Items list region (area + scroll behaviour + optional hide-items toggle) resolved for the tab mnemonic code, or empty when not declared. */
    public Optional<ItemsArea> itemsAreaFor(String tabCode) {
        MenuTab t = tab(tabCode).orElse(null);
        return t == null ? Optional.empty() : t.itemsArea();
    }

    /** The item-list area (coordinates) resolved for the tab, or null when the tab or its item area is not declared. */
    public DTOArea itemsScrollArea(String tabCode) {
        return itemsAreaFor(tabCode).map(ItemsArea::areaCode).map(areasByCode::get).orElse(null);
    }

    /** Max scroll attempts declared for the tab's item list (-scroll based); 0 when the tab/scroll is not declared. */
    public int itemsMaxScrolls(String tabCode) {
        AreaScroll areaScroll = itemsAreaFor(tabCode).map(ItemsArea::scroll).orElse(null);
        return areaScroll == null ? 0 : areaScroll.maxScrolls();
    }

    /** Scroll delay (ms) declared for the tab's item list; 0 when the tab/scroll is not declared. */
    public int itemsScrollDelayMs(String tabCode) {
        AreaScroll areaScroll = itemsAreaFor(tabCode).map(ItemsArea::scroll).orElse(null);
        return areaScroll == null ? 0 : areaScroll.delayMs();
    }

    /** The tab-level "hide items" toggle, or empty when the tab does not declare one (e.g. the Daily tab). */
    public Optional<HideToggle> hideToggleFor(String tabCode) {
        return tab(tabCode).flatMap(MenuTab::hideToggle);
    }

    /** Resolved "hide items" toggle area for the tab, or null when the tab does not declare one. */
    public DTOArea hideToggleArea(String tabCode) {
        return hideToggleFor(tabCode).map(HideToggle::areaCode).map(areasByCode::get).orElse(null);
    }

    /** First menu item whose template mnemonic matches (e.g. "GAME_HOME_SHORTCUTS_RESEARCH_CENTER"). */
    public Optional<MenuItem> itemByTemplate(String templateMnemonic) {
        for (MenuTab tab : tabs) {
            for (MenuItem item : tab.itemsArea().stream().flatMap(a -> a.items().stream()).toList()) {
                if (templateMnemonic != null && templateMnemonic.equals(item.template())) {
                    return Optional.of(item);
                }
            }
        }
        return Optional.empty();
    }

    /** Menu item by its mnemonic code (e.g. "researchCenter"). */
    public Optional<MenuItem> itemByCode(String code) {
        for (MenuTab tab : tabs) {
            for (MenuItem item : tab.itemsArea().stream().flatMap(a -> a.items().stream()).toList()) {
                if (code.equals(item.code())) {
                    return Optional.of(item);
                }
            }
        }
        return Optional.empty();
    }

    // =============================================================================================
    // Menu item accessors, grouped by owning tab in screen/left-menu.json order
    // =============================================================================================

    // ---- City tab: building shortcuts in screen order ----
    /** Infantry Camp shortcut on the City tab. */
    public MenuItem infantryCampItem() { return itemOrThrow("infantryCamp"); }

    /** Lancer Camp shortcut on the City tab. */
    public MenuItem lancerCampItem() { return itemOrThrow("lancerCamp"); }

    /** Marksman Camp shortcut on the City tab. */
    public MenuItem marksmanCampItem() { return itemOrThrow("marksmanCamp"); }

    /** Research Center shortcut on the City tab (default occurrence 1). */
    public MenuItem researchCenterItem() { return itemOrThrow("researchCenter"); }

    /** War Academy shortcut on the City tab (same template as Research Center, occurrence 2 - the second/bottommost match). */
    public MenuItem warAcademyItem() { return itemOrThrow("warAcademy"); }

    /** Expert Training shortcut on the City tab. */
    public MenuItem expertTrainingItem() { return itemOrThrow("expertTraining"); }

    // ---- Wilderness tab ----
    /** March slots shortcut on the Wilderness tab. */
    public MenuItem marchSlotsItem() { return itemOrThrow("marchSlots"); }

    // ---- Daily tab: shortcuts in screen order ----
    /** Arena shortcut on the Daily tab. */
    public MenuItem arenaItem() { return itemOrThrow("arena"); }

    /** Tundra Trek shortcut on the Daily tab. */
    public MenuItem tundraTrekItem() { return itemOrThrow("tundraTrek"); }

    /** Tundra Supplies shortcut on the Daily tab. */
    public MenuItem tundraSuppliesItem() { return itemOrThrow("tundraSupplies"); }

    /** Labyrinth shortcut on the Daily tab. */
    public MenuItem labyrinthItem() { return itemOrThrow("labyrinth"); }

    /** Crystal Lab shortcut on the Daily tab. */
    public MenuItem crystalLabItem() { return itemOrThrow("crystalLab"); }

    /** Life Essence menu shortcut on the Daily tab. */
    public MenuItem lifeEssenceMenuItem() { return itemOrThrow("lifeEssenceMenu"); }

    private MenuItem itemOrThrow(String code) {
        MenuItem item = itemsByCode.get(code);
        if (item == null) throw new IllegalStateException("Left menu structure is missing item code: " + code);
        return item;
    }

    /** Owning tab mnemonic enum for menu tabs and items (CITY = cityTab, WILDERNESS = wildernessTab, DAILY = dailyTab). */
    public enum Tab {
        CITY("cityTab"), WILDERNESS("wildernessTab"), DAILY("dailyTab");

        private final String code;

        Tab(String code) { this.code = code; }

        /** Mnemonic tab code as declared in screen/left-menu.json (e.g. "cityTab"). */
        public String code() { return code; }
    }

    /** Scroll behaviour of an item list area: max scroll attempts and delay between them (from the structure). Scrolling is always vertical. */
    public record AreaScroll(int maxScrolls, int delayMs) {
    }

    /** The scrollable item list region of a tab: the coord-code of its area, its scroll behaviour and its ordered menu items. */
    public record ItemsArea(String areaCode, AreaScroll scroll, List<MenuItem> items) {
    }

    /** A "hide items" toggle declared on a tab (e.g. the Daily tab): the coord-code of its area and the EnumTemplates mnemonics of the on/off state templates. */
    public record HideToggle(String areaCode, String onTemplate, String offTemplate) {
    }

    /** A menu tab: mnemonic code, display name, the mnemonic code of its area, its optional item-list region and its optional hide-items toggle. */
    public record MenuTab(String code, String name, String areaCode, Optional<ItemsArea> itemsArea, Optional<HideToggle> hideToggle) {
    }

    /** A menu item: mnemonic code, display name, the template mnemonic code (may be null), the owning tab and the 1-based occurrence of the template match to tap (defaults to 1 when absent in the structure). */
    public record MenuItem(String code, String name, String template, LeftMenu.Tab tab, int occurrence) {
    }
}