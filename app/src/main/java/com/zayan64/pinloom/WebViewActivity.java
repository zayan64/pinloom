package com.zayan64.pinloom;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebBackForwardList;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;
import org.json.JSONObject;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

public final class WebViewActivity extends Activity {
    private static final int REQ_FILE = 101;
    private static final int REQ_PERM = 102;
    private static final int FAST_PASTE_MIN = 3000;
    private static final int ATTACH_PASTE_MIN = 20000;
    private static final int MAX_PASTE_CHARS = 262144;
    private static final long PASTE_DEDUPE_MS = 250L;
    private static final String DESKTOP_UA =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    private static final String FAST_PASTE_JS =
            "(function(){if(window.__plFast)return;window.__plFast=1;"
          + "document.addEventListener('paste',function(e){"
          + "var t=e.clipboardData&&e.clipboardData.getData('text/plain');"
          + "if(!t||t.length<" + FAST_PASTE_MIN + ")return;"
          + "e.preventDefault();e.stopImmediatePropagation();"
          + "if(window.PinLoomBridge){window.PinLoomBridge.onLargePaste(t);}"
          + "},true);})();";

    // Dormant outside /reels. Adds passive snap-assist (fixes WebView snap-back) + preload hint for next http(s) video.
    private static final String REELS_PERF_JS =
            "(function(){if(window.__plReels){window.__plReels();return;}"
          + "var ID='pl-reels-perf',w=null,was=null,sx=0,sy=0,st=0,sc=null,sTop=0;"
          + "function onReels(){return /^\\/reels(\\/|$)/.test(location.pathname);}"
          + "function cool(){if(!w)return;"
          + "if(was===null)w.removeAttribute('preload');else w.setAttribute('preload',was);w=null;}"
          + "function warm(){var a=document.getElementsByTagName('video'),i=0;"
          + "while(i<a.length&&a[i].paused)i++;var c=a[i],n=a[i+1];"
          + "if(!c||!n||n===w||c.readyState<3||!/^https?:/.test(n.currentSrc||n.src))return;"
          + "cool();if(n.getAttribute('preload')==='auto')return;"
          + "w=n;was=n.getAttribute('preload');n.setAttribute('preload','auto');}"
          + "function apply(){var s=document.getElementById(ID);"
          + "if(!onReels()){cool();if(s)s.remove();return;}"
          + "if(!s){s=document.createElement('style');s.id=ID;"
          + "s.textContent='[style*=\"backdrop-filter\"],header,nav,footer{backdrop-filter:none!important;-webkit-backdrop-filter:none!important}';"
          + "(document.head||document.documentElement).appendChild(s);}"
          + "warm();}"
          + "function findScroller(el){"
          + "while(el&&el!==document.body&&el!==document.documentElement){"
          + "var oy=getComputedStyle(el).overflowY;"
          + "if((oy==='auto'||oy==='scroll')&&el.scrollHeight>el.clientHeight*1.3&&el.getElementsByTagName('video').length>=2)return el;"
          + "el=el.parentElement;}"
          + "var d=document.scrollingElement||document.documentElement;"
          + "return (d&&d.scrollHeight>d.clientHeight*1.3)?d:null;}"
          + "document.addEventListener('touchstart',function(e){"
          + "sc=null;if(!onReels()||e.touches.length!==1)return;"
          + "var t=e.target;"
          + "if(t&&t.closest&&t.closest('[role=\"dialog\"],[contenteditable],input,textarea'))return;"
          + "var el=findScroller(t);if(!el)return;"
          + "sc=el;sTop=el.scrollTop;sx=e.touches[0].clientX;sy=e.touches[0].clientY;st=Date.now();"
          + "},{passive:true,capture:true});"
          + "document.addEventListener('touchend',function(e){"
          + "if(!sc||!onReels()||!e.changedTouches.length){sc=null;return;}"
          + "var el=sc,base=sTop;sc=null;"
          + "var dx=sx-e.changedTouches[0].clientX,dy=sy-e.changedTouches[0].clientY;"
          + "var ady=Math.abs(dy);if(ady<40||Math.abs(dx)>ady)return;"
          + "var dt=Math.max(1,Date.now()-st),vel=ady/dt,h=el.clientHeight;"
          + "if(h<100)return;"
          + "if(ady<h*0.12&&!(ady>=55&&vel>=0.35))return;"
          + "setTimeout(function(){"
          + "if(!onReels()||Math.abs(el.scrollTop-base)>=h*0.45)return;"
          + "var max=Math.max(0,el.scrollHeight-h);"
          + "var target=Math.round(base/h)*h+(dy>0?h:-h);"
          + "target=Math.max(0,Math.min(max,target));"
          + "if(Math.abs(target-el.scrollTop)>20)el.scrollTo({top:target,behavior:'smooth'});"
          + "},40);"
          + "},{passive:true,capture:true});"
          + "window.__plReels=apply;"
          + "['playing','canplaythrough','loadstart'].forEach(function(e){document.addEventListener(e,apply,true);});"
          + "['pushState','replaceState'].forEach(function(k){var o=history[k];"
          + "history[k]=function(){var r=o.apply(this,arguments);apply();return r;};});"
          + "window.addEventListener('popstate',apply);apply();"
          + "})();";

