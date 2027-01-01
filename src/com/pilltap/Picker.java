package com.pilltap;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import com.miui.voiceassist.R;
import java.util.*;
import java.util.concurrent.*;

/** Choosing one action for the double tap, or actions and several apps at once for the menu. */
final class Picker {
    interface Done { void on(List<String> ids); }
    static final class App { final String id, name; App(String id, String name) { this.id = id; this.name = name; } }

    /** Names take a while to load, so the list is read once in the background and kept. */
    private static List<App> apps;
    private static final ExecutorService bg = Executors.newSingleThreadExecutor();
    static List<App> load(Context c) {
        PackageManager pm = c.getPackageManager(); Map<String, App> r = new LinkedHashMap<>();
        for (ResolveInfo i : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String p = i.activityInfo.packageName;
            if (!p.equals(c.getPackageName()) && !r.containsKey(p)) r.put(p, new App("app:" + p, Actions.title(c, "app:" + p)));
        }
        List<App> l = new ArrayList<>(r.values()); java.text.Collator k = java.text.Collator.getInstance();
        l.sort((a, b) -> k.compare(a.name, b.name)); return l;
    }

    private final Activity a; private final Ui ui; private final Look look = new Look(); private final boolean forMenu; private final Done done;
    private final List<String> taken; private final Set<String> ticks = new LinkedHashSet<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Dialog dialog; private boolean appPage; private String query = ""; private List<Object> items = new ArrayList<>(); private BaseAdapter adapter; private TextView add;

    static void show(Activity a, boolean forMenu, Done done) { new Picker(a, forMenu, done).page(false); }
    private Picker(Activity a, boolean forMenu, Done done) {
        this.a = a; ui = new Ui(a); this.forMenu = forMenu; this.done = done; taken = forMenu ? Actions.menu(Draft.of(a)) : Collections.emptyList();
        look.reset(); look.setStyle("frost");
        bg.execute(() -> { // refreshed every time the picker opens: apps come and go
            List<App> l = load(a.getApplicationContext()); main.post(() -> { apps = l; if (adapter != null) filter(); }); });
    }

