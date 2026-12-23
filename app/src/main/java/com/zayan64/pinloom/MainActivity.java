package com.zayan64.pinloom;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MainActivity extends Activity {
    private static final int[] PALETTE = {
            0xFF4285F4, 0xFF7C4DFF, 0xFF00BFA5, 0xFFFF6D00, 0xFFE91E63, 0xFF263238
    };
    private static final Pattern P_URL = Pattern.compile("https?://\\S+");

    private List<SiteEntry> sites;
    private LinearLayout listBox;
    private boolean dark;
    private boolean isVisible;
    private boolean needsRender;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sites = SiteStore.load(this);
        dark = ThemeUtil.isDark(this);
        int bg = ThemeUtil.bg(dark);
        int fg = ThemeUtil.fg(dark);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(16), dp(16), dp(16), dp(16));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("PinLoom");
        title.setTextColor(fg);
        title.setTextSize(24);
        title.setTypeface(null, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button addBtn = new Button(this);
        addBtn.setText("+ Add");
        addBtn.setOnClickListener(v -> showEditDialog(null, null));
        header.addView(addBtn);
        root.addView(header);

        TextView sub = new TextView(this);
        sub.setText("Standalone • Zero external apps");
        sub.setTextColor(fg);
        sub.setTextSize(12);
        sub.setAlpha(0.6f);
        sub.setPadding(0, dp(4), 0, dp(14));
        root.addView(sub);

        ScrollView scroll = new ScrollView(this);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listBox);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        ThemeUtil.applyBars(this, bg, dark);

        render();
        for (SiteEntry s : sites) {
            if (!IconStore.fileFor(this, s.id).exists()) {
                WeakReference<MainActivity> ref = new WeakReference<>(this);
                IconStore.fetchAsync(this, s, () -> {
                    MainActivity a = ref.get();
                    if (a != null && !a.isFinishing() && !a.isDestroyed()) a.requestRender();
                });
            }
        }

        if (Intent.ACTION_SEND.equals(getIntent().getAction())) {
            String txt = getIntent().getStringExtra(Intent.EXTRA_TEXT);
            if (txt != null) {
                Matcher m = P_URL.matcher(txt.length() > 4096 ? txt.substring(0, 4096) : txt);
                if (m.find()) showEditDialog(null, m.group());
            }
        }
    }


    private void requestRender() {
        if (isVisible) render();
        else needsRender = true;
    }

    @Override protected void onStart() {
        super.onStart();
        isVisible = true;
        if (needsRender) {
            render();
            needsRender = false;
        }
    }

    @Override protected void onStop() {
        isVisible = false;
        needsRender = true;
        if (listBox != null) listBox.removeAllViews();
        super.onStop();
    }

    private void render() {
        int cardColor = ThemeUtil.card(dark);
        int fg = ThemeUtil.fg(dark);
        listBox.removeAllViews();
        for (SiteEntry s : sites) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12), dp(12), dp(8), dp(12));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(14));
            bg.setColor(cardColor);
            card.setBackground(bg);

            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.bottomMargin = dp(10);

            ImageView icon = new ImageView(this);
            icon.setImageBitmap(IconStore.getOrFallback(this, s));
            card.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setPadding(dp(12), 0, dp(6), 0);

            TextView name = new TextView(this);
            name.setText(s.title);
            name.setTextColor(fg);
            name.setTextSize(16);
            name.setTypeface(null, Typeface.BOLD);
            info.addView(name);

            String host = Uri.parse(s.url).getHost();
            TextView sub = new TextView(this);
            sub.setText((s.desktop ? "DESKTOP • " : "") + (host != null ? host : s.url));
            sub.setTextColor(fg);
            sub.setTextSize(11);
            sub.setAlpha(0.65f);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(sub);

            card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.setOnClickListener(v -> LaunchActivity.open(this, s));

            card.addView(miniBtn("Pin", fg, v -> pinShortcut(s)));
            card.addView(miniBtn("Edit", fg, v -> showEditDialog(s, null)));
            card.addView(miniBtn("×", fg, v -> {
                sites.remove(s);
                SiteStore.save(this, sites);
                IconStore.fileFor(this, s.id).delete();
                render();
            }));

            listBox.addView(card, cp);
        }
    }

    private Button miniBtn(String label, int fg, View.OnClickListener l) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(label);
        b.setTextColor(fg);
        b.setTextSize(12);
        b.setMinimumWidth(0);
        b.setMinWidth(0);
        b.setPadding(dp(8), dp(4), dp(8), dp(4));
        b.setOnClickListener(l);
        return b;
    }

    private void showEditDialog(SiteEntry existing, String prefillUrl) {
        ScrollView sv = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(12), dp(20), dp(4));
        sv.addView(form);

        EditText titleIn = new EditText(this);
        titleIn.setHint("Title (auto-detected if blank)");
        if (existing != null) titleIn.setText(existing.title);
        form.addView(titleIn);

        EditText urlIn = new EditText(this);
        urlIn.setHint("https://...");
        if (existing != null) urlIn.setText(existing.url);
        else if (prefillUrl != null) urlIn.setText(prefillUrl);
        form.addView(urlIn);

        Switch deskSw = new Switch(this);
        deskSw.setText("Desktop mode");
        deskSw.setPadding(0, dp(10), 0, dp(6));
        deskSw.setChecked(existing != null && existing.desktop);
        form.addView(deskSw);

        Switch wakeSw = new Switch(this);
        wakeSw.setText("Keep screen on");
        wakeSw.setPadding(0, dp(4), 0, dp(10));
        wakeSw.setChecked(existing != null && existing.keepScreenOn);
        form.addView(wakeSw);

        int initZoom = existing != null ? existing.textZoom : 100;
        TextView zoomLabel = new TextView(this);
        zoomLabel.setText("Text zoom: " + initZoom + "%");
        form.addView(zoomLabel);

        SeekBar zoomBar = new SeekBar(this);
        zoomBar.setMax(100);
        zoomBar.setProgress(Math.max(0, Math.min(100, initZoom - 70)));
        zoomBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean u) {
                zoomLabel.setText("Text zoom: " + (70 + p) + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        form.addView(zoomBar);

        final int[] chosen = {existing != null ? existing.color : PALETTE[0]};
        LinearLayout colors = new LinearLayout(this);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        colors.setPadding(0, dp(10), 0, dp(8));
        for (int c : PALETTE) {
            View dot = new View(this);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(c);
            d.setStroke(c == chosen[0] ? dp(3) : 0, Color.WHITE);
            dot.setBackground(d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(28), dp(28));
            lp.rightMargin = dp(8);
            dot.setOnClickListener(v -> {
                chosen[0] = c;
                for (int i = 0; i < colors.getChildCount(); i++) {
                    GradientDrawable cd = (GradientDrawable) colors.getChildAt(i).getBackground();
                    cd.setStroke(PALETTE[i] == c ? dp(3) : 0, Color.WHITE);
                }
            });
            colors.addView(dot, lp);
        }
        form.addView(colors);

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Add Site" : "Edit Site")
                .setView(sv)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    String rawTitle = titleIn.getText().toString().trim();
                    String u = urlIn.getText().toString().trim();
                    if (u.isEmpty()) return;
                    if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
                    String t = rawTitle.isEmpty() ? Uri.parse(u).getHost() : rawTitle;
                    SiteEntry updated = new SiteEntry(
                            existing != null ? existing.id : null, t, u, chosen[0],
                            deskSw.isChecked(), wakeSw.isChecked(), 70 + zoomBar.getProgress());
                    if (existing != null) {
                        int idx = sites.indexOf(existing);
                        if (idx >= 0) sites.set(idx, updated);
                    } else {
                        sites.add(updated);
                    }
                    SiteStore.save(this, sites);
                    boolean autoTitle = rawTitle.isEmpty();
                    WeakReference<MainActivity> ref = new WeakReference<>(this);
                    IconStore.fetchMetaAsync(this, updated, (ft, fc, ok) -> {
                        MainActivity a = ref.get();
                        if (a == null || a.isFinishing() || a.isDestroyed()) return;
                        if ((autoTitle && ft != null && !ft.isEmpty()) || fc != null) {
                            SiteEntry merged = new SiteEntry(
                                    updated.id,
                                    (autoTitle && ft != null && !ft.isEmpty()) ? ft : updated.title,
                                    updated.url,
                                    fc != null ? fc : updated.color,
                                    updated.desktop, updated.keepScreenOn, updated.textZoom);
                            for (int i = 0; i < sites.size(); i++) {
                                if (sites.get(i).id.equals(updated.id)) {
                                    sites.set(i, merged);
                                    SiteStore.save(this, sites);
                                    break;
                                }
                            }
                        }
                        a.requestRender();
                    });
                    render();
                });

        if (existing != null) {
            b.setNeutralButton("Clear All Cookies", (d, w) -> {
                CookieManager.getInstance().removeAllCookies(null);
                CookieManager.getInstance().flush();
                Toast.makeText(this, "All site cookies cleared", Toast.LENGTH_SHORT).show();
            });
        }
        b.show();
    }

    private void pinShortcut(SiteEntry s) {
        ShortcutManager sm = getSystemService(ShortcutManager.class);
        if (sm == null || !sm.isRequestPinShortcutSupported()) {
            Toast.makeText(this, "Launcher does not support pinning", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent i = new Intent(this, LaunchActivity.class);
        i.setAction(LaunchActivity.ACTION_LAUNCH);
        i.putExtra(LaunchActivity.EXTRA_ID, s.id);
        i.putExtra(LaunchActivity.EXTRA_TITLE, s.title);
        i.putExtra(LaunchActivity.EXTRA_URL, s.url);
        i.putExtra(LaunchActivity.EXTRA_COLOR, s.color);
        i.putExtra(LaunchActivity.EXTRA_DESKTOP, s.desktop);
        i.putExtra(LaunchActivity.EXTRA_KEEP_ON, s.keepScreenOn);
        i.putExtra(LaunchActivity.EXTRA_ZOOM, s.textZoom);

        ShortcutInfo info = new ShortcutInfo.Builder(this, s.id)
                .setShortLabel(s.title)
                .setLongLabel(s.title)
                .setIcon(Icon.createWithBitmap(IconStore.getOrFallback(this, s)))
                .setIntent(i)
                .build();
        sm.requestPinShortcut(info, null);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
