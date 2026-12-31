package com.pilltap;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import android.view.*;

/**
 * Catches the double tap on HyperOS versions whose launcher has no such gesture. It is an invisible window under the pill.
 *
 * With the pill shown, the launcher keeps its own window over the bottom 25dp of the screen, above any window of an app, so swipes
 * that start there never come here. A short tap it gives away: 60 ms after the finger is up it sends the tap to whatever lies below
 * and lets touches through for the next 400 ms, so the second tap comes directly. That is read in the code of the launchers 4.39.14
 * of HyperOS 1 and not seen on a phone yet.
 * With the pill hidden every tap comes here directly: seen on a Xiaomi 14 with HyperOS 1.0.14, launcher 4.39.14.7750. The code of
 * the launcher reads otherwise, so nothing here relies on it: two taps have to arrive, however they come.
 */
public class Strip extends Service {
    private static final String ON = "strip", WIDTH = "stripWidth", HEIGHT = "stripHeight", LIFT = "stripLift";
    static final int MIN_WIDTH = 60, MAX_WIDTH = 400, MIN_HEIGHT = 12, MAX_HEIGHT = 60, MAX_LIFT = 60;
    private static Strip live; private static boolean shown;

    // --- settings
    static boolean on(Context c) { return Actions.prefs(c).getBoolean(ON, false); }
    static void on(Context c, boolean v) { Actions.prefs(c).edit().putBoolean(ON, v).apply(); sync(c); }
    static int width(Context c) { return clamp(Actions.prefs(c).getInt(WIDTH, 160), MIN_WIDTH, MAX_WIDTH); }
    static int height(Context c) { return clamp(Actions.prefs(c).getInt(HEIGHT, 25), MIN_HEIGHT, MAX_HEIGHT); }
    static int lift(Context c) { return clamp(Actions.prefs(c).getInt(LIFT, 0), 0, MAX_LIFT); }
    static void width(Context c, int v) { put(c, WIDTH, v); }
    static void height(Context c, int v) { put(c, HEIGHT, v); }
    static void lift(Context c, int v) { put(c, LIFT, v); }
    static void reset(Context c) { Actions.prefs(c).edit().remove(WIDTH).remove(HEIGHT).remove(LIFT).apply(); if (live != null) live.place(); }
    private static void put(Context c, String key, int v) { Actions.prefs(c).edit().putInt(key, v).apply(); if (live != null) live.place(); }
    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    /** The pill can be switched off in the settings of HyperOS. */
    static boolean hidden(Context c) { try { return Settings.Global.getInt(c.getContentResolver(), "hide_gesture_line", 0) == 1; } catch (RuntimeException e) { return false; } }
    /** Whether the strip takes touches away from apps: all of it when the pill is hidden, else the part above the launcher's window. */
    static boolean overApps(Context c) { return hidden(c) || lift(c) + height(c) > 25; }
    /** HyperOS 4 sends the double tap to the assistant by itself, but only while the pill is shown. */
    /** Three buttons, not gestures: the bar of the buttons takes the touches at the bottom edge, so the zone under them hears nothing. */
    static boolean buttons(Context c) {
        try { return Settings.Secure.getInt(c.getContentResolver(), "navigation_mode", -1) == 0 && Settings.Global.getInt(c.getContentResolver(), "force_fsg_nav_bar", 0) != 1; } catch (RuntimeException e) { return false; }
    }
    static boolean unneeded(Context c) { return sends(c) && !hidden(c); }
    /** The gesture of the system is there, and hiding the pill has switched it off: seen on HyperOS 4. */
    static boolean silenced(Context c) { return sends(c) && hidden(c); }
    private static boolean sends(Context c) { try { return "VoiceAssistant".equals(Settings.Secure.getString(c.getContentResolver(), "NavDoubleClick")); } catch (RuntimeException e) { return false; } }

    // --- life of the service
    /** Starts or stops the service as the settings say. */
    static void sync(Context c) {
        Intent i = new Intent(c, Strip.class);
        try { if (on(c) && Settings.canDrawOverlays(c)) c.startForegroundService(i); else c.stopService(i); }
        catch (RuntimeException e) { Report.note("strip not started: " + e); }
    }
    static boolean running() { return live != null && live.view != null && !live.asleep; }
    /** Paints the strip while its settings are open. */
    static void show(boolean v) { shown = v; if (live != null) live.paint(); }

