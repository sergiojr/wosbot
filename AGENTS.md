# WosBot — project facts for future sessions (repo file, English only)

## Module roles
- `wos-serv` — main module: tasks, helpers, screen model.
- `wos-hmi` — NOT a class library: it is the UI application the user runs; it also manages execution settings. `wos-hmi/target` holds the current build used for verification (contains db files with the current settings); `wos-hmi/log` holds runtime logs to inspect when troubleshooting a program problem. `wos-ot`, `wos-persitence`, `wos-utiles` are class libraries.

## Left menu (current architecture)
- Menu structure is data-driven in `wos-serv/src/main/resources/screen/left-menu.json`: hierarchy `menu.tabs[]` (Tab: code/name/area/scroll/items) + `coords` registry (areas/points resolved by mnemonic code). Tabs are ordered by their click-area X (cityTab, wildernessTab, dailyTab); City items in screen order (infantryCamp, lancerCamp, marksmanCamp, researchCenter, warAcademy, expertTraining).
- `serv/screen/LeftMenu` — pure data model (no behavior). `serv/screen/LeftMenuLoader` — parses the JSON DOM without external dependencies. `serv/task/helper/LeftMenuHelper` — behavior: `open(tabCode)` (tab chosen by mnemonic code from the structure, no boolean overload), `close()`, universal `openAndTapShortcut(MenuItem)` (opens the item's owning tab, scrolls per that tab's scroll config from the structure, searches all template matches, sorts top-to-bottom by Y and taps the item's 1-based `occurrence` declared in the JSON; requires at least that many matches — no fallback to the last one; taps at found.x+100 `SHORTCUT_TAP_OFFSET_X`). After exhausting scrolls the helper logs one unified `logger.error("Left menu item not found: <name> (occurrence N)")` — tasks no longer log their own not-found lines.
- `LeftMenu.MenuItem` carries `occurrence` (default 1). `warAcademy` shares the Research Center template with `occurrence: 2` (the second/bottommost match) — intent lives in data, not code.
- `CommonGameAreas` LEFT_MENU_* coordinate constants were removed (zones/points come from the structure); `ButtonConstants.LEFT_MENU*` remain (UpgradeBuildingsTask).
- JSON validity: parse with `Get-Content -Raw | ConvertFrom-Json` after editing.

## Build verification (options; pick by environment — see AGENTS.local.md)
- This repository has a `pom.xml` (maven multi-module), but whether `mvn` works depends on the user's environment. The reliable verification used while developing the left-menu task was wos-serv compilation against the Eclipse/m2e classpath:
  - collect all jars from `<user-home>/.m2/repository/**/*.jar` plus `target/classes` of sibling modules (wos-hmi, wos-ot, wos-persitence, wos-utiles);
  - `javac -encoding UTF-8 -cp <cp> -d wos-serv/target/classes wos-serv/src/main/java/**/*.java` via an argfile (`javac @%TEMP%\wosbot\javac_args.txt`, one arg per line) because the Windows command line hits the length limit; helper script: `wos-serv/scripts/compile_wos_serv_classpath.ps1`.
  - caveat: the classpath may include slf4j *sources* jars; javac then exits 1 with a non-fatal `[removal] SecurityManager` warning. Verify by counting `error:` lines excluding `warning:` in the log (target: 0), not by the exit code.
- Keep file encoding UTF-8 without BOM; when writing commit messages from PowerShell use `[IO.File]::WriteAllText(path, text, UTF8Encoding($false))` (a BOM leaks into the subject otherwise).

## Session / process hygiene
- Branch flow: do ALL work on a separate `feature/*` branch — never commit directly to `dev` (small cleanups/doc fixes included). Create the branch before editing (`git checkout -b feature/...` from `dev`; uncommitted working-tree changes carry over automatically), make the edits, then commit on the feature branch. Leave `dev` untouched; do not merge/squash into `dev` unless the user explicitly asks (squash commits only when asked; separate commits otherwise). Before a commit remove `.git/index.lock` (appears from parallel git processes) and run the whole commit in one sequential PowerShell call to avoid the lock race. After committing on `feature/*`, delete any accumulated `refs/cline/checkpoints` refs (+ the empty `.git\refs\cline` folder).
- Session checkpoint refs (`refs/cline/checkpoints/*`) are created by the agent harness while files are changed but NOT committed. On `dev` this is expected (incremental commits in a public branch are bad, so edits stay uncommitted between squashes) — harmless, but delete them before leaving the tree if they bother you (one-liner in `AGENTS.local.md`). On `feature/*` branches the normal flow is to commit each change, so checkpoint refs should not accumulate; if any appear after a commit, delete the same way.
- Do not commit generated `**/bin`, `*.classpath`, javac logs, `log/`, `temp/` (see .gitignore).

## Code facts (stable across environments)
- `wos-ot/.../EnumTemplates`-style enums are auto-generated from `templates.csv` by path-hierarchy rules; do not hand-write enum entries with dots or non-hierarchical paths; layout enums (actionBars/equipment/navigation) also come from CSV.
- `EmulatorManager.launchWithoutDebugger(String)` exists in the repo; `enableScreenLocationByADB` does NOT exist in the repo (do not call/reference).
- `DelayedTask` changed: `reschedule()` takes no argument (was `reschedule(int minutes)`) — reminder about broken signatures across tasks.
- The working adb path, the javac version and any absolute paths are machine-specific: keep them in `AGENTS.local.md` (gitignored), never here.