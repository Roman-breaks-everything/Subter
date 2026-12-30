package com.pilltap;

import android.app.PendingIntent;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Only alive when the user grants notification access. Stores nothing. */
public class Notes extends NotificationListenerService {
    static volatile Notes live;
    @Override public void onListenerConnected() {
        live = this; android.util.Log.i("PillTap", "notes connected");
        try { for (StatusBarNotification n : getActiveNotifications()) onNotificationPosted(n); } catch (RuntimeException e) { android.util.Log.i("PillTap", "notes: " + e); }
    }
    @Override public void onListenerDisconnected() { live = null; }

    /** While the menu is open Android posts "Subter is displaying over other apps"; the menu is seen without it. */
    @Override public void onNotificationPosted(StatusBarNotification n) { if (ours(n.getPackageName(), n.getTag(), getPackageName())) snoozeNotification(n.getKey(), 7 * 24 * 3600_000L); }
    /** HyperOS drops the service after an update of the app and does not bring it back by itself. */
    static void wake(android.content.Context c) {
        if (live == null && Actions.granted(c, Actions.Need.NOTES)) try { requestRebind(new android.content.ComponentName(c, Notes.class)); } catch (RuntimeException e) { android.util.Log.i("PillTap", "notes: " + e); }
    }
    static boolean ours(String from, String tag, String me) { return "android".equals(from) && tag != null && tag.endsWith("AlertWindowNotification - " + me); }

    /** Opens the newest notification that a person can tap. */
    boolean openLatest() {
        StatusBarNotification best = null;
        for (StatusBarNotification n : getActiveNotifications())
            if (n.isClearable() && n.getNotification().contentIntent != null
                    && (best == null || n.getPostTime() > best.getPostTime())) best = n;
        if (best == null) return false;
        return send(best.getNotification().contentIntent);
    }
    static boolean send(PendingIntent p) {
        try {
            android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic();
            o.setPendingIntentBackgroundActivityStartMode(
                    android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
            p.send(o.toBundle());
            return true;
        } catch (PendingIntent.CanceledException e) { return false; }
    }
}
