package com.pilltap;

import android.content.*;
import android.graphics.Insets;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.FrameLayout;
import android.window.*;
import java.util.List;
import java.util.function.Consumer;

/** The tile menu itself: an empty full-screen root and the panel that moves in it. Overlay shows it; MenuActivity is the spare way. */
final class Menu implements Blocks.Host {
    /** What holds the menu on the screen. */
    interface Shell { void close(); void window(Consumer<WindowManager.LayoutParams> change); }

    static Menu live; static long closed;
    private final Context c; private final Shell shell; private final String trial; private final Look look; private final Ui ui; private final Blocks blocks;
    final Panel panel; final FrameLayout root; boolean leaving; private boolean listening;

    /** "Back" by a swipe from the edge. Over the home screen HyperOS starts the gesture for this window and then always calls it off:
     *  its launcher sees no app to go back from. A swipe called off far from where it began is therefore still a "back". */
    final OnBackAnimationCallback swipe = new OnBackAnimationCallback() {
        private float from = Float.NaN, at;
        @Override public void onBackStarted(BackEvent e) { from = at = e.getTouchX(); }
        @Override public void onBackProgressed(BackEvent e) { if (Float.isNaN(from)) from = e.getTouchX(); at = e.getTouchX(); }
        @Override public void onBackCancelled() { boolean far = Math.abs(at - from) > ui.dp(40); from = Float.NaN; if (far) hide(); } // the finger came back to the edge: the person changed their mind
        @Override public void onBackInvoked() { from = Float.NaN; hide(); }
    };

    /** @param trial class name of the settings screen that shows unsaved settings, or null */
    Menu(Context c, String trial, boolean appear, Shell shell) {
        this.c = c; this.shell = shell; this.trial = trial; SharedPreferences p = trial == null ? Actions.prefs(c) : Draft.of(c);
        look = Look.of(p).fit(); boolean dark = look.dark(c); ui = new Ui(c); List<String> ids = Actions.menu(p); Context app = c.getApplicationContext();
        blocks = new Blocks(ui, look, dark, this, p);
        panel = new Panel(c, look, dark, ids, Actions.sizes(p), true, id -> leave(() -> { if (trial == null) Actions.run(app, id); }), id -> leave(() -> { if (trial != null) return; if (id.startsWith("app:") && Actions.holdFloats(app)) Actions.floating(app, id); else Actions.settings(app, id); }), blocks);
        root = new FrameLayout(c) {
            private OnBackInvokedDispatcher back; private final OnBackInvokedCallback hide = swipe;
            @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); back = findOnBackInvokedDispatcher(); if (back != null) back.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, hide); }
            @Override protected void onDetachedFromWindow() { if (back != null) back.unregisterOnBackInvokedCallback(hide); super.onDetachedFromWindow(); }
            @Override public boolean dispatchKeyEvent(KeyEvent e) { if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP) hide(); return true; } return super.dispatchKeyEvent(e); }
        };
        root.setClipChildren(false); root.setClipToPadding(false); root.setContentDescription(ui.t("Закрыть меню", "Close the menu"));
        root.setOnClickListener(v -> { if (SystemClock.uptimeMillis() - shown > 400) hide(); }); // a third quick tap of the gesture must not close what the first two opened
        root.addView(panel, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        root.setOnApplyWindowInsetsListener((v, in) -> { Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); v.setPadding(i.left, i.top, i.right, i.bottom); return in; });
        panel.pull = new Panel.Pull() {
            @Override public void moved(float dy) { panel.setTranslationY(dy); }
            @Override public void released(boolean away) { if (away) hide(true, null); else Motion.back(panel); }
        };
        resized();
        // A redraw for another theme is not a new appearance.
        if (appear) panel.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() { panel.getViewTreeObserver().removeOnPreDrawListener(this); Motion.in(panel, look, below()); return false; }
        });
    }
    boolean empty() { return panel.grid.getChildCount() == 0 && blocks.empty(); }
    static void tellEmpty(Context c) {
        Actions.toast(c, Lang.t(c, "В меню пока нет плиток", "The menu has no tiles yet")); Actions.open(c, new Intent(c, SettingsActivity.class));
    }

    /** "Home" and "Recents" are announced by the system; the menu must not hang over them. */
    private final BroadcastReceiver system = new BroadcastReceiver() {
        @Override public void onReceive(Context x, Intent i) { closed = SystemClock.uptimeMillis(); gone(); }
    };
    private long shown = -1000;
    void start() { if (listening) return; listening = true; live = this; shown = SystemClock.uptimeMillis(); Notes.wake(c); blocks.start(); c.registerReceiver(system, new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS), Context.RECEIVER_EXPORTED); }
    void stop() { if (!listening) return; listening = false; if (live == this) live = null; blocks.stop(); c.unregisterReceiver(system); }

    /** The same double tap that opens the menu closes it. False when there is nothing to close. */
    static boolean hideOpen() {
        if (live == null) return SystemClock.uptimeMillis() - closed < 500 && closed > 0; // closed by the start of this very gesture
        live.hide(); return true;
    }
    private float below() { return root.getHeight() - panel.getTop() + ui.dp(8); }
    void hide() { hide(false, null); }
    private void hide(boolean pulled, Runnable then) { if (leaving) return; leaving = true; Motion.out(panel, look, below(), pulled, () -> end(then)); }
    /** At once and without going back to the settings: the person is on the way somewhere else. */
    private void gone() { panel.animate().cancel(); leaving = true; stop(); shell.close(); }
    private void end(Runnable then) {
        stop(); shell.close();
        if (trial != null) try { c.startActivity(new Intent().setClassName(c, trial).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP)); } catch (ActivityNotFoundException e) { /* nothing to return to */ }
        // The window has to leave first: some actions look at what is on screen.
        if (then != null) new Handler(Looper.getMainLooper()).postDelayed(then, 60);
    }
    @Override public void leave(Runnable then) { hide(false, then); }
    @Override public void shine(float level) { shell.window(p -> p.screenBrightness = level < 0 ? WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE : Math.max(.001f, level)); }

    @Override public void resized() {
        if (panel == null || panel.getParent() == null) return;
        DisplayMetrics m = c.getResources().getDisplayMetrics(); int width = Panel.width(c), max = (int) (m.heightPixels * .8f);
        panel.maxHeight = max; panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(max, View.MeasureSpec.AT_MOST));
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) panel.getLayoutParams(); p.width = width; p.height = Math.min(panel.getMeasuredHeight(), max);
        p.bottomMargin = Math.min(ui.dp(24) + m.heightPixels * look.height / 100, Math.max(ui.dp(24), m.heightPixels - p.height - ui.dp(40))); panel.setLayoutParams(p);
    }
}
