package com.example;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * Floating Image New full-screen photo screen. It shows immediately
 * with no permission, pins itself so Back, Home, Recents and the
 * notification shade stay blocked, and unlocks only after the screen
 * is held for 10 seconds.
 */
public class FullScreenActivity extends Activity {
    private boolean unlocked = false;
    private long downTime = 0L;
    private View progressBar;
    private final Handler holdHandler = new Handler(Looper.getMainLooper());
    private final Runnable holdRunnable = new Runnable() {
        @Override
        public void run() {
            long held = System.currentTimeMillis() - downTime;
            if (progressBar != null) {
                progressBar.setVisibility(View.GONE); // no clue
                progressBar.setScaleX(Math.min(1f, held / 10000f));
            }
            if (held >= 10000L) {
                stopHoldTimer();
                openSettings();
                return;
            }
            holdHandler.postDelayed(this, 50L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bitmap = PhotoLoader.loadForScreen(this);
        if (bitmap != null) image.setImageBitmap(bitmap);
        root.addView(image, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        progressBar = new View(this);
        progressBar.setBackgroundColor(Color.WHITE);
        progressBar.setVisibility(View.GONE);
        float density = getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, (int) (6 * density));
        progressParams.gravity = Gravity.BOTTOM;
        root.addView(progressBar, progressParams);
        progressBar.setPivotX(0f);
        progressBar.setScaleX(0f);
        setContentView(root);
        hideSystemBars();

        Prefs.setEnabled(this, true);
        PhotoLoader.setAsSystemWallpaper(this);
        // The photo itself needs no permission. The overlay service is
        // only for returning after restart, and only runs if that
        // one-time permission was allowed in settings.
        if (FloatingService.canDrawOverlays(this)) {
            FloatingService.start(this);
        }
    }

    /** Pin this screen so Home, Recents and the shade stay blocked. */
    private void pinScreen() {
        if (unlocked) return;
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                ActivityManager manager = (ActivityManager)
                        getSystemService(ACTIVITY_SERVICE);
                if (manager != null
                        && manager.getLockTaskModeState()
                                == ActivityManager.LOCK_TASK_MODE_NONE) {
                    startLockTask();
                }
            } else {
                startLockTask();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemBars();
        pinScreen();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    private void hideSystemBars() {
        View decor = getWindow().getDecorView();
        int flags = View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        decor.setSystemUiVisibility(flags);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downTime = System.currentTimeMillis();
            holdHandler.removeCallbacks(holdRunnable);
            holdHandler.postDelayed(holdRunnable, 50L);
        } else if (action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_CANCEL) {
            stopHoldTimer();
        }
        return true;
    }

    private void stopHoldTimer() {
        holdHandler.removeCallbacks(holdRunnable);
        if (progressBar != null) {
            progressBar.setVisibility(View.GONE);
            progressBar.setScaleX(0f);
        }
    }

    private void openSettings() {
        unlocked = true;
        try {
            stopLockTask();
        } catch (Exception ignored) {
        }
        FloatingService.settingsOpen(this);
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("settings", true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int key = event.getKeyCode();
        if (key == KeyEvent.KEYCODE_BACK
                || key == KeyEvent.KEYCODE_MENU
                || key == KeyEvent.KEYCODE_APP_SWITCH
                || key == KeyEvent.KEYCODE_HOME) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        return true;
    }

    @Override
    public void onBackPressed() {
    }
}
