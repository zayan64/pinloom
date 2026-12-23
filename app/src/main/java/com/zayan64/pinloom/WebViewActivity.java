package com.zayan64.pinloom;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;
import java.util.ArrayList;
import java.util.List;

public final class WebViewActivity extends Activity {
    private static final int REQ_FILE = 101;
    private static final int REQ_PERM = 102;
    private static final String DESKTOP_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    private WebView webView;
    private ProgressBar progress;
    private ValueCallback<Uri[]> fileCallback;
    private PermissionRequest pendingPerm;
    private float downY;
    private boolean canPull;

    @SuppressLint({"SetJavaScriptEnabled", "ClickableViewAccessibility"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String id = getIntent().getStringExtra(LaunchActivity.EXTRA_ID);
        String title = getIntent().getStringExtra(LaunchActivity.EXTRA_TITLE);
        String url = getIntent().getStringExtra(LaunchActivity.EXTRA_URL);
        if (url == null || url.isEmpty()) url = "https://gemini.google.com";
        if (title == null || title.isEmpty()) title = "PinLoom";
        int color = getIntent().getIntExtra(LaunchActivity.EXTRA_COLOR, 0xFF4285F4);
        boolean desktop = getIntent().getBooleanExtra(LaunchActivity.EXTRA_DESKTOP, false);
        boolean keepOn = getIntent().getBooleanExtra(LaunchActivity.EXTRA_KEEP_ON, false);
        int zoom = getIntent().getIntExtra(LaunchActivity.EXTRA_ZOOM, 100);

        if (keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        boolean dark = ThemeUtil.isDark(this);
        int bg = dark ? 0xFF0E0E10 : 0xFFFFFFFF;

        Bitmap icon = id != null ? IconStore.loadCached(this, id) : null;
        if (icon == null) icon = IconStore.makeFallback(new SiteEntry(id, title, url, color, desktop, keepOn, zoom));
        setTaskDescription(new ActivityManager.TaskDescription(title, icon, bg));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(bg);
        root.setFitsSystemWindows(true);
        webView = new WebView(this);
        webView.setBackgroundColor(bg);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true);
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(progress);
        setContentView(root);
        ThemeUtil.applyBars(this, bg, dark);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setOffscreenPreRaster(true);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setAlgorithmicDarkeningAllowed(true);
        ws.setTextZoom(zoom);
        if (desktop) {
            ws.setUserAgentString(DESKTOP_UA);
            ws.setUseWideViewPort(true);
            ws.setLoadWithOverviewMode(true);
        }

        // 100% self-contained: keep all http/https links inside PinLoom
        webView.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                String scheme = req.getUrl().getScheme();
                return scheme != null && !"http".equals(scheme) && !"https".equals(scheme);
            }
        });

        webView.setDownloadListener((dlUrl, ua, cd, mime, len) -> enqueueDownload(dlUrl, ua, cd, mime));

        webView.setOnLongClickListener(v -> {
            WebView.HitTestResult hit = webView.getHitTestResult();
            int type = hit.getType();
            String extra = hit.getExtra();
            if (extra == null || extra.isEmpty()) return false;
            if (type == WebView.HitTestResult.SRC_ANCHOR_TYPE
                    || type == WebView.HitTestResult.IMAGE_TYPE
                    || type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                boolean isImg = type != WebView.HitTestResult.SRC_ANCHOR_TYPE;
                String[] opts = isImg
                        ? new String[]{"Copy link", "Share", "Save image"}
                        : new String[]{"Copy link", "Share"};
                new AlertDialog.Builder(this)
                        .setTitle(extra)
                        .setItems(opts, (d, i) -> {
                            if (i == 0) {
                                ClipboardManager cm = getSystemService(ClipboardManager.class);
                                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("url", extra));
                                Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
                            } else if (i == 1) {
                                startActivity(Intent.createChooser(
                                        new Intent(Intent.ACTION_SEND).setType("text/plain")
                                                .putExtra(Intent.EXTRA_TEXT, extra), "Share"));
                            } else if (i == 2) {
                                enqueueDownload(extra, ws.getUserAgentString(), null, "image/*");
                            }
                        }).show();
                return true;
            }
            return false;
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int p) {
                progress.setVisibility(p < 100 ? View.VISIBLE : View.GONE);
                progress.setProgress(p);
            }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                String[] accepts = p.getAcceptTypes();
                List<String> mimes = new ArrayList<>();
                if (accepts != null) {
                    for (String a : accepts) {
                        if (a != null && !a.trim().isEmpty()) {
                            for (String part : a.split(",")) {
                                String t = part.trim();
                                if (!t.isEmpty() && !mimes.contains(t)) mimes.add(t);
                            }
                        }
                    }
                }
                if (mimes.size() == 1) {
                    i.setType(mimes.get(0));
                } else if (mimes.size() > 1) {
                    i.setType("*/*");
                    i.putExtra(Intent.EXTRA_MIME_TYPES, mimes.toArray(new String[0]));
                } else {
                    i.setType("*/*");
                }
                if (p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                try { startActivityForResult(Intent.createChooser(i, "Select file"), REQ_FILE); }
                catch (Exception e) {
                    try { startActivityForResult(p.createIntent(), REQ_FILE); }
                    catch (Exception e2) { fileCallback = null; return false; }
                }
                return true;
            }
            @Override public void onPermissionRequest(PermissionRequest req) {
                List<String> need = new ArrayList<>();
                for (String res : req.getResources()) {
                    if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)
                            && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                        need.add(Manifest.permission.CAMERA);
                    }
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)
                            && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        need.add(Manifest.permission.RECORD_AUDIO);
                    }
                }
                if (need.isEmpty()) req.grant(req.getResources());
                else {
                    pendingPerm = req;
                    requestPermissions(need.toArray(new String[0]), REQ_PERM);
                }
            }
        });



        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> {
                    if (webView.canGoBack()) webView.goBack();
                    else moveTaskToBack(true);
                });

        webView.loadUrl(url);
    }

    @Override protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true);
            webView.onResume();
        }
    }

    @Override protected void onPause() {
        if (webView != null) {
            webView.onPause();
            CookieManager.getInstance().flush();
            webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_WAIVED, true);
        }
        super.onPause();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (webView != null && level >= TRIM_MEMORY_BACKGROUND) {
            webView.clearCache(false);
        }
    }

    private void enqueueDownload(String url, String ua, String cd, String mime) {
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            if (mime != null) r.setMimeType(mime);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) r.addRequestHeader("Cookie", cookie);
            if (ua != null) r.addRequestHeader("User-Agent", ua);
            String fn = URLUtil.guessFileName(url, cd, mime);
            r.setTitle(fn);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fn);
            DownloadManager dm = getSystemService(DownloadManager.class);
            if (dm != null) {
                dm.enqueue(r);
                Toast.makeText(this, "Downloading " + fn, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception ignored) {
            Toast.makeText(this, "Download failed", Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_FILE && fileCallback != null) {
            Uri[] out = null;
            if (res == RESULT_OK && data != null) {
                if (data.getClipData() != null && data.getClipData().getItemCount() > 0) {
                    int n = data.getClipData().getItemCount();
                    out = new Uri[n];
                    for (int k = 0; k < n; k++) out[k] = data.getClipData().getItemAt(k).getUri();
                } else if (data.getData() != null) {
                    out = new Uri[]{ data.getData() };
                } else {
                    out = WebChromeClient.FileChooserParams.parseResult(res, data);
                }
            }
            fileCallback.onReceiveValue(out);
            fileCallback = null;
        }
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
        if (req == REQ_PERM && pendingPerm != null) {
            boolean ok = grants.length > 0;
            for (int g : grants) ok &= (g == PackageManager.PERMISSION_GRANTED);
            if (ok) pendingPerm.grant(pendingPerm.getResources());
            else pendingPerm.deny();
            pendingPerm = null;
        }
    }

    @Override protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
