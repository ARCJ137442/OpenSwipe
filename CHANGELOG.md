# Changelog

All notable changes to OpenSwipe are documented here.
Format: [Keep a Changelog](https://keepachangelog.com/); versioning: [SemVer](https://semver.org/).

## [1.3.1] - 2026-12-06

### Fixed

- A swipe that fails to settle an action no longer gets replayed to the app below. Previously a swipe that was retracted or too short could be injected a second time, which looked like the gesture fired twice.

### Added

- Unmatched-touch replay policy in advanced settings: **taps only** (default), always replay (previous behaviour), never replay. Taps inside a trigger band, such as IME edge keys, are still replayed by default.

### Changed

- Default behaviour is now taps-only. Users who need full pass-through can select “always replay”; the previous behaviour is therefore recoverable without a config migration.

## [1.3.0] - 2026-12-05

### Added

- User-defined actions: HTTP requests (method/URL/headers/body/timeout/redirects) and local notifications, with per-segment binding.
- Developer overlay: live trigger bands, touch trail, verdict colours and a state HUD; all windows are non-touchable.
- Runtime diagnostics: live in-app log (2,000 lines) plus `files/diag.log` (2 MB rotation), line/size stats, copy visible log or file tail, other enabled accessibility services.
- Hide from Recents: `AppTask.setExcludeFromRecents` keeps the task out of Recents while the accessibility/keep-alive service stays resident; toggleable, default on.
- In-app gestures: sensors stay active while OpenSwipe's own UI is foreground; developer overlay remains visible in-app.
- Deterministic self-test: inject a left-edge swipe (carries `0x800`) to verify the whole reception/verdict/action path.
- Adjustable gesture defaults: damping, short-swipe threshold, feedback peak; one-tap restore.
- Per-edge trigger thickness: each edge's settings page can override the global width/height, so left and right are independent. The global Settings screen no longer hosts these sliders.

### Fixed

- Real edge touches carrying `FLAG_IS_ACCESSIBILITY_EVENT (0x800)` were dropped by the self-injection guard; the guard now relies on window yielding and the replay queue only.
- Sensor windows had been pinned into the system gesture area with `setFitInsetsTypes(0)`; restored the 1.1.0 flags/inset behaviour.
- Partition lookup now uses raw screen coordinates, so system-bar insets no longer shift partition boundaries.
- Configuration read failures no longer silently disable all gestures; defaults are used with an error state and log.
- Stuck replays are released by a watchdog; the self-test force-resets a pending replay.
- Replayed taps use a 10 ms stroke instead of 50 ms (and no longer derive from the 100 ms tap timeout), shortening the sensor's non-touchable window and reducing cancellation by a following physical tap. AOSP rejects a 0 ms stroke ("Duration must be positive").
- Left/right trigger bands restored to 20dp (bottom stays 10dp) after an over-thin migration.

### Changed

- Default trigger bands: left/right 20dp, bottom 10dp. The bottom band stays below the IME key row.
- Edge configuration format upgraded to v3; older builds fail safe (read error, no overwrite) when reading it.
- `allowBackup` disabled because HTTP headers may contain credentials; diagnostics no longer record manufacturer/model.
- Version corrected from the initial 1.2.1 label to **1.3.0** because this release adds capabilities.

### Security

- `INTERNET` is used only for user-configured actions; no ads, analytics, or background polling.
- HTTP is limited to http/https, 1–30 s timeouts, 64 KB request bodies, 4 KB drained responses, no automatic retries, platform TLS validation.
- Notification actions require the Android 13+ runtime permission; the action fails visibly when it is missing.

## [1.2.0] - 2026-03-31

- Feature parity 1.2.0: edge partitions, swipe/TOUCH modes, presets, action picker, Material 3 UI.