    private static int startedCount = 0;
    private static WeakReference<WebViewActivity> liveOwner = new WeakReference<>(null);
    private static WeakReference<WebViewActivity> waitingOwner = new WeakReference<>(null);

    private FrameLayout root;
    private WebView webView;
    private ProgressBar progress;
    private ValueCallback<Uri[]> fileCallback;
    private PermissionRequest pendingPerm;
    private Bundle savedWebState;
    private Bundle deferredRestore;
    private boolean isVisible;
    private boolean needsRebuild;
    private long lastPasteAt;
    private int pasteEpoch;
    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;

    private String siteUrl;
    private String baseHost;
    private boolean desktop;
    private int zoom;
    private int bg;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String id = getIntent().getStringExtra(LaunchActivity.EXTRA_ID);
        String title = getIntent().getStringExtra(LaunchActivity.EXTRA_TITLE);
        siteUrl = getIntent().getStringExtra(LaunchActivity.EXTRA_URL);
        if (siteUrl == null || siteUrl.isEmpty()) siteUrl = "https://gemini.google.com";
        if (title == null || title.isEmpty()) title = "PinLoom";
        int color = getIntent().getIntExtra(LaunchActivity.EXTRA_COLOR, 0xFF4285F4);
        desktop = getIntent().getBooleanExtra(LaunchActivity.EXTRA_DESKTOP, false);
        boolean keepOn = getIntent().getBooleanExtra(LaunchActivity.EXTRA_KEEP_ON, false);
        zoom = getIntent().getIntExtra(LaunchActivity.EXTRA_ZOOM, 100);
        baseHost = Uri.parse(siteUrl).getHost();