    private final Handler main = new Handler(Looper.getMainLooper()); private Context ui; private WindowManager windows; View view; WindowManager.LayoutParams at; private boolean asleep; private final Taps taps = new Taps();
    private final ContentObserver pill = new ContentObserver(main) { @Override public void onChange(boolean self) { place(); } };

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        super.onCreate(); live = this;
        ui = createWindowContext(getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
        windows = ui.getSystemService(WindowManager.class);
        try { getContentResolver().registerContentObserver(Settings.Global.getUriFor("hide_gesture_line"), false, pill); } catch (RuntimeException e) { Report.note("no watch on the pill: " + e); }
    }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        try {
            getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("strip", Lang.t(this, "Двойной тап по полоске", "Double tap on the pill"), NotificationManager.IMPORTANCE_MIN));
            startForeground(2, new Notification.Builder(this, "strip").setSmallIcon(com.miui.voiceassist.R.drawable.ic_layout_grid)
                    .setContentTitle(Lang.t(this, "Subter ждёт двойной тап", "Subter waits for a double tap"))
                    .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, ZoneActivity.class), PendingIntent.FLAG_IMMUTABLE)).build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } catch (RuntimeException e) { Report.note("startForeground refused: " + e); }
        if (!on(this) || !Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        place(); return START_STICKY;
    }
    @Override public void onConfigurationChanged(Configuration n) { super.onConfigurationChanged(n); place(); }
    @Override public void onDestroy() { if (live == this) live = null; getContentResolver().unregisterContentObserver(pill); remove(); super.onDestroy(); }

    // --- the window
    /** Games and films are watched sideways, so there the strip takes no touches. Its window stays: one added anew would lie over an open panel. */
    private void place() {
        asleep = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE; if (asleep && view == null) return;
        float d = getResources().getDisplayMetrics().density;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(Math.min(Math.round(width(this) * d), getResources().getDisplayMetrics().widthPixels), Math.round(height(this) * d), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        // The two focus flags together put the window under the keyboard: without the second one it lies over it, and two quick taps on the space bar open the panel.
        if (asleep) { p.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; p.width = p.height = 1; }
        at = p; p.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; p.y = Math.round(lift(this) * d); p.setFitInsetsTypes(0); p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; p.setTitle("SubterStrip");
        try {
            if (view != null) { windows.updateViewLayout(view, p); paint(); return; }
            View v = new View(ui); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); v.setOnTouchListener(this::touch); windows.addView(v, p); view = v; paint(); Report.note("strip placed");
        } catch (RuntimeException e) { Log.w("PillTap", "no strip", e); Report.note("strip refused: " + e); }
    }
    private void remove() { if (view != null) try { windows.removeViewImmediate(view); } catch (RuntimeException e) { Log.w("PillTap", "strip was gone", e); } view = null; }
    private void paint() { if (view != null) view.setBackground(shown && !asleep ? Ui.round(0x991F5FE0, 6 * getResources().getDisplayMetrics().density) : null); }

    private float x0, y0; private long t0;
    private boolean touch(View v, MotionEvent e) {
        float d = getResources().getDisplayMetrics().density; long now = SystemClock.uptimeMillis();
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x0 = e.getRawX(); y0 = e.getRawY(); t0 = now; }
        else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            boolean tap = Math.hypot(e.getRawX() - x0, e.getRawY() - y0) < 16 * d && now - t0 < 350; float up = lift(this) + (v.getHeight() - e.getY()) / d;
            boolean open = tap ? taps.tap(now, e.getRawX(), e.getRawY(), ViewConfiguration.get(this).getScaledDoubleTapSlop()) : taps.other();
            Report.note((tap ? "tap" : "not a tap") + " " + Math.round(up) + "dp from the edge, device " + e.getDeviceId() + (open ? " -> double" : ""));
            if (open) main.post(() -> Gate.doubleTap(getApplicationContext()));
        } else if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) taps.other();
        return true;
    }

    /** Two taps in a row at about the same place. Times are those of arrival: the first tap may come from the launcher with a delay. */
    static final class Taps {
        static final int GAP = 450; private long last = -GAP - 1; private float x, y;
        /** @param slop how far apart Android itself lets the two taps of a double tap be */
        boolean tap(long now, float atX, float atY, float slop) {
            boolean two = now - last <= GAP && Math.hypot(atX - x, atY - y) <= slop; last = two ? -GAP - 1 : now; x = atX; y = atY; return two;
        }
        boolean other() { last = -GAP - 1; return false; }
    }

    /** After a restart of the phone or an update of the app. */
    public static class Boot extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if (on(c)) { Report.note("started by " + i.getAction()); sync(c); } }
    }
}
