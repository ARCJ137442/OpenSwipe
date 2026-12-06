<p align="center">
  <img src="docs/icon.svg" width="96" alt="OpenSwipe icon">
</p>

<h1 align="center">OpenSwipe</h1>

<p align="center"><strong>Turn your screen edges into a gesture deck.</strong></p>

<p align="center">Open-source Android edge gestures · No root · No ads · No tracking</p>

<p align="center">
  <a href="https://github.com/ARCJ137442/OpenSwipe/releases/latest"><img src="https://img.shields.io/github/v/release/ARCJ137442/OpenSwipe?style=for-the-badge" alt="Latest release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/ARCJ137442/OpenSwipe?style=for-the-badge" alt="MIT License"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+">
  <img src="https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.1">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
</p>

<p align="center">
  <a href="https://github.com/ARCJ137442/OpenSwipe/releases/latest">Download</a> ·
  <a href="docs/ROADMAP.md">Roadmap</a> ·
  <a href="docs/ARCHITECTURE.md">Architecture</a> ·
  <a href="docs/README.md">Docs</a> ·
  <a href="docs/AI-USAGE.md">AI usage</a>
</p>

<p align="center"><a href="README.md">简体中文</a> | <strong>English</strong></p>

> **1.3.0 is released and ready for daily use.** 1.4.0 is unifying the trigger model into “tap / hold / nudge / swipe → distance slice → action bundle”; see the [roadmap](docs/ROADMAP.md).

## What it is

OpenSwipe is an open-source Android edge-gesture app. It turns the left, right, and bottom screen edges into configurable trigger zones: swipe inward or nudge to go back, go home, launch an app, post a notification, or call your own HTTP endpoint.

No root, no computer, and no dependency on a particular launcher; background and IME behavior still varies by ROM.

## Why OpenSwipe

- **All three edges work**: left, right, and bottom have independent switches and trigger thickness—not just one “back” strip.
- **Actions are genuinely DIY**: bind system actions, app launches, HTTP requests, or local notifications per segment; presets get you started, and every detail remains editable.
- **Problems are visible**: a developer overlay, runtime log, and deterministic self-test help distinguish “touch never arrived”, “verdict missed”, and “action failed”.
- **Restrained by default**: no ads, no tracking; it works offline, and only HTTP actions you explicitly configure ever contact a URL you chose.

## How it works

```text
left / right / bottom edge
      ↓
trigger band + start segment
      ↓
swipe / nudge
      ↓
back, home, recents, launch app, HTTP, notification…
      ↓
no match → tap replay; failed swipe is not replayed (configurable)
```

OpenSwipe creates edge sensor bands through Android's accessibility service and settles an action when the finger lifts. By default only taps are replayed; a failed swipe is not replayed a second time. Replay is a best-effort reconstruction, not native pass-through; see [known limitations](KNOWN-LIMITATIONS.md).

## Features

| Capability | What it does |
|---|---|
| **Three-edge triggers** | Independent left/right/bottom switches and trigger thickness; tune one edge to avoid IME edge keys |
| **Segments** | Multiple start segments per edge, each with its own action, color, and enabled state |
| **Gestures** | Inward swipe or nudge; short and long swipes can bind different actions |
| **System actions** | Back, home, recents, lock, screenshot, split screen, media, volume, and more |
| **Custom actions** | HTTP requests (method / URL / headers / body / timeout) and local notifications per segment |
| **Presets & editing** | iOS / Android / media presets, map selection, draft editing, side-effect-free practice |
| **Feedback** | Follow-finger Bézier stretch, segment colors, sound, and vibration |
| **Diagnostics** | Developer overlay, live runtime log, self-test injection; gestures also work inside the app |
| **Background** | Optional “hide from Recents”; the service still obeys system background policy |
| **Unmatched replay** | Default taps-only; failed/retracted swipes are not replayed; always/never selectable |

## Quick start

1. Download the latest APK from [Releases](https://github.com/ARCJ137442/OpenSwipe/releases/latest). The debug-signed APK installs directly; the unsigned release APK needs your own signature.
2. Install on Android 8.0 (API 26) or newer.
3. Open OpenSwipe and follow the permission guide to enable the accessibility service.
4. Open any edge, choose a segment action, return to the home screen, and swipe inward from that edge.

> If the right-edge band covers the rightmost IME key, narrow that edge's trigger width; see [known limitations](KNOWN-LIMITATIONS.md).

## Privacy and permissions

- **No ads, tracking, or analytics**: no AdMob, Firebase Analytics, or Crashlytics.
- **No network by default**: the `INTERNET` permission serves only HTTP actions you explicitly configure and trigger; no background polling, telemetry, or automatic retries.
- **Accessibility is for gestures**: it creates edge sensor bands, performs system actions, and observes active-window changes to cancel an in-flight gesture; it does not record input or screen text.
- **Logs stay local**: diagnostics are written to app-private storage without input, screen text, or device model; HTTP headers, bodies, and responses are never logged.
- **Backup is off**: `allowBackup=false` keeps credentials in request headers out of system backups.

## Known limitations

- Non-gesture touches inside a band default to tap replay; failed/retracted swipes are not replayed, while IME edge keys still are. Switch to always/never in settings; replay is not native Android pass-through, and very fast repeated taps may see latency or occasional loss.
- System navigation, OEM background restrictions, and IME behavior vary by device; the diagnostics help, but the project cannot guarantee identical behavior on every ROM.
- The current release does not yet have action bundles or arbitrary distance slices, and partition count has a temporary cap; 1.4.0 unifies the trigger model and removes fixed enumeration caps under [roadmap](docs/ROADMAP.md) R1–R5.

See [KNOWN-LIMITATIONS.md](KNOWN-LIMITATIONS.md) for the full boundaries, evidence, and troubleshooting entry points.

## Documentation

| Document | Contents |
|---|---|
| [Roadmap](docs/ROADMAP.md) | Delivered 1.3.0 scope, 1.4.0 plan, later candidates |
| [Architecture](docs/ARCHITECTURE.md) | Runtime chain, invariants, directory responsibilities |
| [Gesture model](docs/plan/GESTURE-TRIGGER-MODEL.md) | 1.4.0 trigger / distance-slice / action-bundle contract |
| [Known limitations](KNOWN-LIMITATIONS.md) | Replay, IME, background recovery, and config boundaries |
| [Changelog](CHANGELOG.md) | What actually shipped in each version |
| [Contributing](CONTRIBUTING.md) | Versioning, commits, branches, design defaults, AI disclosure rules |
| [AI usage](docs/AI-USAGE.md) | AI participation periods, roles, models, and disclosure policy |

## Build from source

Requires JDK 21 and Android SDK 35:

```bash
git clone https://github.com/ARCJ137442/OpenSwipe.git
cd OpenSwipe
./gradlew :app:testDebugUnitTest :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

A release build produces an unsigned package:

```bash
./gradlew :app:assembleRelease
# APK: app/build/outputs/apk/release/app-release-unsigned.apk
```

## AI usage disclosure

AI assisted this project. Participation periods, roles, and models are listed in [docs/AI-USAGE.md](docs/AI-USAGE.md); final design decisions, acceptance, and releases remain the maintainer's responsibility. Disclosure does not change the MIT license.

## License

[MIT](LICENSE)

---

<p align="center"><sub>DIY your gesture navigation · open source saves the world</sub></p>
