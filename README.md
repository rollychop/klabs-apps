# KLabs apps

Android apps by KLabs in one repo: shared libraries in `core/`, one folder per app in `apps/`. Kotlin, Jetpack Compose, minSdk 26.

## Add an app

```
python3 tools/new_app.py "HourTally" --engine
./gradlew :apps:hourtally:assembleDebug
```

The name decides everything: folder `apps/hourtally`, code `app.klabs.hourtally`, Play package id `in.klabs.hourtally`. `--engine` adds a plain Kotlin module for the app's logic, with no Android in it. Then change, in the new app:

1. `Brand.kt`: its colours and fonts. `BrandTest` fails if text would be hard to read.
2. `res/values/colors.xml` and `res/values-night/colors.xml`: the same background colours, plus the icon colour.
3. `res/drawable/ic_launcher_foreground.xml`: the icon.
4. `res/values/strings.xml`: privacy policy page and support email.
5. `ads.properties`: AdMob ids, once the AdMob app exists. Until then `testAds=true` makes release builds show Google's test ads, which earn nothing. Debug builds always use Google's test ads.

## Shared modules

| Module | What it gives an app |
|---|---|
| `core/designsystem` | `KlTheme` with the app's own `KlBrand`; pages, tab bar, buttons, inputs, cards, rolling numbers; page transitions; reduced motion |
| `core/common` | Saved settings, share, rate, email and Play links, the in-app rating prompt |
| `core/appshell` | `KlabsRoot` (theme and settings at the top of the app) and the shared `SettingsScreen` |
| `core/ads` | Consent, banners and full-screen ads (in progress) |
| `core/testing` | Step-by-step UI tests with a screenshot at every step (in progress) |

The starter app shows every control:

| | Home | Controls | Settings |
|---|---|---|---|
| Light | <img src="docs/screens/starter-home-added-light.png" width="200" alt="Home, light"> | <img src="docs/screens/starter-controls-light.png" width="200" alt="Controls, light"> | <img src="docs/screens/starter-settings-light.png" width="200" alt="Settings, light"> |
| Dark | <img src="docs/screens/starter-home-added-dark.png" width="200" alt="Home, dark"> | <img src="docs/screens/starter-controls-dark.png" width="200" alt="Controls, dark"> | <img src="docs/screens/starter-settings-dark.png" width="200" alt="Settings, dark"> |

## Build and test

Needs JDK 17 or newer and the Android SDK (platform 36).

```
./gradlew :apps:starter:testDebugUnitTest     # tests, and screenshots in apps/starter/build/screens
./gradlew :apps:starter:assembleRelease -PdebugSignedRelease=true   # shrunk release APK, signed with the debug key
```

A Play build reads the upload key from `KLABS_UPLOAD_KEYSTORE`, `KLABS_KEYSTORE_PASSWORD`, `KLABS_KEY_ALIAS` and `KLABS_KEY_PASSWORD`. It is never kept in this repo.

Fonts: Bricolage Grotesque and Instrument Sans, under the SIL Open Font License (texts in `core/designsystem/src/main/assets/licenses`).
