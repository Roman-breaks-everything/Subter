package com.pilltap;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import com.miui.voiceassist.R;
import java.util.*;

/** Style, transparency, corners, tile shape, colours, position and theme of the menu, with a live sample on top. */
public class DesignActivity extends Activity {
    private Ui ui; private Look look; private SharedPreferences draft; private Draft.Bar bar; private Panel shown; private boolean dark; private FrameLayout sample; private LinearLayout list; private Mini mini;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); ui = new Ui(this); draft = Draft.of(this); look = Look.of(draft); dark = b == null ? look.dark(this) : b.getBoolean("dark");
        LinearLayout all = ui.column(); all.addView(top(this, ui, ui.t("Оформление меню", "Menu design")));
        sample = new FrameLayout(this); sample.setPadding(ui.dp(6), ui.dp(16), ui.dp(6), ui.dp(16)); sample.setClipToOutline(true);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(ui.dp(14), 0, ui.dp(14), 0); all.addView(sample, p);
        list = ui.column(); list.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), 0); ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); s.addView(list);
        all.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        bar = new Draft.Bar(this, ui, null); all.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        ui.screen(this, all); ui.onInset = () -> bar.inset(ui.bottomInset);
        draw();
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putBoolean("dark", dark); }

    static LinearLayout top(Activity a, Ui ui, String title) {
        LinearLayout l = ui.row(); l.setPadding(ui.dp(4), ui.dp(4), ui.dp(16), ui.dp(4)); l.addView(ui.button(R.drawable.ic_chevron_left, ui.t("Назад", "Back"), a::finish));
        TextView h = ui.bold(title, 19, ui.text); h.setAccessibilityHeading(true); l.addView(h, Ui.fill()); return l;
    }
    private void sample() {
        List<String> ids = Actions.menu(draft); if (ids.isEmpty()) ids = Arrays.asList("play", "home", "shade", "camera");
        sample.removeAllViews(); sample.setBackground(new Rings(dark, ui.dp(22)));
        sample.addView(shown = new Panel(this, Look.of(draft).fit(), dark, ids.subList(0, Math.min(Panel.columns(this), ids.size())), false, id -> { }, null, null), new FrameLayout.LayoutParams(-1, -2));
    }
    private void play() { Panel p = shown; p.post(() -> Motion.in(p, look, sample.getHeight() - p.getTop())); }
    private void change(Runnable r) { r.run(); look.save(draft); draw(); bar.refresh(); }
    private void slide(Runnable r) { r.run(); look.save(draft); sample(); bar.refresh(); if (mini != null) mini.set(look, ui); }

    private void draw() {
        sample(); list.removeAllViews();
        LinearLayout c = ui.card(list, ui.t("Стиль", "Style")); LinearLayout row = null; int n = 0;
        for (Map.Entry<String, Look.Style> e : Look.STYLES.entrySet()) {
            if (n++ % 2 == 0) { row = ui.row(); c.addView(row); }
            boolean on = e.getKey().equals(look.style); String name = ui.t(e.getValue().ru, e.getValue().en);
            TextView v = on ? ui.bold(name, 14, ui.accent) : ui.text(name, 14, ui.text); v.setGravity(Gravity.CENTER); v.setMinHeight(ui.dp(48)); v.setSelected(on);
            if (on) { Drawable d = getDrawable(R.drawable.ic_check).mutate(); d.setTint(ui.accent); d.setBounds(0, 0, ui.dp(16), ui.dp(16)); v.setCompoundDrawablesRelative(d, null, null, null); v.setPadding(ui.dp(10), 0, ui.dp(6), 0); }
            v.setBackground(chip(on)); ui.press(v, ui.dp(14), () -> { if (!on) change(() -> look.setStyle(e.getKey())); });
            LinearLayout.LayoutParams p = Ui.fill(); p.setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)); row.addView(v, p);
        }
        if (n % 2 == 1) row.addView(new Space(this), Ui.fill());
        if (look.glass() && !Glass.supported()) c.addView(ui.hint(ui.t("Стекло Xiaomi и жидкое стекло есть только в HyperOS 4. Здесь панель будет матовой.", "Xiaomi and liquid glass exist only in HyperOS 4. Here the panel will be frosted.")));
        if (!look.solid()) c.addView(ui.slider(ui.t("Прозрачность", "Transparency"), "%", 100, 5, look.transparency, v -> slide(() -> look.transparency = v)));
        else {
            View strength = ui.slider(ui.t("Плотность цвета", "Colour strength"), "%", 100, 5, look.tintShare, v -> slide(() -> look.tintShare = v)), whole = ui.slider(ui.t("Непрозрачность всей панели", "Opacity of the whole panel"), "%", 20, 100, 5, look.opacity, v -> slide(() -> look.opacity = v));
            // Under a solid colour blur cannot be seen: moving it thins the colour, so that something happens.
            Runnable open = () -> { if (look.covered()) { look.tintShare = 70; Ui.move(strength, "%", 5, 70); } };
            c.addView(strength);
            c.addView(ui.slider(ui.t("Размытие фона", "Background blur"), "%", 100, 5, look.blur, v -> slide(() -> { look.blur = v; open.run(); })));
            if (look.shape.equals("none")) c.addView(ui.hint(ui.t("Размытие под кнопками появится, если выбрать форму плиток: сейчас у кнопок нет подложки.", "Blur under buttons needs a tile shape: now the buttons have no background.")));
            else c.addView(ui.slider(ui.t("Размытие под кнопками", "Blur under buttons"), "%", 100, 5, look.tileBlur, v -> slide(() -> { look.tileBlur = v; open.run(); })));
            c.addView(ui.slider(ui.t("Зерно", "Grain"), "%", 100, 5, look.noise, v -> slide(() -> look.noise = v)));
            c.addView(whole);
            c.addView(ui.hint(ui.t("Чем прозрачнее панель, тем труднее читать подписи.", "The clearer the panel, the harder the labels are to read.")));
        }
        c.addView(ui.slider(ui.t("Скругление углов", "Corner radius"), "", 44, 2, look.radius, v -> slide(() -> look.radius = v)));

        String[] shape = Look.SHAPES.get(look.shape); c = ui.card(list, ui.t("Форма плиток: ", "Tile shape: ") + ui.t(shape[0], shape[1])); row = ui.row(); c.addView(row);
        for (Map.Entry<String, String[]> e : Look.SHAPES.entrySet()) {
            boolean on = e.getKey().equals(look.shape), none = e.getKey().equals("none"); ImageView v = new ImageView(this); int s = ui.dp(28);
            if (none) { v.setImageResource(R.drawable.ic_home); v.setImageTintList(android.content.res.ColorStateList.valueOf(on ? ui.accent : ui.dim)); }
            else { GradientDrawable g = Ui.round(on ? ui.accent : ui.dim, 0); g.setCornerRadii(Look.corners(e.getKey(), s)); g.setSize(s, s); v.setImageDrawable(g); }
            v.setScaleType(ImageView.ScaleType.CENTER); v.setBackground(chip(on)); v.setSelected(on); v.setContentDescription(ui.t(e.getValue()[0], e.getValue()[1]));
            ui.press(v, ui.dp(14), () -> change(() -> look.shape = e.getKey())); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ui.dp(56), 1); p.setMargins(ui.dp(3), 0, ui.dp(3), 0); row.addView(v, p);
        }

        c = ui.card(list, ui.t("Набор значков", "Icon set")); row = null; n = 0;
        for (String[] set : Icons.SETS) {
            if (n++ % 2 == 0) { row = ui.row(); c.addView(row); }
            boolean on = set[0].equals(look.icons); LinearLayout v = ui.column(), pics = ui.row(); v.setGravity(Gravity.CENTER); pics.setGravity(Gravity.CENTER); v.setPadding(0, ui.dp(10), 0, ui.dp(8));
            for (String id : new String[]{"home", "last", "camera", "silent"}) { ImageView i = ui.icon(Icons.of(set[0], id), on ? ui.accent : ui.text, 24); ((LinearLayout.LayoutParams) i.getLayoutParams()).setMargins(ui.dp(4), 0, ui.dp(4), 0); pics.addView(i); }
            v.addView(pics); String name = ui.t(set[1], set[2]); TextView t = on ? ui.bold(name, 13, ui.accent) : ui.text(name, 13, ui.text); t.setGravity(Gravity.CENTER); t.setPadding(0, ui.dp(6), 0, 0); v.addView(t);
            v.setBackground(chip(on)); v.setSelected(on); ui.press(v, ui.dp(14), () -> change(() -> look.icons = set[0]));
            LinearLayout.LayoutParams p = Ui.fill(); p.setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)); row.addView(v, p);
        }

        c = ui.card(list, ui.t("Значки приложений", "App icons")); String[] ways = new String[3], says = new String[3]; for (int i = 0; i < 3; i++) { ways[i] = Look.APPS[i][0]; says[i] = ui.t(Look.APPS[i][1], Look.APPS[i][2]); }
        c.addView(ui.segments(ways, says, look.apps, id -> change(() -> look.apps = id)));
        c.addView(ui.hint(ui.t("Для отдельного приложения вид меняется в окне его плитки.", "One app can be changed in the window of its tile.")));

        c = ui.card(list, ui.t("Цвет", "Colour"));
        c.addView(ui.segments(new String[]{"light", "dark"}, new String[]{ui.t("В светлой теме", "Light theme"), ui.t("В тёмной теме", "Dark theme")}, dark ? "dark" : "light", id -> { dark = id.equals("dark"); draw(); }));
        if (look.solid()) {
            int now = look.base(this, dark); int[] ready = dark ? Look.SOLID_DARK : Look.SOLID_LIGHT; boolean own = true; GridLayout g = swatches(c, ui.t("Панель", "Panel"));
            for (int color : ready) { own &= color != now; swatch(g, Ui.round(color, ui.dp(18)), color == now, color, String.format("#%06X", color & 0xFFFFFF), () -> panel(color)); }
            swatch(g, own ? Ui.round(now, ui.dp(18)) : wheel(), own, now, ui.t("Свой цвет", "Custom colour"), () -> ColorSheet.show(this, ui, now, this::panel));
        }
        String tone = dark ? look.toneDark : look.toneLight; GridLayout g = swatches(c, ui.t("Значки", "Icons"));
        for (Map.Entry<String, Look.Tone> e : Look.TONES.entrySet()) {
            int color = e.getKey().equals("plain") ? look.text(dark) : Look.tone(this, e.getKey(), dark);
            swatch(g, e.getKey().equals("wall") ? wheel() : Ui.round(color, ui.dp(18)), e.getKey().equals(tone), color, ui.t(e.getValue().ru, e.getValue().en),
                    () -> change(() -> { if (dark) look.toneDark = e.getKey(); else look.toneLight = e.getKey(); }));
        }
        if (look.solid() && !tone.equals("plain") && look.accent(this, dark) != Look.tone(this, tone, dark))
            c.addView(ui.hint(ui.t("На этой панели такой цвет не виден, поэтому значки того же цвета, что подписи.", "This colour gets lost on the panel, so icons use the label colour.")));

        c = ui.card(list, ui.t("Положение", "Position")); row = ui.row(); c.addView(row); mini = new Mini(this); mini.set(look, ui); row.addView(mini, new LinearLayout.LayoutParams(ui.dp(66), ui.dp(136)));
        LinearLayout.LayoutParams p = Ui.fill(); p.setMarginStart(ui.dp(18)); row.addView(ui.slider(ui.t("Высота от низа", "Height from bottom"), "%", 60, 1, look.height, v -> slide(() -> look.height = v)), p);

        c = ui.card(list, ui.t("Появление", "Appearance")); row = null; n = 0;
        for (Map.Entry<String, String[]> e : Motion.KINDS.entrySet()) {
            if (n++ % 2 == 0) { row = ui.row(); c.addView(row); }
            boolean on = e.getKey().equals(look.motion); String name = ui.t(e.getValue()[0], e.getValue()[1]);
            TextView v = on ? ui.bold(name, 14, ui.accent) : ui.text(name, 14, ui.text); v.setGravity(Gravity.CENTER); v.setMinHeight(ui.dp(48)); v.setSelected(on); v.setPadding(ui.dp(6), 0, ui.dp(6), 0);
            v.setBackground(chip(on)); ui.press(v, ui.dp(14), () -> { change(() -> look.motion = e.getKey()); play(); });
            LinearLayout.LayoutParams o = Ui.fill(); o.setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3)); row.addView(v, o);
        }
        if (n % 2 == 1) row.addView(new Space(this), Ui.fill());
        if (!look.motion.equals("none")) c.addView(ui.slider(ui.t("Скорость", "Speed"), "%", 50, 300, 10, look.speed, v -> { slide(() -> look.speed = v); play(); }));

        c = ui.card(list, null); String[] ids = {"auto", "light", "dark"}, names = {ui.t("Как в системе", "System default"), ui.t("Светлая", "Light"), ui.t("Тёмная", "Dark")};
        c.addView(ui.link(R.drawable.ic_moon, ui.t("Тема меню", "Menu theme"), names[Math.max(0, Arrays.asList(ids).indexOf(look.theme))],
                () -> ui.radio(ui.t("Тема меню", "Menu theme"), ids, names, look.theme, id -> change(() -> { look.theme = id; dark = look.dark(this); }))));
        c.addView(ui.line(ui.icon(R.drawable.ic_refresh, ui.text, 22), ui.t("Сбросить оформление", "Reset design"), null, null, this::reset));
    }
    private void panel(int color) { change(() -> { if (dark) look.solidDark = color; else look.solidLight = color; }); }
    private GridLayout swatches(LinearLayout c, String name) {
        TextView t = ui.text(name, 15, ui.text); t.setPadding(0, ui.dp(14), 0, ui.dp(4)); c.addView(t); GridLayout g = new GridLayout(this); g.setColumnCount(4); c.addView(g); return g;
    }
    private void swatch(GridLayout g, Drawable fill, boolean on, int color, String name, Runnable run) {
        FrameLayout f = new FrameLayout(this); ImageView v = new ImageView(this); GradientDrawable ring = Ui.round(0, ui.dp(22)); if (on) ring.setStroke(ui.dp(3), ui.text);
        if (fill instanceof GradientDrawable) ((GradientDrawable) fill).setStroke(ui.dp(1), Look.alpha(ui.dim, .45f)); // white on white stays visible
        v.setBackground(new LayerDrawable(new Drawable[]{ring, new InsetDrawable(fill, ui.dp(5))})); v.setScaleType(ImageView.ScaleType.CENTER);
        if (on) { v.setImageResource(R.drawable.ic_check); v.setImageTintList(android.content.res.ColorStateList.valueOf(Look.contrast(color, 0xFFFFFFFF) > 3 ? 0xFFFFFFFF : 0xFF111111)); }
        f.addView(v, new FrameLayout.LayoutParams(ui.dp(44), ui.dp(44), Gravity.CENTER)); f.setMinimumHeight(ui.dp(52)); f.setSelected(on); f.setContentDescription(name); ui.press(f, ui.dp(26), run); Panel.add(g, f);
    }
    private void reset() {
        LinearLayout l = ui.column(); l.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(8)); android.app.Dialog[] d = new android.app.Dialog[1];
        TextView v = ui.text(ui.t("Стиль, значки, цвета, форма и высота станут как в начале. Плитки останутся.", "Style, icons, colours, shape and height go back to the start. Tiles stay."), 15, ui.text); v.setPadding(0, 0, 0, ui.dp(16)); l.addView(v);
        l.addView(ui.main(ui.t("Сбросить", "Reset"), () -> { d[0].dismiss(); change(() -> { look.reset(); dark = look.dark(this); }); }));
        d[0] = ui.sheet(ui.t("Сбросить оформление?", "Reset design?"), null, l, false);
    }
    private Drawable chip(boolean on) { GradientDrawable g = Ui.round(ui.field, ui.dp(14)); if (on) g.setStroke(ui.dp(2), ui.accent); return g; }
    private Drawable wheel() {
        GradientDrawable g = Ui.round(0, ui.dp(18)); g.setGradientType(GradientDrawable.SWEEP_GRADIENT); g.setColors(new int[]{0xFFFF8F5A, 0xFFFFD05C, 0xFF3B86F7, 0xFFF8D5E2, 0xFFFF8F5A}); return g;
    }

    /** Coloured rings: bending and blur show best on lines. */
    static final class Rings extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final boolean dark; private final float r;
        Rings(boolean dark, float r) { this.dark = dark; this.r = r; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); int s = c.save(); Path clip = new Path(); clip.addRoundRect(new RectF(b), r, r, Path.Direction.CW); c.clipPath(clip); c.drawColor(dark ? 0xFF101B36 : 0xFFCDE5FC);
            int[] k = dark ? new int[]{0xFF1C4A96, 0xFF403389, 0xFF7B2857, 0xFF96322F, 0xFFA54E1D, 0xFFA97A1C} : new int[]{0xFF3F8DFA, 0xFF7A63E8, 0xFFD9549B, 0xFFF8665F, 0xFFFF9A56, 0xFFFFD36B};
            for (int i = 0; i < k.length; i++) { p.setColor(k[i]); c.drawCircle(b.right, b.bottom, b.width() * (.75f - i * .115f), p); }
            c.restoreToCount(s);
        }
        @Override public void getOutline(Outline o) { o.setRoundRect(getBounds(), r); }
        @Override public void setAlpha(int a) { } @Override public void setColorFilter(ColorFilter f) { } @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
    /** Small phone that shows how high the panel stands. */
    static final class Mini extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private Look k; private Ui ui; Mini(Context c) { super(c); }
        void set(Look k, Ui ui) { this.k = k; this.ui = ui; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = ui.dp(1); p.setStyle(Paint.Style.FILL); p.setColor(ui.field); c.drawRoundRect(d, d, w - d, h - d, 13 * d, 13 * d, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor(ui.dim); c.drawRoundRect(1.5f * d, 1.5f * d, w - 1.5f * d, h - 1.5f * d, 13 * d, 13 * d, p); p.setStyle(Paint.Style.FILL);
            c.drawRoundRect(w * .3f, h - 7 * d, w * .7f, h - 5 * d, d, d, p); float y = Math.max(36 * d, h - 11 * d - h * k.height / 100f), q = k.radius * d * .22f;
            p.setColor(ui.accent); c.drawRoundRect(7 * d, y - 28 * d, w - 7 * d, y, q, q, p);
        }
    }
}
