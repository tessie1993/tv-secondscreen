# Tv secondscreen (`com.bear2bear.secondscreentv`)

An Android app (Kotlin + Jetpack Compose + Material 3) for linking a **Samsung 7 Series Smart TV** over Wi-Fi via **native Wireless Screencast / Smart View / DeX**, launching **1, 2, or 3 real Android apps side-by-side** on the TV, and controlling the TV with a built-in **Samsung 7 Tizen Remote**.

## Features

- **Real Multi-App Split Screen on TV (`1 App` / `2 Split Apps` / `3 Split Apps`)**:
  - Pick any installed or recently used app from your phone (with app icons & search) for Screen 1, Screen 2, and Screen 3.
  - Launches all picked apps side-by-side directly onto your connected Samsung TV wireless display using Android's `ActivityOptions.setLaunchDisplayId`, `setLaunchBounds`, and `FLAG_ACTIVITY_LAUNCH_ADJACENT`.
  - Optional standby preview dock automatically hides when apps launch so nothing blocks your apps on the TV.
- **Native Wireless Screencast (`MediaRouter` + `DisplayManager`)**:
  - Detects Samsung Smart View / Wireless Cast / DeX secondary displays natively with live resolution and refresh rate.
  - One-tap shortcuts for Wireless Cast settings, Developer Options (Freeform / Desktop Mode on secondary display), and Bluetooth Mouse / Keyboard pairing.
- **Dual-Mode Samsung TV Trackpad (`TV Mouse` + `Swipe D-Pad`)**:
  - **TV Mouse mode**: Sends native Samsung Tizen `ProcessMouseDevice` (`Move`, `LeftClick`, `RightClick`) pointer events over the paired Tizen WebSocket with velocity-accelerated 60Hz-conflated movement, adjustable sensitivity (`0.5×–2.5×`), 1-finger tap to click, 2-finger tap for Back/Right-Click, 2-finger vertical scroll + right-edge scroll strip, and split-screen 1/2/3 zone guides.
  - **Swipe D-Pad mode**: Gesture-driven directional swipe navigation (`KEY_UP`/`DOWN`/`LEFT`/`RIGHT`/`ENTER`) with haptic feedback.
  - **Direct TV Keyboard Input**: Sends typed text straight to Samsung TV text fields via Tizen `SendInputString`.
- **Samsung 7 Tizen Remote & Discovery**:
  - SSDP/UPnP + `/24` subnet discovery + manual IP entry + Wake-on-LAN.
  - Secure WebSocket remote on port `8002` with RFC 1918 LAN TOFU TLS certificate pinning and bounded port `8001` fallback.

## Build & Publish

```bash
./gradlew bundleRelease assembleRelease
```

Upload to Google Play Internal Testing via keyless Service Account impersonation:

```bash
GOOGLE_PLAY_IMPERSONATE_SA="play-ci-publisher@gen-lang-client-0472118608.iam.gserviceaccount.com" \
GOOGLE_PLAY_PROJECT_ID="gen-lang-client-0472118608" \
.play-venv/bin/python scripts/upload_play_internal.py ./Samsung7SecondScreen-v1.0.6-release.aab com.bear2bear.secondscreentv internal --version-name 1.0.6
```
