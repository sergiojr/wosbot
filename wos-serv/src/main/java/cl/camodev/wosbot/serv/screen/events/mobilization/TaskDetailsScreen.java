package cl.camodev.wosbot.serv.screen.events.mobilization;

import cl.camodev.wosbot.ot.DTOPoint;
import cl.camodev.wosbot.serv.screen.ScreenModels;

/**
 * Screen model for the task-details screen of Alliance Mobilization - the screen
 * opened by tapping a bonus indicator on the overview (the tap point is dynamic
 * and stays in the task). This screen owns the fixed buttons of the details
 * screen: the refresh button and the accept button.
 *
 * <p>This screen owns its structure: the fields below are parsed in the
 * constructor from task-details.json via the repo-wide
 * {@link ScreenModels#parsedView(Class)} file cache. No per-event loader, no
 * nested model record, no static facade bag - the screen instance is the
 * model. Future per-screen state (open delay, validation, navigation edges)
 * belongs on this instance.</p>
 *
 * @author WoS Bot
 * @see ScreenModels
 */
public final class TaskDetailsScreen {

    
    /** Fixed refresh-button location on the task-details screen (task-details.json coords). */
    private final DTOPoint refreshButton;
    /** Fixed accept-button location on the task-details screen (task-details.json coords). */
    private final DTOPoint acceptButton;

    /** Parse the task-details section from the shared parsed file view into this screen's own fields. */
    public TaskDetailsScreen() {
        ScreenModels.Parsed f = ScreenModels.parsedView(getClass());
        this.refreshButton = ScreenModels.pt(f, "taskDetailsRefreshButton");
        this.acceptButton = ScreenModels.pt(f, "taskDetailsAcceptButton");
    }

    /** Fixed refresh-button location on the task-details screen. */
    public DTOPoint refreshButton() {
        return refreshButton;
    }

    /** Fixed accept-button location on the task-details screen. */
    public DTOPoint acceptButton() {
        return acceptButton;
    }
}