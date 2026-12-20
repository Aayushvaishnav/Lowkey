# Changelog

All notable changes to **Lowkey** are documented in this file.
GitHub Actions automatically extracts the matching `## [vX.Y.Z]` section from this file when publishing tagged releases and appends the built APK's SHA-256 checksum.

## [v0.0.1-alpha] - 2026-12-20

First alpha pre-release of **Lowkey** — a 100% local, zero-telemetry Android keyboard (IME) with on-device voice dictation, rich customization, and strict privacy isolation.

> **Alpha Notice:** This is an early test build signed with the standard Android debug keystore. Expect breaking changes before `0.1.0` / `1.0.0`, and note that future releases signed with a production keystore will require uninstalling this alpha build first.

### Highlights

#### 100% Local & Privacy-First
- **Network-isolated keyboard engine:** The IME runtime has zero network access, zero analytics, zero crash reporting, and zero Google Play Services dependencies.
- **Privacy Guard:** Automatically blocks learning, suggestions, clipboard recording, and voice history in password fields, incognito / `IME_FLAG_NO_PERSONALIZED_LEARNING` fields, and `EXTRA_IS_SENSITIVE` clipboard copies.
- **Direct Boot & Backup Hardening:** Renders safely before first unlock with sensitive panels hidden; Android cloud backup and device transfer are disabled (`allowBackup="false"`).

#### On-Device Voice Dictation (`sherpa-onnx`)
- Downloadable offline English ASR models across **5 tiers (10 models)** with pinned SHA-256 verification and automatic `silero-vad` voice activity detection.
- Tap-to-talk and hold-to-talk trigger modes, 5 live voice visualizers, and an in-app Voice Hub test bench.

#### Typing, Navigation & Local Productivity
- **Offline predictions & text shortcuts:** Built-in 9,884-word English lexicon, personal word learning (respecting incognito/password flags), and case-insensitive text shortcut expansion.
- **Multi-touch gestures:** Configurable 2-finger and 3-finger swipes (e.g. Undo / Redo) designed to ignore fast two-thumb rolling typing.
- **Emoji & Local History panels:** 1,898 Unicode 15.1 emojis with ZWJ-safe skin-tone picker, clipboard & opt-in typing/voice history with inline search, and SAF JSON export.

#### Customization Studio
- **Themes:** 10 built-in themes plus a custom theme editor with wallpaper picker and JSON import/export.
- **Layouts:** Clone/edit keyboard layouts with a visual layout builder and JSON import/export.
- **Effects:** 8 monotonic-clock key-press animations and 5 voice visualizers.

### Requirements & Installation
- **Android:** 8.0+ (`minSdk 26`, `targetSdk 36`)
- **Architecture:** `arm64-v8a`
- **Install:** Download `lowkey-v0.0.1-alpha-arm64-v8a.apk`, install it, then open **Lowkey → Home** to enable the keyboard and set it as default.

### Known Alpha Limitations
- English-only lexicon and ASR model catalog for now.
- Signed with the debug keystore (for alpha testing only).
- `arm64-v8a` only (no 32-bit ARM or x86_64 builds yet).
