package com.zayan64.pinloom;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

public final class LaunchActivity extends Activity {
    static final String ACTION_LAUNCH = "com.zayan64.pinloom.LAUNCH";
    static final String EXTRA_ID = "site_id";
    static final String EXTRA_TITLE = "title";
    static final String EXTRA_URL = "url";
    static final String EXTRA_COLOR = "color";
    static final String EXTRA_FULLSCREEN = "fullscreen";
    static final String EXTRA_DESKTOP = "desktop";
    static final String EXTRA_KEEP_ON = "keep_on";
    static final String EXTRA_ZOOM = "text_zoom";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent in = getIntent();
        SiteEntry entry = SiteStore.findById(this, in.getStringExtra(EXTRA_ID));
        if (entry == null) {
            String url = in.getStringExtra(EXTRA_URL);
            if (url != null && !url.isEmpty()) {
                entry = new SiteEntry(
                        in.getStringExtra(EXTRA_ID),
                        in.getStringExtra(EXTRA_TITLE),
                        url,
                        in.getIntExtra(EXTRA_COLOR, 0xFF4285F4),
                        in.getBooleanExtra(EXTRA_FULLSCREEN, false),
                        in.getBooleanExtra(EXTRA_DESKTOP, false),
                        in.getBooleanExtra(EXTRA_KEEP_ON, false),
                        in.getIntExtra(EXTRA_ZOOM, 100)
                );
            }
        }
        if (entry != null) open(this, entry, null);
        else startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    static void open(Activity act, SiteEntry s, CustomTabsHelper ct) {
        if (s.fullscreen) {
            Intent w = new Intent(act, WebViewActivity.class);
            w.putExtra(EXTRA_ID, s.id);
            w.putExtra(EXTRA_TITLE, s.title);
            w.putExtra(EXTRA_URL, s.url);
            w.putExtra(EXTRA_COLOR, s.color);
            w.putExtra(EXTRA_DESKTOP, s.desktop);
            w.putExtra(EXTRA_KEEP_ON, s.keepScreenOn);
            w.putExtra(EXTRA_ZOOM, s.textZoom);
            w.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
            act.startActivity(w);
        } else if (ct != null) {
            ct.launch(act, s);
        } else {
            CustomTabsHelper.launchStatic(act, s, null, null);
        }
    }
}
