package com.pilltap;

import android.app.ActivityManager;
import android.content.*;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.graphics.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.miui.voiceassist.R;
import java.util.List;

/** What stands next to the tiles: the current track, volume, brightness with dark theme and reading mode. */
final class Blocks {
    /** Id, permission, names and explanations. */
    enum Kind {
        MUSIC(Actions.Need.NOTES, "Сейчас играет", "Now playing", "Трек, пауза и переключение. Видно, пока открыт плеер", "Track, pause and skip. Shown while a player is open"),
        VOLUME(Actions.Need.NONE, "Громкость", "Volume", "Ползунок звука музыки и видео", "Slider for music and video sound"),
        BRIGHTNESS(Actions.Need.SETTINGS, "Яркость", "Brightness", "Ползунок, тёмная тема и режим чтения", "Slider, dark theme and reading mode"),
        STATUS(Actions.Need.NONE, "Системный монитор", "System monitor", "Загрузка и температура процессора, занятая память и хранилище", "Processor load and temperature, used memory and storage"),
        TEMPUS(Actions.Need.NONE, "Tempus", "Tempus", "Сколько времени осталось в группах Tempus", "Time left in the groups of Tempus");
        final Actions.Need need; private final String ru, en, aboutRu, aboutEn;
        Kind(Actions.Need need, String ru, String en, String aboutRu, String aboutEn) { this.need = need; this.ru = ru; this.en = en; this.aboutRu = aboutRu; this.aboutEn = aboutEn; }
        String title(Context c) { return Lang.t(c, ru, en); }
        String about(Context c) { return Lang.t(c, aboutRu, aboutEn); }
        boolean on(Context c) { return on(Actions.prefs(c)); }
        boolean on(SharedPreferences p) { return p.getBoolean("block_" + name(), this != STATUS); } // the status line is off until asked for
        void set(Context c, boolean on) { set(Actions.prefs(c), on); }
        void set(SharedPreferences p, boolean on) { p.edit().putBoolean("block_" + name(), on).apply(); }
    }
    /** From top to bottom: the three blocks and the tiles among them. Anything missing or unknown in the saved line is put right. */
    static List<String> order(SharedPreferences p) {
        List<String> all = java.util.Arrays.asList("MUSIC", "TILES", "VOLUME", "BRIGHTNESS", "STATUS", "TEMPUS"), r = new java.util.ArrayList<>();
        for (String s : p.getString("order", "").split(",")) if (all.contains(s) && !r.contains(s)) r.add(s);
        for (String s : all) if (!r.contains(s)) r.add(s);
        return r;
    }
    static void setOrder(SharedPreferences p, List<String> order) { p.edit().putString("order", String.join(",", order)).apply(); }
    static String orderName(Context c, String k) { return k.equals("TILES") ? Lang.t(c, "Плитки", "Tiles") : Kind.valueOf(k).title(c); }
    interface Host { /** Closes the menu, then runs. */ void leave(Runnable then); /** The height has changed. */ void resized(); /** Brightness at once, 0..1, or -1 to leave it to the phone: the system itself goes to a new value for many seconds. */ void shine(float level); }

    private final Ui ui; private final Look look; private final boolean dark; private final Host host; private final Context c;
    private final int text, accent; final LinearLayout top, sound, shine, status, limits; private LinearLayout bottom; final List<String> order;
    private final Handler main = new Handler(Looper.getMainLooper());

