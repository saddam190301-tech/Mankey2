package com.example;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * Floating Image New: a foreground service that floats the
 * photo full screen over everything as an overlay window, and brings it
 * back after restart and when the screen turns on.
 */
public class FloatingService extends Service {
    static final String ACTION_START = "com.monkeyupdate.app.START";
    static final String ACTION_STOP = "com.monkeyupdate.app.STOP";
    static final String ACTION_SETTINGS = "com.monkeyupdate.app.SETTINGS";
    private static final String CHANNEL_SERVICE = "floating_service";
    private static final String CHANNEL_ALERT = "floating_alert_v1";
    private static final int NOTIF_SERVICE = 1001;
    private static final int NOTIF_ALERT = 1002;

    private WindowManager windowManager;
    private FrameLayout overlayView;
    private boolean overlayShowing = false;
    private boolean settingsOpen = false;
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
    private BroadcastReceiver screenReceiver;

    static boolean canDrawOverlays(Context context) {
        if (Build.VERSION.SDK_INT < 23) return true;
        return Settings.canDrawOverlays(context);
    }

    private static void send(Context context, String action, boolean foreground) {
        Intent intent = new Intent(context, FloatingService.class);
        intent.setAction(action);
        try {
            if (foreground && Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (Exception e) {
            try {
                context.startService(intent);
            } catch (Exception ignored) {
            }
        }
    }

    static void start(Context context) {
        send(context, ACTION_START, true);
    }

    static void stop(Context context) {
        send(context, ACTION_STOP, false);
    }

    static void settingsOpen(Context context) {
        send(context, ACTION_SETTINGS, false);
    }

    static void postFullScreenAlert(Context context) {
        try {
            createChannels(context);
            Intent full = new Intent(context, FullScreenActivity.class);
            full.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pending = PendingIntent.getActivity(context, 7, full, flags);

            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= 26) {
                builder = new Notification.Builder(context, CHANNEL_ALERT);
            } else {
                builder = new Notification.Builder(context);
            }
            builder.setSmallIcon(android.R.drawable.ic_menu_gallery)
                    .setContentTitle("System Update")
                    .setContentText("Showing your full-screen image")
                    .setContentIntent(pending)
                    .setFullScreenIntent(pending, true)
                    .setAutoCancel(true)
                    .setOngoing(false);
            if (Build.VERSION.SDK_INT >= 16) {
                builder.setPriority(Notification.PRIORITY_HIGH);
            }
            NotificationManager manager =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (manager != null) {
                manager.notify(NOTIF_ALERT, builder.build());
            }
        } catch (Exception ignored) {
        }
    }

    private static void createChannels(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_SERVICE, "Floating Image service", NotificationManager.IMPORTANCE_MIN);
        serviceChannel.setDescription("Keeps the full-screen floating image showing");
        serviceChannel.setShowBadge(false);
        manager.createNotificationChannel(serviceChannel);

        NotificationChannel alertChannel = new NotificationChannel(
                CHANNEL_ALERT, "Floating Image alert", NotificationManager.IMPORTANCE_HIGH);
        alertChannel.setDescription("Shows the full-screen image after restart");
        alertChannel.setSound(null, null);
        alertChannel.enableVibration(false);
        alertChannel.setShowBadge(false);
        manager.createNotificationChannel(alertChannel);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;

        if (ACTION_STOP.equals(action)) {
            Prefs.setEnabled(this, false);
            removeOverlay();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_SETTINGS.equals(action)) {
            if (!Prefs.isEnabled(this)) {
                stopSelf();
                return START_NOT_STICKY;
            }
            settingsOpen = true;
            removeOverlay();
            return START_STICKY;
        }

        Prefs.setEnabled(this, true);
        createChannels(this);
        startForeground(NOTIF_SERVICE, buildServiceNotification());
        registerScreenReceiver();
        settingsOpen = false;
        showOverlay();
        return START_STICKY;
    }

