# Student Module Hub 2.0 — Visual Asset Register

All 2.0 artwork is **original AI-generated** illustration in one consistent art
direction ("Academic Prestige"): deep navy subjects on soft cream `#FBF7EE`
backgrounds for light screens; navy-dominant scenes for banners. Palette locked
to Navy `#0B1F3A`, Gold `#C8A24A`, Cream, Teal `#0F7A6C`. No stock imagery, no
attribution requirements, no real institutional branding, no text inside images.

Originals (PNG, generation masters): `assets/illustrations/`.
Shipped assets (WebP, quality 88): `app/src/main/res/drawable-nodpi/`.

| # | Master (PNG) | Shipped (WebP) | Size (px) | KB | Used on |
|---|---|---|---|---|---|
| 1 | assets/illustrations/hero_academic.png | hero_academic.webp | 1312×816 | 28 | Home dashboard hero banner |
| 2 | assets/illustrations/onboard_library.png | onboard_library.webp | 900×900 | 30 | Onboarding step 1 (materials) |
| 3 | assets/illustrations/onboard_organised.png | onboard_organised.webp | 900×900 | 13 | Onboarding step 2 (organisation) |
| 4 | assets/illustrations/onboard_support.png | onboard_support.webp | 900×900 | 16 | Onboarding step 3 (support) |
| 5 | assets/illustrations/state_empty.png | state_empty.webp | 720×538 | 9 | Empty states (HubStatePanel) |
| 6 | assets/illustrations/state_error.png | state_error.webp | 720×538 | 6 | Error states (HubStatePanel) |
| 7 | assets/illustrations/state_offline.png | state_offline.webp | 720×538 | 6 | Offline states (HubStatePanel) |
| 8 | assets/illustrations/auth_university.png | auth_university.webp | 806×1080 | 11 | Auth welcome / login side panel |
| 9 | assets/illustrations/support_guidance.png | support_guidance.webp | 900×672 | 11 | Student services screen header |
| 10 | assets/illustrations/profile_frame.png | profile_frame.webp | 900×900 | 21 | Profile screen header |

Total shipped: **~156 KB** for 10 assets (kept deliberately tiny for entry-level
devices and small APK).

Pre-existing 0.6.0 assets (`graduation_background`, `splash_academic`,
`category_*`, `avatar_student`, `student_community`, `decor_divider`) are
retained and still referenced, so no screen loses its artwork during the
transition. They are progressively superseded by the 2.0 series above.

## Verification

- Dimensions, WebP encoding and file sizes: confirmed with Pillow
  (`assets/verify_assets.py` style check, run locally in the sandbox).
- Palette discipline: each asset was sampled at 80×80 and classified —
  light screens are cream/white dominant with navy+gold subject matter
  (~78–95% background), the hero is 86% navy with gold accents. No blank
  images (≥ 583 unique colours at 100×100 for every asset).
- Presence of every asset is asserted in CI (both
  `build-apk.yml` and `android-catalogue-check.yml` asset sanity steps).

## Rebuild / regeneration

If an asset ever needs regeneration, keep the same prompt structure recorded
above (art direction, palette hex values, "no text/logos/people") and re-run the
Pillow conversion with the sizes in this register so CI checks stay valid.
