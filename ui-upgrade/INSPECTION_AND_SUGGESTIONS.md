# Studymate — UI Inspection & Upgrade Suggestions

> **Scope of this inspection:** Read-only. No workflow, navigation logic,
> backend, or functionality was changed. This document + the interactive
> templates in `ui-upgrade/index.html` are the only additions.
> The Android app in `app/` is untouched.

**App:** Studymate (Student Module Hub) · **Version:** 2.4.0 (versionCode 15)
**Package:** `org.studentmodulehub.app` · **Stack:** Kotlin + Jetpack Compose + Material 3 + Supabase
**Branch inspected:** `arena/df35d770-student-module-hub` from `35729fd`

---

## 1. What the app actually is today

A single-activity Compose app (`MainActivity.kt` → `HubApp`) with a hand-rolled
back-stack (`ui/Nav.kt`, unit-tested by `NavStackTest`). All data flows through
`Backend.kt` (Supabase Auth + Postgrest + Drive edge function). Nothing here
needs to change for a UI upgrade — the upgrade is purely presentational.

### Routes (29 in `Routes`, `ui/Nav.kt`)

| Group | Routes |
|---|---|
| Auth | `onboarding`, `welcome`, `login`, `register`, `forgot`, `reset` |
| Core tabs | `home`, `modules`, `favorites`, `downloads`, `profile` |
| Study flow | `moduleFolder` → `viewer` (Drive PDFs, thumbnails, 3-page previews) |
| Catalogue | `colleges` → `qualifications` → `moduleList` → `moduleRecord`, `search` |
| Services | `services`, `contact`, `moduleRequest`, `reviews`, `youtube`, `studentGuide` |
| Account / legal | `settings`, `admin`, `privacyPolicy`, `termsOfService`, `founderProfile` |

### Screens (9,599 lines of Kotlin)

| File | Screens |
|---|---|
| `screens/AuthScreens.kt` | Onboarding (3-page pager), Welcome, Login, Register, Forgot, Reset |
| `screens/HomeScreens.kt` | Home dashboard, Services, Contact, Request, Downloads, Favourites |
| `screens/ModulesScreens.kt` | Modules grid, Folder (breadcrumbs, search, Thumbnails/List, pagination), Viewer |
| `screens/CatalogueScreens.kt` | Colleges, Qualifications, Module list, Module record, Global search |
| `screens/ProfileScreens.kt` | Profile (avatar), Settings, Reviews/Admin wrappers, Founder |
| `screens/StudentGuideScreen.kt` | UNISA guide (searchable topics + quick links) |
| `AdminPanel.kt`, `YoutubeHub.kt`, `LegalScreens.kt` | Admin, YouTube (WebView), Privacy/Terms |

### Design system today (`ui/Theme.kt`, `ui/DesignSystem.kt`, `ui/ScreenComponents.kt`)

- Tokens: `Space` (2–32 dp, gutter 18 dp), `Radius` (chip 999 / small 12 / card 18 / panel 24), `TouchTarget` 48 dp.
- Components: `HubButton`, `HubSurface`, `HubTextField`, `HubDropdown`, `HubSearchField`, `HubChip/Badge`, `SectionHeader`, `HubStatePanel` (Loading/Empty/Error/Offline), `HubProgressBar`.
- Cards/rows: `ModuleGridCard`, `ModuleRow`, `CatalogueRow`, `ServiceTile`, `DocumentRow` (+ Drive thumbnail loader with disk cache).
- Artwork: 28 original WebP illustrations in `res/drawable-nodpi/` (hero, onboarding, empty/error/offline, auth, community). No stock imagery — keep this.

### What is already good (keep in any template)

