package com.xiaomi.voiceassistant;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;

/** Started by the HyperOS launcher when the navigation pill is double tapped. */
public class VoiceService extends Service {
    private static final String TAG = "PillTap";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        logCall(intent); com.pilltap.Gate.called(intent);
        // The launcher may use startForegroundService(), which requires this call.
        try {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel("tap", "Subter", NotificationManager.IMPORTANCE_MIN));
            startForeground(1, new Notification.Builder(this, "tap")
                    .setSmallIcon(android.R.drawable.ic_menu_compass).build(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE);
        } catch (RuntimeException e) {
            Log.w(TAG, "startForeground refused", e);
        }
        if ("NavDoubleClick".equals(trigger(intent))) com.pilltap.Gate.doubleTap(this);
        else Log.i(TAG, "not a double tap, ignored");
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf(startId);
        return START_NOT_STICKY;
    }

    private static String trigger(Intent intent) {
        if (intent == null) return null;
        String key = intent.getStringExtra("voice_assist_start_from_key"); // HyperOS 4 and HyperOS 2 spell it differently
        if ("double_click_full_screen_gesture_line".equals(key) || "double_click_fullscreen_gesture_line".equals(key)) return "NavDoubleClick";
        return intent.getStringExtra("triggerType");
    }

    private static void logCall(Intent intent) {
        StringBuilder s = new StringBuilder("call ").append(intent);
        Bundle b = intent == null ? null : intent.getExtras();
        if (b != null) for (String k : b.keySet()) s.append(" | ").append(k).append('=').append(b.get(k));
        Log.i(TAG, s.toString());
    }

    @Override public IBinder onBind(Intent intent) { logCall(intent); return null; }
}
