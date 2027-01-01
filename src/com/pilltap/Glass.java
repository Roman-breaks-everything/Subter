package com.pilltap;

import android.util.*;
import android.view.View;
import java.lang.reflect.*;
import java.util.*;

/**
 * The glass that HyperOS 4 draws for its own panels. The methods are hidden and only packages on Xiaomi's list
 * may blur what is behind their window; this package name is on it. Every failure means "use the plain blur".
 */
final class Glass {
    /** Lists the methods of a framework class from inside the framework, where the hidden ones are visible. */
    private static final Property<Class, Method[]> METHODS = methods();
    private static Property<Class, Method[]> methods() {
        try { return Property.of(Class.class, Method[].class, "DeclaredMethods"); } catch (RuntimeException e) { return null; }
    }
    private static final Map<String, Method> found = new HashMap<>();

    private static Object call(Class<?> owner, Object on, String name, Class<?>[] types, Object... args) throws Exception {
        String key = owner.getName() + "." + name;
        Method m = found.get(key);
        if (m == null) {
            if (METHODS == null) throw new NoSuchMethodException(key);
            for (Method x : METHODS.get(owner)) if (x.getName().equals(name) && Arrays.equals(x.getParameterTypes(), types)) m = x;
            if (m == null) throw new NoSuchMethodException(key);
            m.setAccessible(true); found.put(key, m);
        }
        return m.invoke(on, args);
    }
    private static void set(View v, String name, int value) throws Exception { call(View.class, v, name, new Class<?>[]{int.class}, value); }
    private static void set(View v, String name, int a, int b) throws Exception { call(View.class, v, name, new Class<?>[]{int.class, int.class}, a, b); }

    /** The bent glass, since HyperOS 4. */
    static boolean supported() { return blurs() && yes("getSupportedBionicMaterial"); }
    /** The blur of HyperOS, since HyperOS 3. HyperOS 1 and 2 have a part of these methods, but not setMiBlurWinType, without which the picture is wrong. */
    static boolean blurs() { return yes("getSupportedMiBlur") && has("setMiBlurWinType"); }
    /** Looking for a method that is not there is slow, so its absence is remembered. The answers are not: a setting of the phone may change them. */
    private static final Set<String> missing = new HashSet<>(), present = new HashSet<>();
    private static boolean yes(String question) {
        if (missing.contains(question)) return false;
        try { return Boolean.TRUE.equals(call(Class.forName("android.view.ViewRootImpl"), null, question, new Class<?>[0])); }
        catch (NoSuchMethodException e) { missing.add(question); return false; } catch (Throwable e) { return false; }
    }
    private static boolean has(String viewMethod) {
        if (present.contains(viewMethod)) return true; if (missing.contains(viewMethod) || METHODS == null) return false;
        for (Method m : METHODS.get(View.class)) if (m.getName().equals(viewMethod)) { present.add(viewMethod); return true; }
        missing.add(viewMethod); return false;
    }
    /** For the report. */
    static String last = "none"; static String about() { return supported() ? "HyperOS glass" : blurs() ? "HyperOS blur" : "no HyperOS blur"; }
    static String property(String name) {
        try { return (String) call(Class.forName("android.os.SystemProperties"), null, "get", new Class<?>[]{String.class}, name); } catch (Throwable e) { return "?"; }
    }

    /** Blur that Android itself puts behind a view, for phones without the methods of HyperOS. It has no layers of colour, those come from the tint. */
    static boolean window(View v, Look k, float corner) {
        try {
            if (!v.getContext().getSystemService(android.view.WindowManager.class).isCrossWindowBlurEnabled()) { last = "plain colour, window blur is off"; return false; }
            Object root = call(View.class, v, "getViewRootImpl", new Class<?>[0]);
            android.graphics.drawable.Drawable d = (android.graphics.drawable.Drawable) call(root.getClass(), root, "createBackgroundBlurDrawable", new Class<?>[0]);
            call(d.getClass(), d, "setBlurRadius", new Class<?>[]{int.class}, k.solid() ? Math.max(1, Math.round(k.blur * 1.5f)) : 80);
            call(d.getClass(), d, "setCornerRadius", new Class<?>[]{float.class}, corner); v.setBackground(d); last = "Android window blur"; return true;
        } catch (Throwable e) { Log.w("PillTap", "window blur refused", e); last = "plain colour, window blur refused: " + e; return false; }
    }

