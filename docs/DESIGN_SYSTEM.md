# Student Module Hub 2.0 — Design System ("Academic Prestige")

One identity, applied to every screen. Deep navy foundation, rich blue
primary actions, gold academic accents, teal interactive highlights, white
and soft neutrals for readability.

## Colour tokens (`ui/Theme.kt`)

| Token | Hex | Role |
|---|---|---|
| Navy | #0B1F3A | foundation: app bar, hero panels, dark tiles |
| NavyDeep | #06101F | deepest scrim |
| NavySecondary | #14304F | secondary navy surfaces, gradients |
| NavyElevated | #1B3C60 | elevated navy panels |
| NavyMist | #E8EEF6 | navy-tinted background for icon wells |
| Gold | #C8A24A | academic identity accent, app-bar actions |
| SoftGold | #E8CE93 | gold text on navy |
| PaleGold | #FBF3DE | warm badge background |
| AccentText | #8A6A1E | gold that stays legible on white (section labels) |
| Blue | #1E56A0 | primary action colour |
| BlueBright | #2A6FD6 | interactive highlights |
| BlueMist | #E7EFFB | primary-tinted background |
| Teal | #0F7A6C | **selected** interactive state (bottom bar, categories) |
| TealMist | #E1F2EF | teal-tinted background |
| Ink | #101828 | primary text on light |
| Pale | #F6F8FB | page background |
| Surface | #FFFFFF | cards |
| Muted | #55657D | secondary text |
| Hairline | #DCE3EE | card borders, dividers |
| Success / Warning / Danger + Mists | — | status states (never colour alone: always paired with label + icon) |

Contrast: text on Surface uses Ink/Navy (≥ 12:1), secondary text Muted (≈ 5.4:1),
gold is never used for body text on white (AccentText instead). Selected states
pair the teal colour with weight, an indicator pill and a label change.

## Typography

Serif (display/headlines) + sans (UI) — `HubTypography`:

- `displaySmall/headlineLarge/Medium/Small`: serif bold 32/27/23/20 sp — screen
  titles and hero statements.
- `titleLarge/Medium/Small`: sans 18/15/13 sp semibold — card and row titles.
- `bodyLarge/Medium/Small`: sans 15/14/12 sp, line-height ≥ 1.4 — body text.
- `labelLarge/Medium/Small`: sans 14/12/11 sp semibold — buttons, badges, tabs.

## Spacing, radii, targets (`Space`, `Radius`, `TouchTarget`)

- Scale: 2/4/8/12/16/20/24/32 dp; page gutter 18 dp.
- Radii: chips 999 (pill), small 12 (buttons/inputs), card 18, panel 24.
- Touch targets: every interactive element ≥ 48 dp (rows, icon buttons, tab
  items, star toggles).

## Components (`ui/DesignSystem.kt`)

- **HubButton** — Primary (blue), Secondary (white + hairline border), Quiet
  (text-level), Danger; loading spinner state, disabled alpha, icon slot.
- **HubSurface** — card: white, 1 dp hairline border, 18 dp radius, no drop
  shadow (restrained depth).
- **HubTextField** — labelled input: 12 dp radius, blue focus ring, inline
  error/helper, password reveal.
- **HubDropdown** — selector with popup: opens on tap, closes on selection or
  outside tap, marks the selected option (blue + semibold), clamped width.
- **HubSearchField** — pill search input with clear button.
- **HubChip / HubBadge** — pill selectors and small labels.
- **SectionHeader** — title + optional subtitle + inline action link.
- **HubStatePanel** — the four designed states:
  - Loading: spinner + explanation
  - Empty: `state_empty` illustration + guidance
  - Error: `state_error` illustration + human message + retry
  - Offline: `state_offline` illustration + retry
- **HubProgressBar / InlineProgress** — download progress (determinate when
  the server reports size, indeterminate otherwise).
- **HubButton variants never leave a dead state** — every button in the app
  has a real action.

## Navigation design

- **Top bar** (`HubTopBar`): navy, 56 dp, back arrow (when the stack can pop),
  white title (current destination), gold search action on catalogue screens
  only — no icon clutter.
- **Bottom bar** (`HubBottomBar`): five destinations — Home, Modules,
  Downloads, Services, Profile — 60 dp rows, 56×30 dp teal indicator pill,
  teal icon + navy semibold label when selected; hidden on authentication and
  immersive screens; sits above the navigation bar inset (never overlaps).
- **Back contract** (`ui/Nav.kt`, tested by `NavStackTest`):
  `Viewer → Folder(s) → Modules → Home` unwinds in reverse; repeated
  destinations are not pushed twice; tab switches replace the tab entry
  instead of stacking; root exit requires a second back press within 2.2 s
  (toast explains), authentication roots exit normally; the back gesture
  closes the document viewer before its parent screen.
- **State restoration**: each back-stack entry renders inside its own
  `SaveableStateProvider`, so scroll position, search query, filter and sort
  selections survive navigate-away and back, including configuration changes.

## Per-section character

- Home: navy hero + gold brand + quick tiles (navy) — "dashboard".
- Modules: white cards, navy icon wells, gold stars — "library".
- Documents: PDF thumbnails, teal category labels, blue progress — "study".
- Services: teal icon wells — "support".
- Profile: navy monogram art + gold ring — "identity".
- Auth: navy gradient with the university arch artwork — "gateway".