    private Notification buildServiceNotification() {
        Intent open = new Intent(this, MainActivity.class);
        open.putExtra("settings", true);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pending = PendingIntent.getActivity(this, 3, open, flags);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, CHANNEL_SERVICE);
        } else {
            builder = new Notification.Builder(this);
        }
        builder.setSmallIcon(android.R.drawable.ic_menu_gallery)
                .setContentTitle("System Update")
                .setContentText("Full-screen image is showing")
                .setContentIntent(pending)
                .setOngoing(true)
                .setShowWhen(false);
        if (Build.VERSION.SDK_INT >= 16) {
            builder.setPriority(Notification.PRIORITY_MIN);
        }
        return builder.build();
    }

    private void registerScreenReceiver() {
        if (screenReceiver != null) return;
        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (Intent.ACTION_SCREEN_ON.equals(action)
                        || Intent.ACTION_USER_PRESENT.equals(action)) {
                    if (Prefs.isEnabled(FloatingService.this) && !settingsOpen) {
                        showOverlay();
                    }
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        try {
            registerReceiver(screenReceiver, filter);
        } catch (Exception ignored) {
        }
    }

    private void showOverlay() {
        if (overlayShowing || settingsOpen) return;
        if (!canDrawOverlays(this)) {
            postFullScreenAlert(this);
            return;
        }
        try {
            windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
            if (windowManager == null) return;

            overlayView = new FrameLayout(this);
            overlayView.setBackgroundColor(Color.BLACK);
            overlayView.setFocusable(true);
            overlayView.setFocusableInTouchMode(true);

            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Bitmap bitmap = PhotoLoader.loadForScreen(this);
            if (bitmap != null) {
                image.setImageBitmap(bitmap);
            }
            FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT);
            overlayView.addView(image, imageParams);

            progressBar = new View(this);
            progressBar.setBackgroundColor(Color.WHITE);
            progressBar.setVisibility(View.GONE);
            float density = getResources().getDisplayMetrics().density;
            FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, (int) (6 * density));
            progressParams.gravity = Gravity.BOTTOM;
            overlayView.addView(progressBar, progressParams);
            progressBar.setPivotX(0f);
            progressBar.setScaleX(0f);

            overlayView.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    handleTouch(event);
                    return true;
                }
            });
            overlayView.setOnKeyListener(new View.OnKeyListener() {
                @Override
                public boolean onKey(View v, int keyCode, KeyEvent event) {
                    return true;
                }
            });

            int type;
            if (Build.VERSION.SDK_INT >= 26) {
                type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
            } else {
                type = WindowManager.LayoutParams.TYPE_PHONE;
            }
            WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    PixelFormat.OPAQUE);
            params.gravity = Gravity.TOP | Gravity.START;
            if (Build.VERSION.SDK_INT >= 28) {
                params.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            }

            windowManager.addView(overlayView, params);
            overlayView.requestFocus();
            overlayShowing = true;
        } catch (Exception e) {
            overlayShowing = false;
            postFullScreenAlert(this);
        }
    }

    private void handleTouch(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downTime = System.currentTimeMillis();
            holdHandler.removeCallbacks(holdRunnable);
            holdHandler.postDelayed(holdRunnable, 50L);
        } else if (action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_CANCEL) {
            stopHoldTimer();
        }
    }

    private void stopHoldTimer() {
        holdHandler.removeCallbacks(holdRunnable);
        if (progressBar != null) {
            progressBar.setVisibility(View.GONE);
            progressBar.setScaleX(0f);
        }
    }

    private void openSettings() {
        settingsOpen = true;
        removeOverlay();
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra("settings", true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private void removeOverlay() {
        if (overlayView != null && windowManager != null && overlayShowing) {
            try {
                windowManager.removeView(overlayView);
            } catch (Exception ignored) {
            }
        }
        overlayView = null;
        overlayShowing = false;
    }

    @Override
    public void onDestroy() {
        removeOverlay();
        if (screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Exception ignored) {
            }
            screenReceiver = null;
        }
        super.onDestroy();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        if (Prefs.isEnabled(this)) {
            try {
                start(this);
            } catch (Exception ignored) {
            }
        }
        super.onTaskRemoved(rootIntent);
    }
}
