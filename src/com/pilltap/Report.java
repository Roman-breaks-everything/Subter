package com.pilltap;

import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import android.view.WindowManager;
import java.text.SimpleDateFormat;
import java.util.*;

/** What the phone answered, as text the user can read and send. Nothing is sent by the app and nothing is written to disk. */
final class Report {
    private static final int LINES = 60; private static final ArrayDeque<String> notes = new ArrayDeque<>();
    static synchronized void note(String s) {
        Log.i("PillTap", s); if (notes.size() == LINES) notes.removeFirst(); notes.add(new SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT).format(new Date()) + " " + s);
    }
    static synchronized String text(Context c) {
        StringBuilder s = new StringBuilder("Subter ").append(version(c, c.getPackageName()));
        s.append("\nPhone: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(" (").append(Build.DEVICE).append("), Android ").append(Build.VERSION.RELEASE).append(", ").append(Build.VERSION.INCREMENTAL);
        s.append("\nHyperOS: ").append(Glass.property("ro.mi.os.version.incremental")).append("; launcher ").append(version(c, "com.miui.home"));
        s.append("\nNavigation: mode ").append(secure(c, "navigation_mode")).append(", full screen gestures ").append(global(c, "force_fsg_nav_bar")).append(", pill hidden ").append(global(c, "hide_gesture_line")).append(", NavDoubleClick ").append(secure(c, "NavDoubleClick"));
        s.append("\nStrip: ").append(Strip.on(c) ? "on" : "off").append(", window ").append(Strip.running() ? "yes" : "no").append(", ").append(Strip.width(c)).append('x').append(Strip.height(c)).append("dp, lift ").append(Strip.lift(c)).append(", first tap swallowed: ").append(Strip.swallows(c));
        s.append("\nOver other apps: ").append(Settings.canDrawOverlays(c)).append("; battery saver: ").append(c.getSystemService(PowerManager.class).isPowerSaveMode()).append("; no battery limits: ").append(c.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(c.getPackageName()));
        s.append("\nDouble tap does: ").append(Actions.doubleTap(c).startsWith("app:") ? "an app" : Actions.doubleTap(c)).append("; icon of the panel: ").append(PanelActivity.on(c));
        s.append("\nBlur: ").append(Glass.about()).append("; Android window blur ").append(c.getSystemService(WindowManager.class).isCrossWindowBlurEnabled()).append("; style ").append(Look.of(c).style).append("; last panel: ").append(Glass.last);
        s.append("\n--- log\n"); for (String n : notes) s.append(n).append('\n'); return s.toString();
    }
    private static String version(Context c, String pkg) { try { return c.getPackageManager().getPackageInfo(pkg, 0).versionName; } catch (Exception e) { return "?"; } }
    private static String secure(Context c, String k) { try { return Settings.Secure.getString(c.getContentResolver(), k); } catch (RuntimeException e) { return "unreadable"; } }
    private static String global(Context c, String k) { try { return Settings.Global.getString(c.getContentResolver(), k); } catch (RuntimeException e) { return "unreadable"; } }
}