        if (keepOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        boolean dark = ThemeUtil.isDark(this);
        bg = dark ? 0xFF0E0E10 : 0xFFFFFFFF;

        Bitmap icon = id != null ? IconStore.loadCached(this, id) : null;
        if (icon == null) icon = IconStore.makeFallback(new SiteEntry(id, title, siteUrl, color, desktop, keepOn, zoom));
        setTaskDescription(new ActivityManager.TaskDescription(title, icon, bg));

        root = new FrameLayout(this);
        root.setBackgroundColor(bg);
        root.setFitsSystemWindows(true);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));
        root.addView(progress);

        setContentView(root);
        ThemeUtil.applyBars(this, bg, dark);

        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, () -> {
                    if (customView != null) hideCustomView();
                    else if (webView != null && webView.canGoBack()) webView.goBack();
                    else moveTaskToBack(true);
                });

        claimWebViewSlot(savedInstanceState);
    }

    private void claimWebViewSlot(Bundle restore) {
        if (webView != null) return;
        WebViewActivity prev = liveOwner.get();
        if (prev != null && prev != this) {
            if (prev.fileCallback != null || prev.pendingPerm != null) {
                deferredRestore = restore;
                waitingOwner = new WeakReference<>(this);
                return;
            }
            prev.evictForSiteSwitch();
        }
        liveOwner = new WeakReference<>(this);
        createWebView(restore);
    }

    private void evictForSiteSwitch() {
        pasteEpoch++;
        hideCustomView();
        if (webView == null) return;
        try {
            Bundle state = new Bundle();
            if (webView.saveState(state) != null) savedWebState = state;
        } catch (Throwable ignored) {}
        WebView old = webView;
        if (old.getParent() instanceof ViewGroup) ((ViewGroup) old.getParent()).removeView(old);
        old.stopLoading();
        webView = null;
        needsRebuild = true;
        old.destroy();
    }

    private static void resumeWaitingOwner() {
        WebViewActivity next = waitingOwner.get();
        if (next != null && !next.isFinishing() && !next.isDestroyed()) {
            waitingOwner = new WeakReference<>(null);
            if (next.isVisible) {
                Bundle st = next.deferredRestore;
                next.deferredRestore = null;
                next.claimWebViewSlot(st);
            } else {
                if (next.deferredRestore != null) next.savedWebState = next.deferredRestore;
                next.deferredRestore = null;
                next.needsRebuild = true;
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void createWebView(Bundle restore) {
        webView = new FastWebView(this);
        webView.setBackgroundColor(bg);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
        webView.addJavascriptInterface(new PasteBridge(), "PinLoomBridge");

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setAlgorithmicDarkeningAllowed(true);
        ws.setTextZoom(zoom);
        ws.setOffscreenPreRaster(isInstagramUrl(siteUrl));
        if (desktop) {
            ws.setUserAgentString(DESKTOP_UA);
            ws.setUseWideViewPort(true);
            ws.setLoadWithOverviewMode(true);
        }

        webView.setWebViewClient(new WebViewClient() {
            @Override public void onPageStarted(WebView v, String url, Bitmap favicon) {
                pasteEpoch++;
                v.getSettings().setOffscreenPreRaster(isInstagramUrl(url));
            }

            @Override public void onPageFinished(WebView v, String url) {
                v.evaluateJavascript(FAST_PASTE_JS, null);
                boolean isIg = isInstagramUrl(url);
                v.getSettings().setOffscreenPreRaster(isIg);
                if (isIg) v.evaluateJavascript(REELS_PERF_JS, null);
            }

            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                String scheme = req.getUrl().getScheme();
                return scheme != null && !"http".equals(scheme) && !"https".equals(scheme);
            }

            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                pasteEpoch++;
                hideCustomView();
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                    fileCallback = null;
                }
                if (pendingPerm != null) {
                    pendingPerm.deny();
                    pendingPerm = null;
                }
                if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
                v.destroy();
                if (v == webView) webView = null;
                resumeWaitingOwner();
                if (isVisible && webView == null) claimWebViewSlot(savedWebState);
                else if (webView == null) needsRebuild = true;
                return true;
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
                String dlgTitle = extra.length() > 120 ? extra.substring(0, 120) + "…" : extra;
                new AlertDialog.Builder(this)
                        .setTitle(dlgTitle)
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

            @Override public void onShowCustomView(View view, CustomViewCallback cb) {
                if (customView != null) { cb.onCustomViewHidden(); return; }
                customView = view;
                customViewCallback = cb;
                root.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                WindowInsetsController ic = getWindow().getInsetsController();
                if (ic != null) {
                    ic.hide(WindowInsets.Type.systemBars());
                    ic.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
            }

            @Override public void onHideCustomView() {
                hideCustomView();
            }

            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                if (webView != null) webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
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
                if (mimes.size() == 1) i.setType(mimes.get(0));
                else if (mimes.size() > 1) {
                    i.setType("*/*");
                    i.putExtra(Intent.EXTRA_MIME_TYPES, mimes.toArray(new String[0]));
                } else i.setType("*/*");
                if (p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                    i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                }
                try { startActivityForResult(Intent.createChooser(i, "Select file"), REQ_FILE); }
                catch (Exception e) {
                    try { startActivityForResult(p.createIntent(), REQ_FILE); }
                    catch (Exception e2) {
                        fileCallback = null;
                        if (webView != null) webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, !isVisible);
                        resumeWaitingOwner();
                        return false;
                    }
                }
                return true;
            }

            @Override public void onPermissionRequest(PermissionRequest req) {
                String reqHost = req.getOrigin() != null ? req.getOrigin().getHost() : null;
                if (baseHost == null || reqHost == null || !sameSite(baseHost, reqHost)) {
                    req.deny();
                    return;
                }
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

        root.addView(webView, 0, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        WebBackForwardList restored = restore != null ? webView.restoreState(restore) : null;
        if (restored == null) webView.loadUrl(siteUrl);
        savedWebState = null;
        needsRebuild = false;
    }

    private final class PasteBridge {
        @JavascriptInterface public void onLargePaste(String text) {
            if (text != null) runOnUiThread(() -> handleLargePaste(text));
        }
    }

    private void hideCustomView() {
        if (customView == null) return;
        root.removeView(customView);
        customView = null;
        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customViewCallback = null;
        }
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) ic.show(WindowInsets.Type.systemBars());
    }

    private void handleLargePaste(String raw) {
        if (webView == null || !isVisible || isFinishing() || isDestroyed()) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastPasteAt < PASTE_DEDUPE_MS) return;
        lastPasteAt = now;
        if (raw.length() > MAX_PASTE_CHARS) {
            Toast.makeText(this, "Paste too large (max 256 KB); attach as a file", Toast.LENGTH_SHORT).show();
            return;
        }
        int epoch = pasteEpoch;
        if (raw.length() < ATTACH_PASTE_MIN) {
            fastInject(raw, epoch);
            return;
        }
        int kb = Math.max(1, raw.length() / 1024);
        new AlertDialog.Builder(this)
                .setTitle("Large paste (" + kb + " KB)")
                .setMessage("Attach as paste.txt to avoid freezing the editor?")
                .setPositiveButton("Attach as paste.txt", (d, w) -> attachAsTxt(raw, epoch))
                .setNeutralButton("Paste as text", (d, w) -> fastInject(raw, epoch))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void attachAsTxt(String raw, int epoch) {
        if (webView == null || !isVisible || isFinishing() || isDestroyed() || epoch != pasteEpoch) return;
        String q = JSONObject.quote(raw);
        String js = "(function(t){try{"
                + "var f=new File([t],'paste.txt',{type:'text/plain'});"
                + "var dt=new DataTransfer();dt.items.add(f);"
                + "var inp=document.querySelector('input[type=\"file\"]');"
                + "if(inp){inp.files=dt.files;inp.dispatchEvent(new Event('change',{bubbles:true}));return 'ok';}"
                + "var el=document.activeElement||document.body;"
                + "el.dispatchEvent(new DragEvent('drop',{bubbles:true,cancelable:true,dataTransfer:dt}));"
                + "return 'drop';"
                + "}catch(e){return 'fail';}})(" + q + ");";
        webView.evaluateJavascript(js, res -> {
            if (isFinishing() || isDestroyed() || epoch != pasteEpoch) return;
            if ("\"fail\"".equals(res) || "null".equals(res)) fastInject(raw, epoch);
            else if ("\"ok\"".equals(res)) Toast.makeText(this, "Attached paste.txt (" + (raw.length() / 1024) + " KB)", Toast.LENGTH_SHORT).show();
            else Toast.makeText(this, "Dropped paste.txt (" + (raw.length() / 1024) + " KB)", Toast.LENGTH_SHORT).show();
        });
    }

    private void fastInject(String raw, int epoch) {
        if (webView == null || !isVisible || isFinishing() || isDestroyed() || epoch != pasteEpoch) return;
        String q = JSONObject.quote(raw);
        String js = "(function(t){var el=document.activeElement;if(!el)return;"
                + "var prev=el.style.contain,ps=el.spellcheck,pa=el.getAttribute('autocorrect');"
                + "try{el.spellcheck=false;el.setAttribute('autocorrect','off');el.style.contain='layout style';}catch(x){}"
                + "if(el.tagName==='TEXTAREA'||el.tagName==='INPUT'){"
                + "el.setRangeText(t,el.selectionStart,el.selectionEnd,'end');"
                + "el.dispatchEvent(new Event('input',{bubbles:true}));"
                + "}else{document.execCommand('insertText',false,t);}"
                + "requestAnimationFrame(function(){try{el.style.contain=prev||'';el.spellcheck=ps;if(pa===null)el.removeAttribute('autocorrect');else el.setAttribute('autocorrect',pa);}catch(x){}});})(" + q + ");";
        webView.evaluateJavascript(js, null);
        if (raw.length() >= 8000) {
            Toast.makeText(this, "Fast-pasted " + (raw.length() / 1024) + " KB", Toast.LENGTH_SHORT).show();
        }
    }

    private final class FastWebView extends WebView {
        FastWebView(Context ctx) { super(ctx); }

        @Override public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
            InputConnection base = super.onCreateInputConnection(outAttrs);
            if (base == null) return null;
            return new InputConnectionWrapper(base, true) {
                @Override public boolean commitText(CharSequence text, int newCursorPosition) {
                    if (text != null && text.length() >= FAST_PASTE_MIN) {
                        String copy = text.toString();
                        runOnUiThread(() -> handleLargePaste(copy));
                        return true;
                    }
                    return super.commitText(text, newCursorPosition);
                }

                @Override public boolean setComposingText(CharSequence text, int newCursorPosition) {
                    if (text != null && text.length() >= FAST_PASTE_MIN) {
                        String copy = text.toString();
                        runOnUiThread(() -> handleLargePaste(copy));
                        return true;
                    }
                    return super.setComposingText(text, newCursorPosition);
                }

                @Override public boolean performContextMenuAction(int id) {
                    if (id == android.R.id.paste || id == android.R.id.pasteAsPlainText) {
                        ClipboardManager cm = getSystemService(ClipboardManager.class);
                        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null
                                && cm.getPrimaryClip().getItemCount() > 0) {
                            CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(getContext());
                            if (cs != null && cs.length() >= FAST_PASTE_MIN) {
                                String copy = cs.toString();
                                runOnUiThread(() -> handleLargePaste(copy));
                                return true;
                            }
                        }
                    }
                    return super.performContextMenuAction(id);
                }
            };
        }
    }

    private boolean isInstagramUrl(String url) {
        if (url == null) return false;
        String host = Uri.parse(url).getHost();
        return host != null && sameSite("instagram.com", host);
    }

    private boolean sameSite(String a, String b) {
        a = a.toLowerCase().replaceFirst("^www\\.", "");
        b = b.toLowerCase().replaceFirst("^www\\.", "");
        return a.equals(b) || b.endsWith("." + a) || a.endsWith("." + b);
    }

    @Override protected void onStart() {
        super.onStart();
        isVisible = true;
        if (needsRebuild || webView == null) claimWebViewSlot(savedWebState);
        if (startedCount++ == 0 && webView != null) webView.resumeTimers();
    }

    @Override protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
            webView.onResume();
        }
    }

    @Override protected void onPause() {
        if (webView != null) {
            if (fileCallback == null) {
                webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true);
            }
            webView.onPause();
            CookieManager.getInstance().flush();
        }
        super.onPause();
    }

    @Override protected void onStop() {
        isVisible = false;
        if (--startedCount <= 0) {
            startedCount = 0;
            if (webView != null) webView.pauseTimers();
        }
        super.onStop();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        try { if (webView != null) webView.saveState(out); } catch (Throwable ignored) {}
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (webView != null && !isVisible && level >= TRIM_MEMORY_BACKGROUND
                && fileCallback == null && pendingPerm == null) {
            evictForSiteSwitch();
        }
    }

    private void enqueueDownload(String url, String ua, String cd, String mime) {
        if (url == null || url.startsWith("data:") || url.startsWith("blob:")) {
            Toast.makeText(this, "Inline image cannot be saved directly", Toast.LENGTH_SHORT).show();
            return;
        }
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
            if (webView != null) webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, !isVisible);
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
            resumeWaitingOwner();
        }
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
        if (req == REQ_PERM && pendingPerm != null) {
            boolean ok = grants.length > 0;
            for (int g : grants) ok &= (g == PackageManager.PERMISSION_GRANTED);
            if (ok) pendingPerm.grant(pendingPerm.getResources());
            else pendingPerm.deny();
            pendingPerm = null;
            resumeWaitingOwner();
        }
    }

    @Override protected void onDestroy() {
        pasteEpoch++;
        hideCustomView();
        if (liveOwner.get() == this) liveOwner = new WeakReference<>(null);
        if (waitingOwner.get() == this) waitingOwner = new WeakReference<>(null);
        if (webView != null) {
            if (webView.getParent() instanceof ViewGroup) ((ViewGroup) webView.getParent()).removeView(webView);
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
