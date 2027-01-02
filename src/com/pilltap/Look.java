package com.pilltap;

import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import java.util.*;

/** How the tile menu looks. Everything the design screen changes lives here. */
final class Look {
    static final class Style { final String ru, en; final int transparency, radius;
        Style(String ru, String en, int t, int r) { this.ru = ru; this.en = en; transparency = t; radius = r; } }
    static final class Tone { final int light, dark; final String ru, en;
        Tone(int l, int d, String ru, String en) { light = l; dark = d; this.ru = ru; this.en = en; } }

    static final Map<String, Style> STYLES = new LinkedHashMap<>();
    static final Map<String, Tone> TONES = new LinkedHashMap<>();
    static final Map<String, String[]> SHAPES = new LinkedHashMap<>();
    static {
        STYLES.put("hyper", new Style("Стекло Xiaomi", "Xiaomi glass", 85, 32));
        STYLES.put("liquid", new Style("Жидкое стекло", "Liquid glass", 80, 36));
        STYLES.put("frost", new Style("Матовое стекло", "Frosted glass", 100, 28));
        STYLES.put("solid", new Style("Свой стиль", "Custom", 0, 28));
        TONES.put("plain", new Tone(0xFF0B0D10, 0xFFFFFFFF, "как подписи", "same as labels"));
        TONES.put("blue", new Tone(0xFF1F5FE0, 0xFF8DB4FF, "синий", "blue"));
        TONES.put("green", new Tone(0xFF157A45, 0xFF7FD8A4, "зелёный", "green"));
        TONES.put("orange", new Tone(0xFFB8480A, 0xFFFFB285, "оранжевый", "orange"));
        TONES.put("violet", new Tone(0xFF6A3FC4, 0xFFC3A8FF, "фиолетовый", "violet"));
        TONES.put("pink", new Tone(0xFFB52667, 0xFFFFA3C8, "розовый", "pink"));
        TONES.put("gray", new Tone(0xFF3C4350, 0xFFD5DAE3, "графит", "graphite"));
        TONES.put("wall", new Tone(0, 0, "цвета обоев", "wallpaper colours"));
        SHAPES.put("circle", new String[]{"круг", "circle"});
        SHAPES.put("rounded", new String[]{"скруглённый квадрат", "rounded square"});
        SHAPES.put("square", new String[]{"квадрат", "square"});
        SHAPES.put("drop", new String[]{"капля", "drop"});
        SHAPES.put("none", new String[]{"без подложки", "no background"});
    }

    /** Ready panel colours for the solid style. */
    static final int[] SOLID_LIGHT = {0xFFFFFFFF, 0xFFE9EDF3, 0xFFFFF1D0, 0xFFFFDDD2, 0xFFFFD6E6, 0xFFDCE8FF, 0xFFD4F0DF};
    static final int[] SOLID_DARK = {0xFF000000, 0xFF1B1F26, 0xFF3B2A12, 0xFF4A1F14, 0xFF43182E, 0xFF12305F, 0xFF12382A};

    /** How apps are drawn: "mono" one colour like the other tiles, "soft" pale colours, "color" as they are. */
    static final String[][] APPS = {{"mono", "Одноцветные", "One colour"}, {"soft", "Приглушённые", "Muted"}, {"color", "Цветные", "Full colour"}};

    String apps; /** Apps drawn differently from the rest: package=mode. */ final Map<String, String> own = new TreeMap<>();
    String style, shape, icons, motion, toneLight, toneDark, theme;
    /** Only for the solid style, all in percent. */ int tintShare, blur, tileBlur, noise, opacity;
    int speed, transparency, radius, height, solidLight, solidDark;

