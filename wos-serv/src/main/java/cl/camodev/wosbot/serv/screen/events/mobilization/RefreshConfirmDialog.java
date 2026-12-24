package cl.camodev.wosbot.serv.screen.events.mobilization;

import cl.camodev.wosbot.ot.DTOPoint;
import cl.camodev.wosbot.serv.screen.ScreenModels;

/**
 * Screen model for the refresh-confirm dialog of Alliance Mobilization - the
 * confirmation popup that appears after tapping the refresh button on the
 * task-details screen. Tapping the confirm button performs the refresh and
 * returns to the overview (where the mission-cooldown OCR area is read).
 *
 * <p>This screen owns its structure: the field below is parsed in the
 * constructor from refresh-confirm.json via the repo-wide
 * {@link ScreenModels#parsedView(Class)} file cache (the class itself selects
 * the resource by the naming convention, no path/name string is passed). No
 * per-event loader, no nested model record, no static facade bag - the screen
 * instance is the model. Future per-screen state (open delay, validation,
 * navigation edges) belongs on this instance.</p>
 *
 * @author WoS Bot
 * @see ScreenModels
 */
public final class RefreshConfirmDialog {

    
    /** Fixed confirm-button location of the refresh-confirmation popup (refresh-confirm.json coords). */
    private final DTOPoint confirmButton;

    /** Parse the refresh-confirm section from the shared parsed file view into this screen's own field. */
    public RefreshConfirmDialog() {
        this.confirmButton = ScreenModels.pt(ScreenModels.parsedView(getClass()), "refreshConfirmButton");
    }

    /** Fixed confirm-button location of the refresh-confirmation popup. */
    public DTOPoint confirmButton() {
        return confirmButton;
    }
}