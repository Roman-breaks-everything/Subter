package com.pilltap;

import android.content.Context;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.util.*;
import java.util.*;

/**
 * One-colour picture of any app, so that apps look like the other tiles. The developer's own monochrome layer comes first;
 * most apps have none, then the drawing is separated from its background by colour. Photos and patterns give null: a letter is shown.
 */
final class Glyph {
    static final int SIZE = 192;
    private static final LruCache<String, Object> cache = new LruCache<>(80);
    private static final Object NONE = new Object();

    /** White with transparency, cropped to the drawing; null when nothing readable came out. */
    static Bitmap of(Context c, String pkg) {
        Object had = cache.get(pkg); if (had != null) return had == NONE ? null : (Bitmap) had;
        Bitmap b = null; try { b = make(icon(c, pkg)); } catch (Exception e) { Log.i("PillTap", "no glyph for " + pkg + ": " + e); }
        cache.put(pkg, b == null ? NONE : b); return b;
    }
    static void forget() { cache.evictAll(); }

    /** From the app itself: the phone's theme may have replaced what the package manager returns. */
    static Drawable icon(Context c, String pkg) throws PackageManager.NameNotFoundException {
        PackageManager m = c.getPackageManager(); ApplicationInfo a = m.getApplicationInfo(pkg, 0);
        try { if (a.icon != 0) { Drawable d = m.getResourcesForApplication(a).getDrawableForDensity(a.icon, DisplayMetrics.DENSITY_XXXHIGH, null); if (d != null) return d; } } catch (Exception e) { /* the usual way then */ }
        return m.getApplicationIcon(a);
    }

    static Bitmap make(Drawable d) {
        if (d instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d; Drawable mono = a.getMonochrome();
            if (mono != null) { int[] p = pixels(null, mono); byte[] m = new byte[p.length]; for (int i = 0; i < p.length; i++) m[i] = (byte) (p[i] >>> 24); Bitmap b = finish(m, .01f, .97f); if (b != null) return b; }
            return separate(pixels(a.getBackground(), a.getForeground()));
        }
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, SIZE, SIZE); d.draw(new Canvas(b)); int[] p = new int[SIZE * SIZE]; b.getPixels(p, 0, SIZE, 0, 0, SIZE, SIZE); return separate(p);
    }
    /** Layers of an adaptive icon are half as large again as what is seen of them. */
    private static int[] pixels(Drawable back, Drawable front) {
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); int o = SIZE / 4;
        for (Drawable d : new Drawable[]{back, front}) if (d != null) { d.setBounds(-o, -o, SIZE + o, SIZE + o); d.draw(c); }
        int[] p = new int[SIZE * SIZE]; b.getPixels(p, 0, SIZE, 0, 0, SIZE, SIZE); return p;
    }

    private static Bitmap separate(int[] p) {
        int n = SIZE, solid = 0; int[] left = new int[n], right = new int[n]; Arrays.fill(left, n); Arrays.fill(right, -1);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (p[y * n + x] >>> 24 > 127) { solid++; left[y] = Math.min(left[y], x); right[y] = Math.max(right[y], x); }
        if (solid == 0) return null;
        int top = 0, end = n - 1; while (left[top] == n) top++; while (left[end] == n) end--; int span = 0; for (int y = top; y <= end; y++) if (right[y] >= 0) span += right[y] - left[y] + 1;
        boolean plate = solid > span * .97f && solid > n * n * .45f; // a filled plate, not a free-standing drawing
        if (!plate) { byte[] m = new byte[n * n]; for (int i = 0; i < m.length; i++) m[i] = (byte) (p[i] >>> 24); Bitmap b = finish(m, .01f, .8f); if (b != null) return b; }
        // The colour of the background is taken along the rim of the plate.
        List<Integer> rim = new ArrayList<>(); int in = n / 16;
        for (int y = top + in; y <= end - in; y += 2) if (right[y] - left[y] > 4 * in) { rim.add(p[y * n + left[y] + in]); rim.add(p[y * n + right[y] - in]); }
        for (int x = n / 4; x < n * 3 / 4; x += 2) { rim.add(p[(top + in) * n + x]); rim.add(p[(end - in) * n + x]); }
        int r = middle(rim, 16), g = middle(rim, 8), b = middle(rim, 0); float[] off = new float[rim.size()]; for (int i = 0; i < off.length; i++) off[i] = away(rim.get(i), r, g, b); Arrays.sort(off);
        float noise = off[off.length * 8 / 10]; if (noise > .45f) return null; // a photo or a pattern up to the edge
        float[] d = new float[n * n]; float max = 0; for (int i = 0; i < d.length; i++) if (p[i] >>> 24 > 127) { d[i] = away(p[i], r, g, b); max = Math.max(max, d[i]); }
        float lo = noise + .07f, hi = Math.max(lo + .05f, lo + (max - lo) * .45f); if (max < lo + .08f) return null;
        byte[] m = new byte[n * n]; for (int i = 0; i < d.length; i++) { float t = Math.max(0, Math.min(1, (d[i] - lo) / (hi - lo))); m[i] = (byte) Math.round(255 * t * t * (3 - 2 * t)); }
        return finish(m, .015f, .72f);
    }
    private static int middle(List<Integer> all, int shift) { int[] v = new int[all.size()]; for (int i = 0; i < v.length; i++) v[i] = all.get(i) >> shift & 255; Arrays.sort(v); return v[v.length / 2]; }
    /** 0 for the same colour, 1 for black against white. */
    private static float away(int c, int r, int g, int b) {
        float x = (c >> 16 & 255) - r, y = (c >> 8 & 255) - g, z = (c & 255) - b; return (float) Math.sqrt((2 * x * x + 4 * y * y + 3 * z * z) / 9) / 255;
    }

    /** Crops to the drawing; refuses specks and full plates. */
    private static Bitmap finish(byte[] m, float least, float most) {
        int n = SIZE, l = n, t = n, r = -1, b = -1; float sum = 0;
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) { int a = m[y * n + x] & 255; sum += a / 255f; if (a > 60) { l = Math.min(l, x); r = Math.max(r, x); t = Math.min(t, y); b = Math.max(b, y); } }
        sum /= n * n; if (sum < least || sum > most || r < l) return null;
        int side = Math.max(r - l, b - t) + 1, x0 = (l + r + 1 - side) / 2, y0 = (t + b + 1 - side) / 2; int[] out = new int[side * side];
        for (int y = 0; y < side; y++) for (int x = 0; x < side; x++) { int sx = x0 + x, sy = y0 + y; if (sx >= 0 && sy >= 0 && sx < n && sy < n) out[y * side + x] = (m[sy * n + sx] & 255) << 24 | 0xFFFFFF; }
        return Bitmap.createBitmap(out, side, side, Bitmap.Config.ARGB_8888);
    }

    /** The first letter of the name, for apps whose icon cannot be reduced to one colour. */
    static Bitmap letter(String name) {
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(-1); p.setTypeface(Typeface.create("sans-serif-medium", 0)); p.setTextSize(SIZE * 1.1f); p.setTextAlign(Paint.Align.CENTER);
        String s = name.trim(); s = s.isEmpty() ? "?" : s.substring(0, s.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT); Rect r = new Rect(); p.getTextBounds(s, 0, s.length(), r); new Canvas(b).drawText(s, SIZE / 2f, SIZE / 2f - r.exactCenterY(), p); return b;
    }
}