    /**
     * The panel. Call once both views are attached to a window.
     * @param back takes the picture behind it; behindWindow says whether that is other windows or this one
     * @param pane child of back that is drawn as glass; frosted and solid panels leave it empty
     */
    static boolean apply(View back, View pane, Look k, boolean dark, boolean behindWindow) {
        if (k.glass() ? !supported() : !blurs()) return false;
        try {
            if (behindWindow && !Boolean.TRUE.equals(call(View.class, back, "setPassWindowBlurEnabled", new Class<?>[]{boolean.class}, true))) {
                last = "HyperOS blur refused"; return false;
            }
            // Without this the picture is taken at a wrong scale and does not reach the right edge of the panel.
            if (behindWindow) call(View.class, back, "setMiBlurWinType", new Class<?>[]{int.class}, 1);
            set(back, "setMiBackgroundBlurMode", 1); if (behindWindow) last = "HyperOS " + k.style;
            if (!k.glass()) {
                set(back, "setMiBackgroundBlurRadius", k.solid() ? Math.max(k.tileBlur > 0 ? 10 : 1, Math.round(k.blur * 1.5f)) : 70); set(back, "setMiViewBlurMode", 1); // tiles take their picture from the panel, so it cannot be quite sharp: they would turn black
                if (!k.solid()) for (int[] c : dark ? FROST_DARK : FROST_LIGHT) call(View.class, back, "addMiBackgroundBlendColor", new Class<?>[]{int.class, int.class}, c[0], c[1]);
                return true;
            }
            // The wide blur colours the glass, the small one is what is seen through it: the smaller, the clearer.
            boolean liquid = k.style.equals("liquid"); int small = liquid ? 14 : 36;
            set(back, "setMiBackgroundBlurRadius", 120); set(back, "setMiViewBlurMode", 0);
            glass(pane, bend(liquid ? liquid(dark, k.transparency / 100f) : soft(dark, k.transparency / 100f), k.radius * back.getResources().getDisplayMetrics().density));
            set(back, "setMiGlassBlurRadius", small, 500); // on the pane it is ignored
            return true;
        } catch (Throwable e) { Log.w("PillTap", "system glass refused", e); return false; }
    }
    /** The bent edge is never wider than the corner: otherwise a sharp rectangle shows inside the rounded panel. */
    static float[] bend(float[] g, float corner) { float w = Math.max(20, Math.min(g[19], corner)), part = w / g[19]; g[19] = w; g[21] *= part; g[22] *= part; return g; }
    private static void glass(View v, float[] params) throws Exception {
        set(v, "setMiBackgroundBlurMode", 0); set(v, "setMiViewBlurMode", 1); set(v, "setMiViewMaterialType", 1); set(v, "setMiBackgroundBlurEnhanceFlag", 0x2000, 0x2000);
        v.setClipToOutline(false); call(View.class, v, "setMiGlass", new Class<?>[]{float[].class}, (Object) params);
    }

    /** One tile. Xiaomi glass gives every tile its own small glass, as the HyperOS control centre does; Apple forbids glass on glass, so liquid tiles are flat. */
    static boolean plate(View v, Look k, boolean dark, boolean on) {
        if (!blurs()) return false;
        try {
            if (k.style.equals("hyper")) { if (on) { set(v, "setMiViewBlurMode", 0); return false; } glass(v, small(dark, k.transparency / 100f)); return true; }
            if (k.solid() && k.tileBlur > 0) { set(v, "setMiBackgroundBlurMode", 1); set(v, "setMiBackgroundBlurRadius", Math.round(k.tileBlur * 1.5f)); set(v, "setMiViewBlurMode", 1); return true; }
        } catch (Throwable e) { Log.w("PillTap", "tile glass refused", e); }
        return false;
    }

    /** Layers of the HyperOS frosted bars: colour and blend mode (120 darker, 21 soft light, 20 hard light, 28 luminosity, 15 overlay).
     *  Denser layers or a blur of 120 turn the panel into a plain sheet: spots of colour have to stay. */
    private static final int[][] FROST_LIGHT = {{0x05000000, 120}, {0x99FFFFFF, 21}, {0x66FFFFFF, 20}}, FROST_DARK = {{0x2E000000, 120}, {0x66565656, 28}, {0x993F3F3F, 15}};

    /** The glass of HyperOS notification cards; cover is the share of its own colour. */
    private static float[] soft(boolean dark, float clear) {
        float c = dark ? .08f : 1, cover = (dark ? .1f : .3f) + .7f * (1 - clear);
        return new float[]{.67f, .16f, .09f, 0, .24f, 1.4f, dark ? -.08f : .32f, dark ? .3f : 0, .6f, 1, // tone, saturation, brightness, pull of bright places
                .03f, c, c, c, cover, dark ? 0 : .2f, .3f, 1, 1,                                        // own colour
                72, 3.8f, 80, 800, 1.2f, 1, -.4f, .6f, -.8f, 1.4f, .7f, .8f, 1.15f,                     // edge and light
                4, 2, 0, 0, 0, 0, 0, 0, 0, 0};                                                         // bending, colour of the surroundings
    }
    /** Wide bent edge, strong light, almost no colour of its own. With a thickness of 120 and more straight sides and corners bend
     *  differently, and a second outline shows inside the panel. */
    private static float[] liquid(boolean dark, float clear) {
        float c = dark ? .05f : 1, cover = (dark ? .04f : .2f) + .75f * (1 - clear);
        return new float[]{.5f, 1, 0, .4f, .15f, 1.6f, dark ? -.06f : .3f, dark ? .35f : 0, .6f, 1,
                0, c, c, c, cover, 0, .3f, 1, 1,
                90, 2.4f, 80, 500, 1.4f, 1, -.4f, .6f, -.8f, 2.4f, 1.4f, .9f, 1.15f, // the last one is the scale of the picture inside: at any other value it does not reach the sides
                4, 1.2f, 0, 0, 0, 0, 0, 0, 0, 0};
    }
    /** Preset Common_Small_Thin / Regular of the firmware. */
    private static float[] small(boolean dark, float clear) {
        float c = dark ? .12f : 1;
        return new float[]{.5f, 1, 0, .3f, .2f, dark ? 1.4f : 2, dark ? -.12f : .24f, dark ? .5f : .2f, .4f, .8f,
                0, c, c, c, (dark ? .35f : .55f) * clear + (dark ? .8f : .95f) * (1 - clear), 0, .4f, 1.2f, 1,
                40, 3, 60, 300, 1, .8f, -.4f, .6f, -.8f, dark ? 1.8f : 1.4f, .8f, 1.2f, 1.15f,
                1.5f, 1, 0, 0, 0, 0, 0, 0, 0, 0};
    }
}
