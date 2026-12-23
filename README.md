# PinLoom

An ultra-minimal, 100% standalone Android web app runner built on Android System WebView. Pure Java, zero external dependencies, zero background services, and zero telemetry.

## Highlights

- **100% Standalone WebView** — No Custom Tabs or delegation to other browsers. All `http`/`https` links stay inside PinLoom.
- **Zero Bloat** — Pure Java with an empty `dependencies {}` block (no AndroidX, Kotlin runtime, or third-party SDKs).
- **Low RAM Architecture** — One-live-WebView LRU eviction (`liveOwner` / `waitingOwner`), ref-counted `pauseTimers()` / `resumeTimers()`, `onTrimMemory(TRIM_MEMORY_BACKGROUND)` teardown, `WebView.MetricsOptOut`, and bitmap/view cleanup in `MainActivity.onStop()`.
- **Large Paste Protection** — Intercepts huge pastes (such as multi-file codebases) before they freeze rich-text `contenteditable` editors like Gemini, offering a 1-tap **Attach as `paste.txt`** flow.
- **App-Like Task Switching** — Separate Recents card per site (`TaskDescription` + `pinloom://site/<id>` + `FLAG_ACTIVITY_NEW_DOCUMENT`), home-screen pinning via `ShortcutManager`, and `moveTaskToBack(true)` at root.

## Features

- Add, edit, delete, and launch saved sites with auto-fetched page title, `theme-color`, and cached `128×128` PNG icons
- Algorithmic dark mode (`setAlgorithmicDarkeningAllowed(true)`)
- Persistent 1P + 3P cookies flushed in `onPause()`, plus one-tap **Clear All Cookies**
- Image & multi-file uploads (`ACTION_GET_CONTENT` + `EXTRA_MIME_TYPES` + `ClipData`)
- Origin-gated camera and microphone permissions
- `DownloadManager` downloads (with `data:` / `blob:` guard)
- Long-press link/image menu
- Share-to-PinLoom (`ACTION_SEND`, 4,096-character cap)
- Per-site toggles: Desktop mode, Keep screen on, and Text zoom
- Predictive back support (`enableOnBackInvokedCallback="true"`), `adjustResize` keyboard handling, and renderer-crash recovery (`onRenderProcessGone`)

## RAM Usage

Observed on-device in **Developer Options → Running services** (cached background process, single snapshot):

| App | Host | Renderer | Total |
| :--- | ---: | ---: | ---: |
| **PinLoom (v2.2)** | 83 MB | 193 MB | **276 MB** |
| Native Alpha (comparison) | 112 MB | 197 MB | 309 MB |
| PinLoom (earlier v1.5/v1.8) | 100 MB | 239 MB | 339 MB |

*Note: Running Services is a point-in-time snapshot. For controlled comparisons, measure `adb shell dumpsys meminfo` (`TOTAL PSS` + `TOTAL SWAP PSS`) across alternating runs.*

## Technical Specs

- **Package:** `com.zayan64.pinloom`
- **Language:** Pure Java 17
- **Dependencies:** None (`dependencies {}`)
- **SDK:** `minSdk 33` (Android 13+), `targetSdk 35`, `compileSdk 35`
- **ABI:** `arm64-v8a`
- **Toolchain:** Gradle `8.10.2` / AGP `8.7.3`

## Download & Install

Grab the latest signed `PinLoom-v*.apk` from [GitHub Releases](https://github.com/zayan64/pinloom/releases).

Every release is signed with the same persistent PKCS12 keystore so updates install cleanly over older versions without losing data or logins.

## Building (GitHub Actions)

APKs are built and published automatically via `.github/workflows/build.yml` on pushed `v*` tags using these repository secrets:

- `KEYSTORE_B64`
- `KEYSTORE_PASS`
- `KEY_ALIAS`
- `KEY_PASS`

## Known Limitations

- **Google SSO:** Google officially discourages OAuth sign-in inside embedded WebViews. PinLoom intentionally avoids brittle user-agent spoofing.
- **Safe Browsing:** Kept enabled by default.
