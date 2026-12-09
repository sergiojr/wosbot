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
import java.util.stream.Collectors;

public class LeftMenuHelper {

    private static final int SHORTCUT_TAP_OFFSET_X = 100;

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
        logger.debug("Opening left menu - " + tabCode + " tab");
        emuManager.tapAtRandomPoint(emuNumber, leftMenu.triggerArea().topLeft(), leftMenu.triggerArea().bottomRight(), 3, 400);
        DTOArea area = leftMenu.tabArea(tabCode);
        if (area == null) throw new IllegalStateException("Left menu tab not in structure: " + tabCode);
        emuManager.tapAtRandomPoint(emuNumber, area.topLeft(), area.bottomRight(), 3, 100);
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
        LeftMenu.Tab tab = item.tab();
        String tabCode = tab == null ? "cityTab" : tab.code();
        open(tabCode);
        EnumTemplates template = templateOf(item);
        if (template == null) {
            logger.warn("Left menu item '" + item.name() + "' has no template mnemonic");
            return false;
        }
        LeftMenu.ScrollConfig sc = leftMenu.scrollConfigFor(tabCode);
        int attempts = (sc == null || sc.maxScrolls() < 1) ? 1 : sc.maxScrolls() + 1;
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
            if (sc == null || sc.start() == null || sc.end() == null || i >= attempts - 1) break;
            logger.debug("Shortcut not visible, scrolling the left menu... (" + (i + 1) + "/" + sc.maxScrolls() + ")");
            emuManager.executeSwipe(emuNumber, sc.start(), sc.end());
            sleep(sc.delayMs());
        }
        logger.error("Left menu item not found: " + (item.name() != null ? item.name() : item.code()) + " (occurrence " + occurrence + ")");
        return false;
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