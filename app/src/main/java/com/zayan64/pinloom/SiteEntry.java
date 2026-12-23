package com.zayan64.pinloom;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.UUID;

final class SiteEntry {
    final String id;
    final String title;
    final String url;
    final int color;
    final boolean fullscreen;
    final boolean desktop;
    final boolean keepScreenOn;
    final int textZoom;

    SiteEntry(String id, String title, String url, int color, boolean fullscreen,
              boolean desktop, boolean keepScreenOn, int textZoom) {
        this.id = (id == null || id.isEmpty()) ? UUID.randomUUID().toString() : id;
        this.title = title;
        this.url = url;
        this.color = color;
        this.fullscreen = fullscreen;
        this.desktop = desktop;
        this.keepScreenOn = keepScreenOn;
        this.textZoom = (textZoom < 50 || textZoom > 200) ? 100 : textZoom;
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject()
                .put("id", id)
                .put("title", title)
                .put("url", url)
                .put("color", color)
                .put("fullscreen", fullscreen)
                .put("desktop", desktop)
                .put("keepScreenOn", keepScreenOn)
                .put("textZoom", textZoom);
    }

    static SiteEntry fromJson(JSONObject o) {
        return new SiteEntry(
                o.optString("id"),
                o.optString("title", "Site"),
                o.optString("url", "https://gemini.google.com"),
                o.optInt("color", 0xFF4285F4),
                o.optBoolean("fullscreen", false),
                o.optBoolean("desktop", false),
                o.optBoolean("keepScreenOn", false),
                o.optInt("textZoom", 100)
        );
    }
}
