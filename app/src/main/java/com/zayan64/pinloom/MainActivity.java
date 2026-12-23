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
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;

public final class MainActivity extends Activity {
    private static final int[] PALETTE = {
            0xFF4285F4, 0xFF7C4DFF, 0xFF00BFA5, 0xFFFF6D00, 0xFFE91E63, 0xFF263238
    };

    private List<SiteEntry> sites;
    private LinearLayout listBox;
    private TextView statusText;
    private CustomTabsHelper ctHelper;
    private boolean dark;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ctHelper = new CustomTabsHelper();
        sites = SiteStore.load(this);
        dark = CustomTabsHelper.isDark(this);

        int bg = dark ? 0xFF0E0E10 : 0xFFF5F5F7;
        int fg = dark ? 0xFFF2F2F7 : 0xFF111114;
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);


        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setPadding(dp(16), dp(20), dp(16), dp(16));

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
        addBtn.setOnClickListener(v -> showEditDialog(null));
        header.addView(addBtn);
        root.addView(header);

        statusText = new TextView(this);
        statusText.setTextColor(fg);
        statusText.setTextSize(12);
        statusText.setAlpha(0.65f);
        statusText.setPadding(0, dp(4), 0, dp(14));
        statusText.setOnClickListener(v -> pickBrowser());
        root.addView(statusText);

        ScrollView scroll = new ScrollView(this);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listBox);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.setFitsSystemWindows(true);
        setContentView(root);
        try {
            WindowInsetsController ic = getWindow().getInsetsController();
            if (ic != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ic.setSystemBarsAppearance(dark ? 0 : mask, mask);
            }
        } catch (Throwable ignored) {}
        render();
        for (SiteEntry s : sites) {
            if (!IconStore.fileFor(this, s.id).exists()) {
                IconStore.fetchAsync(this, s, this::render);
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        String pkg = ctHelper.bind(this, sites);
        statusText.setText(pkg != null ? "Speed Mode → " + pkg + " (tap to change)" : "No Custom Tabs browser found");
    }

    @Override
    protected void onStop() {
        ctHelper.unbind(this);
        super.onStop();
    }

    private void pickBrowser() {
        List<String> list = CustomTabsHelper.listProviders(this);
        if (list.isEmpty()) return;
        String[] items = list.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Speed Mode browser")
                .setItems(items, (d, idx) -> {
                    CustomTabsHelper.saveProvider(this, items[idx]);
                    String pkg = ctHelper.bind(this, sites);
                    statusText.setText("Speed Mode → " + pkg + " (tap to change)");
                })
                .show();
    }

    private void render() {
        int cardColor = dark ? 0xFF1A1A1F : 0xFFFFFFFF;
        int fg = dark ? 0xFFF2F2F7 : 0xFF111114;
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
            sub.setText((s.fullscreen ? "FULL" : "SPEED") + " • " + (host != null ? host : s.url));
            sub.setTextColor(fg);
            sub.setTextSize(11);
            sub.setAlpha(0.65f);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(sub);

            card.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            card.setOnClickListener(v -> LaunchActivity.open(this, s, ctHelper));

            card.addView(miniBtn("Pin", fg, v -> pinShortcut(s)));
            card.addView(miniBtn("Edit", fg, v -> showEditDialog(s)));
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

    private void showEditDialog(SiteEntry existing) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(12), dp(20), dp(4));

        EditText titleIn = new EditText(this);
        titleIn.setHint("Title (e.g. Gemini)");
        if (existing != null) titleIn.setText(existing.title);
        form.addView(titleIn);

        EditText urlIn = new EditText(this);
        urlIn.setHint("https://...");
        if (existing != null) urlIn.setText(existing.url);
        form.addView(urlIn);

        Switch modeSw = new Switch(this);
        modeSw.setText("Fullscreen WebView (off = Speed Tab)");
        modeSw.setPadding(0, dp(12), 0, dp(12));
        modeSw.setChecked(existing != null && existing.fullscreen);
        form.addView(modeSw);

        final int[] chosen = {existing != null ? existing.color : PALETTE[0]};
        LinearLayout colors = new LinearLayout(this);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        for (int c : PALETTE) {
            View dot = new View(this);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(c);
            d.setStroke(c == chosen[0] ? dp(3) : 0, Color.WHITE);
            dot.setBackground(d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(30));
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

        new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Add Site" : "Edit Site")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (d, w) -> {
                    String t = titleIn.getText().toString().trim();
                    String u = urlIn.getText().toString().trim();
                    if (u.isEmpty()) return;
                    if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
                    if (t.isEmpty()) t = Uri.parse(u).getHost();
                    SiteEntry updated = new SiteEntry(existing != null ? existing.id : null, t, u, chosen[0], modeSw.isChecked());
                    if (existing != null) {
                        int idx = sites.indexOf(existing);
                        if (idx >= 0) sites.set(idx, updated);
                    } else {
                        sites.add(updated);
                    }
                    SiteStore.save(this, sites);
                    IconStore.fetchAsync(this, updated, this::render);
                    if (!updated.fullscreen) ctHelper.prewarm(updated.url);
                    render();
                })
                .show();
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
        i.putExtra(LaunchActivity.EXTRA_FULLSCREEN, s.fullscreen);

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
