# MAGNUS — Beyond Calculation
By CartonIQ · package `com.cartoniq.magnus` · Kotlin + Jetpack Compose · offline-first

One app, 23 tools: Scientific · Solver & offline assistant · 2D/3D Graphing · My Formulas · Finance (EMI, SIP, FD, RD, tax, GST) · Unit + live Currency converter ·
Matrix & Vectors · Calculus · Statistics & Probability · Programmer · Engineering · Geometry · Physics · Chemistry (+ periodic table, equation balancer) ·
Date & Time · Formulas & Constants · OCR Scanner · Notebook & History · Percent/Discount/Profit · Data Storage · Random & Maths Practice · Number Lab · Everyday Helper.

## Status (Phase 1 — core app)
* The maths engine (`engine/`, ~3,000 lines of pure Kotlin) **compiles and passes 322 automated checks** (`sh tools/engine-tests/run.sh`).
* The Android/Compose layer has been written and syntax-checked, but **has not been built or run on a device yet** (no Android SDK where it was written). Expect a few small compile fixes on the first `assembleDebug`.
* Design v2 (this version) replaces the first pastel layout. See CHANGELOG.
* Phase 2 (ads, billing, Privacy Policy, Play Store assets) has NOT been started, per the development guide.

## Build (Termux, per the CartonIQ guide)
```
gradle --no-daemon assembleDebug          # Gradle 8.14.3, AGP 8.7.3, Kotlin 2.0.21, compileSdk/targetSdk 35
```
`gradle.properties` keeps the custom AAPT2 override for Termux. The APK appears in `app/build/outputs/apk/debug/`.
Before any Play submission the project must move to API 36+ (AGP/Gradle upgrade).

## Design
"Paper & ink": warm paper surfaces, one ink colour for outlines and primary actions, a single strawberry accent and flat pastel tints. No gradients.
Bricolage Grotesque (headings, numbers) + DM Sans (text), both SIL OFL, bundled as static files. Custom line-icon set (`ui/components/Icons.kt`).
The mascot is **Magnus, a strawberry-calculator** (`ui/components/Kawaii.kt`, launcher icon in `res/drawable`, source geometry in `docs/mascot.svg`).
Light theme is the default; Dark and Match-phone are chosen in Settings and remembered (key `theme2`). A 4-screen onboarding runs on first launch only (key `onboarded`).

## Architecture
`engine/` pure Kotlin maths (no Android) · `data/` SharedPreferences + JSON files + Keystore-encrypted key · `net/` HttpURLConnection (rates, optional AI) ·
`viewmodel/AppViewModel` (StateFlow) · `ui/components` kawaii widgets and the generic calculator `Panel` · `ui/tools` one file per tool group · `ui/screens` home, history, notebook, settings.
Storage is plain JSON (history/notebook are small lists) instead of Room, and networking uses `HttpURLConnection` instead of OkHttp, to keep the APK light and the Termux build simple.

## Privacy
INTERNET permission (live currency rates and one AdMob banner on Home; the ad IDs in the project are Google's TEST ids, replace them before publishing). No accounts or analytics. Privacy policy: https://cartoniq.runs-at.dev/Magnus_Privacy/ . Cloud backup is off. Currency rates come from `open.er-api.com` (free, attribution shown). The AI solver is optional and uses the person's own API key.
OCR uses on-device ML Kit and the camera app (no CAMERA permission).

## Things to double-check
* Library versions in `app/build.gradle.kts` were chosen from memory and not verified against live repositories.
* Tax slab defaults (India, new regime FY 2025–26) are editable and may be out of date.
* `Terms` text in the app is a plain-language draft, not lawyer-reviewed.
* Scanner works best on printed text; handwriting is unreliable.

Licences: see the in-app Licenses page and `licenses/`.
