package com.pilltap;

import android.content.*;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.provider.Settings;
import android.util.Log;
import android.view.*;
import android.widget.FrameLayout;
import com.miui.voiceassist.R;
import java.util.function.Consumer;

/** Keeps the menu in a window over other apps. Such a window is not a task, so it never gets a card of its own in Recents. */
final class Overlay implements Menu.Shell {
    private static final Handler main = new Handler(Looper.getMainLooper());
    private final Context c; private final WindowManager windows; private final WindowManager.LayoutParams params; private final FrameLayout holder; private final String trial;
    private Menu menu; private boolean open, seen;
    /** Said once while the app lives: a reminder at every double tap would only annoy. */
    static boolean hinted;

    static void show(Context any, String trial) {
        Context app = any.getApplicationContext();
        if (!Settings.canDrawOverlays(app)) {
            // The spare screen may be refused too when the call comes from the background, and nothing would be seen at all.
            if (trial == null && !hinted) { hinted = true; Actions.toast(app, Lang.t(app, "Открой Subter, чтобы закончить настройку", "Open Subter to finish setup")); }
            spare(app, trial); return;
        }
        try { new Overlay(app, trial).add(); } catch (RuntimeException e) { Log.w("PillTap", "no window over other apps", e); spare(app, trial); }
    }
    private static void spare(Context app, String trial) { Actions.open(app, new Intent(app, MenuActivity.class).putExtra("trial", trial)); }

    private Overlay(Context app, String trial) {
        this.trial = trial; Context w = app.createWindowContext(app.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
        c = new ContextThemeWrapper(w, R.style.Sheet); windows = w.getSystemService(WindowManager.class);
        params = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
        params.setFitInsetsTypes(0); params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; params.setTitle("Subter");
        holder = new FrameLayout(c) {
            private int night = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK, turned = getResources().getConfiguration().orientation;
            @Override protected void onConfigurationChanged(Configuration n) {
                super.onConfigurationChanged(n); int now = n.uiMode & Configuration.UI_MODE_NIGHT_MASK; if (now == night && n.orientation == turned) return; night = now; turned = n.orientation;
                main.post(() -> { if (open) fill(false); }); // the same menu in the new theme
            }
            @Override public void onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); seen |= has; }
        };
    }
    private void add() {
        fill(true); if (menu.empty()) { menu.stop(); Menu.tellEmpty(c); return; }
        windows.addView(holder, params); open = true;
        // Banks and some system screens hide windows of other apps: then the menu comes as an ordinary screen.
        main.postDelayed(() -> { if (open && !seen) { Log.i("PillTap", "the window is hidden here"); close(); spare(c.getApplicationContext(), trial); } }, 700);
    }
    private void fill(boolean appear) {
        if (menu != null) menu.stop(); holder.removeAllViews(); menu = new Menu(c, trial, appear, this); if (menu.empty()) return;
        holder.addView(menu.root, new FrameLayout.LayoutParams(-1, -1)); menu.start(); if (!appear) holder.requestApplyInsets();
    }
    @Override public void close() { if (!open) return; open = false; menu.stop(); windows.removeViewImmediate(holder); }
    @Override public void window(Consumer<WindowManager.LayoutParams> change) { change.accept(params); if (open) windows.updateViewLayout(holder, params); }
}
