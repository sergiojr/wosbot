package cl.camodev.wosbot.serv.screen.events.mobilization;

import cl.camodev.wosbot.ot.DTOPoint;
import cl.camodev.wosbot.serv.screen.ScreenModels;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Screen model for the Alliance Monuments screen of Alliance Mobilization - the
 * screen opened by tapping the Alliance Monuments button on the overview (the
 * button tap point is dynamic and stays in the task). It owns the fixed
 * monument click sequence and the back button used to leave the screen.
 *
 * <p>The back button (top-left corner) is a generic navigation affordance, but
 * it is declared here because its only use in the mobilization flow is closing
 * this screen.</p>
 *
 * <p>This screen owns its structure: the fields below are parsed in the
 * constructor from monuments.json via the repo-wide
 * {@link ScreenModels#parsedView(Class)} file cache (coords registry
 * clickPoints codes, backButton code and backClicks count; no templateSearches
 * - the open-button descriptor lives in overview.json/OverviewScreen since
 * AM_ALLIANCE_MONUMENTS is matched on the overview). No per-event loader, no
 * nested model record, no static facade bag - the screen instance is the
 * model. Future per-screen state (open delay, validation, navigation edges)
 * belongs on this instance.</p>
 *
 * @author WoS Bot
 * @see ScreenModels
 */
public final class MonumentsScreen {

    
    /** Ordered, fixed monument positions to click (monuments.json coords + clickPoints). */
    private final List<DTOPoint> monumentClickPoints;
    /** Back-button location used to close the monuments screen (monuments.json coords.monumentBackButton). */
    private final DTOPoint backButton;
    /** Back-button clicks count to close the monuments screen (monuments.json backClicks, not a task constant). */
    private final int backClicksCount;

    /** Parse the monuments section from the shared parsed file view into this screen's own fields. */
    public MonumentsScreen() {
        ScreenModels.Parsed f = ScreenModels.parsedView(getClass());
        Map<String, Object> mo = f.root();
        List<Object> clickCodes = (List<Object>) mo.get("clickPoints");
        List<DTOPoint> clickPoints = new ArrayList<>();
        for (Object code : clickCodes) {
            clickPoints.add(ScreenModels.pt(f, (String) code));
        }
        this.monumentClickPoints = Collections.unmodifiableList(clickPoints);
        this.backButton = ScreenModels.pt(f, "monumentBackButton");
        this.backClicksCount = ScreenModels.num(mo, "backClicks");
    }

    /** Ordered, fixed monument positions to click on the monuments screen. */
    public List<DTOPoint> monumentClickPoints() {
        return monumentClickPoints;
    }

    /** Back-button location used to close the monuments screen. */
    public DTOPoint backButton() {
        return backButton;
    }

    /** Back-button clicks count to close the monuments screen (from the monuments resource, not a task constant). */
    public int backClicksCount() {
        return backClicksCount;
    }
}