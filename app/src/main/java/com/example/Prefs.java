package com.example;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

final class Prefs {
    private static final String NAME = "floating_image_prefs";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_AUTO_PERM = "auto_perm_launched";
    private static final String KEY_WALLPAPER_SET = "wallpaper_set";

    private Prefs() {}

    private static SharedPreferences prefs(Context context) {
        Context ctx = context;
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                ctx = context.createDeviceProtectedStorageContext();
            } catch (Exception ignored) {
                ctx = context;
            }
        }
        return ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, true);
    }

    static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    static boolean autoPermLaunched(Context context) {
        return prefs(context).getBoolean(KEY_AUTO_PERM, false);
    }

    static void setAutoPermLaunched(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_AUTO_PERM, value).apply();
    }

    static boolean wallpaperSet(Context context) {
        return prefs(context).getBoolean(KEY_WALLPAPER_SET, false);
    }

    static void setWallpaperSet(Context context, boolean value) {
        prefs(context).edit().putBoolean(KEY_WALLPAPER_SET, value).apply();
    }
}