    static Look of(Context c) { return of(Actions.prefs(c)); }
    static Look of(SharedPreferences p) {
        Look k = new Look();
        String style = p.getString("style", "hyper"); k.style = known(style.equals("android") ? "solid" : style, STYLES, "hyper"); // "Android" was the same as a colour of one's own
        k.shape = known(p.getString("shape", "circle"), SHAPES, "circle");
        k.toneLight = known(p.getString("toneLight", "plain"), TONES, "plain");
        k.toneDark = known(p.getString("toneDark", "plain"), TONES, "plain");
        k.theme = p.getString("theme", "auto"); k.motion = known(p.getString("motion", "slide"), Motion.KINDS, "slide"); k.speed = Math.max(50, clamp(p.getInt("speed", 100), 300));
        k.icons = p.getString("icons", "line"); if (!Icons.known(k.icons)) k.icons = "line";
        k.solidLight = p.getInt("solidLight", SOLID_LIGHT[5]) | 0xFF000000; k.solidDark = p.getInt("solidDark", SOLID_DARK[5]) | 0xFF000000;
        k.apps = p.getString("apps", "mono"); if (!Arrays.asList("mono", "soft", "color").contains(k.apps)) k.apps = "mono";
        for (String s : p.getString("own", "").split(";")) { int i = s.indexOf('='); if (i > 0) k.own.put(s.substring(0, i), s.substring(i + 1)); }
        k.tintShare = clamp(p.getInt("tintShare", 70), 100); k.blur = clamp(p.getInt("blur", 40), 100); k.tileBlur = clamp(p.getInt("tileBlur", 0), 100); k.noise = clamp(p.getInt("noise", 0), 100); k.opacity = Math.max(20, clamp(p.getInt("opacity", 100), 100));
        k.transparency = clamp(p.getInt("transparency", STYLES.get(k.style).transparency), 100);
        k.radius = clamp(p.getInt("radius", STYLES.get(k.style).radius), 44);
        k.height = clamp(p.getInt("height", 4), 60);
        return k;
    }
    private static String known(String v, Map<String, ?> all, String fallback) { return all.containsKey(v) ? v : fallback; }
    private static int clamp(int v, int max) { return Math.max(0, Math.min(max, v)); }

    void save(Context c) { save(Actions.prefs(c)); }
    /** Everything in one line, to compare two looks. */
    String sum() { return String.join(",", style, shape, icons, motion, toneLight, toneDark, theme, apps, own()) + "," + tintShare + "," + blur + "," + tileBlur + "," + noise + "," + opacity + "," + speed + "," + transparency + "," + radius + "," + height + "," + solidLight + "," + solidDark; }
    void save(SharedPreferences p) {
        p.edit().putString("apps", apps).putString("own", own()).putInt("tintShare", tintShare).putInt("blur", blur).putInt("tileBlur", tileBlur).putInt("noise", noise).putInt("opacity", opacity).putString("motion", motion).putInt("speed", speed).putString("style", style).putString("shape", shape).putString("icons", icons).putInt("solidLight", solidLight).putInt("solidDark", solidDark).putString("toneLight", toneLight)
                .putString("toneDark", toneDark).putString("theme", theme).putInt("transparency", transparency)
                .putInt("radius", radius).putInt("height", height).apply();
    }
    private String own() { StringBuilder s = new StringBuilder(); for (Map.Entry<String, String> e : own.entrySet()) s.append(e.getKey()).append('=').append(e.getValue()).append(';'); return s.toString(); }
    String app(String pkg) { return own.getOrDefault(pkg, apps); }
    /** The bent glass exists only since HyperOS 4. Before it these two styles are drawn as frosted glass; the choice of the user stays saved. */
    Look fit() { if (glass() && !Glass.supported()) style = "frost"; return this; }
    /** The colour hides whatever is behind it, so blur cannot be seen. */
    boolean covered() { return tintShare * opacity > 7500; }
    /** Materials whose edges catch light. */
    boolean lit() { return glass() || style.equals("frost"); }
    /** The corners of what lies inside follow the corners of the panel: as round as drawn while the panel keeps the radius of its style,
     *  and sharper in the same measure when the panel is made sharper. A square panel has square cards and slider tracks. */
    float inner(float dp) { return dp * Math.min(1f, radius / (float) STYLES.get(style).radius); }
    void setStyle(String id) { style = id; transparency = STYLES.get(id).transparency; radius = STYLES.get(id).radius; }
    void reset() { setStyle("hyper"); shape = "circle"; icons = "line"; motion = "slide"; speed = 100; solidLight = SOLID_LIGHT[5]; solidDark = SOLID_DARK[5]; toneLight = toneDark = "plain"; apps = "mono"; own.clear(); tintShare = 70; blur = 40; tileBlur = noise = 0; opacity = 100; theme = "auto"; height = 4; }

    String styleName(Context c) { Style s = STYLES.get(style); return Lang.t(c, s.ru, s.en); }
    String summary(Context c) {
        if (solid()) return styleName(c);
        return styleName(c) + Lang.t(c, ", прозрачность ", ", transparency ") + transparency + "%";
    }

