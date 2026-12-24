package cl.camodev.wosbot.serv.screen.events.mobilization;

import cl.camodev.wosbot.ot.DTOArea;
import cl.camodev.wosbot.ot.DTOPoint;
import cl.camodev.wosbot.serv.screen.ScreenModels;

import java.util.Map;

/**
 * Alliance Mobilization event overview screen - the screen reached after
 * navigating to the event via NavigationHelper (kept out of this class on
 * purpose).
 *
 * <p>This screen owns its structure: the fields below are parsed in the
 * constructor from overview.json via the repo-wide
 * {@link ScreenModels#parsedView(Class)} file cache (one parsed file view per
 * resource, shared by all screens; no per-event loader). The coords registry
 * stores area-typed entries for the OCR regions (one area object per region
 * instead of topLeft/bottomRight point pairs); runtime-relative areas
 * ({@link #pointsOcrArea(DTOPoint)}, {@link #runningTaskSearchArea(DTOPoint)})
 * are composed here from JSON offsets. Coords-less elements located by
 * template matching are exposed as {@link ScreenModels.TemplateSearchSpec} /
 * {@link ScreenModels.TemplateListSearchSpec} descriptors from the same JSON
 * (overview.json templateSearches): the 200%/120% bonus indicators, the
 * task-type detection template list and its proximity deltas
 * ({@link #taskTypeMaxDeltaX()}/{@link #taskTypeMaxDeltaY()}), the running-task
 * timer bar search (offsets from offsets.runningTask), the completed-task
 * indicator, the free-mission button (expected point + tolerance stay area
 * accessors) and the monuments open button (AM_ALLIANCE_MONUMENTS is matched
 * on the overview, so its descriptor lives here). The screen hands descriptors
 * to the task - it performs the template searches; the screen owns its shape,
 * its data and its own cache. Future per-screen state (open delay, validation,
 * navigation edges) belongs on this instance, not in static bags.</p>
 *
 * @author WoS Bot
 * @see ScreenModels
 */
public final class OverviewScreen {

    
    /** Attempts-counter OCR region (overview.json coords.attemptsCounterArea). */
    private final DTOArea attemptsCounterArea;
    /** Expected position of the free-mission (+1 attempt) button (overview.json coords.freeMissionExpectedPoint). */
    private final DTOPoint freeMissionExpectedPoint;
    /** Match tolerance (px) for the free-mission button vs its expected position. */
    private final int freeMissionTolerance;
    /** Left task-availability-timer OCR region (one area object). */
    private final DTOArea leftTaskAvailabilityTimerArea;
    /** Right task-availability-timer OCR region (one area object). */
    private final DTOArea rightTaskAvailabilityTimerArea;
    /** OCR area of the left mission-slot cooldown timer. */
    private final DTOArea leftMissionCooldownArea;
    /** OCR area of the right mission-slot cooldown timer. */
    private final DTOArea rightMissionCooldownArea;
    /** Horizontal split (px) selecting the left/right mission-cooldown areas by the bonus indicator location. */
    private final int missionAreaSplitX;
    /** pointsOcr offsets/area (overview.json offsets.pointsOcr); composed into pointsOcrArea(DTOPoint). */
    private final int pointsOcrOffsetX, pointsOcrOffsetY, pointsOcrAreaWidth, pointsOcrAreaHeight;
    /** task-type proximity deltas (overview.json offsets.taskType). */
    private final int taskTypeMaxDeltaX, taskTypeMaxDeltaY;
    /** running-task timer bar offsets/area (overview.json offsets.runningTask); composed into runningTaskSearchArea. */
    private final int runningTaskOffsetX, runningTaskOffsetY, runningTaskAreaWidth, runningTaskAreaHeight;
    /** Coords-less template-search descriptors (overview.json templateSearches). */
    private final ScreenModels.TemplateSearchSpec bonus200PercentSearchSpec;
    private final ScreenModels.TemplateSearchSpec bonus120PercentSearchSpec;
    private final ScreenModels.TemplateListSearchSpec taskTypeDetectionSearchSpec;
    private final ScreenModels.TemplateSearchSpec runningTaskBarSearchSpec;
    private final ScreenModels.TemplateSearchSpec completedIndicatorSearchSpec;
    private final ScreenModels.TemplateSearchSpec freeMissionButtonSearchSpec;
    private final ScreenModels.TemplateSearchSpec monumentsOpenButtonSearchSpec;