    Blocks(Ui ui, Look look, boolean dark, Host host, SharedPreferences p) {
        this.ui = ui; this.look = look; this.dark = dark; this.host = host; c = ui.c;
        text = look.text(dark); accent = look.mark(c, dark); top = ui.column(); sound = ui.column(); shine = ui.column(); status = ui.column(); limits = ui.column(); limits.setVisibility(View.GONE); order = order(p);
        top.setPadding(ui.dp(12), 0, ui.dp(4), 0); sound.setPadding(ui.dp(12), 0, ui.dp(12), 0); shine.setPadding(ui.dp(12), 0, ui.dp(12), 0);
        if (Kind.MUSIC.on(p)) { if (Actions.granted(c, Actions.Need.NOTES)) player(); else ask(); }
        if (Kind.VOLUME.on(p)) { bottom = sound; volume(); }
        if (Kind.BRIGHTNESS.on(p)) { bottom = shine; brightness(); }
        if (Kind.STATUS.on(p)) status();
        tempusBlock = Kind.TEMPUS.on(p) && Limits.installed(c);
    }
    boolean empty() { return sound.getChildCount() == 0 && shine.getChildCount() == 0 && status.getChildCount() == 0 && (top.getChildCount() == 0 || track != null && track.getVisibility() != View.VISIBLE); }
    /** The track cannot be read without notification access: one line says so and leads to the permission. */
    private void ask() {
        TextView t = ui.text(ui.t("«Сейчас играет»: нужен доступ к уведомлениям", "Now playing needs notification access"), 14, text); t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(ui.dp(48)); t.setPadding(ui.dp(4), 0, ui.dp(4), 0);
        ui.press(t, ui.dp(12), () -> go(Actions.request(c, Actions.Need.NOTES))); top.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Listening only while the menu is on screen. */
    void start() {
        c.getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, watch); read(); monitorTile = tiles == null ? null : (LinearLayout) tiles.findViewWithTag("monitor"); tempusTile = tiles == null ? null : (LinearLayout) tiles.findViewWithTag("tempus");
        if (ram != null || monitorTile != null) { main.removeCallbacks(tick); Status.load(); tick.run(); }
        tempus = tempusBlock || tempusTile != null && Limits.installed(c);
        if (tempus) { listening = true; try { c.getContentResolver().registerContentObserver(Limits.GROUPS, false, told); } catch (RuntimeException e) { Log.w("PillTap", "Tempus gives no signal", e); } tempus(); }
        if (track != null) try { sessions().addOnActiveSessionsChangedListener(changed, listener()); pick(sessions().getActiveSessions(listener())); } catch (SecurityException e) { Log.w("PillTap", "no sessions", e); }
    }
    void stop() {
        c.getContentResolver().unregisterContentObserver(watch); main.removeCallbacks(tick);
        if (tempus) { listening = false; c.getContentResolver().unregisterContentObserver(told); main.removeCallbacks(second); }
        if (track != null) { sessions().removeOnActiveSessionsChangedListener(changed); follow(null); }
    }

