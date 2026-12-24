package cl.camodev.wosbot.serv.screen.events.mobilization;

import cl.camodev.wosbot.ot.DTOPoint;
import cl.camodev.wosbot.serv.screen.ScreenModels;

/**
 * Screen model for the free-mission confirm dialog of Alliance Mobilization -
 * the confirmation popup that appears after tapping the free-mission (+1
 * attempt) button on the overview. The free-mission expected position itself
 * lives on {@link OverviewScreen} (it is matched on the overview); this dialog
 * owns only the confirm-button location of the popup.
 *
 * <p>This screen owns its structure: the field below is parsed in the
 * constructor from free-mission-confirm.json via the repo-wide
 * {@link ScreenModels#parsedView(Class)} file cache (the class itself selects
 * the resource by the naming convention, no path/name string is passed). No
 * per-event loader, no nested model record, no static facade bag - the screen
 * instance is the model. Future per-screen state (open delay, validation,
 * navigation edges) belongs on this instance.</p>
 *
 * @author WoS Bot
 * @see OverviewScreen
 * @see ScreenModels
 */
public final class FreeMissionConfirmDialog {

    
    /** Fixed confirm-button location of the free-mission confirmation popup (free-mission-confirm.json coords). */
    private final DTOPoint confirmButton;

    /** Parse the free-mission-confirm section from the shared parsed file view into this screen's own field. */
    public FreeMissionConfirmDialog() {
        this.confirmButton = ScreenModels.pt(ScreenModels.parsedView(getClass()), "freeMissionConfirmButton");
    }

    /** Fixed confirm-button location of the free-mission confirmation popup. */
    public DTOPoint confirmButton() {
        return confirmButton;
    }
}