    static boolean night(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
    boolean dark(Context c) { return theme.equals("auto") ? night(c) : theme.equals("dark"); }
    boolean solid() { return style.equals("solid"); }
    boolean glass() { return style.equals("hyper") || style.equals("liquid"); }

    static int tone(Context c, String id, boolean dark) {
        if (id.equals("wall")) return c.getColor(dark ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
        Tone t = TONES.get(id); return dark ? t.dark : t.light;
    }
    /** Any panel colour may be chosen, so the icon colour gives way to the label colour when it would be lost. */
    int accent(Context c, boolean dark) {
        String t = dark ? toneDark : toneLight; if (t.equals("plain")) return text(dark); int a = tone(c, t, dark);
        return solid() && contrast(a, tile(c, dark)) < 3 ? text(dark) : a;
    }

    /** Sliders and switched-on buttons lie on the panel itself, not on a tile. */
    int mark(Context c, boolean dark) { int a = accent(c, dark); return solid() && contrast(a, base(c, dark)) < 3 ? text(dark) : a; }

    /** A switch that is on, the filled part of a slider. In the dark HyperOS and Apple make them white with a coloured picture. */
    int on(Context c, boolean dark) { return dark && lit() ? 0xFFFFFFFF : mark(c, dark); }
    int ink(Context c, boolean dark) { return !(dark && lit()) ? over(mark(c, dark)) : toneDark.equals("plain") ? 0xFF14171C : tone(c, toneDark, false); }

    /** Black or white, whichever is seen better on this colour. */
    static int over(int fill) { return contrast(0xFFFFFFFF, fill) >= contrast(0xFF000000, fill) ? 0xFFFFFFFF : 0xFF000000; }

    int base(Context c, boolean dark) {
        if (solid()) return dark ? solidDark : solidLight;
        if (style.equals("hyper")) return dark ? 0xFF1A1D22 : 0xFFEEF0F4;
        return dark ? 0xFF12151A : 0xFFFFFFFF;
    }
    int tile(Context c, boolean dark) {
        switch (style) {
            case "solid": return alpha(mix(text(dark), base(c, dark), .10f), tintShare == 100 ? 1 : (.2f + .7f * tintShare / 100) * (tileBlur > 0 ? .5f : 1)); // thin colour lets the blur under the buttons show
            case "hyper": return dark ? 0x24FFFFFF : 0x66FFFFFF;
            case "liquid": return dark ? 0x38787880 : 0x8CFFFFFF;
            default: return dark ? 0x52000000 : 0x73FFFFFF; // off tiles of the frosted control centre are darker than what is around
        }
    }
    int text(boolean dark) {
        if (!solid()) return dark ? 0xFFFFFFFF : 0xFF0B0D10;
        int p = dark ? solidDark : solidLight; return contrast(0xFFFFFFFF, p) >= contrast(0xFF000000, p) ? 0xFFFFFFFF : 0xFF000000; // one of the two always gives 4.5:1
    }
    private static double luminance(int c) {
        double r = 0; int[] v = {Color.red(c), Color.green(c), Color.blue(c)}; double[] w = {.2126, .7152, .0722};
        for (int i = 0; i < 3; i++) { double x = v[i] / 255.0; r += w[i] * (x <= .03928 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4)); }
        return r;
    }
    static double contrast(int a, int b) { double x = luminance(a), y = luminance(b); return (Math.max(x, y) + .05) / (Math.min(x, y) + .05); }

    /** Share of the tint layer, 0..1. The floor keeps labels at 4.5:1 or better on any background. */
    float tint(boolean dark) { return solid() ? tintShare * opacity / 10000f : 1 - transparency / 100f * (dark ? .36f : .46f); }
    /** With the system glass the material itself evens out the background, so the tint may fade almost completely.
     *  Over a white app the dark material alone is too pale for white labels, hence the floor. */
    float glassTint(boolean dark) { return Math.max(dark ? .2f : 0, 1 - transparency / 100f); }

    static int mix(int a, int b, float part) {
        return Color.rgb(Math.round(Color.red(a) * part + Color.red(b) * (1 - part)),
                Math.round(Color.green(a) * part + Color.green(b) * (1 - part)),
                Math.round(Color.blue(a) * part + Color.blue(b) * (1 - part)));
    }
    static int alpha(int color, float a) { return (color & 0xFFFFFF) | Math.round(a * 255) << 24; }

    /** Corner radii of a tile of the given size, in the order GradientDrawable wants. */
    float[] corners(int size) { return corners(shape, size); }
    static float[] corners(String shape, int size) {
        float r = size * (shape.equals("rounded") ? .36f : shape.equals("square") ? .14f : .5f), s = shape.equals("drop") ? size * .14f : r;
        return new float[]{r, r, r, r, r, r, s, s};
    }
}
