package cl.camodev.wosbot.serv.screen;

import cl.camodev.wosbot.ot.DTOArea;
import cl.camodev.wosbot.ot.DTOPoint;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Content model of the in-game left menu.
 *
 * <p>
 * This class intentionally holds <b>only information about the menu contents</b>:
 * the mnemonic codes of the trigger/close points, the ordered tabs and their
 * items, and the resolved screen areas/points. It contains no behavior and no
 * emulator/OCR dependencies. The behavior lives in {@link LeftMenuHelper}; the
 * JSON loading lives in {@link LeftMenuLoader}.
 * </p>
 *
 * <p>
 * Structural elements (trigger, tabs, close points, items) are referenced by
 * mnemonic codes; the concrete coordinates are resolved from the JSON coords
 * registry by those codes.
 * </p>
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
            for (MenuItem item : tab.items()) {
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

    /** Scroll configuration resolved for the tab mnemonic code, or null when the tab or its scroll is not declared. */
    public ScrollConfig scrollConfigFor(String tabCode) {
        MenuTab t = tab(tabCode).orElse(null);
        return t == null ? null : t.scrollConfig();
    }

    /** First menu item whose template mnemonic matches (e.g. "GAME_HOME_SHORTCUTS_RESEARCH_CENTER"). */
    public Optional<MenuItem> itemByTemplate(String templateMnemonic) {
        for (MenuTab tab : tabs) {
            for (MenuItem item : tab.items()) {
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
            for (MenuItem item : tab.items()) {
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

    /** Scroll configuration for a tab: swipe start/end points, max scroll attempts and delay between them. */
    public record ScrollConfig(DTOPoint start, DTOPoint end, int maxScrolls, int delayMs) {
    }

    /** A menu tab: mnemonic code, display name, the mnemonic code of its area, and its ordered items. */
    public record MenuTab(String code, String name, String areaCode, List<MenuItem> items, ScrollConfig scrollConfig) {
    }

    /** A menu item: mnemonic code, display name, the template mnemonic code (may be null), the owning tab and the 1-based occurrence of the template match to tap (defaults to 1 when absent in the structure). */
    public record MenuItem(String code, String name, String template, LeftMenu.Tab tab, int occurrence) {
    }
}