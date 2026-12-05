# ChatGPT prompt — Home, navigation, and Admin upgrade

## Selected visual references

Open both images before changing code:

- `home-refresh-reference.png` — selected Home/dashboard concept, with the navigation drawer open.
- `admin-refresh-reference.png` — selected Admin control-center concept.

Use the references for visual hierarchy, component style, and organization. They are generated concepts, not captures of the live app; example counts, reading progress, chapter numbers, profile portraits, and status dots are illustrative and must not be copied as hard-coded app data.

## Ready-to-paste implementation prompt

> Upgrade the existing Studymate Android app in this repository using these selected visual references as the design target:
>
> - `ui-upgrade/home-refresh-reference.png`
> - `ui-upgrade/admin-refresh-reference.png`
>
> Do not create another mockup or replace the app with a prototype. Inspect the existing implementation and make the actual Jetpack Compose screens and interactions match these references as closely as possible.
>
> ### Fix the reported usability issues first
>
> 1. **Search must work.** Trace the visible Search button/FAB to the current search route and action. Make the control a real, accessible tap target that opens the existing search flow. Add or update a UI test proving it works; it must not be decorative.
> 2. **Profile avatar must work.** Add the top-corner profile avatar affordance shown in the Home reference and wire its click to the existing Profile route/action (`openProfile`). Use the saved avatar if available and the app’s existing initials/monogram fallback otherwise. Give it a useful content description and test the navigation.
> 3. **Keep the navigation drawer.** Do not remove or replace the hamburger/drawer. Make the menu affordance visible and reliable, and organize existing destinations into clear groups (Study, Support, Account, and Admin where appropriate). Keep Home, Modules, Favourites, Downloads, Student Guide, Services, Contact, Profile, Settings, About, and Admin functionality reachable. Only show admin destinations to authorized admins. Ensure selecting an item opens the same existing route/action and closes the drawer.
>
> ### Home screen target
>
> Follow `home-refresh-reference.png`: greeting/profile area; compact real-data statistic tiles; a prominent Continue Studying module card; a short Recent Modules list; and the blue central Search action integrated with the bottom navigation. Remove the current long stack of repeated quick tiles and service links from the main Home flow. Put secondary services and tools in the retained drawer or a clear Student Services destination instead. Keep essential actions reachable and preserve the current five primary destinations: Home, Modules, Favourites, Downloads, Profile. The central Search action is additional and must call the existing search flow; it must not replace a destination.
>
> The Home image shows the drawer open to demonstrate that secondary destinations remain available. Implement a clean, grouped drawer consistent with that visual, not a permanently open panel.
>
> ### Admin control-center target
>
> Follow `admin-refresh-reference.png` for a serious, mobile-first Admin landing screen: clear title/back navigation, a real search/control entry if it can filter existing destinations, and grouped, scannable operation cards with concise subtitles and obvious actions. Organize the existing admin areas, including:
>
> - Student accounts
> - Telegram collection / module search / groups / live diagnostics
> - Cloud storage (Google Drive, MEGA1, MEGA2)
> - Drive module folders
> - Module catalogue and archived catalogue
> - Featured YouTube/media
>
> Keep the card actions connected to the current Admin sections and backend calls. Do not invent health indicators, queued-job totals, storage amounts, student counts, status dots, or other data. Any status displayed must be driven by existing live state. Keep the existing detailed Telegram workflows and diagnostics available; redesigning the landing page must not hide or remove them.
>
> ### Visual system
>
> Use the selected Template D Study OS appearance throughout these screens: deep navy background, bluish-slate cards, bright blue primary actions and restrained glow, light high-contrast text, cool-gray secondary labels, and small amber highlights. Match the references’ layout hierarchy, card density, spacing, radii, icon scale, and bottom navigation as closely as the Compose app permits. Use the actual user avatar or monogram fallback—not a stock/generated face.
>
> ### Hard workflow constraints
>
> This is a UI/navigation-accessibility upgrade, not a backend redesign. Preserve the existing authentication, Supabase, Google sign-in, Drive listing, downloads, PDF preview, caching, update checks, role checks, Telegram collection, storage routing, catalogue editing, and all current Admin actions. Keep existing callbacks and data sources wherever possible. Do not change `Backend.kt`, database schema, Supabase functions, or core route/back-stack behavior in `ui/Nav.kt`. If a change to a workflow or route is genuinely required, stop and explain why before making it.
>
> Bind the visual elements to real existing data. The sample values in the images (for example 8 modules, 3 saved items, 12 offline files, reading percentages, chapter numbers, status dots) are not authoritative. The app does not currently track reading progress or study streaks; do not display fabricated values or create new backend work for them. Omit unsupported metrics or replace them with truthful existing data while retaining the layout’s visual balance.
>
> ### Inspect, implement, verify
>
> 1. Inspect the current Home, MainActivity Scaffold, `HubTopBar`, `HubBottomBar`, `HubNavigationDrawer`, `Nav.kt`, Profile route, and all sections in `AdminPanel.kt`. Trace each visible click to its callback before changing it.
> 2. Implement the Home, drawer, Profile shortcut, Search action, bottom navigation presentation, and Admin landing view using existing app routes and operations.
> 3. Add tests for Search opening the existing search screen, avatar opening Profile, drawer destinations remaining reachable, and Admin cards opening their existing sections. Preserve the existing back-stack tests.
> 4. Run `testDebugUnitTest` and `assembleDebug`; run instrumented navigation tests if an emulator is available. Fix regressions caused by this change.
> 5. Compare the resulting screens against both reference images and make focused visual corrections. Finish with a concise changed-files summary, test/build results, and any differences caused by data that the app does not currently track.
>
> Do not stop after changing colors. Make the reported controls genuinely clickable, restore and organize the drawer, simplify Home, and give Admin a coherent control-center landing screen while keeping all existing workflows intact.
