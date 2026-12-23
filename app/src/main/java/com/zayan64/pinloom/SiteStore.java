package com.zayan64.pinloom;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import java.util.ArrayList;
import java.util.List;

final class SiteStore {
    private static final String PREFS = "pinloom_sites";
    private static final String KEY = "sites_json";

    static List<SiteEntry> load(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY, null);
        List<SiteEntry> out = new ArrayList<>();
        if (raw == null) {
            out.add(new SiteEntry("gemini-default", "Gemini", "https://gemini.google.com",
                    0xFF4285F4, false, false, false, 100));
            save(ctx, out);
            return out;
        }
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                out.add(SiteEntry.fromJson(arr.getJSONObject(i)));
            }
        } catch (Exception ignored) {}
        return out;
    }

    static void save(Context ctx, List<SiteEntry> list) {
        JSONArray arr = new JSONArray();
        for (SiteEntry s : list) {
            try { arr.put(s.toJson()); } catch (Exception ignored) {}
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply();
    }

    static SiteEntry findById(Context ctx, String id) {
        if (id == null) return null;
        for (SiteEntry s : load(ctx)) {
            if (id.equals(s.id)) return s;
        }
        return null;
    }
}
