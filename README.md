# PinLoom

An ultra-minimal, 100% standalone Android web app runner built on Android System WebView. Pure Java, zero external dependencies, zero background services, and zero telemetry.

## Highlights

- **100% Standalone WebView** — Zero Custom Tabs or delegation to other browsers. All `http`/`https` links stay inside PinLoom.
- **Zero Bloat** — Pure Java with an empty `dependencies {}` block (`minSdk 33`, `targetSdk 35`, `arm64-v8a`).
- **Low RAM Architecture** — One-live-WebView LRU eviction, ref-counted `pauseTimers()`/`resumeTimers()`, `onTrimMemory(TRIM_MEMORY_BACKGROUND)` teardown, `WebView.MetricsOptOut`, and bitmap/view cleanup in `MainActivity.onStop()`.
- **Reels & Video Tuning (v3.2)** — Foreground renderer priority, scoped `setOffscreenPreRaster` only on `instagram.com`, passive `/reels` snap-assist (fixes WebView snap-back on thumb flicks), `backdrop-filter` removal, preload hint for the next non-MSE video (`readyState >= 3`), and fullscreen video support (`onShowCustomView` / `onHideCustomView`).
- **Large Paste Protection** — Intercepts huge pastes before they freeze rich-text editors like Gemini, offering **Attach as `paste.txt`** with 256 KB cap, 250 ms dedupe, and `isVisible`/epoch guards.

## RAM Usage (Running Services, single snapshot)

- **PinLoom (v2.2 baseline):** 83 MB host + 193 MB renderer = **276 MB**
- **Native Alpha (comparison):** 112 MB host + 197 MB renderer = 309 MB

## Known Limits

- **Background push notifications & native Reels/Story editor:** Not available in standalone WebView (web platform limit).
- **Google SSO:** Google discourages OAuth inside embedded WebViews; PinLoom does not spoof user agents.
- **High refresh rate:** PinLoom does not cap frame rate; if locked to 60 Hz, check your ROM's per-app/WebView refresh-rate setting.
