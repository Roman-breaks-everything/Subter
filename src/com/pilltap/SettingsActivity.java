package com.pilltap;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import com.miui.voiceassist.R;
import android.window.*;
import java.util.*;

/** Three pages: what the double tap does, the tiles of the menu, settings. */
public class SettingsActivity extends Activity {
    private Ui ui; private Pager pager; private final TextView[] tabs = new TextView[3]; private final LinearLayout[] pages = new LinearLayout[3];
    private FrameLayout root; private View snack, welcome; private LinearLayout content; private String language; private Draft.Bar save; private SharedPreferences draft; private OnBackInvokedCallback guard; private final Handler main = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); ui = new Ui(this); draft = Draft.of(this); language = Lang.t(this, "ru", "en"); root = new FrameLayout(this); LinearLayout all = content = ui.column(); all.setClipChildren(true); root.addView(all);
        TextView h = ui.bold("Subter", 27, ui.text); h.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), 0); h.setAccessibilityHeading(true); all.addView(h);
        LinearLayout bar = ui.row(); bar.setPadding(ui.dp(12), ui.dp(4), ui.dp(12), 0); all.addView(bar);
        String[] names = {ui.t("Действие", "Action"), ui.t("Меню", "Menu"), ui.t("Настройки", "Settings")};
        pager = new Pager(this, this::mark);
        for (int i = 0; i < 3; i++) {
            int n = i; TextView v = tabs[i] = ui.text(names[i], 17, ui.dim); v.setGravity(Gravity.CENTER); v.setMinHeight(ui.dp(48)); v.setMinWidth(ui.dp(48));
            v.setPadding(ui.dp(9), 0, ui.dp(9), 0); ui.press(v, ui.dp(12), () -> pager.go(n, true)); bar.addView(v);
            pages[i] = ui.column(); ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); s.setClipToPadding(false); s.addView(pages[i]); pager.add(s);
        }
        all.addView(pager, new LinearLayout.LayoutParams(-1, 0, 1)); save = new Draft.Bar(this, ui, () -> { draw(); guard(); }); all.addView(save, new LinearLayout.LayoutParams(-1, -2)); ui.screen(this, root);
        ui.onInset = () -> { for (LinearLayout p : pages) p.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14) + (p == pages[1] ? 0 : ui.bottomInset)); save.inset(ui.bottomInset); };
        ui.onInset.run(); pager.go(b == null ? 0 : b.getInt("page"), false);
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("page", pager.page()); }
    /** Permissions are granted on other screens, so everything is read again on return. */
    @Override protected void onResume() { super.onResume(); Strip.sync(this); draw(); }

    private void mark(int page) {
        if (save != null) save.setVisibility(page == 1 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < 3; i++) {
            boolean on = i == page; tabs[i].setTextColor(on ? ui.text : ui.dim); tabs[i].setSelected(on);
            tabs[i].setTypeface(android.graphics.Typeface.create(on ? "sans-serif-medium" : "sans-serif", 0));
            tabs[i].setBackground(on ? new Underline(ui) : null);
        }
    }
    private static final class Underline extends android.graphics.drawable.LayerDrawable {
        Underline(Ui ui) { super(new android.graphics.drawable.Drawable[]{Ui.round(ui.accent, ui.dp(2))});
            setLayerGravity(0, Gravity.BOTTOM | Gravity.FILL_HORIZONTAL); setLayerHeight(0, ui.dp(3)); setLayerInset(0, ui.dp(9), 0, ui.dp(9), 0); }
    }

    private void draw() { for (LinearLayout p : pages) p.removeAllViews(); drawAction(pages[0]); drawTiles(pages[1]); drawSettings(pages[2]); save.refresh(); guard(); welcome(); }

    /** The first screen of a new install: what the double tap is for. It stays until something is chosen. */
    private void welcome() {
        if (welcome != null) { root.removeView(welcome); welcome = null; }
        boolean ask = !Actions.chosen(this) || getIntent().getBooleanExtra("welcome", false); content.setImportantForAccessibility(ask ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (!ask) return;
        LinearLayout l = ui.column(); l.setBackgroundColor(ui.back); l.setClickable(true); l.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(14) + ui.bottomInset);
        TextView h = ui.bold("Subter", 27, ui.text); h.setPadding(ui.dp(6), 0, ui.dp(6), ui.dp(18)); l.addView(h);
        TextView q = ui.bold(ui.t("Что открывать двойным тапом?", "What should the double tap open?"), 22, ui.text); q.setPadding(ui.dp(6), 0, ui.dp(6), ui.dp(6)); q.setAccessibilityHeading(true); l.addView(q);
        TextView later = ui.hint(ui.t("Потом это можно поменять на вкладке «Действие».", "You can change this later on the Action tab.")); later.setPadding(ui.dp(6), 0, ui.dp(6), ui.dp(16)); l.addView(later);
        ui.card(l, null).addView(ui.link(R.drawable.ic_apps, ui.t("Одно приложение или действие", "One app or action"),
                ui.t("Открывается сразу: помощник, камера, шторка уведомлений", "Opens at once: an assistant, the camera, the notification shade"),
                () -> Picker.show(this, false, ids -> { setDouble(ids.get(0)); ask(ids.get(0)); })));
        ui.card(l, null).addView(ui.link(R.drawable.ic_layout_grid, ui.t("Панель с плитками", "A panel with tiles"),
                ui.t("Выезжает снизу: приложения, переключатели, громкость и яркость", "Slides up from the bottom: apps, toggles, volume and brightness"),
                () -> { setDouble("menu"); pager.go(1, true); }));
        ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); s.setBackgroundColor(ui.back); s.setFillViewport(true); s.addView(l); root.addView(welcome = s, new FrameLayout.LayoutParams(-1, -1));
    }
    /** Closing the app with unsaved changes asks first; otherwise "Back" is left to the system. */
    private void guard() {
        boolean need = Draft.dirty(this); if (need == (guard != null)) return; OnBackInvokedDispatcher d = getOnBackInvokedDispatcher();
        if (need) d.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, guard = () -> Draft.ask(this, ui, this::finish)); else { d.unregisterOnBackInvokedCallback(guard); guard = null; }
    }

    // --- what the double tap does
    private void drawAction(LinearLayout l) {
        String now = Actions.doubleTap(this); Look plain = plain();
        FrameLayout pic = Panel.picture(ui, plain, ui.dark, now, Look.mix(ui.accent, ui.card, .13f), ui.accent, 50);
        LinearLayout c = ui.card(l, ui.t("Двойной тап по полоске", "Double tap on the pill"));
        c.addView(ui.line(pic, Actions.title(this, now), pic == null ? ui.t("Приложение удалено, выбери другое", "The app is gone, choose another") : Actions.about(this, now),
                ui.action(ui.t("Сменить", "Change")), () -> Picker.show(this, false, ids -> { setDouble(ids.get(0)); ask(ids.get(0)); })));
        ui.card(l, null).addView(ui.link(R.drawable.ic_device_mobile_vibration, ui.t("Двойной тап на HyperOS 1–3", "Double tap on HyperOS 1–3"),
                Strip.on(this) && !Settings.canDrawOverlays(this) ? ui.t("Нужно разрешение «Поверх других приложений»", "Needs the permission Display over other apps")
                : Strip.on(this) ? ui.t("Включён, зона тапа ", "On, tap zone ") + Strip.width(this) + "×" + Strip.height(this) : Strip.unneeded(this) ? ui.t("Здесь не нужен", "Not needed here") : ui.t("Включи, если двойной тап не открывает панель", "Turn on if the double tap does not open the panel"), () -> startActivity(new Intent(this, ZoneActivity.class))));
        if (!now.equals("menu")) return;
        if (!Settings.canDrawOverlays(this)) ui.card(l, null).addView(ui.line(ui.icon(R.drawable.ic_shield_check, ui.text, 22), ui.t("Поверх других приложений", "Display over other apps"),
                ui.t("Нужно, чтобы панель выезжала поверх открытого приложения", "Needed for the panel to slide up over the app you are in"), ui.action(ui.t("Выдать", "Allow")),
                () -> grant(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + getPackageName())))));
        List<String> names = new ArrayList<>(); for (String id : Actions.menu(this)) names.add(Actions.title(this, id));
        ui.card(l, null).addView(ui.link(R.drawable.ic_layout_grid, ui.t("Плитки меню", "Menu tiles"),
                names.isEmpty() ? ui.t("Пока пусто", "Empty") : String.join(", ", names), () -> pager.go(1, true)));
    }
    private void setDouble(String id) { Actions.prefs(this).edit().putString("double", id).apply(); getIntent().removeExtra("welcome"); draw(); }
    private static Look plain() { Look k = new Look(); k.reset(); k.setStyle("frost"); return k; }

    // --- tiles
    private GridLayout grid; private TextView bin; private boolean removed;
    private void drawTiles(LinearLayout l) {
        List<String> m = Actions.menu(draft); Look look = Look.of(draft); Look shown = plain(); shown.shape = look.shape; shown.icons = look.icons; shown.apps = look.apps; shown.own.putAll(look.own);
        if (!Actions.doubleTap(this).equals("menu"))
            ui.card(l, null).addView(ui.line(null, ui.t("Меню не назначено", "The menu is not assigned"),
                    ui.t("На двойном тапе сейчас: ", "Double tap now: ") + Actions.title(this, Actions.doubleTap(this)), ui.action(ui.t("Назначить", "Assign")), () -> setDouble("menu")));
        LinearLayout c = ui.card(l, null); c.setPadding(ui.dp(6), ui.dp(12), ui.dp(6), ui.dp(12));
        ui.heading(c, ui.t("Плитки", "Tiles")).setPadding(ui.dp(10), ui.dp(4), 0, ui.dp(8));
        grid = new GridLayout(this); grid.setColumnCount(Panel.columns(this)); c.addView(grid);
        Map<String, Integer> sizes = Actions.sizes(draft); boolean mixed = false; for (String id : m) mixed |= sizes.getOrDefault(id, 1) != 1;
        int cell = mixed ? (getResources().getDisplayMetrics().widthPixels - ui.dp(40)) / grid.getColumnCount() : 0; // the page and the card take 20 dp on each side
        for (String id : m) {
            int size = sizes.getOrDefault(id, 1); View v = size == 1 ? tile(shown, look, id) : Panel.tile(ui, shown, ui.dark, id, size); if (v == null) continue;
            ui.press(v, ui.dp(16), () -> tileSheet(id));
            v.setOnLongClickListener(x -> { x.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); return x.startDragAndDrop(null, new View.DragShadowBuilder(x), x, 0); });
            Panel.add(grid, v, size, cell);
        }
        LinearLayout add = ui.column(); add.setGravity(Gravity.CENTER_HORIZONTAL); add.setPadding(0, ui.dp(7), 0, ui.dp(7));
        ImageView plus = ui.icon(R.drawable.ic_plus, ui.dim, 50); plus.setPadding(ui.dp(13), ui.dp(13), ui.dp(13), ui.dp(13));
        android.graphics.drawable.GradientDrawable g = Ui.round(0, 0); g.setCornerRadii(look.corners(ui.dp(50))); g.setStroke(ui.dp(2), ui.dim, ui.dp(5), ui.dp(4)); plus.setBackground(g);
        add.addView(plus); TextView t = ui.text(ui.t("Добавить", "Add"), 12, ui.text); t.setGravity(Gravity.CENTER); t.setPadding(0, ui.dp(5), 0, 0); add.addView(t);
        ui.press(add, ui.dp(16), () -> Picker.show(this, true, this::addTiles)); Panel.add(grid, add, 1, cell);
        bin = ui.text("", 14, ui.dim); bin.setGravity(Gravity.CENTER); bin.setMinHeight(ui.dp(60)); bin.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8));
        c.addView(bin, new LinearLayout.LayoutParams(-1, -2)); binText(m.isEmpty());
        grid.setOnDragListener(this::drag); bin.setOnDragListener(this::drag);
        LinearLayout lay = ui.card(l, ui.t("Расположение", "Layout"));
        lay.addView(ui.link(R.drawable.ic_layout_grid, ui.t("Схема", "Scheme"), ui.t("Сетка, блоки или крупные плитки", "Grid, blocks or large tiles"), () -> ui.radio(ui.t("Схема расположения", "Layout scheme"),
                new String[]{"grid", "blocks", "large"}, new String[]{ui.t("Сетка: все плитки обычные", "Grid: all tiles ordinary"), ui.t("Блоки: две широкие, потом четыре обычные", "Blocks: two wide, then four ordinary"), ui.t("Крупные: большая и две широкие, остальные обычные", "Large: one large and two wide, the rest ordinary")},
                "", x -> { Actions.scheme(this, draft, x); draw(); })));
        drawOrder(ui.card(l, ui.t("Порядок в панели", "Order in the panel")));
        drawBlocks(ui.card(l, ui.t("Рядом с плитками", "Next to the tiles")));
        ui.card(l, null).addView(designLine());
    }
    /** What goes above what: the tiles, the track and the two sliders. Hold and drag a line, or use the arrows. */
    private void drawOrder(LinearLayout l) {
        List<String> order = Blocks.order(draft); LinearLayout list = ui.column(); l.addView(list);
        if (!Limits.installed(this)) order.remove("TEMPUS"); // nothing to place without Tempus; the saved line gets it back at the end
        for (int i = 0; i < order.size(); i++) {
            String k = order.get(i); int at = i; LinearLayout arrows = ui.row(); arrows.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
            for (int step : new int[]{-1, 1}) {
                ImageView a = ui.icon(R.drawable.ic_chevron_left, ui.text, 48); a.setPadding(ui.dp(13), ui.dp(13), ui.dp(13), ui.dp(13)); a.setRotation(step < 0 ? 90 : -90);
                boolean can = at + step >= 0 && at + step < order.size(); a.setAlpha(can ? 1 : .3f); a.setEnabled(can);
                a.setContentDescription(Blocks.orderName(this, k) + (step < 0 ? ui.t(": выше", ": up") : ui.t(": ниже", ": down")));
                ui.press(a, ui.dp(24), () -> { List<String> n = new ArrayList<>(order); Collections.swap(n, at, at + step); Blocks.setOrder(draft, n); draw(); }); arrows.addView(a);
            }
            LinearLayout row = ui.line(null, Blocks.orderName(this, k), null, arrows, null); row.setTag(k);
            row.setOnLongClickListener(x -> { x.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); return x.startDragAndDrop(null, new View.DragShadowBuilder(x), x, 0); });
            list.addView(row);
        }
        list.setOnDragListener((on, e) -> {
            if (!(e.getLocalState() instanceof View) || ((View) e.getLocalState()).getParent() != list) return false; View v = (View) e.getLocalState();
            switch (e.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED: v.setAlpha(.2f); break;
                case DragEvent.ACTION_DRAG_LOCATION:
                    for (int i = 0; i < list.getChildCount(); i++) { View o = list.getChildAt(i); if (o != v && e.getY() >= o.getTop() && e.getY() <= o.getBottom()) { list.removeView(v); list.addView(v, i); break; } } break;
                case DragEvent.ACTION_DRAG_ENDED: main.post(() -> { List<String> n = new ArrayList<>(); for (int i = 0; i < list.getChildCount(); i++) n.add((String) list.getChildAt(i).getTag()); Blocks.setOrder(draft, n); draw(); }); break;
            }
            return true;
        });
        l.addView(ui.hint(ui.t("Сверху вниз. Удержи строку и перетащи или нажимай стрелки.", "From top to bottom. Hold a line and drag it, or use the arrows.")));
    }
    private void drawBlocks(LinearLayout l) {
        for (Blocks.Kind k : Blocks.Kind.values()) {
            if (k == Blocks.Kind.TEMPUS && !Limits.installed(this)) continue;
            boolean on = k.on(draft), ok = Actions.granted(this, k.need); Switch s = new Switch(this); s.setChecked(on); s.setClickable(false); s.setFocusable(false); s.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            s.setLayoutParams(new LinearLayout.LayoutParams(-2, -2)); s.setThumbTintList(android.content.res.ColorStateList.valueOf(on ? ui.accent : ui.dim)); s.setTrackTintList(android.content.res.ColorStateList.valueOf(on ? ui.accent : ui.dim));
            LinearLayout v = ui.line(null, k.title(this), on && !ok ? ui.t("Нужно разрешение: ", "Permission needed: ") + Actions.needName(this, k.need) : k.about(this), s,
                    () -> { if (on && !ok) { ask(k.title(this), k.need); return; } k.set(draft, !on); draw(); if (!on) ask(k.title(this), k.need); });
            v.setStateDescription(on ? ui.t("Включено", "On") : ui.t("Выключено", "Off")); l.addView(v);
            if (on && !ok) { s.setOnClickListener(x -> { k.set(draft, false); draw(); }); s.setMinHeight(ui.dp(48)); s.setMinWidth(ui.dp(48)); s.setContentDescription(k.title(this)); s.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES); }
        }
    }
    private int tone(Look k) { String t = ui.dark ? k.toneDark : k.toneLight; return t.equals("plain") ? ui.text : Look.tone(this, t, ui.dark); }
    private View tile(Look shown, Look look, String id) {
        View pic = Panel.picture(ui, shown, ui.dark, id, Look.mix(tone(look), ui.card, .13f), tone(look), 50); if (pic == null) return null;
        LinearLayout l = Panel.tile(ui, shown, ui.dark, id); l.removeViewAt(0); l.addView(pic, 0); return l;
    }
    private void binText(boolean empty) {
        bin.setBackground(null); bin.setTextColor(ui.dim);
        bin.setText(empty ? ui.t("Плиток пока нет. Нажми «Добавить» и выбери действия или приложения.", "No tiles yet. Tap Add and pick actions or apps.")
                : ui.t("Нажми плитку, чтобы убрать или подвинуть. Или удержи и перетащи.", "Tap a tile to remove or move it. Or hold and drag."));
    }
    private void binLook(boolean hot) {
        android.graphics.drawable.GradientDrawable g = Ui.round(hot ? ui.red : 0, ui.dp(16)); g.setStroke(ui.dp(2), ui.red, ui.dp(6), ui.dp(4)); bin.setBackground(g);
        bin.setTextColor(hot ? ui.card : ui.red); bin.setText(ui.t("Убрать", "Remove"));
    }
    private boolean drag(View on, DragEvent e) {
        if (!(e.getLocalState() instanceof View)) return false;
        View v = (View) e.getLocalState();
        switch (e.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED: removed = false; v.setAlpha(.2f); binLook(false); break;
            case DragEvent.ACTION_DRAG_ENTERED: if (on == bin) binLook(true); break;
            case DragEvent.ACTION_DRAG_EXITED: if (on == bin) binLook(false); break;
            case DragEvent.ACTION_DRAG_LOCATION: if (on == grid) moveTo(v, e.getX(), e.getY()); break;
            case DragEvent.ACTION_DROP: removed = on == bin; break;
            case DragEvent.ACTION_DRAG_ENDED: if (on == grid) main.post(() -> dropped(v)); break;
        }
        return true;
    }
    private void moveTo(View v, float x, float y) {
        for (int i = 0; i < grid.getChildCount() - 1; i++) {
            View o = grid.getChildAt(i);
            if (o == v || x < o.getLeft() || x > o.getRight() || y < o.getTop() || y > o.getBottom()) continue;
            GridLayout.LayoutParams p = (GridLayout.LayoutParams) v.getLayoutParams(); grid.removeView(v); grid.addView(v, i, p); return;
        }
    }
    private void dropped(View v) {
        String id = (String) v.getTag();
        if (removed) { remove(id); return; }
        List<String> m = new ArrayList<>();
        for (int i = 0; i < grid.getChildCount(); i++) if (grid.getChildAt(i).getTag() != null) m.add((String) grid.getChildAt(i).getTag());
        save(m);
    }
    private void save(List<String> m) { Actions.saveMenu(draft, m); draw(); }
    private void remove(String id) {
        List<String> old = Actions.menu(draft), m = new ArrayList<>(old); m.remove(id); save(m);
        snack(ui.t("Убрано: ", "Removed: ") + Actions.title(this, id), () -> save(old));
    }
    private void addTiles(List<String> ids) {
        List<String> m = Actions.menu(draft); for (String id : ids) if (!m.contains(id)) m.add(id);
        save(m); if (ids.size() == 1) ask(ids.get(0));
    }
    /** The same things as dragging, for those who would rather tap. */
    private void tileSheet(String id) {
        LinearLayout l = ui.column(); l.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(8)); Dialog[] d = new Dialog[1]; List<String> m = Actions.menu(draft); int i = m.indexOf(id);
        l.addView(ui.hint(Actions.about(this, id) + ui.t(". Удержание плитки в меню открывает системные настройки.", ". Holding the tile in the menu opens system settings.")));
        if (Actions.missing(this, id)) l.addView(ui.line(ui.icon(R.drawable.ic_shield_check, ui.text, 22), ui.t("Выдать разрешение", "Allow access"),
                Actions.needName(this, Actions.need(id)), null, () -> { d[0].dismiss(); grant(Actions.need(id)); }));
        if (id.startsWith("app:")) {
            Look k = Look.of(draft); String pkg = id.substring(4), now = k.own.getOrDefault(pkg, ""); String[] ids = {"", "mono", "letter", "soft", "color"},
                    names = {ui.t("Как у всех", "Like the rest"), ui.t("Одноцветный", "One colour"), ui.t("Буква", "Letter"), ui.t("Приглушённый", "Muted"), ui.t("Цветной", "Full colour")};
            l.addView(ui.link(R.drawable.ic_palette, ui.t("Значок", "Icon"), names[Math.max(0, Arrays.asList(ids).indexOf(now))], () -> { d[0].dismiss();
                ui.radio(ui.t("Значок", "Icon"), ids, names, now, x -> { if (x.isEmpty()) k.own.remove(pkg); else k.own.put(pkg, x); k.save(draft); draw(); }); }));
        }
        { boolean list = Actions.shows(id); // a list of readings does not fit an ordinary tile
            String[] ids = list ? new String[]{"2", "4"} : new String[]{"1", "2", "4"}, names = list ? new String[]{ui.t("Широкая: две строки", "Wide: two lines"), ui.t("Большая: четыре строки", "Large: four lines")} : new String[]{ui.t("Обычная", "Ordinary"), ui.t("Широкая: значок и название в строку", "Wide: icon and name in a row"), ui.t("Большая: два на два", "Large: two by two")}; String now = String.valueOf(Actions.sizes(draft).getOrDefault(id, 1));
            l.addView(ui.link(R.drawable.ic_layout_grid, ui.t("Размер", "Size"), names[Math.max(0, Arrays.asList(ids).indexOf(now))], () -> { d[0].dismiss();
                ui.radio(ui.t("Размер плитки", "Tile size"), ids, names, now, x -> { Actions.setSize(draft, id, Integer.parseInt(x)); draw(); }); })); }
        if (i > 0) l.addView(ui.line(ui.icon(R.drawable.ic_arrow_left, ui.text, 22), ui.t("Подвинуть назад", "Move back"), null, null, () -> { d[0].dismiss(); Collections.swap(m, i, i - 1); save(m); tileSheet(id); }));
        if (i < m.size() - 1) l.addView(ui.line(ui.icon(R.drawable.ic_arrow_right, ui.text, 22), ui.t("Подвинуть вперёд", "Move forward"), null, null, () -> { d[0].dismiss(); Collections.swap(m, i, i + 1); save(m); tileSheet(id); }));
        LinearLayout del = ui.line(ui.icon(R.drawable.ic_trash, ui.red, 22), ui.t("Убрать из меню", "Remove from menu"), null, null, () -> { d[0].dismiss(); remove(id); });
        ((TextView) ((LinearLayout) del.getChildAt(1)).getChildAt(0)).setTextColor(ui.red); l.addView(del);
        d[0] = ui.sheet(Actions.title(this, id), null, l, false);
    }

    // --- permissions
    /** Explains the permission right after the action that needs it was chosen. */
    private void ask(String id) { ask(Actions.title(this, id), Actions.need(id)); }
    private void ask(String name, Actions.Need n) {
        if (Actions.granted(this, n)) return;
        String need = Actions.needName(this, n); LinearLayout l = ui.column(); l.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(8)); Dialog[] d = new Dialog[1];
        TextView v = ui.text(ui.t("Для «" + name + "» нужно «" + need + "». Откроется экран Android, включи там Subter.",
                "“" + name + "” needs “" + need + "”. The Android screen will open, turn Subter on there."), 15, ui.text);
        v.setPadding(0, 0, 0, ui.dp(16)); l.addView(v);
        l.addView(ui.main(ui.t("Открыть", "Open"), () -> { d[0].dismiss(); grant(n); }));
        TextView later = ui.bold(ui.t("Позже", "Later"), 16, ui.text); later.setGravity(Gravity.CENTER); later.setMinHeight(ui.dp(52)); ui.press(later, ui.dp(16), () -> d[0].dismiss()); l.addView(later);
        d[0] = ui.sheet(ui.t("Нужно разрешение Android", "Android permission needed"), null, l, false);
    }
    private void grant(Actions.Need n) { grant(Actions.request(this, n)); }
    private void grant(Intent screen) {
        try { startActivity(screen); } catch (ActivityNotFoundException e) { Actions.toast(this, ui.t("Такого экрана на телефоне нет", "This phone has no such screen")); }
    }

    private View designLine() {
        return ui.link(R.drawable.ic_palette, ui.t("Оформление меню", "Menu design"), Look.of(draft).summary(this), () -> startActivity(new Intent(this, DesignActivity.class)));
    }
    // --- settings
    private void drawSettings(LinearLayout l) {
        LinearLayout c = ui.card(l, null);
        String now = Actions.prefs(this).getString("lang", "auto"); String[] ids = {"auto", "ru", "en"}, names = {ui.t("Как в системе", "System default"), "Русский", "English"};
        { String[] hi = {"info", "float"}, hn = {ui.t("Сведения о приложении", "App info"), ui.t("Плавающее окно", "Floating window")}; String hold = Actions.prefs(this).getString("hold", "info");
          c.addView(ui.link(R.drawable.ic_apps, ui.t("Удержание плитки приложения", "Holding an app tile"), hn[Math.max(0, Arrays.asList(hi).indexOf(hold))], () -> ui.radio(ui.t("Удержание плитки приложения", "Holding an app tile"), hi, hn, hold, id -> { Actions.prefs(this).edit().putString("hold", id).apply(); draw(); }))); }
        c.addView(ui.link(R.drawable.ic_language, ui.t("Язык", "Language"), names[Math.max(0, Arrays.asList(ids).indexOf(now))], () -> ui.radio(ui.t("Язык", "Language"), ids, names, now, id -> {
            Actions.prefs(this).edit().putString("lang", id).commit(); if (Lang.t(this, "ru", "en").equals(language)) draw(); else recreate(); })));

        Set<String> used = new LinkedHashSet<>(Actions.menu(draft)); used.add(Actions.doubleTap(this)); Map<Actions.Need, List<String>> needs = new LinkedHashMap<>();
        for (String id : used) if (Actions.need(id) != Actions.Need.NONE) needs.computeIfAbsent(Actions.need(id), k -> new ArrayList<>()).add(Actions.title(this, id));
        for (Blocks.Kind k : Blocks.Kind.values()) if (k.on(draft) && k.need != Actions.Need.NONE) needs.computeIfAbsent(k.need, x -> new ArrayList<>()).add(k.title(this));
        if (Blocks.Kind.BRIGHTNESS.on(draft)) needs.computeIfAbsent(Actions.Need.DND, x -> new ArrayList<>()).add(ui.t("Тёмная тема", "Dark theme"));
        LinearLayout p = ui.card(l, ui.t("Разрешения Android", "Android permissions")); boolean all = true;
        for (Map.Entry<Actions.Need, List<String>> e : needs.entrySet()) {
            boolean ok = Actions.granted(this, e.getKey()); all &= ok; View end;
            if (ok) { LinearLayout r = ui.row(); r.setLayoutParams(new LinearLayout.LayoutParams(-2, -2)); r.addView(ui.icon(R.drawable.ic_check, ui.dim, 20)); r.addView(ui.text(ui.t("Выдано", "Allowed"), 15, ui.dim)); end = r; }
            else end = ui.action(ui.t("Выдать", "Allow"));
            p.addView(ui.line(null, Actions.needName(this, e.getKey()), ui.t("Нужно для: ", "Needed for: ") + String.join("; ", e.getValue()), end, () -> grant(e.getKey())));
        }
        if (needs.isEmpty()) p.addView(ui.hint(ui.t("Выбранным действиям разрешения не нужны.", "The actions you picked need no permissions.")));
        else if (all) p.addView(ui.hint(ui.t("Всё нужное выдано, действия сработают без вопросов.", "Everything needed is allowed.")));

        LinearLayout app = ui.card(l, null);
        app.addView(ui.link(R.drawable.ic_refresh, ui.t("Что нового", "What’s new"), ui.t("Изменения по версиям", "Changes by version"), () -> startActivity(new Intent(this, ChangesActivity.class))));
        app.addView(ui.link(R.drawable.ic_info_circle, ui.t("О приложении", "About"), ui.t("Версия, значки и лицензия", "Version, icons and licence"), () -> startActivity(new Intent(this, AboutActivity.class))));
    }

    /** Says what happened and lets it be undone. */
    private void snack(String s, Runnable undo) {
        if (snack != null) root.removeView(snack);
        LinearLayout l = ui.row(); l.setBackground(Ui.round(0xFF343A45, ui.dp(20))); l.setPadding(ui.dp(18), 0, ui.dp(6), 0); l.setMinimumHeight(ui.dp(52));
        l.addView(ui.text(s, 14, 0xFFFFFFFF), Ui.fill()); TextView v = ui.bold(ui.t("Отменить", "Undo"), 15, 0xFFA9C7FF); v.setGravity(Gravity.CENTER); v.setMinHeight(ui.dp(48)); v.setPadding(ui.dp(12), 0, ui.dp(12), 0);
        View me = snack = l; ui.press(v, ui.dp(14), () -> { root.removeView(me); undo.run(); }); l.addView(v);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM); p.setMargins(ui.dp(20), 0, ui.dp(20), ui.dp(20) + (pager.page() == 1 ? save.getHeight() : ui.bottomInset)); root.addView(l, p);
        l.announceForAccessibility(s); main.postDelayed(() -> root.removeView(me), 6000);
    }
}
