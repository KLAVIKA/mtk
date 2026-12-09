# TMAP Splash Skip

LSPosed module for `com.skt.tmap.ku`.

## Behavior

- Hooks `TmapIntroActivity.W()`, the analyzed splash-ad presentation entry point.
- Publishes `IntroAdShowStatus.Completed` through `SplashViewModel.g` before the ad presentation path runs.
- Skips the ad presentation method only when the status update succeeds.
- Hides the splash ad image, video, background image/video, and gradient views after the intro layout is inflated.
- Leaves TMAP's normal startup initialization checklist and main-activity transition gate in place.
- Does not delete ad data, preferences, or disk caches.

## Install

1. Install the debug APK from the GitHub Actions artifact.
2. Enable **TMAP Splash Skip** in LSPosed.
3. Keep module scope limited to **TMAP**.
4. Force-stop TMAP and launch it again.

## Diagnostics

Filter LSPosed logs for `[TmapSkip]`. Confirm these messages:
- `TmapIntroActivity.W() hook installed`
- `IntroAdShowStatus -> Completed before ad render`
- `W() skipped; splash ad presentation bypassed`
- `ad surface hidden: splash_ad_image` (and the other matching view IDs)

Compilation is verified by GitHub Actions. Runtime behavior must be confirmed on the target TMAP build.
