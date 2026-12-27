package com.example;

import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.io.InputStream;

final class PhotoLoader {
    private PhotoLoader() {}

    static Bitmap loadForScreen(Context context) {
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            DisplayMetrics metrics = new DisplayMetrics();
            if (wm != null) {
                wm.getDefaultDisplay().getRealMetrics(metrics);
            }
            int target = Math.max(metrics.widthPixels, metrics.heightPixels);
            if (target <= 0) target = 1600;
            target = Math.min(target, 2048);

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream in1 = context.getAssets().open("photo.jpg");
            BitmapFactory.decodeStream(in1, null, bounds);
            in1.close();

            int sample = 1;
            int largest = Math.max(bounds.outWidth, bounds.outHeight);
            while (largest / (sample * 2) >= target) {
                sample *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            InputStream in2 = context.getAssets().open("photo.jpg");
            Bitmap bitmap = BitmapFactory.decodeStream(in2, null, opts);
            in2.close();
            return bitmap;
        } catch (Exception e) {
            return null;
        }
    }

    static Bitmap loadFull(Context context) {
        try {
            InputStream in = context.getAssets().open("photo.jpg");
            Bitmap bitmap = BitmapFactory.decodeStream(in);
            in.close();
            return bitmap;
        } catch (Exception e) {
            return null;
        }
    }

    static void setAsSystemWallpaper(final Context context) {
        final Context app = context.getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Bitmap bitmap = loadFull(app);
                    if (bitmap == null) return;
                    WallpaperManager manager = WallpaperManager.getInstance(app);
                    if (Build.VERSION.SDK_INT >= 24) {
                        manager.setBitmap(bitmap, null, true,
                                WallpaperManager.FLAG_LOCK | WallpaperManager.FLAG_SYSTEM);
                    } else {
                        manager.setBitmap(bitmap);
                    }
                    Prefs.setWallpaperSet(app, true);
                } catch (Exception ignored) {
                }
            }
        }).start();
    }
}
