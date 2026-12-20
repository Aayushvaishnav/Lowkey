# Changelog

All notable changes to **Lowkey** are documented in this file.
GitHub Actions automatically extracts the matching `## [vX.Y.Z]` section from this file when publishing tagged releases and appends the built APK's SHA-256 checksum.

## [v0.0.2-alpha] - 2026-12-20

Alpha update focused on theme readability, navigation bar polish, vector key icons, and more reliable Enter / IME action handling.

> **Alpha Notice:** This build is still signed with the standard Android debug keystore. Expect breaking changes before `0.1.0` / `1.0.0`, and note that future releases signed with a production keystore will require uninstalling alpha builds first.

### Changed

#### Themes & Automatic Contrast
- **WCAG-aware contrast safety:** Added relative luminance, contrast ratio, and `contentColorOn` helpers to `KeyboardThemeSpec` and applied them across the keyboard surface, toolbar, overflow drawer, emoji panel, history panel, inline search bar, text edit panel, voice overlay panel, and bottom utility strip so labels and icons stay legible on every surface.
- **Updated built-in theme lineup:** Replaced *Super Coin* and *High Contrast Yellow* with **Rosé Pine** and **Ayu Dark** (keeping 10 built-in themes), and removed the *High contrast keyboard* override toggle from Settings.
- **Palette refinements:** Tuned *Luxury Black & Gold* secondary text (`#C5A85C` → `#7D6220`) and *Nord Frost* action key (`#5E81AC` → `#48668B`) for better legibility.
- **Tests:** Added `builtInThemesMaintainReadableContrast` and updated built-in theme assertions in `ThemeAndLayoutSerializationTest`.

#### Navigation Bar & Keyboard Icons
- **System navigation bar integration:** Added `navigationBarsPadding()`, synced light/dark system navigation bar icon appearance with the active theme's background luminance (with `isNavigationBarContrastEnforced = false` on Android 10+), and removed the duplicate in-keyboard dismiss chevron.
- **Removed bottom-left mic icon:** Removed the microphone icon from the bottom utility strip in `KeyboardRoot` while preserving the `40.dp` bottom spacing so keys clear the bottom edge (voice input remains available via the toolbar and overflow drawer).
- **Updated number/symbol layout:** Changed `Simple Symbols` (`1/2` and `2/2`) to a 5-row layout with `+ × ÷ = / _ < > [ ]`, `! @ # ₹ % ^ & * ( )`, `1/2 - ' " : ; , ? ⌫`, and `ABC , Space . ↵`, keeping height consistent when switching between layers.
- **Vector key icons:** Replaced emoji/glyph labels on the Emoji, Search, Send, and Enter keys with Material vector icons, and updated the Tools toolbar icon to `OpenWith`.

#### IME Action Handling
- **More reliable Enter key behavior:** Respects `IME_FLAG_NO_ENTER_ACTION`, falls back to sending `KEYCODE_ENTER` when `performEditorAction` returns `false` or on single-line fields without an explicit action, and handles `IME_ACTION_PREVIOUS` (`"Prev"`).

### CI & Release Automation
- Added `CHANGELOG.md` and automated release notes extraction with appended APK SHA-256 checksums in `.github/workflows/release.yml`.
- Added persistent release keystore signing support via `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` GitHub Secrets (falling back to the debug keystore if unset) so future updates install in place without uninstalling.

### Requirements & Installation
- **Android:** 8.0+ (`minSdk 26`, `targetSdk 36`)
- **Architecture:** `arm64-v8a`
- **Install:** Download `lowkey-v0.0.2-alpha-arm64-v8a.apk`, install it over `v0.0.1-alpha` (or fresh), then open **Lowkey → Home** if the keyboard is not already enabled.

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
