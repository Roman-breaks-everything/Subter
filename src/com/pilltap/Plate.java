package com.pilltap;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;

/** What lies under an icon. It belongs to the same material as the panel: real glass where the phone gives it, otherwise its look. */
final class Plate extends View {
    private final Look look; private final boolean dark; private Integer fill; private boolean on, attached; private float radius = -1;
    Plate(Context c, Look look, boolean dark) { super(c); this.look = look; this.dark = dark; }
    /** A fixed colour for lists in the settings. */
    Plate fill(int color) { fill = color; draw(); return this; }
    Plate round(float r) { radius = r; draw(); return this; }

    void on(boolean value) { on = value; draw(); if (attached) material(); }
    /** A plate takes the size it is given and never asks for one: under a card it must not stretch the card to all the room there is. */
    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getMode(w) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(w) : 0, MeasureSpec.getMode(h) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(h) : 0);
    }
    @Override protected void onSizeChanged(int w, int h, int a, int b) { super.onSizeChanged(w, h, a, b); draw(); }
    /** After the panel has its own material. */
    void material() {
        attached = true; if (fill != null || !on && bare()) return;
        if (Glass.plate(this, look, dark, on)) { if (look.solid()) draw(); else setBackground(null); } else draw();
    }
    /** "No background" is about round buttons; the track of a slider stays. */
    private boolean bare() { return radius < 0 && look.shape.equals("none"); }
    private float[] corners(int size) { if (radius >= 0) { float[] r = new float[8]; java.util.Arrays.fill(r, radius); return r; } return look.corners(size); }
    private void draw() {
        int size = getWidth(); if (size == 0) return; float[] r = corners(size);
        setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) {
            Path p = new Path(); p.addRoundRect(0, 0, v.getWidth(), v.getHeight(), r, Path.Direction.CW); o.setPath(p); } });
        setClipToOutline(true);
        if (!on && fill == null && bare()) { setBackground(null); return; }
        GradientDrawable g = Ui.round(fill != null ? fill : on ? look.on(getContext(), dark) : look.tile(getContext(), dark), 0); g.setCornerRadii(r);
        if (fill == null && !on && !dark && look.style.equals("frost")) g.setStroke(1, 0x1F000000); // on a white app a white button would be lost
        setBackground(fill == null && !on && look.lit() ? new LayerDrawable(new Drawable[]{g, new Rim(r, getResources().getDisplayMetrics().density, dark, look.style.equals("frost") ? .3f : 1)}) : g);
    }

    /** Light falls from the top left, the far side answers; between them the edge almost disappears. */
    static final class Rim extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final float[] r; private final float w, force; private final boolean dark;
        Rim(float[] r, float w, boolean dark, float force) { this.r = r; this.w = w; this.dark = dark; this.force = force; paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(w); }
        @Override protected void onBoundsChange(Rect b) {
            int hi = Look.alpha(-1, (dark ? .5f : .95f) * force), mid = Look.alpha(-1, (dark ? .05f : .2f) * force), back = Look.alpha(-1, (dark ? .28f : .6f) * force);
            paint.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, new int[]{hi, mid, mid, back}, new float[]{.08f, .42f, .62f, .95f}, Shader.TileMode.CLAMP));
        }
        @Override public void draw(Canvas c) {
            float h = w / 2; Rect b = getBounds(); float[] q = new float[8]; for (int i = 0; i < 8; i++) q[i] = Math.max(0, r[i] - h);
            Path p = new Path(); p.addRoundRect(b.left + h, b.top + h, b.right - h, b.bottom - h, q, Path.Direction.CW); c.drawPath(p, paint);
        }
        @Override public void setAlpha(int a) { } @Override public void setColorFilter(ColorFilter f) { } @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Fine grain, one tile repeated; strength is the opacity of the whole layer. */
    static Drawable noise(Context c, float strength) {
        int n = 128; int[] p = new int[n * n]; java.util.Random r = new java.util.Random(11);
        for (int i = 0; i < p.length; i++) { double v = r.nextGaussian(); int a = (int) Math.min(255, Math.abs(v) * 110); p[i] = a << 24 | (v > 0 ? 0xFFFFFF : 0); }
        BitmapDrawable d = new BitmapDrawable(c.getResources(), Bitmap.createBitmap(p, n, n, Bitmap.Config.ARGB_8888)); d.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT); d.setAlpha(Math.round(255 * strength)); return d;
    }
}
