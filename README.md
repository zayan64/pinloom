# PinLoom

Ultra-minimal pure-Java Android 13+ (`arm64-v8a`) hybrid web app launcher.
- **Speed Mode (default):** Chromium Custom Tabs with `warmup()` and `mayLaunchUrl()` delegating to your main browser (shared RAM, logins, extensions).
- **Fullscreen Mode (optional):** Barebones System WebView with dark mode, file uploads, camera/mic permissions, and pull-to-refresh.
- **Zero bloat:** Zero dependencies, zero background services, zero telemetry.
