# ChatGPT prompts — implement the selected Template D design

The Template D reference images are in this folder:

- `template-d-home.png`
- `template-d-modules.png`
- `template-d-folder.png`
- `template-d-downloads.png`
- `template-d-profile.png`

These are generated visual references, not screenshots of the current app. Their names, counts, streaks, pages, and progress percentages are illustrative; use real app data and do not hard-code them.

## Prompt 1 — Main implementation

Copy and paste this prompt into ChatGPT with the repository available:

> You are upgrading the existing Studymate Android app in this repository. First inspect the codebase and open all five reference images in `ui-upgrade/`: `template-d-home.png`, `template-d-modules.png`, `template-d-folder.png`, `template-d-downloads.png`, and `template-d-profile.png`. Treat these images as the visual source of truth. Implement the selected **Template D — Study OS** in the real Jetpack Compose app; do not merely produce another mockup or a generic dark theme.
>
> ### Visual target
> Reproduce the reference system consistently: deep navy page background; bluish-slate rounded cards; bright electric-blue actions, progress accents and soft glow; white primary text; muted cool-gray secondary text; and restrained amber accents. Match the reference phone layout, card hierarchy, spacing, typography, icon scale, corner radii, and navigation placement as closely as the existing app architecture allows.
>
> The Home screen should follow the supplied image’s hierarchy: greeting/profile area; compact statistic tiles; a prominent Continue Studying card; Recent Modules cards; and the raised circular Search action integrated with the bottom navigation. The Modules, Folder, Downloads/Files, and Profile screens should use the corresponding supplied references, not invent a different layout. Keep secondary screens visually consistent through the shared theme and components.
>
> ### Preserve the app
> This is a **UI-only redesign**. Do not alter authentication, Supabase or Google sign-in, Drive requests, download/save behavior, caching, PDF preview, update checks, admin/review behavior, routes, or back-stack rules. Preserve current callbacks and data flow. Do not change `Backend.kt` or `ui/Nav.kt` unless an unavoidable UI integration requires it; if so, explain the need before changing navigation logic. Do not remove any existing destination or workflow.
>
> The app’s existing primary routes include Home, Modules, Favourites, Downloads, and Profile; secondary routes are available through the drawer. The reference uses Home, Modules, a central Search FAB, Files, and Profile. Map “Files” to the existing Downloads route and Search to the existing search action. Keep Favourites reachable from its existing route (for example, via the existing Home statistic tile and drawer); do not discard its functionality just to copy the picture.
>
> ### Use truthful data
> Bind labels and counts to data the app already has. The numbers and student/module names in the reference images are examples only. The current app does not track study streaks, pages read, or module-completion percentages: **do not fabricate those metrics or display fixed sample progress**. If a metric has no real source, omit it or use that space for truthful information without claiming progress. Do not create new backend tables, services, or workflows for this visual pass.
>
> ### Likely UI files
> Inspect and update the appropriate existing files, particularly `ui/Theme.kt`, `ui/DesignSystem.kt`, `ui/ScreenComponents.kt`, `screens/HomeScreens.kt`, `screens/ModulesScreens.kt`, `screens/ProfileScreens.kt`, and the Scaffold wiring in `MainActivity.kt`. Reuse the existing Compose/Material 3 patterns where possible. Keep touch targets accessible, text readable, and light/dark colors contrast-safe. Do not add placeholder buttons that have no action.
>
> ### Work and verification
> 1. Inspect the current implementation and map each visual element to real data/actions before editing.
> 2. Implement the main five screens to closely match the reference images while preserving current workflows.
> 3. Add or update UI/navigation tests only where needed; keep the existing navigation contract intact.
> 4. Run `testDebugUnitTest`, `assembleDebug`, and the instrumented navigation tests if an emulator is available. Fix failures caused by this change.
> 5. Finish with a concise report listing changed files, tests/build results, and any visual differences that remain because the app does not have a corresponding data source.
>
> Do not stop after changing colors. The goal is to make the real app screens look like the supplied Template D references, within the truthful-data and no-workflow-change constraints above.

## Prompt 2 — Visual comparison and polish

Use this after Prompt 1 has been implemented and the app can be run or screens captured:

> Compare the current Studymate Android screens against the five Template D reference images in `ui-upgrade/`. Review Home, Modules, a module Folder, Downloads/Files, and Profile one screen at a time. Identify concrete mismatches in layout, hierarchy, spacing, card shape, typography, icon treatment, palette, and bottom navigation. Make focused UI-only corrections so the app looks as close as possible to the references. Preserve all existing navigation, callbacks, and workflows. Never hard-code the example streak, counts, page number, or progress shown in an image; use only truthful live values and omit unsupported metrics. Run the relevant tests/build after the corrections and report what changed.
