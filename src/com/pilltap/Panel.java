package com.pilltap;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import com.miui.voiceassist.R;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;

/** The menu itself: material, tint, light edge and tiles on top. Used on screen and in the settings preview. */
final class Panel extends FrameLayout {
    /** A finger pulls the panel down. */
    interface Pull { void moved(float dy); void released(boolean away); }

    final GridLayout grid; final View pane, tint, grain; int maxHeight = Integer.MAX_VALUE; Pull pull; private ScrollView scroll;
    private final Look look; private final boolean dark, behindWindow; 
    boolean glass;

    Panel(Context c, Look look, boolean dark, List<String> ids, boolean behindWindow, Ui.Pick tap, Ui.Pick hold, Blocks blocks) {
        super(c);
        this.look = look; this.dark = dark; this.behindWindow = behindWindow;
        Ui ui = new Ui(c); float r = ui.dp(look.glass() ? Math.max(2, look.radius) : look.radius); // glass with square corners loses its lens
        ViewOutlineProvider shape = new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
        };
        setBackground(Ui.round(0, r)); setOutlineProvider(shape); setClipToOutline(true);
        pane = new View(c); pane.setOutlineProvider(shape); addView(pane, new LayoutParams(-1, -1));
        tint = new View(c); addView(tint, new LayoutParams(-1, -1)); tint(look.tint(dark));
        grain = new View(c); addView(grain, new LayoutParams(-1, -1)); if (look.solid() && look.noise > 0) grain.setBackground(Plate.noise(c, look.noise / 100f * .3f));
        if (look.lit()) { float[] all = new float[8]; java.util.Arrays.fill(all, r); Drawable rim = new Plate.Rim(all, ui.dp(1), dark, look.style.equals("frost") ? .6f : .9f);
            if (dark) setForeground(rim); else { GradientDrawable line = Ui.round(0, r); line.setStroke(Math.max(1, ui.dp(.6f)), 0x1A000000); setForeground(new LayerDrawable(new Drawable[]{rim, line})); } } // on a white app the edge would be lost
        grid = new GridLayout(c); grid.setColumnCount(columns(c)); grid.setPadding(ui.dp(5), 0, ui.dp(5), 0);
        for (String id : ids) {
            LinearLayout v = tile(ui, look, dark, id); if (v == null) continue;
            if (blocks != null) state(ui, look, dark, id, v); // the live menu, not the preview
            ui.press(v, ui.dp(16), () -> tap.on(id)); add(grid, v);
            if (hold != null) { v.setOnLongClickListener(x -> { hold.on(id); return true; }); holdLabel(v); }
        }
        ScrollView s = new ScrollView(c); s.setVerticalScrollBarEnabled(false); s.addView(grid); scroll = s;
        LinearLayout all = ui.column(); all.setPadding(0, ui.dp(12), 0, ui.dp(12)); addView(all, new LayoutParams(-1, -2)); if (look.solid()) all.setAlpha(look.opacity / 100f); // the blur behind stays whole
        if (blocks != null) all.addView(blocks.top);
        all.addView(s, new LinearLayout.LayoutParams(-1, -2, 1)); // many tiles scroll, the sliders stay
        if (blocks != null) all.addView(blocks.bottom);
    }
    /** The screen reader says what holding does. */
    static void holdLabel(View v) {
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View h, AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(h, i);
                i.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, Lang.t(h.getContext(), "Открыть настройки", "Open settings")));
            }
        });
    }

    private float x0, y0; private boolean pulling; private VelocityTracker speed;
    /** Buttons and sliders keep their touches; a clear move down from the top of the list belongs to the panel. */
    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return pull != null && follow(e); }
    @Override public boolean onTouchEvent(MotionEvent e) { if (pull == null) return super.onTouchEvent(e); follow(e); return true; }
    private boolean follow(MotionEvent e) {
        if (speed == null) speed = VelocityTracker.obtain(); MotionEvent raw = MotionEvent.obtain(e); raw.setLocation(e.getRawX(), e.getRawY()); speed.addMovement(raw); raw.recycle();
        float dx = e.getRawX() - x0, dy = e.getRawY() - y0;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: x0 = e.getRawX(); y0 = e.getRawY(); pulling = false; break;
            case MotionEvent.ACTION_MOVE:
                if (!pulling && dy > ViewConfiguration.get(getContext()).getScaledTouchSlop() && dy > 1.3f * Math.abs(dx) && !scroll.canScrollVertically(-1)) { pulling = true; y0 = e.getRawY(); dy = 0; if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true); }
                if (pulling) pull.moved(Math.max(0, dy)); break;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                if (pulling) { speed.computeCurrentVelocity(1000); float d = getResources().getDisplayMetrics().density; pull.released(e.getActionMasked() == MotionEvent.ACTION_UP && (dy > getHeight() * .3f || speed.getYVelocity() > 700 * d && dy > 12 * d)); }
                speed.recycle(); speed = null; boolean was = pulling; pulling = false; return was;
        }
        return pulling;
    }

    /** The tiles decide the size; the material and the tint only fill it. */
    @Override protected void onMeasure(int w, int h) {
        View tiles = getChildAt(3); if (MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED || MeasureSpec.getSize(h) > maxHeight) h = maxHeight == Integer.MAX_VALUE ? h : MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST); measureChild(tiles, w, h);
        super.onMeasure(MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(w), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(tiles.getMeasuredHeight(), MeasureSpec.EXACTLY));
    }

    private void tint(float share) { tint.setBackgroundColor(Look.alpha(look.base(getContext(), dark), share)); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (look.solid() && look.blur == 0 && look.tileBlur == 0) return;
        glass = Glass.apply(this, pane, look, dark, behindWindow);
        if (!glass && behindWindow && Glass.window(this, look, getResources().getDisplayMetrics().density * look.radius)) { if (!look.solid()) tint(look.tint(dark)); return; } // the blur of Android itself
        if (glass) { if (!look.solid()) tint(look.glassTint(dark)); plates(this); }
        else if (look.solid()) return;
        else if (behindWindow) tint(Math.max(.92f, look.tint(dark))); // nothing blurs the app behind, so labels need a denser colour
    }

    private static void plates(ViewGroup g) { for (int i = 0; i < g.getChildCount(); i++) { View v = g.getChildAt(i); if (v instanceof Plate) ((Plate) v).material(); else if (v instanceof ViewGroup) plates((ViewGroup) v); } }

    /** Large system text needs wider tiles. */
    static int columns(Context c) { return c.getResources().getConfiguration().fontScale > 1.3f ? 3 : 4; }
    static void add(GridLayout g, View v) {
        GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, GridLayout.TOP), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        p.width = 0; p.bottomMargin = 0; g.addView(v, p);
    }

    /** Null when the app is no longer installed. */
    static LinearLayout tile(Ui ui, Look look, boolean dark, String id) {
        View pic = picture(ui, look, dark, id, null, look.accent(ui.c, dark), 50); if (pic == null) return null;
        String name = Actions.title(ui.c, id);
        LinearLayout l = ui.column(); l.setGravity(Gravity.CENTER_HORIZONTAL); l.setPadding(ui.dp(1), ui.dp(7), ui.dp(1), ui.dp(7)); l.setTag(id);
        l.addView(pic); TextView t = ui.text(name, 12, look.text(dark)); t.setGravity(Gravity.CENTER); t.setMaxLines(3);
        t.setPadding(0, ui.dp(5), 0, 0); l.addView(t, new LinearLayout.LayoutParams(-1, -2));
        l.setContentDescription(Actions.missing(ui.c, id) ? name + ui.t(", нужно разрешение", ", permission needed") : name);
        return l;
    }

    /** A switch that is on is filled, like the buttons beside the sliders; the ringer also names its state. */
    private static void state(Ui ui, Look look, boolean dark, String id, LinearLayout tile) {
        Boolean on = Actions.state(ui.c, id); if (on == null) return;
        if (id.equals("silent")) { ((TextView) tile.getChildAt(1)).setText(Actions.ringer(ui.c)); tile.setStateDescription(Actions.ringer(ui.c)); }
        else tile.setStateDescription(on ? ui.t("Включено", "On") : ui.t("Выключено", "Off"));
        tile.setSelected(on); if (!on) return;
        FrameLayout pic = (FrameLayout) tile.getChildAt(0); ((Plate) pic.getChildAt(0)).on(true); ((ImageView) pic.getChildAt(1)).setImageTintList(ColorStateList.valueOf(look.ink(ui.c, dark)));
    }

    /** The round (or other) picture of an action or app, with "!" when Android permission is missing. */
    static FrameLayout picture(Ui ui, Look look, boolean dark, String id, Integer fill, int color, int sizeDp) {
        int size = ui.dp(sizeDp); FrameLayout f = new FrameLayout(ui.c); f.setLayoutParams(new LinearLayout.LayoutParams(size, size)); boolean none = look.shape.equals("none");
        Plate plate = new Plate(ui.c, look, dark); if (fill != null && !none) plate.fill(fill); f.addView(plate, new LayoutParams(-1, -1));
        ImageView v = new ImageView(ui.c); f.addView(v, new LayoutParams(-1, -1)); int p = ui.dp(sizeDp * (none ? .18f : .25f));
        if (id.startsWith("app:")) {
            String pkg = id.substring(4), mode = look.app(pkg); Drawable d;
            try { d = Glyph.icon(ui.c, pkg); } catch (Exception e) { return null; }
            if (mode.equals("mono") || mode.equals("letter")) {
                Bitmap b = mode.equals("mono") ? Glyph.of(ui.c, pkg) : null; v.setImageBitmap(b != null ? b : Glyph.letter(Actions.title(ui.c, id))); v.setImageTintList(ColorStateList.valueOf(color)); v.setPadding(p, p, p, p);
            } else {
                v.setImageDrawable(d); if (mode.equals("soft")) { ColorMatrix m = new ColorMatrix(); m.setSaturation(.3f); v.setColorFilter(new ColorMatrixColorFilter(m)); }
                if (!none) { v.setOutlineProvider(clip(look)); v.setClipToOutline(true); }
            }
        } else { v.setImageResource(Icons.of(look.icons, id)); v.setImageTintList(ColorStateList.valueOf(color)); v.setPadding(p, p, p, p); }
        if (Actions.missing(ui.c, id)) {
            ImageView m = new ImageView(ui.c); m.setImageResource(R.drawable.ic_exclamation_mark);
            m.setImageTintList(ColorStateList.valueOf(look.text(dark))); m.setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
            GradientDrawable g = Ui.round(look.solid() ? look.base(ui.c, dark) : dark ? 0xFF2B313B : 0xFFFFFFFF, ui.dp(10)); g.setStroke(ui.dp(1), Look.alpha(look.text(dark), .3f)); m.setBackground(g);
            f.addView(m, new LayoutParams(ui.dp(20), ui.dp(20), Gravity.BOTTOM | Gravity.END));
            m.setTranslationX(ui.dp(4)); m.setTranslationY(ui.dp(3)); f.setClipChildren(false);
        }
        return f;
    }
    private static ViewOutlineProvider clip(Look look) {
        return new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                Path p = new Path(); p.addRoundRect(0, 0, v.getWidth(), v.getHeight(), look.corners(v.getWidth()), Path.Direction.CW); o.setPath(p);
            }
        };
    }
}
