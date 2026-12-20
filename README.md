# Lowkey

Lowkey is a local Android keyboard (IME) with on-device voice dictation, customizable themes and layouts, and strict privacy isolation. Voice transcription, word predictions, emoji search, clipboard history, and customization all run locally on your device without telemetry, analytics, or Google Play Services.

![Lowkey keyboard using the Ayu Dark theme with number row, long-press hints, toolbar, and English (India) layout](assets/keyboard-ayu-dark.jpg)

![Lowkey demo showing key-press ripples, offline voice dictation with Moonshine Tiny and Liquid Waveform, and the Quick Tools drawer](assets/demo-voice-and-quick-tools.gif)

Watch the full-resolution MP4: [demo-voice-and-quick-tools.mp4](assets/demo-voice-and-quick-tools.mp4) (3.2 MB).

---

## Requirements

- Android 8.0 or newer (`minSdk 26`, `targetSdk 36`)
- `arm64-v8a` device architecture
- Microphone permission for on-device voice dictation

## Installation

1. Download `lowkey-v0.0.2-alpha-arm64-v8a.apk` from [GitHub Releases](https://github.com/Aayushvaishnav/Lowkey/releases).
2. Verify the APK checksum against the SHA-256 hash listed in the release notes if desired.
3. Install the APK on your device.
4. Open **Lowkey** and go to **Home** to complete the three-step setup:
   - Enable **Lowkey** in Android keyboard settings.
   - Set **Lowkey** as your default keyboard.
   - Grant microphone permission if you plan to use voice dictation.

Once enabled, the setup card collapses to show that Lowkey is the active default keyboard. The **Home** tab also includes a test field so you can try themes, effects, gestures, and dictation right away.

> **Alpha notice:** Early alpha releases use a debug keystore when persistent signing secrets are absent. Expect breaking changes before `0.1.0` / `1.0.0`, and be aware that switching from a debug-signed alpha to a production-signed release requires uninstalling the alpha build first.

---

## Key Features

### Privacy and Local Isolation

Lowkey runs as a local-first keyboard and avoids cloud spellcheck, analytics, crash reporting, and online GIF APIs.

- **Network isolation:** The `INTERNET` permission exists only for user-initiated speech model downloads from GitHub. All networking code lives inside the downloader package (`asr/download`), and a unit test (`ImeNetworkIsolationTest`) checks that the `ime` package contains zero references to OkHttp, `java.net`, `HttpURLConnection`, or the downloader.
- **Privacy Guard:** Lowkey blocks learning, suggestions, clipboard capture, and typing history in password fields (detected via both `inputType` class and variation masks), incognito / `IME_FLAG_NO_PERSONALIZED_LEARNING` fields, and clipboard entries flagged `EXTRA_IS_SENSITIVE`. Android does not expose dedicated input types for OTP or credit-card fields, so keep typing history off or enable **Incognito** mode when entering those values.
- **Lock-screen and Direct Boot safety:** Before first unlock after reboot, Lowkey renders with bundled defaults without accessing credential-encrypted storage. While the screen is locked, the History panel and clipboard toolbar button are hidden, and recording pauses.
- **Backup disabled:** Android cloud backup and device-to-device transfer are turned off (`allowBackup="false"` with exclude-all extraction rules), so local history stays on the device.

### On-Device Voice Dictation

Voice input is powered by `sherpa-onnx` (`sherpa-onnx-2.0.4.aar`) and a bundled Silero VAD model (`silero_vad.int8.onnx`). Choose from 10 English models across five tiers, all downloadable on demand inside the **Voice AI** tab and verified against pinned SHA-256 digests before extraction.

| Voice Overlay (Liquid Waveform) | Voice Overlay (Particle Ring) |
| :---: | :---: |
| ![Voice overlay using Moonshine Tiny with Liquid Waveform visualizer](assets/voice-overlay-waveform.jpg) | ![Voice overlay using Moonshine Tiny with Particle Ring visualizer](assets/voice-overlay-particle-ring.jpg) |

- Switch instantaneously between downloaded models directly from the in-keyboard model pill.
- Use **tap to toggle**, **hold to talk**, or **both**, with optional preview-before-insert and automatic trailing space / capitalization.
- Automatically stop recording on silence using Silero VAD with a configurable timeout.
- Pick from five voice visualizers: **Pulse Orb**, **Liquid Waveform**, **Equalizer Bars**, **Particle Ring**, and **Minimal Line**.
- Benchmark transcription latency on-device using the **Test Mic** control inside the **Voice AI** tab.

| Voice AI Hub (Model Catalog) | Voice Behavior and Silero VAD |
| :---: | :---: |
| ![Voice AI Hub showing active model, Test Mic button, and Ultra-light model catalog](assets/voice-ai-hub-models.jpg) | ![Voice behavior settings for mic trigger mode, Silero VAD auto-stop, and silence timeout](assets/voice-behavior-vad-settings.jpg) |

#### Downloadable English Speech Models

All archives are downloaded from the official `k2-fsa/sherpa-onnx` `asr-models` release. For Whisper archives that include both fp32 and int8 weights plus sample WAV files, Lowkey prunes unused files after extraction to reduce disk usage.

| Tier | Model | Mode | Download | RAM Hint | Speed | Accuracy | Summary |
| :--- | :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| Ultra-light | Streaming Zipformer en-20M | Streaming | 107.6 MB | ~140 MB | 5/5 | 2/5 | Smallest live-typing option, suited to low-RAM phones |
| Ultra-light | Moonshine Tiny | Offline | 29.9 MB | ~120 MB | 5/5 | 3/5 | Fast dictation on very little RAM |
| Light | Zipformer Kroko | Streaming | 57.3 MB | ~180 MB | 5/5 | 3/5 | Small streaming model for live word output as you speak |
| Light | Whisper tiny.en | Offline | 118.1 MB | ~220 MB | 4/5 | 3/5 | Widely tested baseline, weaker on strong accents |
| Balanced | Streaming Zipformer en | Streaming | 305.4 MB | ~320 MB | 4/5 | 4/5 | Larger, more accurate live-streaming model than en-20M |
| Balanced | Parakeet TDT-CTC 110M | Offline | 104.3 MB | ~280 MB | 4/5 | 4/5 | Good punctuation and capitalization for its size |
| Balanced | Moonshine Base | Offline | 111.3 MB | ~260 MB | 4/5 | 4/5 | Clear accuracy step up from Tiny while staying fast |
| Balanced | Whisper base.en | Offline | 208.6 MB | ~340 MB | 3/5 | 4/5 | Decent accent handling at a modest size |
| Quality | Whisper small.en | Offline | 635.7 MB | ~720 MB | 2/5 | 5/5 | Strong accuracy, slower than Parakeet models |
| Best quality | Parakeet TDT 0.6B v2 (int8) | Offline | 482.4 MB | ~880 MB | 3/5 | 5/5 | Highest English accuracy with native punctuation and casing |

### Local History Panel

Open the History panel from the top toolbar to browse on-device history across three tabs: **Clipboard**, **Voice**, and **Typing**. All history is stored in a local Room SQLite database and can be searched, deleted individually, exported to JSON via the Storage Access Framework, or wiped completely.

| Clipboard History Tab | Voice Transcription History Tab |
| :---: | :---: |
| ![In-keyboard History panel on the Clipboard tab with pin and delete buttons](assets/history-clipboard-tab.jpg) | ![In-keyboard History panel on the Voice tab showing past transcripts, model IDs, latency, and timestamps](assets/history-voice-tab.jpg) |

- **Clipboard (on by default):** Saves copied text and local image references with SHA-256 deduplication, pinning, and retention limits. Entries marked sensitive by the OS are ignored.
- **Voice (on by default):** Lists past local dictations with the model ID, inference latency, and timestamp so you can re-insert any transcript in one tap.
- **Typing (off by default, opt-in):** Disabled until you enable it in **Settings**. Password fields, no-learning fields, locked states, and Incognito mode always bypass recording.

### Customization Studio

The **Studio** tab contains four sub-tabs (`Design`, `Make`, `Gesture`, and `FX`) for tailoring how Lowkey looks and responds, independent of system dark mode.

![Studio Design tab showing built-in keyboard themes including OLED Dark, Strawberry Milk, Luxury Black & Gold, Pastel Mint, Simple Purple, Simple Sky, Cyber Neon, and Nord Frost](assets/studio-theme-gallery.jpg)

#### Themes (`Design`)
- **10 built-in themes:** OLED Dark, Strawberry Milk, Luxury Black & Gold, Pastel Mint, Simple Purple, Simple Sky, Cyber Neon, Nord Frost, Rosé Pine, and Ayu Dark.
- **WCAG-aware contrast:** Surface text and icons automatically adapt based on relative luminance so labels remain readable across every theme.
- **Custom Theme Editor:** Configure solid colors, gradients, or local wallpaper images (with blur and dim sliders), key shapes, borders, corner radius, opacity, fonts, and shadows. Save themes to your library and import or export JSON.

#### Layouts (`Make`)
- **5 built-in presets:** English (India) Simple, English Compact, English Programmer, Simple Symbols, and Math Keyboard.
- **Visual Layout Builder:** Clone or edit layouts by tapping any key to change its primary label, long-press characters, width weight, or special action, then add, remove, or reorder rows. Supports JSON import and export.
- **Display modes:** Switch between Standard, One-Handed, Floating, and Split modes from the Quick Tools drawer or Settings.

#### Multi-Finger Gestures (`Gesture`)
- Configure independent **Two-Finger** (enabled by default: Left = Undo, Right = Redo) and **Three-Finger** directional swipes (Up, Down, Left, Right).
- **Available actions:** None, Undo, Redo, Select All, Copy, Cut, Paste, Start Voice Input, Open Clipboard, Delete Word, Cursor to Start, Cursor to End, Switch Layout, and Toggle Incognito.
- **Rolling-typing protection:** `TouchArbiter` commits keys on release and only triggers a gesture when 2 or 3 fingers land within 80 ms and travel in the same dominant direction (at least 24 dp, within a 30-degree spread, in 400 ms), avoiding accidental triggers during fast two-thumb typing.

#### Animations and Effects (`FX`)
- **8 key-press effects:** None, Scale Bounce, Ripple Wave, Neon Edge Glow, Particle Burst, Color Wave Cascade, Matrix Spark, and Pop-Up Magnifier.
- **5 gesture trail styles:** None, Neon Ribbon, Sparkle Dust, Ink Stroke, and Rainbow Glow.
- **4 panel transitions:** Slide Up, Crossfade, Spring Scale, and Instant.
- **5 voice visualizers:** Pulse Orb, Liquid Waveform, Equalizer Bars, Particle Ring, and Minimal Line.
- Tune animation speed, intensity, glow radius, custom color, theme accent matching, or rainbow cycling.

### Typing, Navigation, and Emoji

- **Offline predictions and shortcuts:** Bundled 9,884-word English frequency lexicon paired with personal word learning (paused in password/incognito fields) and case-insensitive text shortcut expansion. Suggestions stay suggestion-only instead of auto-replacing what you type.
- **Cursor and deletion controls:** Swipe along the spacebar to move the cursor and hold or swipe left on Backspace to delete words. The Quick Tools drawer also opens a dedicated Text Edit panel with cursor arrows and Select/Copy/Paste/Undo/Redo controls.
- **Offline emoji panel:** 1,898 Unicode 15.1 emojis with offline keyword search, ZWJ-safe skin-tone long-press selection, kaomoji, and math/Unicode symbols.
- **System navigation bar integration:** Syncs light/dark navigation bar icon contrast with the active theme luminance and pads the bottom edge cleanly.

---

## Companion App Overview

| Tab | Purpose |
| :--- | :--- |
| **Home** | Three-step IME setup wizard, active status cards, privacy summary, and interactive typing/voice test sandbox |
| **Studio** | `Design` (themes and theme editor), `Make` (visual layout builder), `Gesture` (multi-finger swipe actions), and `FX` (animations and visualizers) |
| **Voice AI** | 10-model catalog with download progress and SHA-256 verification, active model selector, Test Mic latency bench, and Silero VAD settings |
| **Settings** | Languages, smart typing and text shortcuts, style and layout, haptic/sound feedback, local history manager, and privacy audit |

---

## Permissions

| Permission | Reason |
| :--- | :--- |
| `RECORD_AUDIO` | Captures microphone audio for on-device `sherpa-onnx` voice transcription |
| `VIBRATE` | Provides optional key-tap haptic feedback |
| `INTERNET` | Used solely by `asr/download/ModelDownloadManager` for user-initiated speech model downloads from GitHub |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` | Keeps large model downloads running reliably in the background |
| `POST_NOTIFICATIONS` | Displays foreground download progress notifications |

You can review every permission and privacy toggle inside the app under **Settings > Privacy Audit**.

---

## Current Limitations

- English only for both the bundled lexicon (`en_IN`, `en_US` subtypes) and the speech model catalog.
- `arm64-v8a` builds only (no 32-bit ARM or `x86_64` releases yet).
- Alpha builds may be signed with the debug keystore until production signing secrets are configured.

---

## Build from Source

Requires JDK 17+ and the Android SDK (`compileSdk 36`, `minSdk 26`).

```bash
# Run unit tests and build the debug APK
./gradlew testDebugUnitTest assembleDebug

# Install on a connected arm64-v8a device
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Build a minified release APK (falls back to debug signing without env vars)
./gradlew testDebugUnitTest assembleRelease
```

To sign a release build locally, provide these environment variables:

```bash
export KEYSTORE_PATH=/path/to/lowkey-release.jks
export KEYSTORE_PASSWORD=...
export KEY_ALIAS=...
export KEY_PASSWORD=...
```

### Project Layout

```text
app/src/main/java/io/github/aayushvaishnav/lowkey/
  app/     Companion Compose UI (Home, Studio, Voice AI, Settings)
  asr/     Model catalog, AudioRecord, Silero VAD, sherpa-onnx engine, and download/
  core/    DataStore prefs, Room database, themes, layouts, animations, and gestures
  ime/     InputMethodService, PrivacyGuard, TouchArbiter, predictions, and IME UI
```

---

## Design Inspiration

Lowkey's customization workflow was inspired by Samsung Keyboard and Keys Cafe. The two reference screenshots below are from **Samsung Keys Cafe** rather than Lowkey itself:

| Keys Cafe Layout Builder (Reference) | Keys Cafe Gesture Settings (Reference) |
| :---: | :---: |
| ![Samsung Keys Cafe layout builder reference screenshot](assets/reference-keys-cafe-layouts.jpg) | ![Samsung Keys Cafe gesture settings reference screenshot](assets/reference-keys-cafe-gestures.jpg) |

---

## Further Documentation

- [Changelog](CHANGELOG.md)
- [Implementation Plan and Specification](docs/implementation.md)
- [Build and Verification Walkthrough](docs/walkthrough.md)
