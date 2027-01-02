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
import java.util.Map;

/** The menu itself: material, tint, light edge and tiles on top. Used on screen and in the settings preview. */
final class Panel extends FrameLayout {
    /** A finger pulls the panel down. */
    interface Pull { void moved(float dy); void released(boolean away); }

    final GridLayout grid; final View pane, tint, grain; int maxHeight = Integer.MAX_VALUE; Pull pull; private ScrollView scroll;
    private final Look look; private final boolean dark, behindWindow; private final Ui ui; private final Ui.Pick tap, hold; private final boolean live; private LinearLayout all; Blocks held;
    boolean glass;

    Panel(Context c, Look look, boolean dark, List<String> ids, boolean behindWindow, Ui.Pick tap, Ui.Pick hold, Blocks blocks) { this(c, look, dark, ids, null, behindWindow, tap, hold, blocks); }
    Panel(Context c, Look look, boolean dark, List<String> ids, Map<String, Integer> sizes, boolean behindWindow, Ui.Pick tap, Ui.Pick hold, Blocks blocks) {
        super(c);
        this.look = look; this.dark = dark; this.behindWindow = behindWindow; this.tap = tap; this.hold = hold; live = blocks != null; held = blocks;
        ui = new Ui(c); float r = ui.dp(look.glass() ? Math.max(2, look.radius) : look.radius); // glass with square corners loses its lens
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
        fill(ids, sizes); if (blocks != null && live) blocks.tiles = grid;
        ScrollView s = new ScrollView(c); s.setVerticalScrollBarEnabled(false); s.addView(grid); scroll = s;
        all = ui.column(); all.setPadding(0, ui.dp(12), 0, ui.dp(12)); addView(all, new LayoutParams(-1, -2)); if (look.solid()) all.setAlpha(look.opacity / 100f); // the blur behind stays whole
        if (blocks == null) all.addView(s, new LinearLayout.LayoutParams(-1, -2, 1));
        else for (String k : blocks.order) switch (k) {
            case "TILES": all.addView(s, new LinearLayout.LayoutParams(-1, -2, 1)); break; // many tiles scroll, the sliders stay
            case "MUSIC": all.addView(blocks.top); break;
            case "VOLUME": all.addView(blocks.sound); break;
            case "STATUS": all.addView(blocks.status); break;
            case "TEMPUS": all.addView(blocks.limits); break;
            default: all.addView(blocks.shine);
        }
    }
    /** Puts the tiles in: also after a tile has changed its size. */
    void fill(List<String> ids, Map<String, Integer> sizes) {
        grid.removeAllViews();
        // Tiles of different sizes need cells of one exact width: shared weights divide the row unevenly.
        boolean mixed = false; if (sizes != null) for (String id : ids) mixed |= sizes.getOrDefault(id, 1) != 1;
        int side = ui.dp(mixed ? 9 : 5); grid.setPadding(side, 0, side, 0); // cards end where the sliders do: 9 and their own margin of 3
        int cell = mixed ? (width(getContext()) - 2 * side) / grid.getColumnCount() : 0;
        for (String id : ids) {
            int size = sizes == null ? 1 : sizes.getOrDefault(id, 1);
            LinearLayout v = tile(ui, look, dark, id, size); if (v == null) continue;
            if (live) state(ui, look, dark, id, v); // the live menu, not the preview
            if (live && size != 1) { // a card lies on the material of the theme, not on a grey of its own
                v.setBackground(null); FrameLayout w = new FrameLayout(getContext()); w.addView(new Plate(getContext(), look, dark).round(ui.dp(look.inner(18))), new LayoutParams(-1, -1)); w.addView(v, new LayoutParams(-1, -1)); add(grid, w, size, cell);
            } else add(grid, v, size, cell);
            if (!id.equals("monitor")) ui.press(v, ui.dp(size == 1 ? 16 : look.inner(18)), () -> tap.on(id)); // it only shows
            if (hold != null) { v.setOnLongClickListener(x -> { hold.on(id); return true; }); holdLabel(v); }
        }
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

    /** A card stands 8 from the round buttons and from another card, and as far from the end of the panel as from its sides: blocks come and go, so it is counted before each measure. */
    private void space() {
        if (held == null) return; java.util.List<View> shown = new java.util.ArrayList<>();
        for (int i = 0; i < all.getChildCount(); i++) { View v = all.getChildAt(i); if (seen(v)) shown.add(v); }
        for (int i = 0; i < shown.size(); i++) { View v = shown.get(i); if (v != held.status && v != held.limits) continue;
            int top = ui.dp(gap(i == 0 ? null : shown.get(i - 1))), bottom = ui.dp(gap(i + 1 == shown.size() ? null : shown.get(i + 1)));
            if (v.getPaddingTop() != top || v.getPaddingBottom() != bottom) v.setPadding(v.getPaddingLeft(), top, v.getPaddingRight(), bottom); }
    }
    private static boolean seen(View v) {
        if (v.getVisibility() != VISIBLE) return false; if (!(v instanceof LinearLayout)) return true;
        ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) if (g.getChildAt(i).getVisibility() == VISIBLE) return true; return false;
    }
    /** What a card leaves on its own side of a neighbour: the track of the volume is 4 inside its row, the buttons of the brightness fill theirs. */
    int gap(View next) { return next == null ? 0 : next == held.shine ? 8 : next == held.sound || next == held.status || next == held.limits ? 4 : 3; }
    /** The tiles decide the size; the material and the tint only fill it. */
    @Override protected void onMeasure(int w, int h) {
        space(); View tiles = all; if (MeasureSpec.getMode(h) == MeasureSpec.UNSPECIFIED || MeasureSpec.getSize(h) > maxHeight) h = maxHeight == Integer.MAX_VALUE ? h : MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST); measureChild(tiles, w, h);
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
    /** The width of the panel on this screen. */
    static int width(Context c) { android.util.DisplayMetrics m = c.getResources().getDisplayMetrics(); return Math.min(m.widthPixels - Math.round(20 * m.density), Math.round(420 * m.density)); }
    static void add(GridLayout g, View v) { add(g, v, 1, 0); }
    /** A wide tile takes two columns, a large one two columns and two rows. With a cell width every tile is exactly as wide as its cells. */
    static void add(GridLayout g, View v, int size, int cell) {
        if (cell == 0) {
            GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, GridLayout.TOP), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            p.width = 0; p.bottomMargin = 0; g.addView(v, p); return;
        }
        int span = size == 1 ? 1 : Math.min(2, g.getColumnCount()), d = size == 1 ? 0 : Math.round(3 * g.getResources().getDisplayMetrics().density);
        GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED, size == 4 ? 2 : 1, size == 1 ? GridLayout.TOP : GridLayout.FILL), GridLayout.spec(GridLayout.UNDEFINED, span));
        p.width = cell * span - 2 * d; p.setMargins(d, d, d, d); g.addView(v, p);
    }

    static LinearLayout tile(Ui ui, Look look, boolean dark, String id) { return tile(ui, look, dark, id, 1); }
    /** Null when the app is no longer installed. A wide or large tile is a card with the name beside or under the picture and a line for the state. */
    static LinearLayout tile(Ui ui, Look look, boolean dark, String id, int size) {
        if (size != 1 && Actions.shows(id)) { // the list itself is put in by Blocks while the menu is open; here is the plate and, for the settings, the name
            if (id.equals("tempus") && !Limits.installed(ui.c)) return null;
            LinearLayout l = ui.column(); l.setTag(id); l.setTag(R.id.size, size); l.setBackground(Ui.round(Look.alpha(look.text(dark), .08f), ui.dp(look.inner(18)))); // seen in the settings; in the menu a plate of the material of the theme takes its place l.setGravity(Gravity.CENTER_VERTICAL);
            l.setPadding(ui.dp(12), ui.dp(9), ui.dp(12), ui.dp(9)); l.setMinimumHeight(ui.dp(size == 4 ? 130 : 62)); String name = Actions.title(ui.c, id);
            TextView t = ui.strong(name, 12, look.text(dark)); t.setMaxLines(2); l.addView(t); l.setContentDescription(name); return l;
        }
        if (size != 1) {
            boolean big = size == 4; View pic = picture(ui, look, dark, id, null, look.accent(ui.c, dark), big ? 56 : 44); if (pic == null) return null;
            String name = Actions.title(ui.c, id);
            LinearLayout l = big ? ui.column() : ui.row(); l.setTag(id); l.setTag(R.id.size, size); l.setBackground(Ui.round(Look.alpha(look.text(dark), .08f), ui.dp(look.inner(18)))); // seen in the settings; in the menu a plate of the material of the theme takes its place
            l.setPadding(ui.dp(big ? 12 : 10), ui.dp(big ? 12 : 9), ui.dp(8), ui.dp(big ? 12 : 9)); l.setMinimumHeight(ui.dp(big ? 130 : 62)); l.addView(pic); // two wide tiles and the gap between them
            LinearLayout texts = ui.column(); texts.setPadding(big ? 0 : ui.dp(9), 0, 0, 0); if (big) texts.setGravity(Gravity.BOTTOM);
            TextView t = ui.strong(name, 12, look.text(dark)); t.setMaxLines(2); texts.addView(t); // one text size in the whole panel
            TextView sub = ui.text("", 12, Look.alpha(look.text(dark), .72f)); sub.setMaxLines(1); sub.setVisibility(View.GONE); texts.addView(sub);
            l.addView(texts, big ? new LinearLayout.LayoutParams(-1, 0, 1) : new LinearLayout.LayoutParams(0, -2, 1));
            l.setContentDescription(Actions.missing(ui.c, id) ? name + ui.t(", нужно разрешение", ", permission needed") : name);
            return l;
        }
        View pic = picture(ui, look, dark, id, null, look.accent(ui.c, dark), 50); if (pic == null) return null;
        String name = Actions.title(ui.c, id);
        LinearLayout l = ui.column(); l.setGravity(Gravity.CENTER_HORIZONTAL); l.setPadding(ui.dp(1), ui.dp(7), ui.dp(1), ui.dp(7)); l.setTag(id); l.setTag(R.id.size, 1);
        l.addView(pic); TextView t = ui.text(name, 12, look.text(dark)); t.setGravity(Gravity.CENTER); t.setMaxLines(3);
        t.setPadding(0, ui.dp(5), 0, 0); l.addView(t, new LinearLayout.LayoutParams(-1, -2));
        l.setContentDescription(Actions.missing(ui.c, id) ? name + ui.t(", нужно разрешение", ", permission needed") : name);
        return l;
    }

    /** A switch that is on is filled, like the buttons beside the sliders; the ringer also names its state. */
    private static void state(Ui ui, Look look, boolean dark, String id, LinearLayout tile) {
        Boolean on = Actions.state(ui.c, id); if (on == null) return;
        TextView sub = tile.getChildAt(1) instanceof ViewGroup ? (TextView) ((ViewGroup) tile.getChildAt(1)).getChildAt(1) : null; // a card has a line of its own for the state
        String said = id.equals("silent") ? Actions.ringer(ui.c) : on ? ui.t("Включено", "On") : ui.t("Выключено", "Off");
        if (sub != null) { sub.setText(said); sub.setVisibility(View.VISIBLE); } else if (id.equals("silent")) ((TextView) tile.getChildAt(1)).setText(said);
        tile.setStateDescription(said);
        tile.setSelected(on); if (!on) return;
        FrameLayout pic = (FrameLayout) tile.getChildAt(0); ((Plate) pic.getChildAt(0)).on(true); ((ImageView) pic.getChildAt(1)).setImageTintList(ColorStateList.valueOf(look.ink(ui.c, dark)));
    }

    /** The round (or other) picture of an action or app, with "!" when Android permission is missing. */
    static FrameLayout picture(Ui ui, Look look, boolean dark, String id, Integer fill, int color, int sizeDp) {
        int size = ui.dp(sizeDp); FrameLayout f = new FrameLayout(ui.c); f.setLayoutParams(new LinearLayout.LayoutParams(size, size)); boolean none = look.shape.equals("none");
        Plate plate = new Plate(ui.c, look, dark); if (fill != null && !none) plate.fill(fill); f.addView(plate, new LayoutParams(-1, -1));
        ImageView v = new ImageView(ui.c); f.addView(v, new LayoutParams(-1, -1)); int p = ui.dp(sizeDp * (none ? .18f : .25f));
        if (id.startsWith("app:") || id.equals("tempus")) {
            String pkg = id.equals("tempus") ? Limits.APP : id.substring(4), mode = look.app(pkg); Drawable d;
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
