package com.pilltap;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import com.miui.voiceassist.R;

/** Colours and small building blocks shared by the screens. Touch targets are 48dp or more, text is 12sp or more. */
final class Ui {
    final Context c; final boolean dark;
    final int back, card, text, dim, field, accent, red;

    Ui(Context c) {
        this.c = c; dark = Look.night(c);
        back = dark ? 0xFF0C0E12 : 0xFFF1F3F7; card = dark ? 0xFF1B1F26 : 0xFFFFFFFF;
        text = dark ? 0xFFF1F3F7 : 0xFF14171C; dim = dark ? 0xFFA3ABB8 : 0xFF5F6672;
        field = dark ? 0xFF2B313B : 0xFFE9EDF3; accent = dark ? 0xFF8DB4FF : 0xFF1F5FE0; red = dark ? 0xFFF2B8B5 : 0xFFB3261E;
    }

    String t(String ru, String en) { return Lang.t(c, ru, en); }
    int dp(float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    TextView text(CharSequence s, float sp, int color) {
        TextView v = new TextView(c); v.setText(s); v.setTextSize(sp); v.setTextColor(color); return v;
    }
    /** Numbers in the lists and titles of the cards: really bold, so that a number stands apart from its name at one text size. */
    TextView strong(CharSequence s, float sp, int color) { TextView v = text(s, sp, color); v.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false)); return v; }
    TextView bold(CharSequence s, float sp, int color) {
        TextView v = text(s, sp, color); v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); return v;
    }
    static GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(radius); return g;
    }
    LinearLayout column() { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); l.setClipChildren(false); return l; }
    LinearLayout row() { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); l.setClipChildren(false); return l; }
    static LinearLayout.LayoutParams fill() { return new LinearLayout.LayoutParams(0, -2, 1); }

    /** Adds a rounded card to the list and returns it. */
    LinearLayout card(LinearLayout list, String title) {
        LinearLayout l = column(); l.setBackground(round(card, dp(22))); l.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.bottomMargin = dp(12); list.addView(l, p);
        if (title != null) heading(l, title);
        return l;
    }
    TextView heading(LinearLayout l, String title) {
        TextView h = bold(title, 16, text); h.setPadding(0, dp(4), 0, dp(8)); h.setAccessibilityHeading(true); l.addView(h); return h;
    }
    TextView hint(String s) { TextView v = text(s, 14, dim); v.setPadding(0, dp(6), 0, dp(6)); return v; }

    ImageView icon(int res, int color, int size) {
        ImageView v = new ImageView(c); v.setImageResource(res); v.setImageTintList(ColorStateList.valueOf(color));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size))); return v;
    }
    /** Button with a picture only; the label is read aloud. */
    ImageView button(int res, String label, Runnable run) {
        ImageView v = icon(res, text, 48); v.setPadding(dp(12), dp(12), dp(12), dp(12)); v.setContentDescription(label);
        press(v, dp(24), run); return v;
    }
    void press(View v, float radius, Runnable run) {
        v.setForeground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x33FFFFFF : 0x1F000000), null, round(-1, radius)));
        v.setClickable(true); v.setFocusable(true); v.setOnClickListener(x -> run.run());
    }

    /** One row of a list: picture, name, explanation or current value, something at the end. */
    LinearLayout line(View start, String title, String sub, View end, Runnable run) {
        LinearLayout l = row(); l.setMinimumHeight(dp(56)); l.setPadding(0, dp(6), 0, dp(6)); l.setClipToPadding(false);
        if (start != null) { l.addView(start); ((LinearLayout.LayoutParams) start.getLayoutParams()).setMarginEnd(dp(14)); }
        LinearLayout mid = column(); mid.addView(text(title, 16, text));
        if (!TextUtils.isEmpty(sub)) { TextView s = text(sub, 13, dim); s.setPadding(0, dp(2), 0, 0); mid.addView(s); }
        l.addView(mid, fill());
        if (end != null) { l.addView(end); ((LinearLayout.LayoutParams) end.getLayoutParams()).setMarginStart(dp(10)); }
        if (run != null) press(l, dp(12), run);
        return l;
    }
    LinearLayout link(int res, String title, String sub, Runnable run) {
        return line(icon(res, text, 22), title, sub, icon(R.drawable.ic_chevron_right, dim, 22), run);
    }
    TextView action(String s) { TextView v = bold(s, 15, accent); v.setLayoutParams(new LinearLayout.LayoutParams(-2, -2)); return v; }

    TextView main(String s, Runnable run) {
        TextView v = bold(s, 16, 0xFFFFFFFF); v.setGravity(Gravity.CENTER); v.setMinHeight(dp(52));
        v.setBackground(round(0xFF1F5FE0, dp(16))); press(v, dp(16), run); return v;
    }

    interface Pick { void on(String id); }

    /** Two or three equal choices side by side. */
    View segments(String[] ids, String[] names, String now, Pick cb) {
        LinearLayout l = row(); l.setBackground(round(field, dp(14))); l.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i]; boolean on = id.equals(now);
            TextView v = on ? bold(names[i], 14, accent) : text(names[i], 14, text);
            v.setGravity(Gravity.CENTER); v.setMinHeight(dp(48)); v.setPadding(dp(4), 0, dp(4), 0); v.setSelected(on);
            if (on) v.setBackground(round(card, dp(11)));
            press(v, dp(11), () -> cb.on(id)); l.addView(v, fill());
        }
        return l;
    }

    interface Slide { void on(int value); }
    View slider(String name, String unit, int max, int step, int now, Slide cb) { return slider(name, unit, 0, max, step, now, cb); }
    View slider(String name, String unit, int min, int max, int step, int now, Slide cb) {
        LinearLayout l = column(), head = row(); TextView v = bold(now + unit, 15, text);
        head.addView(text(name, 15, text), fill()); head.addView(v); head.setPadding(0, dp(6), 0, 0); l.addView(head);
        SeekBar s = new SeekBar(c); s.setMin(min / step); s.setMax(max / step); s.setProgress(Math.round(now / (float) step)); s.setContentDescription(name);
        s.setProgressTintList(ColorStateList.valueOf(accent)); s.setThumbTintList(ColorStateList.valueOf(accent));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean user) { if (user) { v.setText(p * step + unit); cb.on(p * step); } }
            public void onStartTrackingTouch(SeekBar b) { } public void onStopTrackingTouch(SeekBar b) { }
        });
        l.addView(s, new LinearLayout.LayoutParams(-1, dp(48))); return l;
    }

    /** Moves a slider made above from the program. */
    static void move(View slider, String unit, int step, int value) {
        LinearLayout l = (LinearLayout) slider; ((SeekBar) l.getChildAt(1)).setProgress(Math.round(value / (float) step)); ((TextView) ((LinearLayout) l.getChildAt(0)).getChildAt(1)).setText(value + unit);
    }

    /** Lets the content run under the system bars and keeps it clear of them. */
    void screen(Activity a, View root) {
        root.setBackgroundColor(back); a.setContentView(root); ((ViewGroup) root).setClipChildren(true); // scrolled content stays in its place
        Window w = a.getWindow(); w.setDecorFitsSystemWindows(false); w.setStatusBarColor(0); w.setNavigationBarColor(0);
        int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        WindowInsetsController i = w.getInsetsController(); if (i != null) i.setSystemBarsAppearance(dark ? 0 : light, light);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets b = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(b.left, b.top, b.right, 0); bottomInset = b.bottom;
            if (onInset != null) onInset.run(); return in;
        });
    }
    int bottomInset; Runnable onInset;

    /** Bottom sheet: grabber, title, close button. Closes by back, by a tap outside and by pulling it down. */
    Dialog sheet(String title, Runnable goBack, View body, boolean tall) {
        Dialog d = new Dialog(c, R.style.Bottom); LinearLayout l = column(), top = column(), head = row();
        GradientDrawable g = round(card, 0); float r = dp(28); g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0}); l.setBackground(g); l.setClipChildren(true);
        View grab = new View(c); grab.setBackground(round(dim, dp(2)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(32), dp(4)); p.gravity = Gravity.CENTER_HORIZONTAL; p.topMargin = dp(10);
        top.addView(grab, p);
        if (goBack != null) head.addView(button(R.drawable.ic_chevron_left, t("Назад", "Back"), () -> { d.dismiss(); goBack.run(); }));
        TextView h = bold(title, 18, text); h.setAccessibilityHeading(true); head.addView(h, fill());
        head.addView(button(R.drawable.ic_x, t("Закрыть", "Close"), d::dismiss));
        head.setPadding(goBack != null ? dp(4) : dp(16), dp(4), dp(4), dp(4)); top.addView(head); l.addView(top);
        float[] y = new float[1];
        top.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) y[0] = e.getRawY();
            else if (e.getAction() == MotionEvent.ACTION_MOVE) l.setTranslationY(Math.max(0, e.getRawY() - y[0]));
            else if (e.getRawY() - y[0] > dp(60)) d.dismiss(); else l.animate().translationY(0);
            return true;
        });
        if (tall) l.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        else { ScrollView s = new ScrollView(c); s.addView(body); l.addView(s, new LinearLayout.LayoutParams(-1, -2, 1)); }
        d.setContentView(l); Window w = d.getWindow(); w.setGravity(Gravity.BOTTOM); w.setDecorFitsSystemWindows(false);
        WindowManager.LayoutParams a = w.getAttributes(); a.setFitInsetsTypes(0); w.setAttributes(a); // reaches the very bottom, under the pill
        l.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(0, 0, 0, in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime()).bottom + dp(8)); return in; });
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        w.setLayout(-1, tall ? (int) (c.getResources().getDisplayMetrics().heightPixels * .88f) : -2);
        d.show(); return d;
    }

    /** One choice from a short list. */
    void radio(String title, String[] ids, String[] names, String now, Pick cb) {
        LinearLayout l = column(); l.setPadding(dp(16), 0, dp(16), dp(8)); Dialog[] d = new Dialog[1];
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i]; boolean on = id.equals(now); View mark = new View(c); GradientDrawable g = round(0, dp(11));
            g.setStroke(dp(on ? 7 : 2), on ? accent : dim); mark.setBackground(g); mark.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
            LinearLayout v = line(mark, names[i], null, null, () -> { d[0].dismiss(); cb.on(id); }); v.setSelected(on);
            l.addView(v);
        }
        d[0] = sheet(title, null, l, false);
    }
}
