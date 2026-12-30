package com.pilltap;

import android.app.Activity;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.*;
import java.util.function.Consumer;

/** The menu as an ordinary screen: only where a window over other apps is not allowed. */
public class MenuActivity extends Activity implements Menu.Shell {
    Menu menu; Panel panel;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0); overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0); setVolumeControlStream(AudioManager.STREAM_MUSIC);
        menu = new Menu(this, getIntent().getStringExtra("trial"), b == null, this); panel = menu.panel;
        if (menu.empty()) { Menu.tellEmpty(this); finish(); return; }
        Window w = getWindow(); w.setDecorFitsSystemWindows(false); w.setLayout(-1, -1); w.setStatusBarColor(0); w.setNavigationBarColor(0);
        WindowManager.LayoutParams a = w.getAttributes(); a.setFitInsetsTypes(WindowInsets.Type.statusBars()); a.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; w.setAttributes(a); // the status bar keeps the colours of the app below
        setContentView(menu.root); boolean night = Look.night(this); int bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
        WindowInsetsController i = w.getInsetsController(); if (i != null) i.setSystemBarsAppearance(night ? 0 : bars, bars); setTitle(Lang.t(this, "Меню Subter", "Subter menu"));
    }
    @Override protected void onStart() { super.onStart(); if (!isFinishing()) menu.start(); }
    /** Switching the dark theme redraws the menu, it does not close it. */
    @Override protected void onStop() { super.onStop(); menu.stop(); if (!isChangingConfigurations()) finishAndRemoveTask(); }
    @Override public void close() { finishAndRemoveTask(); }
    @Override public void window(Consumer<WindowManager.LayoutParams> change) { WindowManager.LayoutParams p = getWindow().getAttributes(); change.accept(p); getWindow().setAttributes(p); }
}
