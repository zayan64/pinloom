package com.zayan64.pinloom;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class IconStore {
    interface MetaCallback {
        void onMeta(String title, Integer themeColor, boolean iconUpdated);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Pattern P_TITLE = Pattern.compile("<title[^>]*>([^<]{1,80})</title>", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_THEME = Pattern.compile("name=[\"']theme-color[\"'][^>]*content=[\"'](#[0-9a-fA-F]{6})[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_MANIFEST = Pattern.compile("rel=[\"']manifest[\"'][^>]*href=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_TOUCH = Pattern.compile("rel=[\"']apple-touch-icon[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    static File fileFor(Context ctx, String id) {
        return new File(ctx.getFilesDir(), "icon_" + id + ".png");
    }

    static Bitmap loadCached(Context ctx, String id) {
        File f = fileFor(ctx, id);
        return f.exists() ? BitmapFactory.decodeFile(f.getAbsolutePath()) : null;
    }

    static Bitmap getOrFallback(Context ctx, SiteEntry s) {
        Bitmap b = loadCached(ctx, s.id);
        return b != null ? b : makeFallback(s);
    }

    static Bitmap makeFallback(SiteEntry s) {
        int sz = 128;
        Bitmap bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(s.color);
        cv.drawRoundRect(new RectF(0, 0, sz, sz), 30f, 30f, p);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(64f);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        String ch = s.title.isEmpty() ? "?" : s.title.substring(0, 1).toUpperCase();
        Paint.FontMetrics fm = p.getFontMetrics();
        cv.drawText(ch, sz / 2f, sz / 2f - (fm.ascent + fm.descent) / 2f, p);
        return bmp;
    }

    private static Bitmap roundCrop(Bitmap src) {
        int sz = 128;
        Bitmap scaled = Bitmap.createScaledBitmap(src, sz, sz, true);
        Bitmap out = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        cv.drawRoundRect(new RectF(0, 0, sz, sz), 30f, 30f, p);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        cv.drawBitmap(scaled, 0, 0, p);
        return out;
    }

    static void fetchAsync(Context ctx, SiteEntry s, Runnable onDone) {
        fetchMetaAsync(ctx, s, (t, c, ok) -> { if (onDone != null) onDone.run(); });
    }

    static void fetchMetaAsync(Context ctx, SiteEntry s, MetaCallback cb) {
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            Uri uri = Uri.parse(s.url);
            String host = uri.getHost();
            if (host == null || host.isEmpty()) return;
            String scheme = uri.getScheme() != null ? uri.getScheme() : "https";
            String origin = scheme + "://" + host;

            String foundTitle = null;
            Integer foundColor = null;
            List<String> iconUrls = new ArrayList<>();

            String html = fetchText(s.url, 65536);
            if (html != null) {
                Matcher mt = P_TITLE.matcher(html);
                if (mt.find()) foundTitle = mt.group(1).trim();
                Matcher mc = P_THEME.matcher(html);
                if (mc.find()) {
                    try { foundColor = Color.parseColor(mc.group(1)); } catch (Exception ignored) {}
                }
                Matcher ma = P_TOUCH.matcher(html);
                if (ma.find()) iconUrls.add(resolve(origin, ma.group(1)));
                Matcher mm = P_MANIFEST.matcher(html);
                if (mm.find()) {
                    String mJson = fetchText(resolve(origin, mm.group(1)), 65536);
                    if (mJson != null) {
                        try {
                            JSONObject o = new JSONObject(mJson);
                            String sn = o.optString("short_name", o.optString("name", "")).trim();
                            if (!sn.isEmpty()) foundTitle = sn;
                            String tc = o.optString("theme_color", "").trim();
                            if (tc.startsWith("#")) {
                                try { foundColor = Color.parseColor(tc); } catch (Exception ignored) {}
                            }
                            JSONArray icons = o.optJSONArray("icons");
                            if (icons != null) {
                                for (int i = icons.length() - 1; i >= 0; i--) {
                                    String src = icons.getJSONObject(i).optString("src", "");
                                    if (!src.isEmpty() && !src.endsWith(".svg")) {
                                        iconUrls.add(0, resolve(origin, src));
                                    }
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                }
            }
            iconUrls.add(origin + "/apple-touch-icon.png");
            iconUrls.add("https://www.google.com/s2/favicons?domain=" + Uri.encode(host) + "&sz=128");

            boolean savedIcon = false;
            for (String u : iconUrls) {
                Bitmap bmp = downloadBitmap(u);
                if (bmp != null && bmp.getWidth() >= 48 && bmp.getHeight() >= 48) {
                    try (FileOutputStream out = new FileOutputStream(fileFor(app, s.id))) {
                        roundCrop(bmp).compress(Bitmap.CompressFormat.PNG, 95, out);
                        savedIcon = true;
                    } catch (Exception ignored) {}
                    break;
                }
            }

            final String ft = foundTitle;
            final Integer fc = foundColor;
            final boolean fi = savedIcon;
            if (cb != null) MAIN.post(() -> cb.onMeta(ft, fc, fi));
        }).start();
    }

    private static String resolve(String origin, String href) {
        if (href.startsWith("http://") || href.startsWith("https://")) return href;
        if (href.startsWith("//")) return "https:" + href;
        return origin + (href.startsWith("/") ? href : "/" + href);
    }

    private static String fetchText(String urlStr, int maxBytes) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) PinLoom/2.2");
            if (conn.getResponseCode() != 200) return null;
            try (InputStream is = conn.getInputStream();
                 ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int n, total = 0;
                while ((n = is.read(buf)) != -1 && total < maxBytes) {
                    bos.write(buf, 0, n);
                    total += n;
                }
                return new String(bos.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static Bitmap downloadBitmap(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "PinLoom/2.2");
            if (conn.getResponseCode() != 200) return null;
            try (InputStream is = conn.getInputStream();
                 ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int n, total = 0;
                while ((n = is.read(buf)) != -1) {
                    total += n;
                    if (total > 524288) return null;
                    bos.write(buf, 0, n);
                }
                byte[] data = bos.toByteArray();
                return BitmapFactory.decodeByteArray(data, 0, data.length);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
