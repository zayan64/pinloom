# PinLoom

Ultra-minimal pure-Java Android 13+ (`minSdk 33`, `targetSdk 35`, `arm64-v8a`) standalone WebView web app launcher.
- **100% standalone:** Zero external dependencies, zero Custom Tabs, zero browser handoffs, zero telemetry.
- **Low-RAM architecture:** One-live-WebView LRU across separate Recents tasks, `pauseTimers()` when backgrounded, `onTrimMemory` state-saving teardown, and `128px` cached favicons.
- **Features:** Auto-fetched `title`/`theme-color`/icon, `ShortcutManager` pinning, Share-to-PinLoom, image/file uploads (`ClipData` + `EXTRA_MIME_TYPES`), camera/mic origin gating, downloads, dark mode, Desktop mode, Keep screen on, and Text zoom.
