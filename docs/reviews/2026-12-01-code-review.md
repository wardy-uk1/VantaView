# VantaView code review – 1 December 2026

Reviewed: the whole app on `main` (184 Kotlin files, about 30,400 lines), with extra attention on everything changed since v2.2.0. That covers the film and series page redesign, Collections, the stream-choice and player changes, and the full-screen and edge fixes.

Tools: Android lint (`lintDebug`), the Kotlin compiler's warnings, the unit tests, a read-through of the new code, and the automated phone and TV emulator checks.

## Summary

| | Before | After |
|---|---|---|
| Lint errors | 17 | **0** |
| Kotlin compiler warnings | 13 | **0** |
| Logic bugs found in review | 3 | **0** (fixed) |
| Unit tests | pass | pass |
| VantaView crashes on the TV emulators (Android 9, Android 9 with 1 GB, Google TV 14) | none | none |

All fixes are in the **test build** only (commits `638ce38`, `fad450b` and `11e0ead`). The main release (2.2.2) is unchanged.

## App size

The APK is **117 MB** (test build 117.1 MB; release 2.2.2 117.1 MB).

| Part | Size (compressed) | Notes |
|---|---|---|
| Torrent engine (libtorrent4j) | about 64 MB | one copy for each of 4 processor types |
| Text reading for Smart Add (Tesseract and Leptonica, plus English data) | about 26 MB | 4 copies, plus 2 MB of data |
| AI subtitles (Whisper) | about 8 MB | 4 copies |
| App code (dex) | about 12 MB | not shrunk (R8 is off) |
| Translations, pictures, everything else | about 2 MB | |

About 101 MB is native libraries, packed for arm64, armv7, x86_64 and x86. The two Intel builds, about 54 MB, are mainly used by emulators.

Ways to reduce it. **None of these is done yet**; each one is a decision:

1. Ship only the ARM libraries in main releases. That brings it to about 63 MB. Phones, TVs and Fire Sticks are unaffected, and test builds keep the Intel copies for the emulator checks.
2. Compress the native libraries inside the APK. That's roughly 20 to 30 MB less to download, but more space taken once installed.
3. Turn on R8 code shrinking. That's roughly 6 to 8 MB less, but it needs rules and testing for code loaded by name (Room, Hilt, JNI libraries, JSON).

## Findings and fixes

### Logic bugs (found by reading the code)

| # | Where | What was wrong | Fix | Resolution |
|---|---|---|---|---|
| 1 | Film page on TVs and wide screens (`DetailsScreen.kt`) | Pressing ▶ Play while the streams panel was still loading cleared the panel. The panel then started loading again by itself, and that cancelled the play. | The panel only starts loading by itself when nothing is already looking for a stream (`ui.finding == null`). | Fixed in `638ce38`; build passes. |
| 2 | Episode ⋯ › Choose stream on TVs and wide screens (`DetailsScreen.kt`) | Opened the old pop-up list instead of the new side panel. | Wide screens show the episode's streams in the side panel (`vm.showStreams(v)`); phones keep the pop-up. | Fixed in `638ce38`; build passes. |
| 3 | Player › Streams list (`VodPlayerViewModel.kt`) | A stream picked by hand was skipped after 15 seconds if it was slow to start. The 15-second limit is meant only for streams VantaView tries by itself. | The player remembers whether the stream playing was chosen by the viewer (`chosenNow`), and the 15-second limit doesn't apply to those. | Fixed in `638ce38`; build passes. |

### Lint errors

| # | Lint check | Where | What it meant | Fix | Resolution |
|---|---|---|---|---|---|
| 4 | UnsafeOptInUsageError (×8) | `PlayerExtras.kt` (stream info overlay) | Used Media3 player calls marked "unstable" without saying so. | Marked the overlay `@OptIn(UnstableApi::class)`. | Gone from the lint report. |
| 5 | RestrictedApi (×3) | `MainActivity.kt` (key presses) | Lint thought `super.dispatchKeyEvent` was off-limits. It's Activity's own key handling, a known false alarm. | Suppressed on that method, with a comment explaining why. | Gone from the lint report. |
| 6 | ByteOrderMark (×3) | `NuvioImport.kt`, `StalkerClient.kt` | An invisible byte-order-mark character was typed straight into the code (used to strip one from downloaded text). | Replaced with the escape `"﻿"`. It does the same thing and is visible. | Gone from the lint report. |
| 7 | UnusedBoxWithConstraintsScope | `ConsoleHome.kt` | A layout measured the screen size but never used it. | Changed to a plain `Box`. | Gone from the lint report. |
| 8 | ProduceStateDoesNotAssignValue (×2) | `GuideScreen.kt`, `LiveScreen.kt` | Lint said the guide loaders never set their value. They do, so this is a false alarm. Rewriting them the standard way didn't satisfy it. | Suppressed on the two functions, with a comment explaining why. | Gone from the lint report: lint now shows **0 errors** (run `46621046892`). |

### Compiler warnings

| # | Where | What it meant | Fix | Resolution |
|---|---|---|---|---|
| 9 | `AppShell.kt`, `HomeScreen.kt` | The TV Series icon used an outdated icon (`Icons.Filled.List`). | Switched to `Icons.AutoMirrored.Filled.List`, which also flips correctly for right-to-left languages. | No warnings. |
| 10 | `LivePreview.kt` | `LocalLifecycleOwner` came from its old, deprecated place. | Imported it from `androidx.lifecycle.compose`. | No warnings. |
| 11 | `LiveViewModel.kt` (×9), `AddonRepository.kt` | Used experimental coroutine features without marking them. | Marked with `@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)`. | No warnings. |

### Checked and left as they are (deliberate)

| Lint check | Why it stays |
|---|---|
| InsecureBaseConfiguration (plain http allowed) | Many IPTV providers only serve http. |
| SetJavaScriptEnabled | The YouTube trailer player needs JavaScript. It only loads YouTube's own player. |
| CustomX509TrustManager | Existing certificate handling for providers. Not changed in this review. |
| OldTargetApi (targets Android 14) | Moving to a newer target changes several Android behaviours, so it should be a planned change of its own. |
| GradleDependency (×16) | Newer library versions exist. Updating them is a separate job with its own testing. |
| Smaller notes (AutoboxingStateCreation, ApplySharedPref, ModifierParameter and others) | Style and small performance hints, not faults. |

### Emulator checks

- **TV emulators (Android 9, Android 9 with 1 GB, Google TV 14): VantaView had no crashes.**
  - The crash reports in those logs all come from the emulator's own built-in "Live Channels" app (`com.android.tv`, "no such column: failed_reason"). That isn't VantaView.
- **Memory on the 1 GB TV:** 75 to 104 MB while browsing and playing a channel.
- **The phone check for these exact commits was still running when this write-up was made.**
  - The previous phone run (29 November) confirmed the strip fix: the player fills the width after being sideways.
  - It also confirmed the new film and series pages sideways: the artwork, logo, IMDb badge and the Streams and Episodes panels.

## Still open

- A decision on the app size options above.
- The phone check doesn't yet reach the film page held upright, and doesn't tap Android's location question away (the button uses a curly apostrophe). These are problems with the test script, not the app.
- u/Turbulent-Invite2673's buffering: their full log shows one channel whose stream arrived too slowly. Every other channel played smoothly. We're waiting to hear which channels buffer for them.
