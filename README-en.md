# <img src="docs/icon.svg" width="48" align="center"/> OpenSwipe

**Open-source Android gesture navigation** — Custom gesture navigation powered by AccessibilityService. No root required.

No ads · No tracking · Fully open-source · Free forever

**English** | [中文](README.md)

[Docs](docs/README.md) · [Roadmap](docs/ROADMAP.md) · [Architecture](docs/ARCHITECTURE.md) · [Known limitations](KNOWN-LIMITATIONS.md) · [AI usage disclosure](docs/AI-USAGE.md)

---

### Features

| Category | Feature | Status |
|----------|---------|--------|
| **Gesture Engine** | Partition-based engine (trigger segment → action; swipe or nudge, independent bindings) | ✅ |
| **Segment Control** | Enable/disable each segment, its actions and feedback color | ✅ |
| **Trigger Mode** | Swipe or nudge per segment; choose inward-only or legacy any-direction nudges | ✅ |
| **Persistence** | DataStore; current format v3, read failures fall back safely | ✅ |
| **Presets** | Built-in presets (iOS-style / Android Classic / Media Control) | ✅ |
| **Edge Segments** | Configurable segments per edge; 1.3.0 caps at 4 per side / 3 at the bottom, 1.4.0 removes the fixed caps | ✅ |
| **System Actions** | Back/home/recents, lock, screenshot, split screen, media and volume, and more | ✅ |
| **Custom Actions** | HTTP requests (method/URL/headers/body/timeout/redirects) and local notifications per segment | ✅ |
| **Edge Config** | Per-edge trigger width & height | ✅ |
| **Developer Overlay** | Live trigger bands, touch trail, verdict and state HUD; all non-touchable | ✅ |
| **Runtime Log** | Memory + file, live refresh, line/size stats, copy visible log or file tail | ✅ |
| **Hidden from Recents** | No task entry in Recents while the service stays resident; toggleable | ✅ |
| **Map & Practice** | Open a segment on the map, edit and practice without committing, then apply | ✅ |
| **Modern UI** | Jetpack Compose Material3 | ✅ |
| **Branding** | Custom vector icon | ✅ |

The defaults are **20dp** on the left/right and **10dp** at the bottom, with each band inset by the system bars as in the working 1.1.0 build. Every edge can override its own trigger width/height in that edge's settings page. The 20dp right band can overlap part of the IME's rightmost key (for example p); if taps on that key are intermittent, set the right edge to 10dp and those touches reach the IME natively. Non-gesture input inside a band is replayed on a best-effort basis, not native Android pass-through. See [known limitations](KNOWN-LIMITATIONS.md).

### Privacy Promise

- ❌ **Zero ads** — No AdMob, AppLovin, or Facebook Ads
- ❌ **Zero tracking** — No Firebase Analytics or Crashlytics
- ⚠️ **No network by default** — Only HTTP actions you configure and trigger contact the URL you chose; no background polling, no analytics
- ✅ **Fully open-source** — Every line of code is auditable

### 🤖 AI Usage Disclosure

AI assisted this project. Model names, roles, and time ranges are listed in [docs/AI-USAGE.md](docs/AI-USAGE.md); final design decisions, acceptance, and releases remain the maintainer's responsibility.

### Installation

1. Download APK from [Releases](https://github.com/ARCJ137442/OpenSwipe/releases)
2. Install on your device
3. Open the app → Follow the permission guide to enable AccessibilityService
4. Swipe from screen edges and enjoy!

### Architecture

```
com.openswipe/
├── service/     → AccessibilityService + keep-alive + auto-start on boot
├── overlay/     → TYPE_ACCESSIBILITY_OVERLAY window management
├── gesture/     → edge detection, verdicts, touch replay
├── rule/        → legacy rule graph (migration/compatibility only)
├── action/      → system actions + user HTTP/notification actions
├── diag/        → runtime log and diagnostics
├── feedback/    → Bézier stretch + haptic feedback
└── ui/          → Jetpack Compose Material3
```

**Tech Stack**: Kotlin 2.1 · Jetpack Compose · Material3 · DataStore · Coroutines

**Core Principle**:
```kotlin
// System-level actions via AccessibilityService, no Root needed
performGlobalAction(GLOBAL_ACTION_BACK)     // Back
performGlobalAction(GLOBAL_ACTION_HOME)     // Home
performGlobalAction(GLOBAL_ACTION_RECENTS)  // Recents
```

### Build

```bash
git clone https://github.com/ARCJ137442/OpenSwipe.git
cd OpenSwipe
./gradlew assembleDebug
# APK output: app/build/outputs/apk/debug/app-debug.apk
```

Requirements: Android Studio 2024.2+ · JDK 21 · Android SDK 35

### Roadmap

Current release: **1.3.0** (2026-12-05). Future plans and status are maintained only in [docs/ROADMAP.md](docs/ROADMAP.md).

### License

[MIT](LICENSE)

---

> Last updated: 2026-12-05

> ✨ *DIY your gesture navigation — open source saves the world* 🚀