- ✅ Real back-stack with per-entry state restoration (`SaveableStateProvider` per `Screen.key`) — Back unwinds `Viewer → Folder → Modules → Home` correctly.
- ✅ Designed loading / empty / error / offline states everywhere (`HubStatePanel`) — no blank screens.
- ✅ 48 dp touch targets, labelled actions, content descriptions.
- ✅ Cached catalogue, folder contents, thumbnails; downloads outside nav flow with live progress; max 2 concurrent downloads.
- ✅ Auth hardening (Keystore vault, PKCE deep link, Google Credential Manager + Custom Tabs fallback).
- ✅ In-app PDF preview + external open via `FileProvider`; update checker (`StudymateUpdater` + WorkManager).

---

## 2. Findings — why it does not yet feel like a "proper app"

### 🔴 P0 — Navigation: the bottom bar exists but is never shown

`HubBottomBar` is fully implemented in `ui/ScreenComponents.kt:243` (5 tabs:
Home / Modules / Favourites / Downloads / Profile, teal pill, 48 dp targets)
and `HubTab` + `showsBottomBar()` exist in `ui/Nav.kt` — **but `MainActivity.kt`
never adds it to the `Scaffold`**. The `Scaffold` only sets `topBar` +
`snackbarHost`. Primary navigation is therefore **drawer-only**: the user must
tap the hamburger in `HubTopBar` → `ModalNavigationDrawer` → `HubNavigationDrawer`
(10 text-only items, no icons) to switch tabs.

Consequences:

- It feels like a website / document browser, not a native app. Every other
  study app (Drive, Notion, Duolingo) uses a bottom bar for the 5 core tabs.
- The instrumented test `NavigationFlowTest.bottomBarSwitchesFiveTabsAndReturnsHome`
  clicks `"Modules tab"`, `"Downloads tab"` etc. — nodes that do not exist in
  the current UI. The test and the app have drifted apart.
- `HubTopBar` is crowded: back arrow *or* logo + title + search icon + hamburger,
  all on one 56 dp row. The drawer duplicates what a bottom bar should do.

**Fix (UI-only, no workflow change):** wire `HubBottomBar` into
`Scaffold(bottomBar = …)` gated by the existing `showsBottomBar(route)`,
demote the drawer to a "More" menu (Guide, Services, Contact, Settings,
Founder), keep the exact same `NavStack` / `switchTab` / `push` / `pop` calls.
All 4 templates in `index.html` show this pattern (variants differ in style).

### 🟠 P1 — Cards: five card types, one visual language

`ModuleGridCard`, `ModuleRow`, `CatalogueRow`, `ServiceTile`, `DocumentRow`
are all: white surface + 1 dp `Hairline` border + 18 dp radius + a single
icon well. There is no hierarchy between "module", "document", "service",
and "college" — the eye cannot scan the library.

Specific gaps:

- Every module uses the same `MenuBook` icon in a `NavyMist` well. A Study
  Guide, Assignment, Tutorial Letter and Past Paper are indistinguishable
  until you read the tiny teal category label in `DocumentRow`.
  The app already has category art (`category_study_materials`,
  `category_assignments`, `category_past_papers`, `category_research`) that
  is barely used.
- `DocumentRow` packs thumbnail + title + category + size + a full-width
  "Choose folder & download" button into one row — heavy for a list of 8.
  The primary action (Preview) and secondary action (Download) compete.
- `ServiceTile` chevrons are `Gold` — but `Gold` in `Theme.kt` is aliased to
  `#2563EB` (blue). See §3.
- No category colour-coding, no file-type badge hierarchy, no progress or
  "downloaded ✓" state on the card itself (progress lives in `FileMetaRow`).

**Fix:** introduce a card hierarchy per template — e.g. large module cards
with category art + code badge, compact document rows with PDF thumbnail +
category chip + overflow/download icon button, service tiles with tinted
icon wells per service. Same data, same callbacks (`onOpen`, `onToggleFavorite`,
`onDownload`, `onPreview`).

### 🟠 P1 — Home is a long scroll, not a dashboard

`HomeScreen` stacks: 196 dp hero → search bar → 4 quick tiles → stats strip →
Recent modules (horizontal) → community banner → 4 service tiles → admin tile.
A student lands, scrolls, and must remember where things are. Missing:

