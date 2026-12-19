package cl.camodev.wosbot.serv.task.helper;

import cl.camodev.wosbot.console.enumerable.EnumTemplates;
import cl.camodev.wosbot.emulator.EmulatorManager;
import cl.camodev.wosbot.logging.ProfileLogger;
import cl.camodev.wosbot.ot.DTOArea;
import cl.camodev.wosbot.ot.DTOImageSearchResult;
import cl.camodev.wosbot.ot.DTOPoint;
import cl.camodev.wosbot.ot.DTOProfiles;
import cl.camodev.wosbot.serv.task.constants.SearchConfigConstants;
import cl.camodev.wosbot.serv.screen.LeftMenu;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Behavior of the in-game left menu (the data model itself is {@link LeftMenu}, parsed by
 * {@link LeftMenuLoader} from {@code wos-serv/src/main/resources/screen/left-menu.json}).
 *
 * <p>Core flow: {@link #open(String)} opens the menu and switches to a tab chosen by its mnemonic
 * code from the structure (no boolean overload); {@link #close()} closes it. The universal
 * {@link #openAndTapShortcut(MenuItem)} opens the item's owning tab, scrolls the tab's item-list
 * area per the structure's {@code itemsArea} via {@code EmulatorManager.executeAreaScroll(area,
 * EmulatorManager.ScrollDirection.VERTICAL)} - the swipe endpoints are computed inside the area,
 * inset from its edges by {@code SCROLL_EDGE_INSET_PX} (>= half the max touch slop), and each
 * scroll is a "settled" scroll (controlled swipe + perpendicular settle drag with
 * {@code SETTLE_NUDGE_PX}, > touch slop so it is a drag not a tap) that kills residual fling. It
 * searches all template matches, sorts top-to-bottom by Y and taps the item's 1-based
 * {@code occurrence} declared in the JSON (requires at least that many matches - no fallback to
 * the last one), tapping at found.x+100 ({@code SHORTCUT_TAP_OFFSET_X}).</p>
 *
 * <p>Hide-items toggle: the search on a tab that declares a tab-level {@code hideToggle} in the
 * structure (presence drives the behaviour, never the tab code) always runs in two passes. The
 * first pass searches with the toggle ON (the item list is collapsed, so fewer matches and a
 * faster search - most tasks are found here); if the scrolls are exhausted without a match, the
 * helper turns the toggle OFF (all items visible) and searches the same scrolls again. The
 * original toggle state is NOT restored - the setting is left OFF after the lookup.</p>
 */
public class LeftMenuHelper {

    private static final int SHORTCUT_TAP_OFFSET_X = 100;

    // March-list overlay on the World screen: when 4+ marches are active the
    // overlay is expanded and its header (this area) can cover the left-menu
    // trigger. Tapping the header toggles the overlay, so we collapse it first.
    private static final DTOPoint MARCH_OVERLAY_HEADER_TOP_LEFT = new DTOPoint(10, 220);
    private static final DTOPoint MARCH_OVERLAY_HEADER_BOTTOM_RIGHT = new DTOPoint(240, 250);
    private static final int MARCH_OVERLAY_COLLAPSE_SLEEP_MS = 600;

    private final EmulatorManager emuManager;
    private final String emuNumber;
    private final TemplateSearchHelper templateSearchHelper;
    private final ProfileLogger logger;
    private final LeftMenu leftMenu;

    public LeftMenuHelper(EmulatorManager emuManager, String emuNumber, TemplateSearchHelper templateSearchHelper,
                          DTOProfiles profile, LeftMenu leftMenu) {
        this.emuManager = Objects.requireNonNull(emuManager, "emuManager");
        this.emuNumber = Objects.requireNonNull(emuNumber, "emuNumber");
        this.templateSearchHelper = Objects.requireNonNull(templateSearchHelper, "templateSearchHelper");
        this.logger = new ProfileLogger(LeftMenuHelper.class, Objects.requireNonNull(profile, "profile"));
        this.leftMenu = Objects.requireNonNull(leftMenu, "leftMenu");
    }

    /**
     * Opens the left menu and navigates to the tab identified by its mnemonic code
     * from the menu structure (e.g. "cityTab", "wildernessTab", "dailyTab").
     *
     * <p>Taps the menu trigger area from the structure (random points, several retries),
     * then taps the tab area resolved by code. Throws if the tab code is not present
     * in the loaded structure.
     *
     * @param tabCode mnemonic code of the tab to open (matches the structure key)
     */
    public void open(String tabCode) {
        openMenuOnTab(tabCode);
    }

    /** Opens the left menu and switches to the given tab without triggering hide-setting restoration. */
    private void openMenuOnTab(String tabCode) {
        collapseMarchOverlayIfExpanded();
        logger.debug("Opening left menu - " + tabCode + " tab");
        emuManager.tapAtRandomPoint(emuNumber, leftMenu.triggerArea().topLeft(), leftMenu.triggerArea().bottomRight(), 3, 400);
        DTOArea area = leftMenu.tabArea(tabCode);
        if (area == null) throw new IllegalStateException("Left menu tab not in structure: " + tabCode);
        emuManager.tapAtRandomPoint(emuNumber, area.topLeft(), area.bottomRight(), 3, 100);
    }

    /**
     * Collapses the march-list overlay on the World screen when it is expanded.
     *
     * <p>When 4+ marches are active the overlay is expanded and its header can cover the
     * left-menu trigger, so the menu open would tap through the overlay and fail. The
     * overlay is toggled by tapping its header (the 10:220-240:250 area). If the expanded
     * template is detected inside that area the header is tapped to collapse the overlay
     * before the menu is opened. Idempotent: on the Home screen (or when already collapsed)
     * the template does not match and nothing is tapped.</p>
     */
    private void collapseMarchOverlayIfExpanded() {
        DTOArea headerArea = new DTOArea(MARCH_OVERLAY_HEADER_TOP_LEFT, MARCH_OVERLAY_HEADER_BOTTOM_RIGHT);
        TemplateSearchHelper.SearchConfig config = TemplateSearchHelper.SearchConfig.builder()
                .withArea(headerArea).withMaxAttempts(1).withThreshold(90).build();
        DTOImageSearchResult expanded = templateSearchHelper.searchTemplate(EnumTemplates.GAME_HOME_WORLD_MARCHES_EXPANDED, config);
        if (expanded == null || !expanded.isFound()) {
            return;
        }
        logger.info("March overlay is expanded on the World screen - collapsing it before opening the menu");
        DTOPoint center = new DTOPoint((MARCH_OVERLAY_HEADER_TOP_LEFT.getX() + MARCH_OVERLAY_HEADER_BOTTOM_RIGHT.getX()) / 2,
                (MARCH_OVERLAY_HEADER_TOP_LEFT.getY() + MARCH_OVERLAY_HEADER_BOTTOM_RIGHT.getY()) / 2);
        emuManager.tapAtPoint(emuNumber, center);
        sleep(MARCH_OVERLAY_COLLAPSE_SLEEP_MS);
    }

    /**
     * Closes the left menu by tapping on the close points from the menu structure.
     *
     * <p>Two-step close sequence:
     * <ol>
     *   <li>Tap the close-tab point (city tab area) to deselect the current tab</li>
     *   <li>Tap the close-outside point to fully close the menu</li>
     * </ol>
     *
     * <p>Throws if the loaded menu structure is missing the close points.
     */
    public void close() {
        logger.debug("Closing left menu");
        if (leftMenu.closeTabPoint() == null || leftMenu.closeOutsidePoint() == null)
            throw new IllegalStateException("Left menu structure is missing close points");
        emuManager.tapAtPoint(emuNumber, leftMenu.closeTabPoint());
        sleep(500);
        emuManager.tapAtPoint(emuNumber, leftMenu.closeOutsidePoint());
        sleep(500);
    }

    private boolean tapMatch(DTOPoint found) {
        emuManager.tapAtPoint(emuNumber, new DTOPoint(found.getX() + SHORTCUT_TAP_OFFSET_X, found.getY()));
        return true;
    }

    public boolean tapShortcut(LeftMenu.MenuItem item) {
        Objects.requireNonNull(item, "item");
        EnumTemplates template = templateOf(item);
        if (template == null) {
            logger.warn("Left menu item '" + item.name() + "' has no template mnemonic");
            return false;
        }
        logger.debug("Looking for left menu shortcut: " + item.name() + " (" + template.getTemplate() + ")");
        DTOImageSearchResult result = templateSearchHelper.searchTemplate(template, SearchConfigConstants.DEFAULT_SINGLE);
        if (result != null && result.isFound()) {
            logger.debug("Tapping left menu shortcut '" + item.name() + "' (single match, 100px right offset)");
            return tapMatch(result.getPoint());
        }
        return false;
    }

    /** Opens the item's owning tab, scrolls per that tab's scroll config, then taps the occurrence declared on the menu item (structure property "occurrence", 1-based, sorted top-to-bottom by Y). */
    public boolean openAndTapShortcut(LeftMenu.MenuItem item) {
        Objects.requireNonNull(item, "item");
        int occurrence = Math.max(1, item.occurrence());
        String tabCode = item.tab() == null ? "cityTab" : item.tab().code();
        open(tabCode);
        EnumTemplates template = templateOf(item);
        if (template == null) {
            logger.warn("Left menu item '" + item.name() + "' has no template mnemonic");
            return false;
        }
        Optional<LeftMenu.ItemsArea> itemsArea = leftMenu.itemsAreaFor(tabCode);
        LeftMenu.AreaScroll areaScroll = itemsArea.isPresent() ? itemsArea.get().scroll() : null;
        int attempts = (areaScroll == null || areaScroll.maxScrolls() < 1) ? 1 : areaScroll.maxScrolls() + 1;
        int delayMs = areaScroll == null ? 1000 : areaScroll.delayMs();
        DTOArea scrollArea = leftMenu.itemsScrollArea(tabCode);
        Optional<LeftMenu.HideToggle> hideToggle = leftMenu.hideToggleFor(tabCode);
        // First pass: search with the "hide items" toggle ON (fewer items on screen, faster search).
        // The Daily tab usually has the toggle ON from previous sessions - make sure it is.
        if (hideToggle.isPresent()) {
            setHideSetting(tabCode, true);
        }
        if (searchAndTapItem(item, template, occurrence, attempts, delayMs, scrollArea)) {
            return true;
        }
        // Second pass: reveal all items and search the same scrolls again. The toggle is left
        // OFF afterwards - the original state is intentionally not restored.
        if (hideToggle.isPresent() && setHideSetting(tabCode, false)) {
            logger.info("Left menu item '" + item.name() + "' not found with '" + tabCode + "' tab hide-items toggle ON - turning it OFF and searching again");
            if (searchAndTapItem(item, template, occurrence, attempts, delayMs, scrollArea)) {
                return true;
            }
        }
        logger.error("Left menu item not found: " + (item.name() != null ? item.name() : item.code()) + " (occurrence " + occurrence + ")");
        return false;
    }

    /** Runs the scroll/search/tap loop for a menu item; returns true when the occurrence was found and tapped. */
    private boolean searchAndTapItem(LeftMenu.MenuItem item, EnumTemplates template, int occurrence, int attempts, int delayMs, DTOArea scrollArea) {
        for (int i = 0; i < attempts; i++) {
            List<DTOImageSearchResult> found = templateSearchHelper.searchTemplates(template, SearchConfigConstants.MULTIPLE_RESULTS);
            if (found != null && !found.isEmpty()) {
                found = found.stream().sorted(Comparator.comparingInt(r -> r.getPoint().getY())).collect(Collectors.toList());
                if (found.size() >= occurrence) {
                    logger.debug("Tapping left menu item '" + item.name() + "' occurrence " + occurrence + " of " + found.size() + " (100px right offset)");
                    return tapMatch(found.get(occurrence - 1).getPoint());
                }
                logger.debug("Only " + found.size() + " match(es) of '" + item.name() + "' found, occurrence " + occurrence + " required - scrolling");
            }
            if (scrollArea == null || i >= attempts - 1) break;
            logger.debug("Shortcut not visible, scrolling the left menu... (" + (i + 1) + "/" + (attempts - 1) + ")");
            emuManager.executeAreaScroll(emuNumber, scrollArea, EmulatorManager.ScrollDirection.VERTICAL);
            sleep(delayMs);
        }
        return false;
    }

    /** Turns the tab's "hide items" toggle ON (wantOn=true) or OFF (wantOn=false) when it is not
     * already in that state; the toggle area and the on/off template mnemonics come from the tab's
     * structure entry ({@code hideToggle}). Returns false when the tab has no toggle or the current
     * state cannot be read. No state is captured or restored - the caller decides the desired state.
     */
    private boolean setHideSetting(String tabCode, boolean wantOn) {
        Optional<LeftMenu.HideToggle> hideToggle = leftMenu.hideToggleFor(tabCode);
        DTOArea area = leftMenu.hideToggleArea(tabCode);
        if (hideToggle.isEmpty() || area == null) {
            return false;
        }
        Boolean current = readHideSetting(tabCode);
        if (current == null || current == wantOn) {
            return current != null;
        }
        DTOPoint center = new DTOPoint((area.topLeft().getX() + area.bottomRight().getX()) / 2, (area.topLeft().getY() + area.bottomRight().getY()) / 2);
        logger.info("'" + tabCode + "' tab 'hide items' toggle is " + (current ? "ON" : "OFF") + " - turning it " + (wantOn ? "ON" : "OFF"));
        emuManager.tapAtPoint(emuNumber, center);
        sleep(600);
        return true;
    }

    /** Reads the current state of the tab's "hide items" checkbox by searching its area for the on/off templates. Returns null when the tab/area/state cannot be determined. */
    private Boolean readHideSetting(String tabCode) {
        Optional<LeftMenu.HideToggle> hideToggle = leftMenu.hideToggleFor(tabCode);
        DTOArea area = leftMenu.hideToggleArea(tabCode);
        if (hideToggle.isEmpty() || area == null) {
            return null;
        }
        String onTemplateMnemonic = hideToggle.get().onTemplate();
        String offTemplateMnemonic = hideToggle.get().offTemplate();
        if (onTemplateMnemonic == null || offTemplateMnemonic == null) {
            return null;
        }
        EnumTemplates onTemplate = EnumTemplates.valueOf(onTemplateMnemonic);
        EnumTemplates offTemplate = EnumTemplates.valueOf(offTemplateMnemonic);
        TemplateSearchHelper.SearchConfig config = TemplateSearchHelper.SearchConfig.builder().withArea(area).withMaxAttempts(1).withThreshold(90).build();
        DTOImageSearchResult onResult = templateSearchHelper.searchTemplate(onTemplate, config);
        if (onResult != null && onResult.isFound()) {
            return Boolean.TRUE;
        }
        DTOImageSearchResult offResult = templateSearchHelper.searchTemplate(offTemplate, config);
        if (offResult != null && offResult.isFound()) {
            return Boolean.FALSE;
        }
        return null;
    }

    public boolean isShortcutVisible(LeftMenu.MenuItem item) {
        EnumTemplates template = templateOf(item);
        if (template == null) return false;
        DTOImageSearchResult result = templateSearchHelper.searchTemplate(template, SearchConfigConstants.DEFAULT_SINGLE);
        return result != null && result.isFound();
    }

    private EnumTemplates templateOf(LeftMenu.MenuItem item) {
        if (item == null || item.template() == null) return null;
        return EnumTemplates.valueOf(item.template());
    }

    private void sleep(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); logger.warn("Interrupted while waiting for left menu transition"); }
    }
}
