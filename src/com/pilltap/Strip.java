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
 * The launcher keeps its own window over the bottom of the screen (25dp; 20.5dp or 13dp when the pill is hidden), above any window of an app,
 * so swipes that start there never come here. A short tap it gives away: 60 ms after the finger is up it sends the tap to whatever lies
 * below and lets touches through for the next 400 ms, so the second tap comes directly. With the pill hidden the first tap is not
 * sent on. In apps that hide the navigation bar the launcher's window takes no touches at all and both taps come directly.
 * Read in the code of the launchers 4.39.14 of HyperOS 1.0.12 and 1.0.14 for Xiaomi 14; later launchers may differ.
 */
public class Strip extends Service {
    private static final String ON = "strip", WIDTH = "stripWidth", HEIGHT = "stripHeight", LIFT = "stripLift";
    static final int MIN_WIDTH = 60, MAX_WIDTH = 400, MIN_HEIGHT = 12, MAX_HEIGHT = 60, MAX_LIFT = 60;
    private static Strip live; private static boolean shown;

    // --- settings
    static boolean on(Context c) { return Actions.prefs(c).getBoolean(ON, false); }
    static void on(Context c, boolean v) { Actions.prefs(c).edit().putBoolean(ON, v).apply(); sync(c); }
    static int width(Context c) { return clamp(Actions.prefs(c).getInt(WIDTH, 160), MIN_WIDTH, MAX_WIDTH); }
    /** Under a visible pill the strip stays inside the launcher's window; without the pill it looks out a little. */
    static int height(Context c) { return clamp(Actions.prefs(c).getInt(HEIGHT, hidden(c) ? 36 : 25), MIN_HEIGHT, MAX_HEIGHT); }
    static int lift(Context c) { return clamp(Actions.prefs(c).getInt(LIFT, 0), 0, MAX_LIFT); }
    static void width(Context c, int v) { put(c, WIDTH, v); }
    static void height(Context c, int v) { put(c, HEIGHT, v); }
    static void lift(Context c, int v) { put(c, LIFT, v); }
    static void reset(Context c) { Actions.prefs(c).edit().remove(WIDTH).remove(HEIGHT).remove(LIFT).apply(); if (live != null) live.place(); }
    private static void put(Context c, String key, int v) { Actions.prefs(c).edit().putInt(key, v).apply(); if (live != null) live.place(); }
    private static int clamp(int v, int min, int max) { return Math.max(min, Math.min(max, v)); }

    /** The pill can be switched off in the settings of HyperOS. */
    static boolean hidden(Context c) { try { return Settings.Global.getInt(c.getContentResolver(), "hide_gesture_line", 0) == 1; } catch (RuntimeException e) { return false; } }
    /** Xiaomi 13 and 14 families, for which the launcher keeps a higher window when the pill is hidden. */
    private static final java.util.List<String> TALL = java.util.Arrays.asList("fuxi", "nuwa", "ishtar", "houji", "shennong");
    /** Height of the launcher's own window in dp: touches that start in it are the launcher's. */
    static float launcherZone(Context c) { return !hidden(c) ? 25 : TALL.contains(Build.DEVICE) ? 20.5f : 13; }
    /** Only the launchers of HyperOS 1 are known to swallow the first tap when the pill is hidden. Elsewhere two taps must arrive, or one tap would open the panel. */
    static boolean swallows(Context c) {
        try { return hidden(c) && swallows(c.getPackageManager().getPackageInfo("com.miui.home", 0).versionName); } catch (Exception e) { return false; }
    }
    static boolean swallows(String launcher) { return launcher != null && launcher.matches("[A-Z]+-4\\..*"); }
    /** The part of the strip above the launcher's window takes touches away from apps. */
    static boolean overApps(Context c) { return lift(c) + height(c) > launcherZone(c); }
    /** HyperOS 4 sends the double tap to the assistant by itself. */
    static boolean unneeded(Context c) { try { return "VoiceAssistant".equals(Settings.Secure.getString(c.getContentResolver(), "NavDoubleClick")); } catch (RuntimeException e) { return false; } }

    // --- life of the service
    /** Starts or stops the service as the settings say. */
    static void sync(Context c) {
        Intent i = new Intent(c, Strip.class);
        try { if (on(c) && Settings.canDrawOverlays(c)) c.startForegroundService(i); else c.stopService(i); }
        catch (RuntimeException e) { Report.note("strip not started: " + e); }
    }
    static boolean running() { return live != null && live.view != null; }
    /** Paints the strip while its settings are open. */
    static void show(boolean v) { shown = v; if (live != null) live.paint(); }

    private final Handler main = new Handler(Looper.getMainLooper()); private Context ui; private WindowManager windows; private View view; private final Taps taps = new Taps();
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
    /** Games and films are watched sideways, so there the strip is taken away. */
    private void place() {
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) { remove(); return; }
        float d = getResources().getDisplayMetrics().density;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(Math.min(Math.round(width(this) * d), getResources().getDisplayMetrics().widthPixels), Math.round(height(this) * d), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL; p.y = Math.round(lift(this) * d); p.setFitInsetsTypes(0); p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; p.setTitle("SubterStrip");
        try {
            if (view != null) { windows.updateViewLayout(view, p); return; }
            View v = new View(ui); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); v.setOnTouchListener(this::touch); windows.addView(v, p); view = v; paint(); Report.note("strip placed");
        } catch (RuntimeException e) { Log.w("PillTap", "no strip", e); Report.note("strip refused: " + e); }
    }
    private void remove() { if (view != null) try { windows.removeViewImmediate(view); } catch (RuntimeException e) { Log.w("PillTap", "strip was gone", e); } view = null; }
    private void paint() { if (view != null) view.setBackground(shown ? Ui.round(0x991F5FE0, 6 * getResources().getDisplayMetrics().density) : null); }

    private float x0, y0; private long t0;
    private boolean touch(View v, MotionEvent e) {
        float d = getResources().getDisplayMetrics().density; long now = SystemClock.uptimeMillis();
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x0 = e.getRawX(); y0 = e.getRawY(); t0 = now; }
        else if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            boolean tap = Math.hypot(e.getRawX() - x0, e.getRawY() - y0) < 16 * d && now - t0 < 350; float up = lift(this) + (v.getHeight() - e.getY()) / d;
            boolean lost = swallows(this) && up < launcherZone(this), open = tap ? taps.tap(now, lost) : taps.other();
            Report.note((tap ? "tap" : "not a tap") + " " + Math.round(up) + "dp from the edge, device " + e.getDeviceId() + (lost ? ", counted as the second" : "") + (open ? " -> double" : ""));
            if (open) main.post(() -> Gate.doubleTap(getApplicationContext()));
        } else if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) taps.other();
        return true;
    }

    /** Two taps in a row. Times are those of arrival: the first tap comes from the launcher with a delay. */
    static final class Taps {
        static final int GAP = 450; private long last = -GAP - 1;
        /** @param lost with the pill hidden the launcher swallows the first tap in its zone, so one that does arrive is the second */
        boolean tap(long now, boolean lost) {
            boolean two = lost || now - last <= GAP; last = two ? -GAP - 1 : now; return two;
        }
        boolean other() { last = -GAP - 1; return false; }
    }

    /** After a restart of the phone or an update of the app. */
    public static class Boot extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) { if (on(c)) { Report.note("started by " + i.getAction()); sync(c); } }
    }
}
