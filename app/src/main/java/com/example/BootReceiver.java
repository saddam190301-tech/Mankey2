package com.example;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Prefs.isEnabled(context)) return;
        try {
            FloatingService.postFullScreenAlert(context);
            FloatingService.start(context);
        } catch (Exception e) {
            try {
                FloatingService.postFullScreenAlert(context);
            } catch (Exception ignored) {
            }
        }
    }
}
