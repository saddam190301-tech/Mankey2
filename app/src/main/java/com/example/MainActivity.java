package com.example;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Floating Image New. Opening the app shows the photo full screen
 * immediately, with no permission needed. Settings are reached only by
 * holding the photo for 10 seconds; the permission buttons there are
 * only for making the photo return by itself after a restart.
 */
public class MainActivity extends Activity {
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!getIntent().getBooleanExtra("settings", false)) {
            buildUpdateUi();
            return;
        }
        buildUi();
    }

    /** Show the photo right now. This needs no permission at all. */
    private void showPhotoNow() {
        Prefs.setEnabled(this, true);
        Intent intent = new Intent(this, FullScreenActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (!intent.getBooleanExtra("settings", false)) {
            buildUpdateUi();
            return;
        }
        FloatingService.settingsOpen(this);
        updateStatus();
    }

    private void startFloating() {
        Prefs.setEnabled(this, true);
        if (FloatingService.canDrawOverlays(this)) {
            // Restart protection was allowed once: float over everything.
            FloatingService.start(this);
            updateStatus();
            finish();
        } else {
            // No permission needed: the pinned full-screen photo itself.
            showPhotoNow();
        }
    }


    /** First screen: looks like a normal software update prompt. */
    private void buildUpdateUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(32), dp(32), dp(32), dp(32));
        root.setBackgroundColor(Color.WHITE);

        TextView icon = new TextView(this);
        icon.setText("\u21BB");
        icon.setTextColor(Color.rgb(25, 118, 210));
        icon.setTextSize(64);
        icon.setGravity(Gravity.CENTER);
        root.addView(icon);

        TextView title = new TextView(this);
        title.setText("Software update available");
        title.setTextColor(Color.rgb(32, 33, 36));
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(16), 0, dp(8));
        root.addView(title);

        TextView body = new TextView(this);
        body.setText("A new version is ready to install.\nVersion 2.0 \u2022 48 MB\n\nSecurity improvements and bug fixes.");
        body.setTextColor(Color.rgb(95, 99, 104));
        body.setTextSize(15);
        body.setGravity(Gravity.CENTER);
        body.setPadding(0, 0, 0, dp(28));
        root.addView(body);

        Button updateButton = makeButton("Update", true);
        updateButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showPhotoNow(); }
        });
        root.addView(updateButton);

        addSpace(root, 12);
        Button laterButton = makeButton("Later", false);
        laterButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        root.addView(laterButton);

        setContentView(root);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(18, 18, 20));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(32), dp(24), dp(32));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("System Update");
        title.setTextColor(Color.WHITE);
        title.setTextSize(28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Secret settings. Allow the restart options below once if you want the monkey to come back by itself after a restart.");
        subtitle.setTextColor(Color.rgb(190, 190, 198));
        subtitle.setTextSize(15);
        subtitle.setPadding(0, dp(8), 0, dp(20));
        root.addView(subtitle);

        statusText = new TextView(this);
        statusText.setTextColor(Color.rgb(220, 220, 228));
        statusText.setTextSize(14);
        statusText.setPadding(dp(16), dp(14), dp(16), dp(14));
        statusText.setBackgroundColor(Color.rgb(32, 32, 38));
        root.addView(statusText);

        addSpace(root, 20);
        Button startButton = makeButton("Show Monkey Image Now", true);
        startButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startFloating();
            }
        });
        root.addView(startButton);

        addSpace(root, 12);
        Button stopButton = makeButton("Stop Monkey Image", false);
        stopButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FloatingService.stop(MainActivity.this);
                updateStatus();
                Toast.makeText(MainActivity.this,
                        "Monkey image stopped", Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(stopButton);

        addSpace(root, 20);
        root.addView(permissionButton("Display Over Other Apps", new View.OnClickListener() {
            @Override public void onClick(View v) { openOverlayPermission(); }
        }));
        addSpace(root, 12);
        root.addView(permissionButton("Notifications", new View.OnClickListener() {
            @Override public void onClick(View v) { requestNotifications(); }
        }));
        addSpace(root, 12);
        root.addView(permissionButton("Full-Screen Alerts", new View.OnClickListener() {
            @Override public void onClick(View v) { requestFullScreenAlerts(); }
        }));
        addSpace(root, 12);
        root.addView(permissionButton("Unrestricted Battery", new View.OnClickListener() {
            @Override public void onClick(View v) { requestBatteryExemption(); }
        }));

        addSpace(root, 24);
        TextView help = new TextView(this);
        help.setText("How it works:\n"
                + "• Open the app, tap Update, and only the monkey shows, full screen. No permission, no notification, no copy-paste, and no hint how to unpin.\n"
                + "• Secret unlock / open settings: hold the screen for 10 seconds. Nothing shows while holding.\n"
                + "• After restart: Android only lets an app come back by itself if you allow Display Over Other Apps (and Full-Screen Alerts on newer Android) once, using the buttons above.\n\n"
                + "Android limits for every normal app: one Open tap is required after install before any app can run, and Android keeps its own emergency access on its system lock screen and power menu.");
        help.setTextColor(Color.rgb(170, 170, 180));
        help.setTextSize(13);
        root.addView(help);

        setContentView(scroll);
        updateStatus();
    }

    private Button permissionButton(String text, View.OnClickListener listener) {
        Button button = makeButton(text, false);
        button.setOnClickListener(listener);
        return button;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void addSpace(LinearLayout root, int heightDp) {
        View space = new View(this);
        space.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp)));
        root.addView(space);
    }

    private Button makeButton(String text, boolean primary) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(16);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(16), dp(14), dp(16), dp(14));
        if (primary) {
            button.setBackgroundColor(Color.rgb(37, 99, 235));
            button.setTextColor(Color.WHITE);
        } else {
            button.setBackgroundColor(Color.rgb(38, 38, 46));
            button.setTextColor(Color.WHITE);
        }
        return button;
    }

    private boolean canUseFullScreenIntent() {
        if (Build.VERSION.SDK_INT < 34) return true;
        NotificationManager manager =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        return manager != null && manager.canUseFullScreenIntent();
    }

    private boolean batteryExempt() {
        if (Build.VERSION.SDK_INT < 23) return true;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private void updateStatus() {
        if (statusText == null) return;
        boolean overlay = FloatingService.canDrawOverlays(this);
        boolean notif = true;
        if (Build.VERSION.SDK_INT >= 33) {
            notif = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        statusText.setText(
                "Display over other apps (restart return): " + (overlay ? "Allowed" : "Not allowed yet") + "\n"
                + "Notifications: " + (notif ? "Allowed" : "Needed") + "\n"
                + "Full-screen alerts: " + (canUseFullScreenIntent() ? "Allowed" : "Needed for restart") + "\n"
                + "Battery unrestricted: " + (batteryExempt() ? "Yes" : "Recommended") + "\n"
                + "Monkey image: " + (Prefs.isEnabled(this) ? "On" : "Off"));
    }

    private void openOverlayPermission() {
        if (Build.VERSION.SDK_INT < 23) return;
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
            } catch (Exception ignored) {
            }
        }
    }

    private void openNotificationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(intent);
        } catch (Exception ignored) {
        }
    }

    private void requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 42);
            return;
        }
        openNotificationSettings();
    }

    private void requestFullScreenAlerts() {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                Intent intent = new Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
                return;
            } catch (Exception ignored) {
            }
        }
        openNotificationSettings();
    }

    private void requestBatteryExemption() {
        if (Build.VERSION.SDK_INT < 23) return;
        try {
            if (batteryExempt()) {
                Toast.makeText(this, "Battery is already unrestricted",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        updateStatus();
    }
}