- **Continue studying** (last opened module/document) — the #1 pattern in study apps.
- **Categories** (Study Guides / Assignments / Past Papers / Tutorial Letters) as
  tappable chips that filter the library.
- **Recently viewed / Recently downloaded** grouping.
- Any sense of progress (e.g. "3 of 5 modules started", download storage used).

### 🟡 P2 — Colour & type identity is confused

`ui/Theme.kt` comments say "clean blue and slate", `docs/DESIGN_SYSTEM.md`
says "Academic Prestige: deep navy + gold", but the code says:

| Token | Actual value | Problem |
|---|---|---|
| `Navy` | `#08090B` | Near-black, not navy. Status/nav bars are black (`MainActivity`). |
| `Gold` | `#2563EB` | Actually blue. Used for stars, chevrons, progress, logo ring — so "gold" accents render blue. |
| `SoftGold` / `PaleGold` | `#DBEAFE` / `#EFF6FF` | Light blue tints, not gold. |
| `AccentText` | `#1D4ED8` | Blue. |
| Typography | All `SansSerif` | Docs promise serif display + sans UI; code has no serif. |

The result is a competent blue/slate app that *claims* a navy/gold prestige
identity it does not have. Any template must pick one identity and apply it
consistently (Template B does this properly; Templates A/C/D pick cleaner
identities).

### 🟡 P2 — Folder screen uses pagination buttons

`FolderScreen` pages documents 8-at-a-time with "Previous / Next" buttons and
"Page 1 of N". On a phone this feels like a desktop website. The standard
pattern is continuous `LazyColumn` (already used elsewhere) with the existing
search + category filter. The "Thumbnails / List" dropdown only changes
thumbnail size (`compact` flag) — it is not a real layout switch.

### 🟡 P2 — Persistent chrome on every screen

- `HubLegalFooter` (Privacy • Terms + "Established 2026") renders under
  *every* non-auth screen, eating vertical space.
- `HubFloatingContact` FAB (WhatsApp/Telegram/Email) floats on every screen,
  overlapping content and competing with the (missing) bottom bar.
- The `decor_wave` image is drawn behind every screen at 18% alpha — subtle,
  but it sits behind text.

These should move into Settings / Profile / a "More" sheet, or appear once
on Home — not on every screen.

### 🟡 P2 — Small polish gaps

- Settings reuses `Settings`/`MenuBook` icons for Privacy, Terms, Guide,
  Contact — icons do not match their rows.
- Downloads has no search, no storage-usage header, no swipe-to-delete,
  no "Open in…" chooser hint.
- No pull-to-refresh anywhere (Modules has a manual "Refresh" button).
- No skeleton loading — `HubStatePanel(Loading)` is a spinner + text.
- No dark mode, no dynamic colour, no large-text / font-scale check beyond
  the type scale.
- YouTube screen is two stacked `WebView`s (featured + 560 dp channel) —
  heavy; a native thumbnail list would be lighter (optional, Phase 3).

---

## 3. Suggestions — what to add (without touching workflow)

All suggestions below are **additive UI/features**. They reuse existing
`Backend` calls, `NavStack` routes, and callbacks. Nothing is removed or
re-routed.

### Phase 1 — "Proper app" foundation (do first, any template)

1. **Restore the bottom navigation bar** (5 tabs) in `Scaffold`; keep drawer
   as "More". Fixes P0, re-aligns `NavigationFlowTest`.
2. **Simplify the top bar:** logo/title + search + avatar (or back + title +
   overflow). Remove hamburger from the top bar when bottom bar is present.
3. **Card hierarchy:** module cards (art + code + updated), document rows
   (thumbnail + category chip + download icon), service tiles (tinted wells).
   Wire the existing `category_*.webp` art + `drivePdfCategory()` colours.
4. **Home restructure:** greeting + search → Continue studying → Categories
   chips → Recent modules → Services (grouped). Move legal footer + contact
   FAB off every screen.