    /** Parse the overview section from the shared parsed file view into this screen's own fields. */
    public OverviewScreen() {
        ScreenModels.Parsed f = ScreenModels.parsedView(getClass());
        Map<String, Object> ov = f.root();
        Map<String, Object> offsets = ScreenModels.map(ov, "offsets");
        Map<String, Object> pointsOcr = ScreenModels.map(offsets, "pointsOcr");
        Map<String, Object> taskType = ScreenModels.map(offsets, "taskType");
        Map<String, Object> runningTask = ScreenModels.map(offsets, "runningTask");
        Map<String, Object> templateSearches = ScreenModels.map(ov, "templateSearches");
        this.attemptsCounterArea = ScreenModels.area(f, "attemptsCounterArea");
        this.freeMissionExpectedPoint = ScreenModels.pt(f, "freeMissionExpectedPoint");
        this.freeMissionTolerance = ScreenModels.num(ov, "freeMissionTolerance");
        this.leftTaskAvailabilityTimerArea = ScreenModels.area(f, "leftTaskAvailabilityTimerArea");
        this.rightTaskAvailabilityTimerArea = ScreenModels.area(f, "rightTaskAvailabilityTimerArea");
        this.leftMissionCooldownArea = ScreenModels.area(f, "leftMissionCooldownArea");
        this.rightMissionCooldownArea = ScreenModels.area(f, "rightMissionCooldownArea");
        this.missionAreaSplitX = ScreenModels.num(ov, "missionAreaSplitX");
        this.pointsOcrOffsetX = ScreenModels.num(pointsOcr, "x");
        this.pointsOcrOffsetY = ScreenModels.num(pointsOcr, "y");
        this.pointsOcrAreaWidth = ScreenModels.num(pointsOcr, "width");
        this.pointsOcrAreaHeight = ScreenModels.num(pointsOcr, "height");
        this.taskTypeMaxDeltaX = ScreenModels.num(taskType, "maxDeltaX");
        this.taskTypeMaxDeltaY = ScreenModels.num(taskType, "maxDeltaY");
        this.runningTaskOffsetX = ScreenModels.num(runningTask, "x");
        this.runningTaskOffsetY = ScreenModels.num(runningTask, "y");
        this.runningTaskAreaWidth = ScreenModels.num(runningTask, "width");
        this.runningTaskAreaHeight = ScreenModels.num(runningTask, "height");
        this.bonus200PercentSearchSpec = ScreenModels.singleSearchSpec(templateSearches, "bonus200Percent");
        this.bonus120PercentSearchSpec = ScreenModels.singleSearchSpec(templateSearches, "bonus120Percent");
        this.taskTypeDetectionSearchSpec = ScreenModels.listSearchSpec(templateSearches, "taskTypeDetection");
        this.runningTaskBarSearchSpec = ScreenModels.singleSearchSpec(templateSearches, "runningTaskBar");
        this.completedIndicatorSearchSpec = ScreenModels.singleSearchSpec(templateSearches, "completedIndicator");
        this.freeMissionButtonSearchSpec = ScreenModels.singleSearchSpec(templateSearches, "freeMissionButton");
        this.monumentsOpenButtonSearchSpec = ScreenModels.singleSearchSpec(templateSearches, "monumentsOpenButton");
    }

    /** Attempts-counter OCR region as a single area object. */
    public DTOArea attemptsCounterArea() {
        return attemptsCounterArea;
    }

    /** Expected position of the free-mission (+1 attempt) button on the overview. */
    public DTOPoint freeMissionExpectedPoint() {
        return freeMissionExpectedPoint;
    }

    /** Match tolerance (px) for the free-mission button vs its expected position. */
    public int freeMissionTolerance() {
        return freeMissionTolerance;
    }

    /** Left task-availability-timer OCR region (one area object). */
    public DTOArea leftTaskAvailabilityTimerArea() {
        return leftTaskAvailabilityTimerArea;
    }

