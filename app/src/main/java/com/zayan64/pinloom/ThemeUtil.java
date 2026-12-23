package com.zayan64.pinloom;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.view.WindowInsetsController;

final class ThemeUtil {
    static boolean isDark(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    static int bg(boolean dark) { return dark ? 0xFF0E0E10 : 0xFFF5F5F7; }
    static int card(boolean dark) { return dark ? 0xFF1A1A1F : 0xFFFFFFFF; }
    static int fg(boolean dark) { return dark ? 0xFFF2F2F7 : 0xFF111114; }

    static void applyBars(Activity act, int barColor, boolean dark) {
        act.getWindow().setStatusBarColor(barColor);
        act.getWindow().setNavigationBarColor(barColor);
        try {
            WindowInsetsController ic = act.getWindow().getInsetsController();
            if (ic != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ic.setSystemBarsAppearance(dark ? 0 : mask, mask);
            }
        } catch (Throwable ignored) {}
    }
}
