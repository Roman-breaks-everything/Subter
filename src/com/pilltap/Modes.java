package com.pilltap;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.service.notification.*;
import android.util.Log;
import java.util.Map;

/** Dark theme and the HyperOS reading mode. When the system refuses, its own screen opens instead. */
final class Modes {
    static final String READING = "screen_paper_mode_enabled";

    static boolean dark(Context c) { return Look.night(c); }
    /** False when the system did not accept the change. */
    static boolean setDark(Context c, boolean on) {
        // A theme darkened by our own mode goes light only when that mode is switched off: the setting of the system already says "light".
        if (!on && Build.VERSION.SDK_INT >= 35 && Actions.granted(c, Actions.Need.DND) && rule(c, false)) return true;
        UiModeManager m = c.getSystemService(UiModeManager.class); int want = on ? UiModeManager.MODE_NIGHT_YES : UiModeManager.MODE_NIGHT_NO;
        try { m.setNightMode(want); if (m.getNightMode() == want) return true; } catch (RuntimeException e) { Log.w("PillTap", "dark theme refused", e); }
        return Build.VERSION.SDK_INT >= 35 && Actions.granted(c, Actions.Need.DND) && rule(c, on); // HyperOS locks the line above
    }
    /** A mode of our own (Android 15+) may darken the theme at once when a person asked. It leaves sound and notifications alone.
     *  It can only darken: a theme that is dark by the system schedule stays dark, then false is returned. */
    private static boolean rule(Context c, boolean on) {
        NotificationManager n = c.getSystemService(NotificationManager.class); Uri uri = Uri.parse("condition://com.miui.voiceassist/dark");
        try {
            String id = null; for (Map.Entry<String, AutomaticZenRule> e : n.getAutomaticZenRules().entrySet()) if (uri.equals(e.getValue().getConditionId())) id = e.getKey();
            if (!on && (id == null || n.getAutomaticZenRuleState(id) != Condition.STATE_TRUE)) return false;
            String name = Lang.t(c, "Subter: тёмная тема", "Subter: dark theme");
            AutomaticZenRule had = id == null ? null : n.getAutomaticZenRule(id);
            if (had != null && !name.equals(had.getName())) { had.setName(name); n.updateAutomaticZenRule(id, had); } // the app or its language was renamed
            if (id == null) id = n.addAutomaticZenRule(new AutomaticZenRule.Builder(name, uri).setConfigurationActivity(new ComponentName(c, SettingsActivity.class))
                    .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL).setDeviceEffects(new ZenDeviceEffects.Builder().setShouldUseNightMode(true).build()).build());
            n.setAutomaticZenRuleState(id, new Condition(uri, name, on ? Condition.STATE_TRUE : Condition.STATE_FALSE, Condition.SOURCE_USER_ACTION));
            return true;
        } catch (RuntimeException e) { Log.w("PillTap", "dark mode rule refused", e); return false; }
    }

    /** The setting exists only in HyperOS and MIUI. */
    static boolean hasReading(Context c) {
        try { return Settings.System.getInt(c.getContentResolver(), READING, -1) != -1; } catch (RuntimeException e) { return false; }
    }
    static boolean reading(Context c) {
        try { return Settings.System.getInt(c.getContentResolver(), READING, 0) == 1; } catch (RuntimeException e) { return false; }
    }
    static boolean setReading(Context c, boolean on) {
        try { return Settings.System.putInt(c.getContentResolver(), READING, on ? 1 : 0) && reading(c) == on; }
        catch (RuntimeException e) { Log.w("PillTap", "reading mode refused", e); return false; }
    }

    static boolean auto(Context c) { return Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == 1; }
    static void setAuto(Context c, boolean on) { Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, on ? 1 : 0); }

    private static final double R = .5, A = .17883277, B = .28466892, C = .55991073;
    /** The eye notices small changes in the dark more, so the slider is curved like the system one. 0..1000 to 1..255. */
    static int brightness(int slider) {
        double x = slider / 1000.0, y = x <= R ? Math.pow(x / R, 2) : Math.exp((x - C) / A) + B;
        return (int) Math.round(1 + 254 * Math.min(1, y / 12));
    }
    static int slider(int brightness) {
        double y = Math.max(0, Math.min(1, (brightness - 1) / 254.0)) * 12, x = y <= 1 ? Math.sqrt(y) * R : A * Math.log(y - B) + C;
        return (int) Math.round(1000 * Math.max(0, Math.min(1, x)));
    }
}
