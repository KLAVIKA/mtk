# TMAP Splash Skip

LSPosed module for `com.skt.tmap.ku`.

## Build

This project is built by the GitHub Actions workflow:
`.github/workflows/tmap-build.yml`

The workflow uploads the debug APK as an artifact named
`TMAP-Splash-Skip-debug`.

## Install

1. Download `app-debug.apk` from the workflow artifact.
2. Install it on the Android device.
3. Enable **TMAP Splash Skip** in LSPosed.
4. Keep the module scope limited to **TMAP**.
5. Force-stop TMAP and launch it again.

## Current behavior and limitations

The module shortens matching Handler/View delayed posts from 500–15000 ms to
10 ms and CountDownTimer durations from 1000–15000 ms to 50 ms during the
intro phase. It logs Activity names and matched timers with the `[TmapSkip]`
tag. It does not yet identify obfuscated TMAP-specific ad methods or
Coroutine-based delays; those require runtime logs or APK inspection.
