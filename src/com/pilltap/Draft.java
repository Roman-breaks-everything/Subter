package com.pilltap;

import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import com.miui.voiceassist.R;
import java.util.*;

/** Changes of the menu wait here until "Save". The menu itself reads the saved settings, a trial run reads these. */
final class Draft {
    /** Not about the menu, saved at once. */
    private static final Set<String> OTHER = Set.of("double", "lang", "hold", "strip", "stripWidth", "stripHeight", "stripLift");

    /** Starts from the saved settings; unsaved changes survive leaving the app. */
    static SharedPreferences of(Context c) {
        SharedPreferences d = c.getSharedPreferences("draft", Context.MODE_PRIVATE);
        if (!d.getBoolean("open", false)) { copy(Actions.prefs(c), d); d.edit().putBoolean("open", true).apply(); }
        return d;
    }
    private static void copy(SharedPreferences from, SharedPreferences to) {
        SharedPreferences.Editor e = to.edit();
        for (String k : to.getAll().keySet()) if (!OTHER.contains(k)) e.remove(k);
        for (Map.Entry<String, ?> x : from.getAll().entrySet()) {
            if (OTHER.contains(x.getKey()) || x.getKey().equals("open")) continue; Object v = x.getValue();
            if (v instanceof String) e.putString(x.getKey(), (String) v); else if (v instanceof Integer) e.putInt(x.getKey(), (Integer) v); else if (v instanceof Boolean) e.putBoolean(x.getKey(), (Boolean) v);
        }
        e.commit();
    }
    static void save(Context c) { copy(of(c), Actions.prefs(c)); }
    static void drop(Context c) { of(c); copy(Actions.prefs(c), c.getSharedPreferences("draft", Context.MODE_PRIVATE)); of(c); }

    /** Compares what the settings mean, not which of them happen to be written down. */
    static boolean dirty(Context c) { return !sum(Actions.prefs(c)).equals(sum(of(c))); }
    private static String sum(SharedPreferences p) {
        StringBuilder s = new StringBuilder(Look.of(p).sum()).append(Actions.menu(p)).append(new java.util.TreeMap<>(Actions.sizes(p))).append(Blocks.order(p)); for (Blocks.Kind k : Blocks.Kind.values()) s.append(k.on(p)); return s.toString();
    }

    /** The menu with the unsaved settings over the home screen; closing it leads back here. */
    static void show(Activity a) {
        Context app = a.getApplicationContext(); String from = a.getClass().getName(); a.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> Overlay.show(app, from), 450); // going home closes such windows, so it waits
    }

    /** "Show menu" and "Save" at the bottom of both screens that change the menu. */
    static final class Bar extends LinearLayout {
        private final Activity a; private final Ui ui; private final TextView save;
        Bar(Activity a, Ui ui, Runnable saved) {
            super(a); this.a = a; this.ui = ui; setBackgroundColor(ui.back);
            TextView show = ui.bold(ui.t("Показать меню", "Show menu"), 16, ui.text); show.setGravity(Gravity.CENTER); show.setMinHeight(ui.dp(52)); show.setBackground(Ui.round(ui.field, ui.dp(16)));
            ui.press(show, ui.dp(16), () -> Draft.show(a)); LayoutParams p = new LayoutParams(0, -2, 1); p.setMarginEnd(ui.dp(10)); addView(show, p);
            save = ui.main(ui.t("Сохранить", "Save"), () -> { Draft.save(a); refresh(); Actions.toast(a, ui.t("Сохранено", "Saved")); if (saved != null) saved.run(); }); addView(save, new LayoutParams(0, -2, 1));
            inset(0); refresh();
        }
        void inset(int bottom) { setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(12) + bottom); }
        void refresh() { boolean on = Draft.dirty(a); save.setEnabled(on); save.setAlpha(on ? 1 : .38f); }
    }

    /** Asked only when the app is closed with changes that were not saved. */
    static void ask(Activity a, Ui ui, Runnable done) {
        LinearLayout l = ui.column(); l.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(8)); Dialog[] d = new Dialog[1];
        TextView v = ui.text(ui.t("Ты изменил меню, но не сохранил. Без сохранения останется прежнее.", "The menu was changed but not saved. Without saving it stays as it was."), 15, ui.text); v.setPadding(0, 0, 0, ui.dp(16)); l.addView(v);
        l.addView(ui.main(ui.t("Сохранить", "Save"), () -> { d[0].dismiss(); save(a); done.run(); }));
        TextView no = ui.bold(ui.t("Не сохранять", "Don't save"), 16, ui.text); no.setGravity(Gravity.CENTER); no.setMinHeight(ui.dp(52)); ui.press(no, ui.dp(16), () -> { d[0].dismiss(); drop(a); done.run(); }); l.addView(no);
        d[0] = ui.sheet(ui.t("Сохранить изменения?", "Save changes?"), null, l, false);
    }
}