    /** Right task-availability-timer OCR region (one area object). */
    public DTOArea rightTaskAvailabilityTimerArea() {
        return rightTaskAvailabilityTimerArea;
    }

    /** OCR area of the left mission-slot cooldown timer. */
    public DTOArea leftMissionCooldownArea() {
        return leftMissionCooldownArea;
    }

    /** OCR area of the right mission-slot cooldown timer. */
    public DTOArea rightMissionCooldownArea() {
        return rightMissionCooldownArea;
    }

    /** Mission-cooldown OCR area selected by the bonus indicator location. */
    public DTOArea missionCooldownArea(DTOPoint bonusLocation) {
        return bonusLocation.getX() < missionAreaSplitX
                ? leftMissionCooldownArea
                : rightMissionCooldownArea;
    }

    /** "Left"/"Right" side name for logging, derived from the bonus indicator location. */
    public String missionSideName(DTOPoint bonusLocation) {
        return bonusLocation.getX() < missionAreaSplitX ? "Left" : "Right";
    }

    /** OCR area holding the points value, computed relative to the bonus indicator. */
    public DTOArea pointsOcrArea(DTOPoint bonusLocation) {
        DTOPoint topLeft = new DTOPoint(
                bonusLocation.getX() + pointsOcrOffsetX,
                bonusLocation.getY() + pointsOcrOffsetY);
        DTOPoint bottomRight = new DTOPoint(
                topLeft.getX() + pointsOcrAreaWidth,
                topLeft.getY() + pointsOcrAreaHeight);
        return new DTOArea(topLeft, bottomRight);
    }

    /** Max horizontal distance (px) from the bonus indicator for a task-type match. */
    public int taskTypeMaxDeltaX() {
        return taskTypeMaxDeltaX;
    }

    /** Max vertical distance (px) from the bonus indicator for a task-type match. */
    public int taskTypeMaxDeltaY() {
        return taskTypeMaxDeltaY;
    }

    /** Template-search area for the running-task timer bar, relative to the bonus indicator. */
    public DTOArea runningTaskSearchArea(DTOPoint bonusLocation) {
        DTOPoint topLeft = new DTOPoint(
                bonusLocation.getX() + runningTaskOffsetX,
                bonusLocation.getY() + runningTaskOffsetY);
        DTOPoint bottomRight = new DTOPoint(
                topLeft.getX() + runningTaskAreaWidth,
                topLeft.getY() + runningTaskAreaHeight);
        return new DTOArea(topLeft, bottomRight);
    }

    /** Search descriptor for the 200% bonus indicator (coords-less template search). */
    public ScreenModels.TemplateSearchSpec bonus200PercentSearchSpec() {
        return bonus200PercentSearchSpec;
    }

    /** Search descriptor for the 120% bonus indicators (coords-less template search, up to 2 results). */
    public ScreenModels.TemplateSearchSpec bonus120PercentSearchSpec() {
        return bonus120PercentSearchSpec;
    }

    /** List of task-type templates to scan near the bonus indicator (threshold/limits from JSON). */
    public ScreenModels.TemplateListSearchSpec taskTypeDetectionSearchSpec() {
        return taskTypeDetectionSearchSpec;
    }

    /** Search descriptor for the running-task timer bar (template + threshold + delay; relative area composed on call). */
    public ScreenModels.TemplateSearchSpec runningTaskBarSearchSpec() {
        return runningTaskBarSearchSpec;
    }

    /** Search descriptor for the completed-task indicator. */
    public ScreenModels.TemplateSearchSpec completedIndicatorSearchSpec() {
        return completedIndicatorSearchSpec;
    }

    /** Search descriptor for the free-mission button (expected point/tolerance remain separately in the JSON coords). */
    public ScreenModels.TemplateSearchSpec freeMissionButtonSearchSpec() {
        return freeMissionButtonSearchSpec;
    }

    /** Search descriptor for the monuments open button, searched on the overview (coords-less, found by AM_ALLIANCE_MONUMENTS). */
    public ScreenModels.TemplateSearchSpec monumentsOpenButtonSearchSpec() {
        return monumentsOpenButtonSearchSpec;
    }
}