    private void page(boolean appPage) {
        this.appPage = appPage; query = ""; LinearLayout body = ui.column(); body.setPadding(ui.dp(16), 0, ui.dp(16), 0);
        LinearLayout box = ui.row(); box.setBackground(Ui.round(ui.field, ui.dp(24))); box.setPadding(ui.dp(14), 0, 0, 0);
        box.addView(ui.icon(R.drawable.ic_search, ui.dim, 22)); EditText q = new EditText(a); q.setBackground(null); q.setSingleLine(); q.setTextSize(16);
        q.setTextColor(ui.text); q.setHintTextColor(ui.dim); q.setMinHeight(ui.dp(48)); q.setInputType(InputType.TYPE_CLASS_TEXT);
        q.setHint(appPage ? ui.t("Найти приложение", "Find an app") : ui.t("Действие или приложение", "Action or app")); box.addView(q, Ui.fill());
        View clear = ui.button(R.drawable.ic_x, ui.t("Очистить", "Clear"), () -> q.setText("")); clear.setVisibility(View.INVISIBLE); box.addView(clear);
        body.addView(box);
        ListView list = new ListView(a); list.setDivider(null); list.setSelector(new ColorDrawable(0)); list.setVerticalScrollBarEnabled(false);
        TextView none = ui.hint(ui.t("Ничего не нашлось.", "Nothing found.")); FrameLayout f = new FrameLayout(a); f.addView(list); f.addView(none); list.setEmptyView(none);
        body.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        adapter = new BaseAdapter() {
            public int getCount() { return items.size(); } public Object getItem(int i) { return items.get(i); } public long getItemId(int i) { return i; }
            public boolean areAllItemsEnabled() { return false; } public boolean isEnabled(int i) { return false; }
            public View getView(int i, View old, ViewGroup p) { return row(items.get(i)); }
        };
        list.setAdapter(adapter);
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) { } public void onTextChanged(CharSequence s, int x, int y, int z) { }
            public void afterTextChanged(Editable e) { query = e.toString().trim(); clear.setVisibility(query.isEmpty() ? View.INVISIBLE : View.VISIBLE); filter(); }
        });
        String installed = ui.t("Установленные приложения", "Installed apps"); add = null;
        if (!appPage) {
            View line = new View(a); line.setBackgroundColor(ui.field); body.addView(line, new LinearLayout.LayoutParams(-1, ui.dp(1)));
            body.addView(ui.link(R.drawable.ic_apps, installed, forMenu ? ui.t("Можно отметить сразу несколько", "Tick several at once")
                    : ui.t("Открывать выбранное приложение", "Open the app you choose"), () -> { dialog.dismiss(); page(true); }));
        } else if (forMenu) {
            add = ui.main("", () -> { dialog.dismiss(); done.on(new ArrayList<>(ticks)); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = ui.dp(8); body.addView(add, p); count();
        }
        filter();
        dialog = ui.sheet(appPage ? installed : forMenu ? ui.t("Добавить в меню", "Add to menu") : ui.t("Двойной тап", "Double tap"),
                appPage ? () -> page(false) : null, body, true);
    }

    private boolean hit(String s) { return s.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)); }
    private void filter() {
        items = new ArrayList<>(); List<App> known = apps == null ? Collections.emptyList() : apps;
        if (!appPage) {
            if (!forMenu && (hit(Actions.title(a, "menu")))) { items.add(new String[]{ui.t("Меню", "Menu")}); items.add("menu"); }
            for (String[] g : Actions.GROUPS) {
                boolean head = false;
                for (int i = 2; i < g.length; i++) if (!taken.contains(g[i]) && (forMenu || !Actions.shows(g[i])) && (!g[i].equals("tempus") || Limits.installed(a)) && hit(Actions.title(a, g[i]) + " " + Actions.about(a, g[i]))) {
                    if (!head) { items.add(new String[]{ui.t(g[0], g[1])}); head = true; } items.add(g[i]);
                }
            }
        }
        if (appPage || !query.isEmpty()) {
            boolean head = appPage;
            for (App x : known) if (hit(x.name) && (appPage || !taken.contains(x.id))) {
                if (!head) { items.add(new String[]{ui.t("Приложения", "Apps")}); head = true; } items.add(x);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private View row(Object o) {
        if (o instanceof String[]) {
            TextView v = ui.text(((String[]) o)[0], 14, ui.dim); v.setPadding(0, ui.dp(16), 0, ui.dp(4)); v.setAccessibilityHeading(true); return v;
        }
        if (o instanceof String) {
            String id = (String) o;
            return ui.line(Panel.picture(ui, look, ui.dark, id, Look.mix(ui.accent, ui.card, .13f), ui.accent, 48), Actions.title(a, id), Actions.about(a, id), null, () -> one(id));
        }
        App x = (App) o; ImageView icon = new ImageView(a); icon.setLayoutParams(new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44)));
        bg.execute(() -> { try { Drawable d = a.getPackageManager().getApplicationIcon(x.id.substring(4)); main.post(() -> icon.setImageDrawable(d)); } catch (Exception e) { /* removed meanwhile */ } });
        if (!appPage || !forMenu) return ui.line(icon, x.name, null, null, () -> one(x.id));
        boolean had = taken.contains(x.id); CheckBox box = new CheckBox(a); box.setClickable(false); box.setFocusable(false); box.setChecked(had || ticks.contains(x.id));
        box.setButtonTintList(android.content.res.ColorStateList.valueOf(ui.accent)); box.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        LinearLayout l = ui.line(icon, x.name, had ? ui.t("Уже в меню", "Already in the menu") : null, box, had ? null : () -> {
            if (!ticks.remove(x.id)) ticks.add(x.id); box.setChecked(ticks.contains(x.id)); count(); });
        if (had) l.setAlpha(.5f); return l;
    }
    private void one(String id) { dialog.dismiss(); done.on(Collections.singletonList(id)); }
    private void count() {
        if (add == null) return; boolean any = !ticks.isEmpty(); add.setEnabled(any);
        add.setText(any ? ui.t("Добавить: ", "Add: ") + ticks.size() : ui.t("Отметь приложения", "Tick some apps"));
        add.setBackground(Ui.round(any ? 0xFF1F5FE0 : ui.field, ui.dp(16))); add.setTextColor(any ? 0xFFFFFFFF : ui.dim);
    }
}