    // --- status
    /** The grid of tiles of the live menu: a tile may show the same numbers as a block. */
    ViewGroup tiles; private LinearLayout monitorTile, tempusTile;
    private TextView ram, disk, cpu, heat, heatName;
    /** Fresh numbers every two seconds while the menu is open. */
    private final Runnable tick = new Runnable() { @Override public void run() { measure(); main.postDelayed(this, 2000); } };
    /** A card of the same material as the track of a slider. Inside is a list: the name on the left, the number on the right. */
    private LinearLayout card(LinearLayout into, int minDp) {
        into.setPadding(ui.dp(12), ui.dp(3), ui.dp(12), ui.dp(3)); FrameLayout f = new FrameLayout(c); Plate plate = new Plate(c, look, dark).round(ui.dp(look.inner(18))); f.addView(plate, new FrameLayout.LayoutParams(-1, -1)); // the material of the theme, as under the sliders
        LinearLayout l = ui.row(); l.setPadding(ui.dp(12), ui.dp(11), ui.dp(12), ui.dp(11)); l.setMinimumHeight(ui.dp(minDp)); f.addView(l, new FrameLayout.LayoutParams(-1, -1));
        into.addView(f, new LinearLayout.LayoutParams(-1, -2)); if (into.isAttachedToWindow()) plate.material(); // a card made after the panel got its glass
        return l;
    }
    /** A column of the list; columns stand 24dp apart. */
    private LinearLayout column(LinearLayout card) {
        LinearLayout l = ui.column(); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.gravity = Gravity.TOP; if (card.getChildCount() > 0) p.setMarginStart(ui.dp(24)); card.addView(l, p); return l; // lines of the two columns stand on the same rows, also when one column is shorter
    }
    /** One line of the list; returns the number, its name is the first child of the line. One text size in the whole panel: names plain, numbers bold. */
    private TextView line(LinearLayout into, String name) {
        LinearLayout l = ui.row(); TextView n = ui.text(name, 12, text); n.setMaxLines(1); n.setEllipsize(TextUtils.TruncateAt.END); l.addView(n, Ui.fill());
        TextView v = ui.strong("", 12, text); v.setMaxLines(1); v.setFontFeatureSettings("tnum"); LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-2, -2); vp.setMarginStart(ui.dp(8)); l.addView(v, vp); // digits of one width: the line does not twitch
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); if (into.getChildCount() > 0) p.topMargin = ui.dp(8); into.addView(l, p); return v;
    }
    private static TextView nameOf(TextView value) { return (TextView) ((ViewGroup) value.getParent()).getChildAt(0); }
    private void status() {
        LinearLayout card = card(status, 64), left = column(card), right = column(card);
        cpu = line(left, ui.t("ЦП", "CPU")); heat = line(left, ""); heatName = nameOf(heat); ram = line(right, ui.t("ОЗУ", "RAM")); disk = line(right, ui.t("Хранилище", "Storage"));
        Status.load(); measure(); // the load is a difference between two looks: the first one only starts the count
    }
    private void measure() {
        float load = Status.load(), pace = load < 0 ? Status.pace() : -1; boolean known = load >= 0 || pace >= 0;
        String busy = known ? (load >= 0 ? "" : "~") + Math.round((load >= 0 ? load : pace) * 100) + "%" : Status.counting() ? "…" : null; // "~" marks a guess from the speed of the cores
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo(); c.getSystemService(ActivityManager.class).getMemoryInfo(m);
        long all = Math.max(m.totalMem, m.advertisedMem); String mem = of(all - m.availMem, all), room = null;
        try {
            long total, free;
            try { android.app.usage.StorageStatsManager st = c.getSystemService(android.app.usage.StorageStatsManager.class); total = st.getTotalBytes(android.os.storage.StorageManager.UUID_DEFAULT); free = st.getFreeBytes(android.os.storage.StorageManager.UUID_DEFAULT); }
            catch (java.io.IOException | RuntimeException e) { StatFs s = new StatFs(Environment.getDataDirectory().getPath()); total = s.getTotalBytes(); free = s.getAvailableBytes(); }
            room = of(decimal(total - free), decimal(total));
        } catch (RuntimeException e) { /* no storage to tell about */ }
        float chip = Status.heat(); int t = Integer.MIN_VALUE;
        if (Float.isNaN(chip)) { Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); t = b == null ? Integer.MIN_VALUE : b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE); }
        boolean any = !Float.isNaN(chip) || t != Integer.MIN_VALUE; String degrees = any ? Math.round(Float.isNaN(chip) ? t / 10f : chip) + " °C" : null, whose = Float.isNaN(chip) ? ui.t("Батарея", "Battery") : ui.t("Темп. ЦП", "CPU temp");
        String cpuName = ui.t("ЦП", "CPU"), ramName = ui.t("ОЗУ", "RAM"), diskName = ui.t("Хранилище", "Storage");
        if (ram != null) {
            shown(cpu, busy != null); if (busy != null) cpu.setText(busy); ram.setText(mem); shown(disk, room != null); if (room != null) disk.setText(room);
            shown(heat, any); if (any) { heatName.setText(whose); heat.setText(degrees); }
            for (TextView v : new TextView[]{cpu, ram, disk, heat}) ((View) v.getParent()).setContentDescription(nameOf(v).getText() + ": " + v.getText() + (v == heat && Status.hot(c) ? ui.t(", горячо", ", hot") : ""));
        }
        if (monitorTile != null) {
            List<String[]> rows = new java.util.ArrayList<>(); boolean big = (Integer) monitorTile.getTag(R.id.size) == 4;
            if (busy != null) rows.add(new String[]{cpuName, big || !any ? busy : busy + "  " + degrees}); if (any && (big || busy == null)) rows.add(new String[]{whose, degrees});
            rows.add(new String[]{ramName, mem}); if (room != null) rows.add(new String[]{diskName, room});
            list(monitorTile, rows, Actions.title(c, "monitor"));
        }
    }
    /** A wide tile has room for two lines of the list, a large one for four. */
    private void list(LinearLayout tile, List<String[]> rows, String name) {
        int room = (Integer) tile.getTag(R.id.size) == 4 ? 4 : 2, n = Math.min(room, rows.size());
        if (tile.getChildCount() != n || !(tile.getChildAt(0) instanceof LinearLayout)) { tile.removeAllViews(); for (int i = 0; i < n; i++) line(tile, ""); }
        StringBuilder said = new StringBuilder(name);
        for (int i = 0; i < n; i++) { LinearLayout l = (LinearLayout) tile.getChildAt(i); ((TextView) l.getChildAt(0)).setText(rows.get(i)[0]); ((TextView) l.getChildAt(1)).setText(rows.get(i)[1]); said.append(i == 0 ? ": " : ", ").append(rows.get(i)[0]).append(' ').append(rows.get(i)[1]); }
        tile.setContentDescription(said);
    }
    /** Storage is sold and named in decimal gigabytes, memory in binary ones. */
    private static long decimal(long bytes) { return Math.round(bytes / 1e9 * 1073741824d); }
    private String of(long used, long total) { return gb(used) + "/" + gb(total) + ui.t(" ГБ", " GB"); }
    private static void shown(TextView v, boolean on) { ((View) v.getParent()).setVisibility(on ? View.VISIBLE : View.GONE); }
    private String gb(long bytes) { float g = bytes / 1073741824f; String s = String.format(java.util.Locale.ROOT, g < 10 ? "%.1f" : "%.0f", g); return s.replace('.', ui.t(",", ".").charAt(0)); }

    // --- Tempus
    private boolean tempus, tempusBlock, listening; private List<Limits.Group> groups; private final List<TextView> times = new java.util.ArrayList<>();
    private final ContentObserver told = new ContentObserver(main) { @Override public void onChange(boolean self) { tempus(); } };
    /** Tempus says the time once; the seconds between its signals are counted here. */
    private final Runnable second = new Runnable() { @Override public void run() {
        long now = System.currentTimeMillis(); boolean runs = false, ended = false; List<String[]> rows = new java.util.ArrayList<>(); int first = -1;
        for (int i = 0; i < groups.size(); i++) {
            Limits.Group g = groups.get(i); String t = Limits.text(ui, g, now); runs |= g.counting; ended |= g.counting && g.left(now) == 0; rows.add(new String[]{g.name, t}); if (g.counting) first = i;
            if (i < times.size()) { times.get(i).setText(t); ((View) times.get(i).getParent()).setContentDescription("Tempus, " + g.name + ": " + t); }
        }
        if (tempusTile != null) { if (first > 0) rows.add(0, rows.remove(first)); list(tempusTile, rows, "Tempus"); } // the group that runs now comes first
        if (ended) tempus(); else if (runs) main.postDelayed(this, 1000);
    } };
    /** The answer may have to wake Tempus, so the question is asked off the main thread. */
    private void tempus() { Context a = c.getApplicationContext(); new Thread(() -> { List<Limits.Group> r = Limits.read(a); main.post(() -> { if (listening) limits(r); }); }, "tempus").start(); }
    void limits(List<Limits.Group> r) {
        main.removeCallbacks(second); boolean was = limits.getVisibility() == View.VISIBLE, now = r != null && !r.isEmpty(); int before = limits.getChildCount() == 0 ? 0 : times.size();
        if (!now) { limits.setVisibility(View.GONE); if (was) host.resized(); return; }
        if (tempusBlock && before != r.size()) {
            limits.removeAllViews(); times.clear(); LinearLayout card = card(limits, 40), left = column(card), right = r.size() > 1 ? column(card) : null;
            for (int i = 0; i < r.size(); i++) times.add(line(i % 2 == 0 ? left : right, ""));
            ui.press(card, ui.dp(look.inner(18)), () -> { Intent i = Limits.open(c); if (i != null) go(i); });
        }
        groups = r; for (int i = 0; i < times.size(); i++) nameOf(times.get(i)).setText(r.get(i).name);
        if (tempusBlock) limits.setVisibility(View.VISIBLE); second.run(); if (tempusBlock && (!was || before != r.size())) host.resized();
    }

    // --- sliders
    private SeekBar vol, light; private boolean held; private Toggle read, auto;
    private final ContentObserver watch = new ContentObserver(main) { @Override public void onChange(boolean self) { read(); } };
    private void read() {
        if (held) return;
        if (vol != null) vol.setProgress(audio().getStreamVolume(AudioManager.STREAM_MUSIC));
        if (light != null) light.setProgress(Modes.slider(Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128)));
        if (read != null) mark(read, Modes.reading(c));
        if (auto != null) autoMark();
    }
    private AudioManager audio() { return c.getSystemService(AudioManager.class); }

    private void volume() {
        LinearLayout r = row("volume", "volume", Kind.VOLUME); AudioManager a = audio();
        vol = bar(Kind.VOLUME.title(c), a.getStreamMinVolume(AudioManager.STREAM_MUSIC), a.getStreamMaxVolume(AudioManager.STREAM_MUSIC), v -> a.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0));
        r.addView(track(vol), slot());
    }
    private void brightness() {
        LinearLayout r = ui.row(); bottom.addView(r, new LinearLayout.LayoutParams(-1, -2));
        auto = toggle("x_sun", ui.t("Автояркость", "Auto brightness"), "autobright"); ((LinearLayout.LayoutParams) auto.getLayoutParams()).setMarginStart(0); autoMark(); r.addView(auto);
        auto.setOnClickListener(v -> {
            if (!Actions.granted(c, Actions.Need.SETTINGS)) { go(Actions.request(c, Actions.Need.SETTINGS)); return; }
            Modes.setAuto(c, !Modes.auto(c)); host.shine(-1); read(); });
        if (Actions.granted(c, Actions.Need.SETTINGS)) {
            light = bar(Kind.BRIGHTNESS.title(c), 0, 1000, v -> { int n = Modes.brightness(v); host.shine((n - 1) / 254f); Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, n); });
            r.addView(track(light), slot());
        } else {
            TextView t = ui.text(ui.t("Разрешить менять яркость", "Allow changing brightness"), 14, text); t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(ui.dp(48)); t.setPadding(ui.dp(4), 0, ui.dp(4), 0);
            ui.press(t, ui.dp(12), () -> go(Actions.request(c, Actions.Need.SETTINGS))); r.addView(t, Ui.fill());
        }
        Toggle night = toggle("x_dark", ui.t("Тёмная тема", "Dark theme"), "x_dark"); mark(night, Modes.dark(c)); r.addView(night);
        night.setOnClickListener(v -> { boolean on = !Modes.dark(c);
            // A change of the theme redraws the menu; if it is still here in a moment, the theme did not change.
            if (Modes.setDark(c, on)) { main.postDelayed(() -> { if (night.isAttachedToWindow() && Modes.dark(c) != on) byHand(on); }, 900); return; }
            if (!on) { byHand(false); return; }
            if (Actions.granted(c, Actions.Need.DND)) { refused("x_dark"); return; }
            Actions.toast(c, ui.t("Нужно разрешение: ", "Permission needed: ") + Actions.needName(c, Actions.Need.DND)); go(Actions.request(c, Actions.Need.DND)); });
        if (!Modes.hasReading(c)) return; // only HyperOS has this mode
        read = toggle("x_read", ui.t("Режим чтения", "Reading mode"), "x_read"); mark(read, Modes.reading(c)); r.addView(read);
        read.setOnClickListener(v -> { boolean on = !Modes.reading(c); if (Modes.setReading(c, on)) mark(read, on); else refused("x_read"); });
    }
    /** The sun has an "A" in it while the phone chooses the brightness itself; Phosphor has no such picture, so Tabler lends its own. */
    private void autoMark() { boolean on = Modes.auto(c); auto.icon.setImageResource(!on ? Icons.of(look.icons, "x_sun") : look.icons.equals("solid") ? Icons.of("solid", "autobright") : R.drawable.ic_brightness_auto); mark(auto, on); }
    private void byHand(boolean on) {
        Actions.toast(c, on ? ui.t("Система не дала включить тёмную тему, включи её здесь", "The system refused the dark theme, turn it on here")
                : ui.t("Тёмную тему включило расписание, выключить её можно только здесь", "The schedule turned the dark theme on, it can only be turned off here"));
        refused("x_dark");
    }
    /** The system does not let apps switch it: its own screen is one tap away. */
    private void refused(String id) { Context a = c.getApplicationContext(); host.leave(() -> Actions.settings(a, id)); }
    private void go(Intent i) { Context a = c.getApplicationContext(); host.leave(() -> Actions.open(a, i)); }

    /** The picture at the start opens the system settings of the slider. */
    private LinearLayout row(String icon, String settings, Kind k) {
        LinearLayout r = ui.row(); bottom.addView(r, new LinearLayout.LayoutParams(-1, -2));
        ImageView v = ui.icon(Icons.of(look.icons, icon), text, 48); v.setPadding(ui.dp(13), ui.dp(13), ui.dp(13), ui.dp(13));
        v.setContentDescription(k.title(c) + ui.t(": настройки", ": settings")); ui.press(v, ui.dp(24), () -> refused(settings)); v.setOnLongClickListener(x -> { refused(settings); return true; });
        r.addView(v); return r;
    }
    private LinearLayout.LayoutParams slot() { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ui.dp(48), 1); p.setMargins(ui.dp(6), 0, ui.dp(4), 0); return p; }
    private View track(SeekBar s) {
        FrameLayout f = new FrameLayout(c); Plate back = new Plate(c, look, dark).round(ui.dp(look.inner(20))); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, ui.dp(40), Gravity.CENTER_VERTICAL); f.addView(back, p);
        FrameLayout in = new FrameLayout(c); in.addView(s, new FrameLayout.LayoutParams(-1, ui.dp(48), Gravity.CENTER)); f.addView(in, new FrameLayout.LayoutParams(-1, -1)); return f;
    }
    /** A thick capsule of the same material as the tiles; the filled part looks like a tile that is on. */
    private SeekBar bar(String name, int min, int max, Ui.Slide cb) {
        SeekBar s = new SeekBar(c); s.setMin(min); s.setMax(max); s.setContentDescription(name); s.setSplitTrack(false); s.setThumb(null); s.setBackground(null); s.setPadding(0, 0, 0, 0);
        android.graphics.drawable.GradientDrawable full = Ui.round(look.on(c, dark), ui.dp(look.inner(20))); android.graphics.drawable.ClipDrawable part = new android.graphics.drawable.ClipDrawable(full, Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL);
        android.graphics.drawable.LayerDrawable all = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{part}); all.setId(0, android.R.id.progress); s.setProgressDrawable(all); s.setMinHeight(ui.dp(40)); s.setMaxHeight(ui.dp(40));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int v, boolean user) { if (user) try { cb.on(v); } catch (RuntimeException e) { Log.w("PillTap", name, e); } }
            public void onStartTrackingTouch(SeekBar b) { held = true; } public void onStopTrackingTouch(SeekBar b) { held = false; }
        });
        return s;
    }

    /** Round button of the same material as the tiles. */
    private static final class Toggle extends FrameLayout { Plate plate; ImageView icon; Toggle(Context c) { super(c); } }
    private Toggle toggle(String icon, String name, String settings) {
        Toggle v = new Toggle(c); v.addView(v.plate = new Plate(c, look, dark), new FrameLayout.LayoutParams(-1, -1)); v.icon = ui.icon(Icons.of(look.icons, icon), text, 48); v.icon.setPadding(ui.dp(13), ui.dp(13), ui.dp(13), ui.dp(13)); v.addView(v.icon, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)); p.setMarginStart(ui.dp(6)); v.setLayoutParams(p); v.setContentDescription(name); ui.press(v, ui.dp(24), () -> { });
        v.setOnLongClickListener(x -> { refused(settings); return true; }); Panel.holdLabel(v); return v;
    }
    private void mark(Toggle v, boolean on) {
        v.plate.on(on); v.icon.setImageTintList(ColorStateList.valueOf(on ? look.ink(c, dark) : text));
        v.setSelected(on); v.setStateDescription(on ? ui.t("Включено", "On") : ui.t("Выключено", "Off"));
    }

    // --- current track
    private LinearLayout track; private ImageView art, back, play, next; private TextView song, artist; private MediaController now;
    private final MediaSessionManager.OnActiveSessionsChangedListener changed = this::pick;
    private final MediaController.Callback heard = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { show(); }
        @Override public void onMetadataChanged(MediaMetadata m) { show(); }
        @Override public void onSessionDestroyed() { follow(null); show(); }
    };
    private MediaSessionManager sessions() { return c.getSystemService(MediaSessionManager.class); }
    private ComponentName listener() { return new ComponentName(c, Notes.class); }

    private void player() {
        track = ui.row(); track.setPadding(0, 0, 0, ui.dp(6)); track.setVisibility(View.GONE); top.addView(track);
        LinearLayout open = ui.row(); open.setMinimumHeight(ui.dp(48)); art = new ImageView(c); art.setScaleType(ImageView.ScaleType.CENTER_CROP); art.setBackground(Ui.round(look.tile(c, dark), ui.dp(look.inner(10)))); art.setClipToOutline(true);
        open.addView(art, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44))); LinearLayout names = ui.column(); names.setPadding(ui.dp(10), 0, ui.dp(4), 0);
        names.addView(song = line(ui.bold("", 14, text))); names.addView(artist = line(ui.text("", 12, text))); open.addView(names, Ui.fill()); track.addView(open, Ui.fill());
        ui.press(open, ui.dp(10), () -> { android.app.PendingIntent p = now == null ? null : now.getSessionActivity(); String pkg = now == null ? null : now.getPackageName(); Context a = c.getApplicationContext();
            host.leave(() -> { if ((p == null || !Notes.send(p)) && pkg != null) Actions.run(a, "app:" + pkg); }); });
        track.addView(back = skip("back", ui.t("Предыдущий трек", "Previous track"), () -> now.getTransportControls().skipToPrevious()));
        track.addView(play = skip("x_pause", ui.t("Пауза", "Pause"), () -> { if (playing(now)) now.getTransportControls().pause(); else now.getTransportControls().play(); }));
        track.addView(next = skip("next", ui.t("Следующий трек", "Next track"), () -> now.getTransportControls().skipToNext()));
        try { pick(sessions().getActiveSessions(listener())); } catch (SecurityException e) { Log.w("PillTap", "no sessions", e); }
    }
    private static TextView line(TextView v) { v.setSingleLine(true); v.setEllipsize(TextUtils.TruncateAt.END); return v; }
    private ImageView skip(String icon, String name, Runnable run) {
        ImageView v = ui.icon(Icons.of(look.icons, icon), text, 48); v.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12)); v.setContentDescription(name); ui.press(v, ui.dp(24), () -> { if (now != null) run.run(); }); return v;
    }

    private static boolean playing(MediaController m) {
        PlaybackState s = m.getPlaybackState(); if (s == null) return false;
        int n = s.getState(); return n == PlaybackState.STATE_PLAYING || n == PlaybackState.STATE_BUFFERING || n == PlaybackState.STATE_CONNECTING;
    }
    private static String title(MediaController m) {
        MediaMetadata d = m.getMetadata(); CharSequence s = d == null ? null : d.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE); if (d != null && TextUtils.isEmpty(s)) s = d.getText(MediaMetadata.METADATA_KEY_TITLE);
        return s == null ? "" : s.toString();
    }
    /** Something that plays wins; otherwise the first paused player that knows its track. */
    static MediaController choose(List<MediaController> all) {
        MediaController rest = null;
        if (all != null) for (MediaController m : all) {
            if (playing(m)) return m;
            PlaybackState s = m.getPlaybackState(); if (rest == null && s != null && s.getState() == PlaybackState.STATE_PAUSED && !title(m).isEmpty()) rest = m;
        }
        return rest;
    }
    private void pick(List<MediaController> all) { follow(choose(all)); show(); }
    private void follow(MediaController m) { if (now != null) now.unregisterCallback(heard); now = m; if (m != null) m.registerCallback(heard, main); }

    private void show() {
        int was = track.getVisibility(); track.setVisibility(now == null ? View.GONE : View.VISIBLE);
        if (now != null) {
            String name = title(now), app = Actions.title(c, "app:" + now.getPackageName()); MediaMetadata d = now.getMetadata(); String by = d == null ? null : d.getString(MediaMetadata.METADATA_KEY_ARTIST);
            song.setText(name.isEmpty() ? app : name); artist.setText(!TextUtils.isEmpty(by) ? by : name.isEmpty() ? "" : app); artist.setVisibility(artist.length() == 0 ? View.GONE : View.VISIBLE);
            Bitmap b = d == null ? null : d.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART); if (b == null && d != null) b = d.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (b != null) art.setImageBitmap(b); else try { art.setImageDrawable(c.getPackageManager().getApplicationIcon(now.getPackageName())); } catch (Exception e) { art.setImageDrawable(null); }
            boolean on = playing(now); play.setImageResource(Icons.of(look.icons, on ? "x_pause" : "x_go")); play.setContentDescription(on ? ui.t("Пауза", "Pause") : ui.t("Продолжить", "Play"));
            can(back, PlaybackState.ACTION_SKIP_TO_PREVIOUS); can(next, PlaybackState.ACTION_SKIP_TO_NEXT);
        }
        if (was != track.getVisibility()) host.resized();
    }
    /** A video or a podcast may have nothing to skip to. */
    private void can(View v, long action) {
        PlaybackState s = now.getPlaybackState(); boolean ok = s != null && (s.getActions() & action) != 0; v.setEnabled(ok); v.setAlpha(ok ? 1 : .38f);
    }
}
