# Student Module Hub 2.0

Premium academic Android application for organised student study materials —
Kotlin, Jetpack Compose, Material 3, Supabase.

- Package: `org.studentmodulehub.app` (unchanged)
- Version: **2.0.0** (versionCode 6 — continuous with 0.6.0/5)
- Backend: existing Supabase project (data, accounts and schema preserved)

## What 2.0 changes

### Navigation engineering (the core fix)
0.6.0 routed with a string state and sent most Back presses to the home
screen. 2.0 has a real back stack (`ui/Nav.kt`, unit-tested):

- `Home → Modules → Module materials → Document viewer`, and Back unwinds
  in reverse order — never a jump to home.
- Each stack entry restores its own scroll position, search query, filters
  and sort (per-entry `SaveableStateProvider`).
- No duplicate destinations; tab switches replace the tab entry; the
  document viewer closes before its parent screen; root exit needs a second
  Back press (with an explanatory toast).
- Five-destination bottom navigation (Home, Modules, Downloads, Services,
  Profile) with teal selected state and 48 dp targets, correctly inset away
  from the system navigation bar; hidden on auth and full-screen viewer
  screens.
- Consistent navy top bar: Back (when it can pop), title, and a single gold
  search action on catalogue screens.

### Design system ("Scholentra Academic")
Academic cobalt (#0037B0) primary actions, sage green (#176B4B) secondary
accents, alabaster surfaces and crisp borders. No gold/yellow brand accents.
Tokens, type scale, spacing, radii and components are defined in
`ui/Theme.kt` and `ui/DesignSystem.kt`; documented in
`docs/DESIGN_SYSTEM.md`.

### Original AI-generated artwork
Ten consistent illustrations (hero, onboarding set, empty/error/offline
states, auth, services, profile) — WebP, ~156 KB total, documented in
`docs/ASSET_REGISTER.md` with a reproducible verification script
(`assets/verify_assets.py`). No stock imagery, no attribution, no fake
institutional branding.

### Every screen redesigned
Onboarding (skippable, never repeated for returning users), welcome,
login/register/forgot/reset, home dashboard, study modules (search + sort),
module folders (breadcrumbs, thumbnails, download progress), document
viewer, downloads, services index, contact, module request, reviews,
videos, profile, settings, admin, and the full catalogue
(colleges/qualifications/modules) with global search.

### Loading, empty, error and offline states
Designed into the system (`HubStatePanel`): every list screen explains
loading, empty results, failures and offline conditions with retry actions —
no blank screens, no stack traces.

### Google sign-in
Hardened native Credential Manager flow (combined request, local ID-token
audience check, actionable errors) plus a browser Custom-Tabs fallback
through the existing PKCE deep link. Full diagnosis:
`docs/GOOGLE_SIGNIN_DIAGNOSIS.md` — including the console-side checklist
(Android OAuth client with release + debug SHA-1; Supabase provider Web
client pair).

### Performance and data efficiency
Catalogue and folder contents are cached per session; thumbnails are cached
on disk; downloads run outside the navigation flow with live progress;
lists are lazy; requests are deduplicated.

### Security (unchanged posture)
Session stays in the Android Keystore-encrypted vault; anon key only; no
secrets in source or logs; RLS untouched; `allowBackup=false`,
`usesCleartextTraffic=false` retained.

## Build

Same as 0.6.0: `gradle testDebugUnitTest assembleDebug` locally (requires
Java 17 + Android SDK; the repo has no wrapper jar — CI uses Gradle 8.9).
Release builds are produced by `.github/workflows/build-apk.yml`
(`workflow_dispatch`) using the persistent signing key from CI secrets; it
verifies package, version, and that the APK certificate matches both the
keystore and the previous release before uploading. A signed AAB is also
produced.

## Testing

- **Unit tests** (`app/src/test`): `NavStackTest` (back-stack contract),
  `ValidationTest`.
- **Instrumented emulator tests** (`app/src/androidTest`):
  `NavigationFlowTest` — six on-device tests of the exact study flow Back
  chain, tab switching, dropdown behaviour and root-exit guard. Run in CI
  via the catalogue-check workflow with the `emulator` input.
- **Release verification** (CI): package identity, versionCode 6, signing
  certificate match against keystore and the previous release APK.
- Physical-device testing has **not** been performed; see the limitations
  section in the 2.0 delivery report.

## Google Drive folder-based module library

Unchanged from 0.6.0: study materials are served from Drive folders named
with module codes through the `drive-materials` Supabase edge function
(Three-page previews, thumbnails, PDF downloads with progress).

## Google sign-in setup

`GOOGLE_WEB_CLIENT_ID` is injected at build time (`-P` flag / CI secret).
Debug builds made without the flag intentionally show "not configured".
Console-side requirements are listed in
`docs/GOOGLE_SIGNIN_DIAGNOSIS.md` §5.

## Repository upload note

Secrets (Supabase publishable key, Google client ID, release keystore) are
never committed: gradle.properties keys are injected by CI, the keystore
lives only in the `ANDROID_KEYSTORE_BASE64` secret.
