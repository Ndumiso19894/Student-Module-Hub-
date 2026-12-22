# Scholentra Academic — Design System

Approved direction from the Google Stitch project: https://stitch.google.com/projects/8190515921406346732

## Principles
- Crisp, low-data, architectural interface across responsive web and native Android.
- Cobalt primary actions and sage-green secondary accents.
- Flat surfaces, 1 px borders, restrained motion, no decorative photography.
- No gold, yellow or amber brand accents.
- No AI tutor/chat. Student Assistant remains curated guidance and official links.
- Preserve all current backend services, user data, permissions and workflows.

## Colour tokens

| Token | Hex | Role |
|---|---|---|
| Primary / cobalt | #0037B0 | Primary actions, active links, focus rings |
| Primary container | #1D4ED8 | Hover and strong selected states |
| Primary soft | #E0E7FF | Icon wells and selected surfaces |
| On primary | #FFFFFF | Text/icons on cobalt |
| Secondary / sage | #176B4B | Secondary actions and positive states |
| Secondary container | #D1FAE5 | Sage-tinted surfaces |
| Background | #FAF8FF | Main page background |
| Surface | #FFFFFF | Cards, fields and panels |
| Surface low | #F3F2FE | Subtle grouped areas |
| Surface container | #EDEDF9 | Nested surfaces |
| Ink | #1A1B23 | Primary text |
| Muted | #434655 | Secondary text |
| Muted light | #747686 | Supporting labels |
| Outline variant | #C4C5D7 | Card borders and dividers |
| Dark surface | #11131B | Footer and dark panels |
| Info | #0369A1 | Informational states |
| Error | #BA1A1A | Errors only |

Amber may remain only for semantically meaningful warning states; it is not a brand accent.

## Typography
- Display/headings: Outfit, 600–700.
- Body/UI: Geist, 400–600.
- Module codes, credits, file sizes and dates: Geist Mono, 500, tabular numerals.
- Web fallback: Plus Jakarta Sans / Inter / system sans-serif.
- Android currently uses platform sans-serif to avoid runtime font downloads and preserve offline readability.

## Spacing, radii and interaction
- 4 px base grid: 4, 8, 12, 16, 24 and 32 px.
- Web max-width 1280 px; page margin 24 px desktop and 16 px mobile.
- Android gutter 16 dp.
- Radii: 4 px small, 6 px default, 8 px large.
- Minimum touch target: 48 dp Android; 44 px web.
- State transitions 100 ms; surface transitions 150 ms. Honour reduced-motion preferences.

## Layout guidance
### Website
- Public navigation in one row: Home, Modules, UNISA catalogue, Student guides, Services and Sign in.
- Signed-in workspace may use a 240 px left navigation rail.
- Module discovery and search are the first major homepage action.
- Guides remain available below module discovery and in Student Guides navigation.
- Preserve Google Drive and every supported MEGA storage filter.
- Responsive layouts collapse to one column on narrow screens.

### Android
- Native Jetpack Compose, not embedded website HTML.
- Preserve existing tested navigation/back-stack contract and destinations.
- Keep existing five-destination navigation and central search action where implemented; Stitch's four-tab mock is not permission to remove Downloads or Services.
- Use low-data surfaces and avoid large decorative image banners.
- Preserve folders, viewer, download progress, favorites, services, profile and admin routes.

## Stitch screen mapping

| Stitch screen | Existing target |
|---|---|
| Web — Public Homepage | docs-site/index.html and homepage CSS/JS |
| Web — Module Library & Search | docs-site/modules.html, study-library.css and related JS |
| Web — Sign In | docs-site/account.html and Supabase/Google auth scripts |
| Web — Student Dashboard | docs-site/dashboard.html, portal.css and portal.js |
| Android — Home & Library | HomeScreens.kt and ModulesScreens.kt |
| Android — Student Dashboard | Existing student workspace routes and Compose components |

Stitch's example student names, module counts, credits, dates, files and orders are illustrative placeholders. Never hardcode them; bind all displayed data to existing Supabase, Drive, MEGA and local app sources.

## Existing functionality to preserve
- Supabase authentication, sessions, RLS and role-gated administration.
- Google sign-in.
- PayFast checkout, ITN verification and paid-order tracking.
- Telegram module collection and its progress/history.
- Google Drive and MEGA storage routing and module folder data.
- Qualification and module catalogue.
- Module requests, downloads and document preview.
- Academic progress, exam dates, study planner, focus sessions, bookmarks and reading history.
- Student community, moderated reviews and curated UNISA Student Assistant.
- Android navigation stack, state restoration, offline/error/empty states and download progress.

## Component rules
- Buttons: cobalt primary; white outlined secondary; real loading/disabled states.
- Cards: white surface, 1 px outline-variant border, 6–8 px radius, no heavy shadow.
- Inputs: white surface, visible labels, cobalt focus ring.
- Badges: compact, text-labelled and never colour-only.
- Numeric academic data uses tabular numerals.
- Every interactive control retains a real action.

## First implementation pass
This branch applies the new palette and spacing foundation to website and Android, moves the existing guide carousel below homepage module discovery, updates PWA browser chrome, and replaces the large Android home banner with a lightweight search entry. Detailed layout work for each remaining screen is staged for subsequent commits after full visual comparison and feature-level testing.
