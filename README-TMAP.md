# TMAP Splash Skip

LSPosed module for TMAP package `com.skt.tmap.ku`.

## Behavior

The module changes only the splash-ad display duration:

- Image splash: hooks `com.skt.tmap.advertise.SplashViewModel.c2(duration)` and changes the display duration passed from the Glide callback to `0 ms`.
- Video splash: after `SplashViewModel.Z0()` starts the splash-video path, invokes the same `SplashViewModel.c()` completion method used by the normal player-ended callback.

It does not delete TMAP preferences, ad payloads, image caches, or video caches. It does not modify TMAP's four startup initialization checks or main-activity navigation gate.

## Install

1. Install the debug APK from the GitHub Actions artifact.
2. Enable **TMAP Splash Skip** in LSPosed.
3. Keep the module scope limited to **TMAP**.
4. Force-stop TMAP and launch it again.

## Diagnostics

Filter the LSPosed log for `[TmapSkip]`. The module logs whether the target ViewModel loaded, which hooks were installed, and when the image duration or video completion path was invoked.

Compilation confirms the APK was generated; actual behavior still needs confirmation on the target TMAP version.