5. **Continuous document list** in Folder (drop Previous/Next), real
   Grid/List toggle, category filter chips (Study Guide, Tutorial Letter,
   Assignment, Past Paper, Memorandum… — from `MaterialCategories`).
6. **Pull-to-refresh + skeleton loaders** on Modules / Folder / Catalogue.
7. **Fix the palette** in `Theme.kt` (real navy or real gold — pick per
   template) and add a serif display face if Template B is chosen.

### Phase 2 — Study experience (high value, medium effort)

8. **Continue studying / Recently viewed** (local prefs, like favourites).
9. **PDF viewer upgrades:** page indicator, bookmark, share, "downloaded ✓"
   state, reading position restore (viewer already restores via `Screen.viewer`).
10. **Download manager:** storage-used header, search, swipe-delete,
    pause/resume (extends existing progress map), "Open with…" hint.
11. **Global search upgrades:** recent searches, category filters, Drive +
    catalogue + documents in one results list (search already queries all three).
12. **Offline badge + offline library** grouping in Downloads.

### Phase 3 — Engagement & retention

13. **Notifications:** new module/material, request status, exam reminders
    (WorkManager already used for update checks — reuse the pattern).
14. **Study streak / goals / progress rings** (local, opt-in).
15. **Dark mode** (Template D is dark-first; others can add it in Phase 3).
16. **Reviews & request tracking:** show "Your requests" status in Profile;
    rating stars in Reviews (data already exists: `StudentReview`).
17. **Student Guide favourites + recent topics** (guide already searchable).
18. **Native YouTube list** (thumbnails + duration) instead of dual WebView.

### Phase 4 — Admin & growth (optional)

19. Admin analytics (views/downloads per module — needs a backend table).
20. Share module / share app deep links (`org.studentmodulehub.app://` already registered).
21. Widgets (favourites / continue studying) — needs `Glance`, new module.

---

## 4. The four templates (choose one)

Open **`ui-upgrade/index.html`** in a browser. It shows the *same* real
screens (Home, Modules, Folder/Documents, Downloads, Profile) in four
complete design languages, with a working phone mockup you can tap through.
Each template maps to concrete Kotlin files so implementation is mechanical:

| Template | Identity | Navigation | Best for | Effort |
|---|---|---|---|---|
| **A — Proper App (Material 3)** ⭐ Recommended | Clean blue, white cards, soft elevation | Bottom bar (5) + top search | Feels like a native Play Store app; safest upgrade | Low |
| **B — Academic Prestige** | Deep navy + real gold + serif display | Bottom bar + drawer "More" | Premium university brand; keeps current art | Medium |
| **C — Clean Library** | Minimal light, Drive/Notion-like, list-first | Top search + bottom bar (minimal) | Fastest scanning; study-focus, calm | Low–Medium |
| **D — Study OS (Dark)** | Dark dashboard, stats, progress | Bottom bar + centre search FAB | Wow factor, streaks, "continue studying" | Medium–High |

**Selected direction:** Template D — Study OS (Dark), confirmed by the user.
The implementation uses the dark navy/slate palette, blue actions, amber
highlights, dark cards, a five-destination bottom bar, and a clearer
"Continue studying" home section. Streak/progress values are not shown because
the app does not currently track that data; no sample metrics are fabricated.

---

## 5. What will NOT change (workflow guarantee)

- ✅ `NavStack`, `Routes`, back-stack rules, `NavStackTest` — untouched.
- ✅ `Backend.kt` (Supabase, Drive, downloads, auth) — untouched.
- ✅ Existing callbacks (`onOpenFolder`, `onDownload`, `onToggleFavorite`, …) — same signatures and behavior.
- ✅ Data, caching, thumbnails, update checker, admin, reviews — untouched.
- ✅ Package, versioning, signing, CI — untouched.

The UI layer changes `Theme.kt`, `DesignSystem.kt`, `ScreenComponents.kt`,
screen composables, and `MainActivity.kt` only to connect the already-defined
five-tab bar to existing tab actions. `Nav.kt` and its stack rules are unchanged;
no backend or study/download workflow was modified.
