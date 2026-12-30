package com.pilltap;

import android.app.*;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.text.*;
import android.view.*;
import android.widget.*;

/** Any colour: three sliders and the hex code. */
final class ColorSheet {
    interface Done { void on(int color); }
    private final float[] hsv = new float[3]; private final Ui ui; private final SeekBar[] bars = new SeekBar[3]; private View sample; private EditText hex; private boolean typing;

    static void show(Activity a, Ui ui, int now, Done done) { new ColorSheet(a, ui, now, done); }
    private ColorSheet(Activity a, Ui ui, int now, Done done) {
        this.ui = ui; Color.colorToHSV(now, hsv); LinearLayout l = ui.column(); l.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(8)); Dialog[] d = new Dialog[1];
        LinearLayout top = ui.row(); l.addView(top); sample = new View(a); top.addView(sample, new LinearLayout.LayoutParams(0, ui.dp(52), 1));
        hex = new EditText(a); hex.setSingleLine(); hex.setTextSize(16); hex.setTextColor(ui.text); hex.setGravity(Gravity.CENTER); hex.setMinHeight(ui.dp(52)); hex.setBackground(Ui.round(ui.field, ui.dp(16)));
        hex.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)}); hex.setContentDescription(ui.t("Код цвета", "Colour code"));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ui.dp(120), ui.dp(52)); p.setMarginStart(ui.dp(12)); top.addView(hex, p);
        String[] names = {ui.t("Оттенок", "Hue"), ui.t("Насыщенность", "Saturation"), ui.t("Яркость", "Brightness")};
        for (int i = 0; i < 3; i++) {
            int n = i; TextView t = ui.text(names[i], 15, ui.text); t.setPadding(0, ui.dp(12), 0, 0); l.addView(t); SeekBar s = bars[i] = new SeekBar(a); s.setContentDescription(names[i]); s.setMax(n == 0 ? 359 : 100); s.setSplitTrack(false);
            s.setMinHeight(ui.dp(16)); s.setMaxHeight(ui.dp(16)); GradientDrawable thumb = Ui.round(0xFFFFFFFF, ui.dp(14)); thumb.setSize(ui.dp(28), ui.dp(28)); thumb.setStroke(ui.dp(2), 0xFF5F6672); s.setThumb(thumb);
            s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar b, int v, boolean user) { if (user) { hsv[n] = n == 0 ? v : v / 100f; draw(true); } }
                public void onStartTrackingTouch(SeekBar b) { } public void onStopTrackingTouch(SeekBar b) { }
            });
            l.addView(s, new LinearLayout.LayoutParams(-1, ui.dp(48)));
        }
        hex.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) { } public void onTextChanged(CharSequence s, int x, int y, int z) { }
            public void afterTextChanged(Editable e) { if (typing) return; Integer c = parse(e.toString()); if (c != null) { Color.colorToHSV(c, hsv); draw(false); } }
        });
        TextView ok = ui.main(ui.t("Готово", "Done"), () -> { d[0].dismiss(); done.on(Color.HSVToColor(hsv)); }); p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = ui.dp(12); l.addView(ok, p);
        draw(true); d[0] = ui.sheet(ui.t("Цвет панели", "Panel colour"), null, l, false);
    }
    static Integer parse(String s) { s = s.trim().replace("#", ""); return s.matches("[0-9a-fA-F]{6}") ? (Integer) (int) (0xFF000000L | Long.parseLong(s, 16)) : null; }

    private void draw(boolean code) {
        int c = Color.HSVToColor(hsv); GradientDrawable g = Ui.round(c, ui.dp(16)); g.setStroke(ui.dp(1), Look.alpha(ui.dim, .45f)); sample.setBackground(g);
        int[] hue = new int[13]; for (int i = 0; i < 13; i++) hue[i] = Color.HSVToColor(new float[]{i * 30 % 360, 1, 1});
        track(0, hue); track(1, Color.HSVToColor(new float[]{hsv[0], 0, hsv[2]}), Color.HSVToColor(new float[]{hsv[0], 1, hsv[2]})); track(2, 0xFF000000, Color.HSVToColor(new float[]{hsv[0], hsv[1], 1}));
        bars[0].setProgress(Math.round(hsv[0]) % 360); bars[1].setProgress(Math.round(hsv[1] * 100)); bars[2].setProgress(Math.round(hsv[2] * 100));
        if (code) { typing = true; hex.setText(String.format("#%06X", c & 0xFFFFFF)); typing = false; }
    }
    private void track(int i, int... colors) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors); g.setCornerRadius(ui.dp(8)); g.setStroke(ui.dp(1), Look.alpha(ui.dim, .45f));
        android.graphics.Rect b = bars[i].getProgressDrawable() == null ? null : bars[i].getProgressDrawable().copyBounds(); bars[i].setProgressDrawable(g); if (b != null) g.setBounds(b);
    }
}
