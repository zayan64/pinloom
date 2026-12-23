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
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

final class IconStore {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static File fileFor(Context ctx, String id) {
        return new File(ctx.getFilesDir(), "icon_" + id + ".png");
    }

    static Bitmap loadCached(Context ctx, String id) {
        File f = fileFor(ctx, id);
        if (!f.exists()) return null;
        return BitmapFactory.decodeFile(f.getAbsolutePath());
    }

    static Bitmap getOrFallback(Context ctx, SiteEntry s) {
        Bitmap b = loadCached(ctx, s.id);
        return b != null ? b : makeFallback(s);
    }

    static Bitmap makeFallback(SiteEntry s) {
        int sz = 192;
        Bitmap bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(s.color);
        cv.drawRoundRect(new RectF(0, 0, sz, sz), 44f, 44f, p);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(96f);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        String ch = s.title.isEmpty() ? "?" : s.title.substring(0, 1).toUpperCase();
        Paint.FontMetrics fm = p.getFontMetrics();
        cv.drawText(ch, sz / 2f, sz / 2f - (fm.ascent + fm.descent) / 2f, p);
        return bmp;
    }

    private static Bitmap roundCrop(Bitmap src) {
        int sz = 192;
        Bitmap scaled = Bitmap.createScaledBitmap(src, sz, sz, true);
        Bitmap out = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        cv.drawRoundRect(new RectF(0, 0, sz, sz), 44f, 44f, p);
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        cv.drawBitmap(scaled, 0, 0, p);
        return out;
    }

    static void fetchAsync(Context ctx, SiteEntry s, Runnable onDone) {
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            Uri uri = Uri.parse(s.url);
            String host = uri.getHost();
            if (host == null || host.isEmpty()) return;
            String scheme = uri.getScheme() != null ? uri.getScheme() : "https";
            String[] urls = {
                    scheme + "://" + host + "/apple-touch-icon.png",
                    "https://www.google.com/s2/favicons?domain=" + Uri.encode(host) + "&sz=192"
            };
            for (String u : urls) {
                Bitmap bmp = download(u);
                if (bmp != null && bmp.getWidth() >= 48 && bmp.getHeight() >= 48) {
                    Bitmap rounded = roundCrop(bmp);
                    try (FileOutputStream out = new FileOutputStream(fileFor(app, s.id))) {
                        rounded.compress(Bitmap.CompressFormat.PNG, 95, out);
                    } catch (Exception ignored) {}
                    if (onDone != null) MAIN.post(onDone);
                    return;
                }
            }
        }).start();
    }

    private static Bitmap download(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "PinLoom/1.1");
            if (conn.getResponseCode() != 200) return null;
            try (InputStream is = conn.getInputStream()) {
                return BitmapFactory.decodeStream(is);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
