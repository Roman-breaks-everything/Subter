package com.pilltap;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

/** Tempus, a screen time limiter, tells how much time is left in each of its groups. Read only while the menu is open; without Tempus there is nothing to show. */
final class Limits {
    static final String APP = "am.hourlimit";
    static final Uri GROUPS = Uri.parse("content://am.hourlimit.state/groups");

    /** One group of apps as Tempus gives it. */
    static final class Group {
        String name, state; long left, opens, asOf; boolean counting;
        /** Milliseconds left right now: Tempus says them once, the seconds between its signals are counted here. */
        long left(long now) { return Math.max(0, counting ? left - Math.max(0, now - asOf) : left); }
    }
    static boolean installed(Context c) { try { c.getPackageManager().getPackageInfo(APP, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; } }
    static Intent open(Context c) { return c.getPackageManager().getLaunchIntentForPackage(APP); }

    /** The groups, or null when Tempus is absent, old, or says it is not working. May start the process of Tempus, so not for the main thread. */
    static List<Group> read(Context c) {
        try (Cursor q = c.getContentResolver().query(GROUPS, null, null, null, null)) { return q == null ? null : rows(q); }
        catch (RuntimeException e) { Log.w("PillTap", "no state of Tempus", e); return null; }
    }
    static List<Group> rows(Cursor q) {
        Bundle x = q.getExtras(); if (x != null && x.containsKey("working") && !x.getBoolean("working")) return null;
        int name = q.getColumnIndex("name"), state = q.getColumnIndex("state"), left = q.getColumnIndex("session_left_ms"), day = q.getColumnIndex("day_left_ms"), opens = q.getColumnIndex("opens_at"), counting = q.getColumnIndex("counting"), asOf = q.getColumnIndex("as_of");
        if (name < 0 || state < 0 || left < 0) return null; // not the format this version knows
        List<Group> r = new ArrayList<>();
        while (q.moveToNext()) {
            Group g = new Group(); g.name = q.getString(name); g.state = String.valueOf(q.getString(state)); g.left = q.getLong(left);
            if (day >= 0 && !q.isNull(day)) g.left = Math.min(g.left, q.getLong(day)); // the day limit may end before the session does
            g.opens = opens >= 0 && !q.isNull(opens) ? q.getLong(opens) : 0; g.counting = counting >= 0 && q.getInt(counting) == 1; g.asOf = asOf >= 0 ? q.getLong(asOf) : 0;
            if (g.name != null) r.add(g);
        }
        return r;
    }
    /** What stands under the name of the group: the time left, or when it opens again. */
    static String text(Ui ui, Group g, long now) {
        switch (g.state) {
            case "open": case "weekend": return clock(g.left(now));
            case "locked": case "break": return ui.t("до ", "until ") + android.text.format.DateFormat.getTimeFormat(ui.c).format(new java.util.Date(g.opens));
            case "day_done": return ui.t("до завтра", "tomorrow");
            case "off": return ui.t("выкл.", "off");
            default: return "—";
        }
    }
    /** Whole seconds, the rest dropped: the same as Tempus shows in its own notification, so the two never differ by a second. */
    static String clock(long ms) { long s = ms / 1000; return s >= 3600 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", s / 3600, s % 3600 / 60, s % 60) : String.format(java.util.Locale.ROOT, "%02d:%02d", s / 60, s % 60); }
}
