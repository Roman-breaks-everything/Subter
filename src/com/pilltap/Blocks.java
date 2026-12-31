package com.pilltap;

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
        BRIGHTNESS(Actions.Need.SETTINGS, "Яркость", "Brightness", "Ползунок, тёмная тема и режим чтения", "Slider, dark theme and reading mode");
        final Actions.Need need; private final String ru, en, aboutRu, aboutEn;
        Kind(Actions.Need need, String ru, String en, String aboutRu, String aboutEn) { this.need = need; this.ru = ru; this.en = en; this.aboutRu = aboutRu; this.aboutEn = aboutEn; }
        String title(Context c) { return Lang.t(c, ru, en); }
        String about(Context c) { return Lang.t(c, aboutRu, aboutEn); }
        boolean on(Context c) { return on(Actions.prefs(c)); }
        boolean on(SharedPreferences p) { return p.getBoolean("block_" + name(), true); }
        void set(Context c, boolean on) { set(Actions.prefs(c), on); }
        void set(SharedPreferences p, boolean on) { p.edit().putBoolean("block_" + name(), on).apply(); }
    }
    interface Host { /** Closes the menu, then runs. */ void leave(Runnable then); /** The height has changed. */ void resized(); /** Brightness at once, 0..1, or -1 to leave it to the phone: the system itself goes to a new value for many seconds. */ void shine(float level); }

    private final Ui ui; private final Look look; private final boolean dark; private final Host host; private final Context c;
    private final int text, accent; final LinearLayout top, bottom;
    private final Handler main = new Handler(Looper.getMainLooper());

    Blocks(Ui ui, Look look, boolean dark, Host host, SharedPreferences p) {
        this.ui = ui; this.look = look; this.dark = dark; this.host = host; c = ui.c;
        text = look.text(dark); accent = look.mark(c, dark); top = ui.column(); bottom = ui.column();
        top.setPadding(ui.dp(12), 0, ui.dp(4), 0); bottom.setPadding(ui.dp(12), 0, ui.dp(12), 0);
        if (Kind.MUSIC.on(p)) { if (Actions.granted(c, Actions.Need.NOTES)) player(); else ask(); }
        if (Kind.VOLUME.on(p)) volume();
        if (Kind.BRIGHTNESS.on(p)) brightness();
    }
    boolean empty() { return bottom.getChildCount() == 0 && (top.getChildCount() == 0 || track != null && track.getVisibility() != View.VISIBLE); }
    /** The track cannot be read without notification access: one line says so and leads to the permission. */
    private void ask() {
        TextView t = ui.text(ui.t("«Сейчас играет»: нужен доступ к уведомлениям", "Now playing needs notification access"), 14, text); t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(ui.dp(48)); t.setPadding(ui.dp(4), 0, ui.dp(4), 0);
        ui.press(t, ui.dp(12), () -> go(Actions.request(c, Actions.Need.NOTES))); top.addView(t, new LinearLayout.LayoutParams(-1, -2));
    }

    /** Listening only while the menu is on screen. */
    void start() {
        c.getContentResolver().registerContentObserver(Settings.System.CONTENT_URI, true, watch); read();
        if (track != null) try { sessions().addOnActiveSessionsChangedListener(changed, listener()); pick(sessions().getActiveSessions(listener())); } catch (SecurityException e) { Log.w("PillTap", "no sessions", e); }
    }
    void stop() {
        c.getContentResolver().unregisterContentObserver(watch);
        if (track != null) { sessions().removeOnActiveSessionsChangedListener(changed); follow(null); }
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
        FrameLayout f = new FrameLayout(c); Plate back = new Plate(c, look, dark).round(ui.dp(20)); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, ui.dp(40), Gravity.CENTER_VERTICAL); f.addView(back, p);
        FrameLayout in = new FrameLayout(c); in.addView(s, new FrameLayout.LayoutParams(-1, ui.dp(48), Gravity.CENTER)); f.addView(in, new FrameLayout.LayoutParams(-1, -1)); return f;
    }
    /** A thick capsule of the same material as the tiles; the filled part looks like a tile that is on. */
    private SeekBar bar(String name, int min, int max, Ui.Slide cb) {
        SeekBar s = new SeekBar(c); s.setMin(min); s.setMax(max); s.setContentDescription(name); s.setSplitTrack(false); s.setThumb(null); s.setBackground(null); s.setPadding(0, 0, 0, 0);
        android.graphics.drawable.GradientDrawable full = Ui.round(look.on(c, dark), ui.dp(20)); android.graphics.drawable.ClipDrawable part = new android.graphics.drawable.ClipDrawable(full, Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL);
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
        LinearLayout open = ui.row(); open.setMinimumHeight(ui.dp(48)); art = new ImageView(c); art.setScaleType(ImageView.ScaleType.CENTER_CROP); art.setBackground(Ui.round(look.tile(c, dark), ui.dp(10))); art.setClipToOutline(true);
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
