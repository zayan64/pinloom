package com.zayan64.pinloom;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import java.util.ArrayList;
import java.util.List;

final class CustomTabsHelper {
    private static final String PREFS = "pinloom_cfg";
    private static final String KEY_PKG = "ct_pkg";
    private static final String ACTION_CT = "android.support.customtabs.action.CustomTabsService";
    private static final String DESC_CT = "android.support.customtabs.ICustomTabsService";
    private static final int TX_WARMUP = IBinder.FIRST_CALL_TRANSACTION + 1;
    private static final int TX_NEW_SESSION = IBinder.FIRST_CALL_TRANSACTION + 2;
    private static final int TX_MAY_LAUNCH = IBinder.FIRST_CALL_TRANSACTION + 3;

    private static final String EXTRA_SESSION = "android.support.customtabs.extra.SESSION";
    private static final String EXTRA_COLOR = "android.support.customtabs.extra.TOOLBAR_COLOR";
    private static final String EXTRA_NAV_COLOR = "androidx.browser.customtabs.extra.NAVIGATION_BAR_COLOR";
    private static final String EXTRA_HIDE_BAR = "android.support.customtabs.extra.ENABLE_URLBAR_HIDING";
    private static final String EXTRA_TITLE = "android.support.customtabs.extra.TITLE_VISIBILITY";
    private static final String EXTRA_SHARE = "android.support.customtabs.extra.SHARE_MENU_ITEM";
    private static final String EXTRA_SCHEME = "androidx.browser.customtabs.extra.COLOR_SCHEME";

    private IBinder service;
    private final Binder callback = new Binder();
    private ServiceConnection conn;
    private boolean bound;
    private String providerPkg;

    static List<String> listProviders(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        List<ResolveInfo> list = pm.queryIntentServices(
                new Intent(ACTION_CT), PackageManager.ResolveInfoFlags.of(0));
        List<String> out = new ArrayList<>();
        if (list != null) {
            for (ResolveInfo ri : list) {
                String p = ri.serviceInfo.packageName;
                if (!out.contains(p)) out.add(p);
            }
        }
        return out;
    }

    static void saveProvider(Context ctx, String pkg) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PKG, pkg).apply();
    }

    static String resolveProvider(Context ctx) {
        PackageManager pm = ctx.getPackageManager();
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = sp.getString(KEY_PKG, null);
        if (saved != null && supportsCt(pm, saved)) return saved;

        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"));
        view.addCategory(Intent.CATEGORY_BROWSABLE);
        ResolveInfo def = pm.resolveActivity(view, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY));
        if (def != null && def.activityInfo != null && supportsCt(pm, def.activityInfo.packageName)) {
            return def.activityInfo.packageName;
        }
        List<String> all = listProviders(ctx);
        return all.isEmpty() ? null : all.get(0);
    }

    private static boolean supportsCt(PackageManager pm, String pkg) {
        return pm.resolveService(new Intent(ACTION_CT).setPackage(pkg),
                PackageManager.ResolveInfoFlags.of(0)) != null;
    }

    static boolean isDark(Context ctx) {
        return (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    String bind(Context ctx, List<SiteEntry> sites) {
        unbind(ctx);
        providerPkg = resolveProvider(ctx);
        if (providerPkg == null) return null;
        conn = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                service = binder;
                callWarmup(binder);
                callNewSession(binder);
                for (SiteEntry s : sites) {
                    if (!s.fullscreen) {
                        callMayLaunchUrl(binder, Uri.parse(s.url));
                        break;
                    }
                }
            }
            @Override public void onServiceDisconnected(ComponentName name) {
                service = null;
            }
        };
        try {
            bound = ctx.bindService(new Intent(ACTION_CT).setPackage(providerPkg), conn, Context.BIND_AUTO_CREATE);
        } catch (Exception ignored) {}
        return providerPkg;
    }

    void unbind(Context ctx) {
        if (bound && conn != null) {
            try { ctx.unbindService(conn); } catch (Exception ignored) {}
            bound = false;
        }
        service = null;
    }

    void prewarm(String url) {
        if (service != null) callMayLaunchUrl(service, Uri.parse(url));
    }

    private void callWarmup(IBinder b) {
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
            d.writeInterfaceToken(DESC_CT);
            d.writeLong(0L);
            b.transact(TX_WARMUP, d, r, 0);
            r.readException();
        } catch (Exception ignored) {
        } finally { d.recycle(); r.recycle(); }
    }

    private void callNewSession(IBinder b) {
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
            d.writeInterfaceToken(DESC_CT);
            d.writeStrongBinder(callback);
            b.transact(TX_NEW_SESSION, d, r, 0);
            r.readException();
        } catch (Exception ignored) {
        } finally { d.recycle(); r.recycle(); }
    }

    private void callMayLaunchUrl(IBinder b, Uri uri) {
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
            d.writeInterfaceToken(DESC_CT);
            d.writeStrongBinder(callback);
            d.writeInt(1);
            uri.writeToParcel(d, 0);
            d.writeInt(0);
            d.writeTypedList(null);
            b.transact(TX_MAY_LAUNCH, d, r, 0);
            r.readException();
        } catch (Exception ignored) {
        } finally { d.recycle(); r.recycle(); }
    }

    void launch(Context ctx, SiteEntry s) {
        launchStatic(ctx, s, service != null ? callback : null, providerPkg);
    }

    static void launchStatic(Context ctx, SiteEntry s, IBinder sessionToken, String pkg) {
        boolean dark = isDark(ctx);
        int barColor = dark ? 0xFF0E0E10 : 0xFFFFFFFF;
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(s.url));
        Bundle extras = new Bundle();
        extras.putBinder(EXTRA_SESSION, sessionToken);
        i.putExtras(extras);
        i.putExtra(EXTRA_COLOR, barColor);
        i.putExtra(EXTRA_NAV_COLOR, barColor);
        i.putExtra(EXTRA_HIDE_BAR, true);
        i.putExtra(EXTRA_TITLE, 1);
        i.putExtra(EXTRA_SHARE, true);
        i.putExtra(EXTRA_SCHEME, dark ? 2 : 1);
        if (pkg == null) pkg = resolveProvider(ctx);
        if (pkg != null) i.setPackage(pkg);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(i);
        } catch (Exception e) {
            Intent fallback = new Intent(Intent.ACTION_VIEW, Uri.parse(s.url));
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(fallback);
        }
    }
}
