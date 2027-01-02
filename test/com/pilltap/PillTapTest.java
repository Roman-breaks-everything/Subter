package com.pilltap;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.*;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.*;
import android.content.pm.*;
import android.media.AudioManager;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import com.xiaomi.voiceassistant.VoiceService;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class PillTapTest {
    static final String CLAUDE = "com.anthropic.claude";
    Application app;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication(); Actions.prefs(app).edit().putString("lang", "ru").putString("double", "app:" + CLAUDE).commit(); blocks(false); Menu.live = null; Menu.closed = 0; Overlay.hinted = false;
        Settings.System.putInt(app.getContentResolver(), Modes.READING, 0); // as on HyperOS, where the reading mode exists
        installApp(CLAUDE); installApp("com.a"); installApp("com.b"); installHome("com.home");
    }

    void blocks(boolean on) { for (Blocks.Kind k : Blocks.Kind.values()) k.set(app, on); }
    void installApp(String pkg) { install(pkg, Intent.CATEGORY_LAUNCHER); }
    void installHome(String pkg) { install(pkg, Intent.CATEGORY_HOME); }
    void install(String pkg, String category) {
        ShadowPackageManager pm = shadowOf(app.getPackageManager());
        PackageInfo p = new PackageInfo(); p.packageName = pkg; p.applicationInfo = new ApplicationInfo();
        p.applicationInfo.packageName = pkg; p.applicationInfo.name = pkg; pm.installPackage(p);
        pm.setApplicationIcon(pkg, new android.graphics.drawable.ColorDrawable(0));
        ComponentName c = new ComponentName(pkg, pkg + ".Main"); pm.addActivityIfNotPresent(c);
        IntentFilter f = new IntentFilter(Intent.ACTION_MAIN); f.addCategory(category); f.addCategory(Intent.CATEGORY_DEFAULT);
        pm.addIntentFilterForActivity(c, f);
    }

    /** Long enough for the animation, the pause and the action after it. */
    static void settle() { ShadowLooper.idleMainLooper(3, java.util.concurrent.TimeUnit.SECONDS); }
    Intent started() { return shadowOf(app).getNextStartedActivity(); }
    void tap(Intent i) { Robolectric.buildService(VoiceService.class, i).create().startCommand(0, 1); }
    static Intent gesture(String type) { return new Intent(Intent.ACTION_ASSIST).putExtra("triggerType", type); }

    // --- the launcher side
    @Test public void doubleTapOpensTheChosenApp() {
        tap(gesture("NavDoubleClick")); assertEquals(CLAUDE, started().getComponent().getPackageName());
    }
    @Test public void doubleTapRecognisedByStartKeyOnly() {
        tap(new Intent().putExtra("voice_assist_start_from_key", "double_click_full_screen_gesture_line"));
        assertEquals(CLAUDE, started().getComponent().getPackageName());
    }
    @Test public void otherTriggersAndNullDoNothing() {
        tap(gesture("NavLongPress")); tap(new Intent()); tap(null); assertNull(started());
    }
    @Test public void chosenActionIsUsed() {
        Actions.prefs(app).edit().putString("double", "app:com.b").commit();
        tap(gesture("NavDoubleClick")); assertEquals("com.b", started().getComponent().getPackageName());
    }
    @Test public void removedAppDoesNotCrash() {
        Actions.prefs(app).edit().putString("double", "app:gone").commit();
        tap(gesture("NavDoubleClick")); assertNull(started());
        assertEquals("Приложение не установлено", ShadowToast.getTextOfLatestToast());
    }
    @Test public void serviceStopsItself() {
        Service s = Robolectric.buildService(VoiceService.class, gesture("NavDoubleClick")).create().startCommand(0, 1).get();
        assertTrue(shadowOf(s).isStoppedBySelf());
    }

    // --- permissions
    @Test public void missingPermissionOpensItsOwnScreen() {
        special(AppOpsManager.MODE_IGNORED);
        Map<String, String> want = new LinkedHashMap<>();
        want.put("rotate", Settings.ACTION_MANAGE_WRITE_SETTINGS); want.put("dnd", Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
        want.put("prev", Settings.ACTION_USAGE_ACCESS_SETTINGS); want.put("clear", Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
        want.put("lock", android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
        for (Map.Entry<String, String> e : want.entrySet()) {
            Actions.run(app, e.getKey()); Intent i = started();
            assertNotNull(e.getKey(), i); assertEquals(e.getKey(), e.getValue(), i.getAction());
        }
    }
    @Test public void everyFreeActionRunsWithoutFailure() {
        for (Map.Entry<String, Actions.Info> e : Actions.ALL.entrySet()) if (e.getValue().need == Actions.Need.NONE) {
            ShadowToast.reset(); Actions.run(app, e.getKey());
            String t = ShadowToast.getTextOfLatestToast();
            assertFalse(e.getKey() + ": " + t, t != null && (t.startsWith("Не получилось") || t.startsWith("Действие")));
        }
    }

    // --- actions
    @Test public void autoRotateFlipsBothWays() {
        shadowOf(app.getSystemService(AppOpsManager.class)).setMode(AppOpsManager.OPSTR_WRITE_SETTINGS,
                android.os.Process.myUid(), app.getPackageName(), AppOpsManager.MODE_ALLOWED);
        ContentResolver r = app.getContentResolver(); Settings.System.putInt(r, Settings.System.ACCELEROMETER_ROTATION, 1);
        Actions.run(app, "rotate"); assertEquals(0, Settings.System.getInt(r, Settings.System.ACCELEROMETER_ROTATION, -1));
        Actions.run(app, "rotate"); assertEquals(1, Settings.System.getInt(r, Settings.System.ACCELEROMETER_ROTATION, -1));
    }
    @Test public void ringerCyclesThroughThreeModes() {
        shadowOf(app.getSystemService(NotificationManager.class)).setNotificationPolicyAccessGranted(true);
        AudioManager a = app.getSystemService(AudioManager.class); a.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
        int[] want = {AudioManager.RINGER_MODE_VIBRATE, AudioManager.RINGER_MODE_SILENT, AudioManager.RINGER_MODE_NORMAL};
        for (int w : want) { Actions.run(app, "silent"); assertEquals(w, a.getRingerMode()); }
    }
    @Test public void dndTurnsOnAndOff() {
        NotificationManager n = app.getSystemService(NotificationManager.class); shadowOf(n).setNotificationPolicyAccessGranted(true);
        n.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
        Actions.run(app, "dnd"); assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, n.getCurrentInterruptionFilter());
        Actions.run(app, "dnd"); assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, n.getCurrentInterruptionFilter());
    }
    void used(String... pkgs) {
        shadowOf(app.getSystemService(AppOpsManager.class)).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), app.getPackageName(), AppOpsManager.MODE_ALLOWED);
        ShadowUsageStatsManager u = shadowOf(app.getSystemService(UsageStatsManager.class));
        long t = System.currentTimeMillis() - 60_000;
        for (String p : pkgs) u.addEvent(p, t += 1000, UsageEvents.Event.ACTIVITY_RESUMED);
    }
    @Test public void previousAppSkipsLauncherAndRepeats() {
        used("com.a", "com.home", "com.b", "com.home", "com.b", "com.home", "com.miui.voiceassist");
        Actions.run(app, "prev"); assertEquals("com.a", started().getComponent().getPackageName());
    }
    @Test public void previousAppWithoutHistoryOnlyTells() {
        used("com.a"); Actions.run(app, "prev"); assertNull(started());
    }
    @Test public void appInfoIsForTheForegroundApp() {
        used("com.a", "com.b"); Actions.run(app, "info"); assertEquals("package:com.b", started().getDataString());
    }
    @Test public void unknownActionDoesNotCrash() { Actions.run(app, "torch"); Actions.run(app, ""); }

    // --- menu
    GridLayout grid(Activity a) { return ((MenuActivity) a).panel.grid; }
    MenuActivity openMenu(String items) {
        if (items != null) Actions.prefs(app).edit().putString("menu", items).commit();
        return Robolectric.buildActivity(MenuActivity.class).setup().get();
    }
    @Test public void menuShowsDefaults() { assertTrue(grid(openMenu(null)).getChildCount() >= 6); }
    @Test public void defaultTilesHaveNoPause() { Actions.prefs(app).edit().remove("menu").commit(); assertFalse("the Now playing line already has a pause", Actions.menu(app).contains("play")); assertTrue(Actions.menu(app).contains("prev")); }
    @Test public void menuTapRunsActionAndCloses() {
        MenuActivity m = openMenu("app:com.b"); grid(m).getChildAt(0).performClick(); settle(); assertTrue(m.isFinishing()); assertEquals("com.b", started().getComponent().getPackageName());
    }
    @Test public void menuSurvivesEmptyUnknownAndRemoved() {
        MenuActivity empty = openMenu(""); assertTrue(empty.isFinishing());
        assertEquals(SettingsActivity.class.getName(), started().getComponent().getClassName());
        assertEquals(1, grid(openMenu("torch,app:gone,,play")).getChildCount());
    }

    // --- beside the tiles
    android.media.session.MediaSession music(boolean playing) {
        shadowOf(app.getSystemService(NotificationManager.class)).setNotificationListenerAccessGranted(new ComponentName(app, Notes.class), true);
        android.media.session.MediaSession s = new android.media.session.MediaSession(app, "t"); android.media.session.MediaController m = s.getController();
        ShadowMediaController sm = shadowOf(m); sm.setPackageName("com.a"); state(m, playing);
        sm.setMetadata(new android.media.MediaMetadata.Builder().putString(android.media.MediaMetadata.METADATA_KEY_TITLE, "Песня").putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, "Группа").build());
        shadowOf(app.getSystemService(android.media.session.MediaSessionManager.class)).addController(m); return s;
    }
    static void state(android.media.session.MediaController m, boolean playing) {
        shadowOf(m).setPlaybackState(new android.media.session.PlaybackState.Builder().setActions(android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT)
                .setState(playing ? android.media.session.PlaybackState.STATE_PLAYING : android.media.session.PlaybackState.STATE_PAUSED, 0, 1).build());
    }
    SeekBar bar(View v, String name) { if (v instanceof SeekBar && name.contentEquals(v.getContentDescription())) return (SeekBar) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { SeekBar b = bar(((ViewGroup) v).getChildAt(i), name); if (b != null) return b; } return null; }
    void slide(SeekBar b, int to) { // as a finger does: the listener hears user == true
        shadowOf(b).getOnSeekBarChangeListener().onProgressChanged(b, to, true);
    }
    @Test public void musicRowShowsTheTrackAndSkips() {
        blocks(true); music(true); MenuActivity m = openMenu("play"); assertTrue(texts(page(m)).contains("Песня")); assertTrue(texts(page(m)).contains("Группа"));
        assertNotNull(find(page(m), "Пауза")); assertTrue(find(page(m), "Следующий трек").isEnabled()); assertFalse(find(page(m), "Предыдущий трек").isEnabled());
        press(page(m), "Следующий трек"); assertFalse("the menu stays", m.isFinishing()); press(page(m), "Песня"); assertTrue(m.isFinishing());
        settle(); assertEquals("com.a", started().getComponent().getPackageName());
    }
    @Test public void musicRowIsHiddenWithoutMusicOrPermission() {
        blocks(true); MenuActivity m = openMenu("play"); assertNull(find(page(m), "Следующий трек"));
        shadowOf(app.getSystemService(NotificationManager.class)).setNotificationListenerAccessGranted(new ComponentName(app, Notes.class), true);
        assertNull(find(page(openMenu("play")), "Следующий трек"));
    }
    @Test public void pausedTrackCanBeResumed() { blocks(true); music(false); assertNotNull(find(page(openMenu("play")), "Продолжить")); }
    @Test public void slidersChangeVolumeAndBrightness() {
        blocks(true); special(AppOpsManager.MODE_ALLOWED); MenuActivity m = openMenu("home"); AudioManager a = app.getSystemService(AudioManager.class);
        slide(bar(page(m), "Громкость"), 3); assertEquals(3, a.getStreamVolume(AudioManager.STREAM_MUSIC));
        slide(bar(page(m), "Яркость"), 1000); assertEquals(255, Settings.System.getInt(app.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 0));
        slide(bar(page(m), "Яркость"), 0); assertEquals(1, Settings.System.getInt(app.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 0)); assertFalse(m.isFinishing());
        slide(bar(page(m), "Яркость"), 500); assertEquals("at once", (Modes.brightness(500) - 1) / 254f, m.getWindow().getAttributes().screenBrightness, .001);
    }
    @Test public void autoBrightnessIsShownAndSwitched() {
        blocks(true); special(AppOpsManager.MODE_ALLOWED); Modes.setAuto(app, true); MenuActivity m = openMenu("home"); View v = find(page(m), "Автояркость"); assertTrue(v.isSelected()); assertEquals("Включено", v.getStateDescription());
        slide(bar(page(m), "Яркость"), 500); v.performClick(); assertFalse(Modes.auto(app)); assertFalse(v.isSelected()); assertEquals(-1, m.getWindow().getAttributes().screenBrightness, 0); v.performClick(); assertTrue(Modes.auto(app)); assertFalse(m.isFinishing());
        special(AppOpsManager.MODE_IGNORED); v.performClick(); settle(); assertTrue(m.isFinishing()); assertEquals(Settings.ACTION_MANAGE_WRITE_SETTINGS, started().getAction());
    }
    @Test public void switchTilesShowTheirState() {
        special(AppOpsManager.MODE_ALLOWED); NotificationManager n = app.getSystemService(NotificationManager.class); shadowOf(n).setNotificationPolicyAccessGranted(true); AudioManager a = app.getSystemService(AudioManager.class); ContentResolver r = app.getContentResolver();
        for (String shape : new String[]{"circle", "none"}) for (boolean on : new boolean[]{true, false}) {
            Actions.prefs(app).edit().putString("shape", shape).commit(); Settings.System.putInt(r, Settings.System.ACCELEROMETER_ROTATION, on ? 1 : 0); Modes.setAuto(app, on);
            n.setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_PRIORITY : NotificationManager.INTERRUPTION_FILTER_ALL); a.setRingerMode(on ? AudioManager.RINGER_MODE_VIBRATE : AudioManager.RINGER_MODE_NORMAL);
            GridLayout g = grid(openMenu("rotate,dnd,autobright,silent,home")); for (int i = 0; i < 4; i++) { assertEquals(shape + i, on, g.getChildAt(i).isSelected()); assertNotNull(g.getChildAt(i).getStateDescription()); }
            assertFalse(g.getChildAt(4).isSelected()); assertNull(g.getChildAt(4).getStateDescription()); assertTrue(texts(g.getChildAt(3)).contains(on ? "Вибрация" : "Звук включён"));
        }
        a.setRingerMode(AudioManager.RINGER_MODE_SILENT); assertTrue(texts(grid(openMenu("silent"))).contains("Без звука"));
    }
    @Test public void brightnessCurveGoesThereAndBack() {
        int last = 0; for (int i = 0; i <= 1000; i++) { int v = Modes.brightness(i); assertTrue(v >= last && v >= 1 && v <= 255); last = v; }
        for (int v = 1; v <= 255; v++) assertEquals(v, Modes.brightness(Modes.slider(v)), 1);
    }
    @Test public void brightnessWithoutPermissionAsksForIt() {
        blocks(true); special(AppOpsManager.MODE_IGNORED); MenuActivity m = openMenu("home"); assertNull(bar(page(m), "Яркость")); press(page(m), "Разрешить менять яркость");
        settle(); assertEquals(Settings.ACTION_MANAGE_WRITE_SETTINGS, started().getAction());
    }
    @Test public void darkThemeSwitchesBothWays() {
        blocks(true); UiModeManager u = app.getSystemService(UiModeManager.class); MenuActivity m = openMenu("home"); press(page(m), "Тёмная тема");
        assertEquals(UiModeManager.MODE_NIGHT_YES, u.getNightMode()); assertFalse(m.isFinishing()); assertTrue(Modes.setDark(app, false)); assertEquals(UiModeManager.MODE_NIGHT_NO, u.getNightMode());
    }
    @Test public void redrawForDarkThemeKeepsTheMenu() {
        blocks(true); org.robolectric.android.controller.ActivityController<MenuActivity> k = Robolectric.buildActivity(MenuActivity.class).setup();
        k.recreate(); assertFalse(k.get().isFinishing()); assertNotNull(find(page(k.get()), "Тёмная тема"));
    }
    @Test public void readingModeSwitchesWhenTheSystemAllows() {
        blocks(true); special(AppOpsManager.MODE_ALLOWED); MenuActivity m = openMenu("home"); press(page(m), "Режим чтения"); assertTrue(Modes.reading(app)); assertTrue(find(page(m), "Режим чтения").isSelected());
        press(page(m), "Режим чтения"); assertFalse(Modes.reading(app));
    }
    @Test public void readingModeIsOnlyWhereTheSystemHasIt() {
        blocks(true); special(AppOpsManager.MODE_ALLOWED); assertNotNull(find(page(openMenu("home")), "Режим чтения"));
        android.provider.Settings.System.putString(app.getContentResolver(), Modes.READING, null); assertFalse(Modes.hasReading(app));
        MenuActivity m = openMenu("home"); assertNull("plain Android has no reading mode", find(page(m), "Режим чтения")); assertNotNull(find(page(m), "Тёмная тема"));
    }
    @Test public void nowPlayingAsksForNotificationAccess() {
        blocks(true); MenuActivity m = openMenu("home"); assertTrue(texts(page(m)).contains("«Сейчас играет»: нужен доступ к уведомлениям"));
        press(page(m), "«Сейчас играет»"); settle(); assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, started().getAction());
        Blocks.Kind.MUSIC.set(app, false); assertFalse("no line when the block is off", texts(page(openMenu("home"))).contains("«Сейчас играет»: нужен доступ к уведомлениям"));
        Blocks.Kind.MUSIC.set(app, true); music(false); assertFalse("no line once access is given", texts(page(openMenu("home"))).contains("«Сейчас играет»: нужен доступ к уведомлениям"));
    }
    @Test public void threeButtonsAreNamedOnTheZoneScreen() {
        android.content.ContentResolver r = app.getContentResolver(); assertFalse("unknown navigation says nothing", Strip.buttons(app));
        Settings.Secure.putInt(r, "navigation_mode", 2); assertFalse(Strip.buttons(app)); assertFalse(shows(zone(), "Сейчас включены три кнопки"));
        Settings.Secure.putInt(r, "navigation_mode", 0); assertTrue(Strip.buttons(app)); assertTrue(shows(zone(), "Сейчас включены три кнопки"));
        Settings.Global.putInt(r, "force_fsg_nav_bar", 1); assertFalse("HyperOS gestures", Strip.buttons(app));
    }
    @Test public void holdingATileOpensItsSettings() {
        MenuActivity m = openMenu("app:com.b,bt"); assertTrue(grid(m).getChildAt(0).performLongClick()); settle(); assertTrue(m.isFinishing());
        Intent i = started(); assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, i.getAction()); assertEquals("package:com.b", i.getDataString()); assertNull(started());
        for (String id : Actions.ALL.keySet()) if (!id.equals("camera") && !id.equals("timer")) assertTrue(id + " has only the general screen", Actions.settingsOf(app, id).size() > 1);
    }
    void answers(String pkg, String action) {
        installApp(pkg); IntentFilter f = new IntentFilter(action); f.addCategory(Intent.CATEGORY_DEFAULT);
        try { shadowOf(app.getPackageManager()).addIntentFilterForActivity(new ComponentName(pkg, pkg + ".Main"), f); } catch (Exception e) { throw new RuntimeException(e); }
    }
    @Test public void cameraAndAssistantOpenWithoutAsking() {
        answers("org.codeaurora.snapcam", android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA); answers("com.android.camera", android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
        Actions.run(app, "camera"); assertEquals("com.android.camera", started().getPackage()); assertEquals("package:com.android.camera", Actions.settingsOf(app, "camera").get(0).getDataString());
        answers("com.a", Intent.ACTION_ASSIST); answers("com.b", Intent.ACTION_ASSIST); Settings.Secure.putString(app.getContentResolver(), "assistant", "com.b/com.b.Main"); Actions.run(app, "assist"); assertEquals("com.b", started().getPackage());
    }
    @Test public void holdingFallsBackWhenTheScreenIsAbsent() {
        shadowOf(app).checkActivities(true); shadowOf(app.getPackageManager()).addActivityIfNotPresent(new ComponentName("s", "s.S"));
        IntentFilter f = new IntentFilter(Settings.ACTION_DISPLAY_SETTINGS); f.addCategory(Intent.CATEGORY_DEFAULT);
        try { shadowOf(app.getPackageManager()).addIntentFilterForActivity(new ComponentName("s", "s.S"), f); } catch (Exception e) { throw new RuntimeException(e); }
        Actions.settings(app, "x_read"); assertEquals(Settings.ACTION_DISPLAY_SETTINGS, started().getAction()); Actions.settings(app, "bt"); assertEquals("Не получилось открыть настройки", ShadowToast.getTextOfLatestToast());
    }
    @Test public void blocksAreTurnedOffInSettings() {
        blocks(true); special(AppOpsManager.MODE_IGNORED); SettingsActivity s = settings(); assertTrue(texts(page(s)).contains("Рядом с плитками"));
        Blocks.Kind.VOLUME.set(app, false); MenuActivity m = openMenu("home"); assertNull(bar(page(m), "Громкость")); assertNotNull(find(page(m), "Режим чтения"));
        for (Blocks.Kind k : Blocks.Kind.values()) k.set(app, false); s = settings(); press(page(s), "Ползунок звука"); assertTrue(Blocks.Kind.VOLUME.on(Draft.of(app)));
        press(page(s), "Ползунок звука"); assertFalse(Blocks.Kind.VOLUME.on(Draft.of(app))); press(page(s), "Ползунок, тёмная"); assertTrue(Blocks.Kind.BRIGHTNESS.on(Draft.of(app))); assertTrue(texts(sheet()).contains("Нужно разрешение Android"));
    }

    // --- settings
    List<String> texts(View v) {
        List<String> r = new ArrayList<>();
        if (v instanceof TextView) r.add(((TextView) v).getText().toString());
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) r.addAll(texts(((ViewGroup) v).getChildAt(i)));
        return r;
    }
    /** Smallest clickable view that shows or announces the text. */
    View find(View v, String start) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View f = find(((ViewGroup) v).getChildAt(i), start); if (f != null) return f; }
        if (!v.hasOnClickListeners()) return null;
        if (v.getContentDescription() != null && v.getContentDescription().toString().startsWith(start)) return v;
        for (String t : texts(v)) if (t.startsWith(start)) return v;
        return null;
    }
    void press(View root, String start) { View v = find(root, start); assertNotNull(start + " in " + texts(root), v); v.performClick(); ShadowLooper.idleMainLooper(); }
    List<String> menu() { return Actions.menu(Draft.of(app)); }
    Look look() { return Look.of(Draft.of(app)); }
    Activity design() { Draft.drop(app); return Robolectric.buildActivity(DesignActivity.class).setup().get(); }
    SettingsActivity settings() { Draft.drop(app); return Robolectric.buildActivity(SettingsActivity.class).setup().get(); }
    View page(Activity a) { return a.getWindow().getDecorView(); }
    View sheet() { Dialog d = ShadowDialog.getLatestDialog(); assertTrue(d.isShowing()); View v = d.getWindow().getDecorView();
        v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(9000, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1080, 9000); return v; }
    void loaded() throws Exception { for (int i = 0; i < 20; i++) { Thread.sleep(20); ShadowLooper.idleMainLooper(); } }

    @Test public void removingEveryTileWorksAndCanBeUndone() {
        Actions.prefs(app).edit().putString("menu", "play,volume").commit(); SettingsActivity s = settings();
        press(page(s), "Пауза"); press(sheet(), "Убрать"); assertEquals(Arrays.asList("volume"), menu());
        press(page(s), "Отменить"); assertEquals(Arrays.asList("play", "volume"), menu());
        press(page(s), "Пауза"); press(sheet(), "Убрать"); press(page(s), "Громкость"); press(sheet(), "Убрать");
        assertTrue(menu().isEmpty()); assertFalse(texts(page(s)).contains("—"));
    }
    @Test public void tilesMoveByButtons() {
        Actions.prefs(app).edit().putString("menu", "play,volume,home").commit(); SettingsActivity s = settings();
        press(page(s), "Громкость"); press(sheet(), "Подвинуть назад"); assertEquals(Arrays.asList("volume", "play", "home"), menu());
        assertNull(find(sheet(), "Подвинуть назад")); press(sheet(), "Подвинуть вперёд"); press(sheet(), "Подвинуть вперёд");
        assertEquals(Arrays.asList("play", "home", "volume"), menu()); assertNull(find(sheet(), "Подвинуть вперёд"));
    }
    @Test public void pickingDoubleTapActionIsSaved() {
        SettingsActivity s = settings(); press(page(s), CLAUDE); press(sheet(), "Меню с плитками");
        assertEquals("menu", Actions.doubleTap(app)); assertNotNull(find(page(s), "Плитки меню"));
        tap(gesture("NavDoubleClick")); assertEquals(MenuActivity.class.getName(), started().getComponent().getClassName());
    }
    @Test public void severalAppsAreAddedAtOnce() throws Exception {
        Actions.prefs(app).edit().putString("menu", "play,app:com.a").commit(); SettingsActivity s = settings();
        press(page(s), "Добавить"); press(sheet(), "Установленные приложения"); loaded();
        press(sheet(), CLAUDE); press(sheet(), "com.b"); View had = find(sheet(), "com.a"); assertFalse("already in the menu", had != null && texts(had).contains("com.a")); press(sheet(), "Добавить: 2");
        assertEquals(Arrays.asList("play", "app:com.a", "app:" + CLAUDE, "app:com.b"), menu());
    }
    EditText field(View v) { if (v instanceof EditText) return (EditText) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { EditText f = field(((ViewGroup) v).getChildAt(i)); if (f != null) return f; } return null; }
    @Test public void searchFindsActionsAndApps() throws Exception {
        SettingsActivity s = settings(); press(page(s), "Добавить"); loaded();
        field(sheet()).setText("ГРОМК"); View v = sheet(); assertNotNull(find(v, "Громкость")); assertNull(find(v, "Камера"));
        field(sheet()).setText("com.b"); assertNotNull(find(sheet(), "com.b"));
        field(sheet()).setText("zzz"); assertTrue(texts(sheet()).contains("Ничего не нашлось."));
        press(sheet(), "Очистить"); assertNotNull(find(sheet(), "Главный экран"));
    }
    @Test public void choosingActionExplainsItsPermission() {
        special(AppOpsManager.MODE_IGNORED); Actions.prefs(app).edit().putString("menu", "play").commit(); SettingsActivity s = settings();
        press(page(s), "Добавить"); press(sheet(), "Автоповорот"); assertTrue(texts(sheet()).contains("Нужно разрешение Android"));
        press(sheet(), "Открыть"); Intent i = shadowOf(s).getNextStartedActivity(); assertEquals(Settings.ACTION_MANAGE_WRITE_SETTINGS, i.getAction());
    }
    @Test public void permissionListFollowsTheChoice() {
        special(AppOpsManager.MODE_ALLOWED); Actions.prefs(app).edit().putString("menu", "rotate").commit();
        assertTrue(texts(page(settings())).contains("Всё нужное выдано, действия сработают без вопросов."));
        special(AppOpsManager.MODE_IGNORED); assertTrue(texts(page(settings())).contains("Выдать"));
        Actions.prefs(app).edit().putString("menu", "play").commit(); assertTrue(texts(page(settings())).contains("Выбранным действиям разрешения не нужны."));
    }
    @Test public void nameIsSubterEverywhere() {
        assertEquals("Subter", app.getString(com.miui.voiceassist.R.string.app_name));
        for (Activity a : new Activity[]{settings(), Robolectric.buildActivity(AboutActivity.class).setup().get()}) { assertTrue(texts(page(a)).contains("Subter")); for (String t : texts(page(a))) assertFalse(t, t.contains("PillTap") || t.contains("pilltap")); }
    }
    @Test public void languageSwitches() {
        SettingsActivity s = settings(); press(page(s), "Язык"); press(sheet(), "English");
        assertTrue(texts(page(settings())).contains("Settings")); assertEquals("Camera", Actions.title(app, "camera"));
        for (String t : texts(page(settings()))) assertFalse(t, t.matches("(?s).*[А-Яа-я].*"));
    }

    // --- icons of apps
    static android.graphics.drawable.Drawable plain(int color) { return new android.graphics.drawable.ColorDrawable(color); }
    /** A disc in the middle, as a logo. */
    static android.graphics.drawable.Drawable disc(int color) {
        return new android.graphics.drawable.Drawable() { final android.graphics.Paint p = new android.graphics.Paint(1); { p.setColor(color); }
            public void draw(android.graphics.Canvas c) { c.drawCircle(getBounds().exactCenterX(), getBounds().exactCenterY(), getBounds().width() * .16f, p); }
            public void setAlpha(int a) { } public void setColorFilter(android.graphics.ColorFilter f) { } public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; } };
    }
    static int alpha(android.graphics.Bitmap b, float x, float y) { return b.getPixel((int) (b.getWidth() * x), (int) (b.getHeight() * y)) >>> 24; }
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void glyphIsTheDrawingNotThePlate() {
        int[][] pairs = {{0xFFFFFFFF, 0xFF000000}, {0xFF000000, 0xFFFFFFFF}, {0xFF20A060, 0xFFFFFFFF}, {0xFFFFFFFF, 0xFFE03030}, {0xFF808080, 0xFFC05050}};
        for (int[] k : pairs) { android.graphics.Bitmap b = Glyph.make(new android.graphics.drawable.AdaptiveIconDrawable(plain(k[0]), disc(k[1]))); String w = Integer.toHexString(k[0]) + " " + Integer.toHexString(k[1]);
            assertNotNull(w, b); assertTrue(w, alpha(b, .5f, .5f) > 200); assertTrue(w, alpha(b, .04f, .04f) < 40); }
        assertNull("nothing drawn", Glyph.make(new android.graphics.drawable.AdaptiveIconDrawable(plain(0xFF3366FF), plain(0))));
        android.graphics.Bitmap own = Glyph.make(new android.graphics.drawable.AdaptiveIconDrawable(plain(-1), plain(0xFF123456), disc(0xFF000000))); assertTrue(alpha(own, .5f, .5f) > 200); assertTrue(alpha(own, .04f, .04f) < 40);
    }
    @Test public void appIconModeIsKeptPerApp() {
        Actions.prefs(app).edit().putString("menu", "app:com.b,home").commit(); SettingsActivity s = settings(); press(page(s), "com.b"); press(sheet(), "Значок"); press(sheet(), "Буква");
        assertEquals("letter", look().app("com.b")); assertEquals("mono", look().app("com.a")); assertEquals("mono", Look.of(app).app("com.b")); press(page(s), "Меню"); press(page(s), "Сохранить"); assertEquals("letter", Look.of(app).app("com.b"));
        press(page(s), "com.b"); press(sheet(), "Значок"); press(sheet(), "Как у всех"); assertEquals("mono", look().app("com.b"));
        for (String m : new String[]{"mono", "soft", "color"}) { Actions.prefs(app).edit().putString("apps", m).commit(); assertEquals(2, grid(openMenu(null)).getChildCount()); }
    }
    @Test public void solidExtrasAreAppliedAndKept() {
        Actions.prefs(app).edit().putString("style", "solid").putInt("tintShare", 40).putInt("noise", 50).putInt("opacity", 60).putInt("blur", 70).putInt("tileBlur", 30).commit(); Look k = Look.of(app); assertEquals(.24f, k.tint(true), .001);
        MenuActivity m = openMenu("play"); settle(); assertEquals(1, m.panel.getAlpha(), .01); assertEquals(.6f, ((View) grid(m).getParent().getParent()).getAlpha(), .01); assertNotNull(m.panel.grain.getBackground()); assertTrue(find(page(design()), "Свой цвет") != null);
        List<String> t = texts(page(design())); for (String n : new String[]{"Плотность цвета", "Размытие фона", "Размытие под кнопками", "Зерно", "Непрозрачность всей панели"}) assertTrue(n, t.contains(n));
    }

    // --- the window over other apps
    Menu overlay(String items) { ShadowSettings.setCanDrawOverlays(true); Actions.prefs(app).edit().putString("menu", items).commit(); Actions.run(app, "menu"); moment(); return Menu.live; }
    /** Less than the time after which a window without focus gives way to the spare screen: there is no focus in these tests. */
    static void moment() { ShadowLooper.idleMainLooper(400, java.util.concurrent.TimeUnit.MILLISECONDS); }
    @Test public void menuIsAWindowAndNotAScreen() {
        Menu m = overlay("app:com.b,home"); assertNotNull(m); assertNull("no activity, so no card in Recents", started()); assertTrue(m.root.isAttachedToWindow());
        m.panel.grid.getChildAt(0).performClick(); settle(); assertNull(Menu.live); assertFalse(m.root.isAttachedToWindow()); assertEquals("com.b", started().getComponent().getPackageName());
    }
    @Test public void homeAndRecentsCloseTheMenu() {
        for (String why : new String[]{"fs_gesture", "recentapps", "homekey"}) {
            Menu m = overlay("home"); assertNotNull(why, m); app.sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS).putExtra("reason", why)); ShadowLooper.idleMainLooper(); assertNull(why, Menu.live); assertFalse(m.root.isAttachedToWindow()); assertNull(started()); settle();
        }
    }
    @Test public void theWindowIsClosedByTheSecondDoubleTap() {
        Actions.prefs(app).edit().putString("double", "menu").commit(); Menu m = overlay("home"); tap(gesture("NavDoubleClick")); moment(); assertNull(Menu.live); tap(gesture("NavDoubleClick")); assertNotNull(Menu.live); assertNotSame(m, Menu.live);
    }
    @Test public void aHiddenWindowGivesWayToTheScreen() { overlay("home"); settle(); assertNull(Menu.live); assertEquals(MenuActivity.class.getName(), started().getComponent().getClassName()); }
    @Test public void withoutThePermissionTheMenuIsAScreen() { ShadowSettings.setCanDrawOverlays(false); Actions.run(app, "menu"); assertEquals(MenuActivity.class.getName(), started().getComponent().getClassName()); }
    @Test public void onlyOurOwnSystemNoteIsHidden() {
        String t = "com.android.server.wm.AlertWindowNotification - "; assertTrue(Notes.ours("android", t + "com.miui.voiceassist", "com.miui.voiceassist")); assertFalse(Notes.ours("android", t + "com.other", "com.miui.voiceassist")); assertFalse(Notes.ours("android", null, "com.miui.voiceassist")); assertFalse(Notes.ours("com.x", t + "com.miui.voiceassist", "com.miui.voiceassist"));
    }

    // --- draft
    @Test public void nothingChangesUntilSaved() {
        Actions.prefs(app).edit().putString("menu", "play,volume").commit(); SettingsActivity s = settings(); press(page(s), "Меню"); assertFalse(Draft.dirty(app)); assertFalse(find(page(s), "Сохранить").isEnabled());
        press(page(s), "Пауза"); press(sheet(), "Убрать"); assertEquals(Arrays.asList("play", "volume"), Actions.menu(app)); assertTrue(find(page(s), "Сохранить").isEnabled());
        Activity d = Robolectric.buildActivity(DesignActivity.class).setup().get(); press(page(d), "Матовое стекло"); assertEquals("hyper", Look.of(app).style); assertEquals("frost", look().style);
        press(page(d), "Сохранить"); assertEquals("frost", Look.of(app).style); assertEquals(Arrays.asList("volume"), Actions.menu(app)); assertFalse(Draft.dirty(app));
    }
    @Test public void leavingWithoutSavingAsks() {
        SettingsActivity s = settings(); press(page(s), "Автоповорот"); press(sheet(), "Убрать"); Draft.ask(s, new Ui(s), s::finish); press(sheet(), "Не сохранять"); assertTrue(s.isFinishing()); assertFalse(Draft.dirty(app)); assertTrue(menu().contains("rotate"));
        s = settings(); press(page(s), "Автоповорот"); press(sheet(), "Убрать"); Draft.ask(s, new Ui(s), s::finish); press(sheet(), "Сохранить"); assertFalse(Actions.menu(app).contains("rotate"));
    }
    @Test public void trialShowsTheDraftAndRunsNothing() {
        Actions.prefs(app).edit().putString("menu", "app:com.b").commit(); Draft.drop(app); Actions.saveMenu(Draft.of(app), Arrays.asList("home", "volume"));
        MenuActivity m = Robolectric.buildActivity(MenuActivity.class, new Intent().putExtra("trial", DesignActivity.class.getName())).setup().get(); assertEquals(2, grid(m).getChildCount());
        grid(m).getChildAt(0).performClick(); settle(); assertTrue(m.isFinishing()); assertEquals(DesignActivity.class.getName(), started().getComponent().getClassName()); assertNull(started());
        assertEquals(1, grid(openMenu(null)).getChildCount());
    }

    // --- coming and going
    @Test public void everyAnimationEndsInPlace() {
        for (String kind : Motion.KINDS.keySet()) for (int speed : new int[]{50, 300}) {
            Actions.prefs(app).edit().putString("motion", kind).putInt("speed", speed).commit(); MenuActivity m = openMenu("play,home,volume"); settle();
            assertEquals(kind, 0, m.panel.getTranslationY(), .5); assertEquals(1, m.panel.getAlpha(), .01); assertEquals(1, m.panel.getScaleX(), .01); assertEquals(1, m.panel.getScaleY(), .01);
            for (int i = 0; i < 3; i++) { assertEquals(1, grid(m).getChildAt(i).getAlpha(), .01); assertEquals(0, grid(m).getChildAt(i).getTranslationY(), .5); }
            ((View) m.panel.getParent()).performClick(); settle(); assertTrue(kind, m.isFinishing());
        }
    }
    @Test public void secondDoubleTapCloses() {
        Actions.prefs(app).edit().putString("double", "menu").commit(); MenuActivity m = openMenu("play"); tap(gesture("NavDoubleClick")); settle();
        assertTrue(m.isFinishing()); assertNull(started()); assertFalse(Menu.hideOpen());
    }
    void finger(View v, float dx, float dy, int steps, long ms) {
        long t = android.os.SystemClock.uptimeMillis(); for (int i = 0; i <= steps + 1; i++) { float k = Math.min(1f, i / (float) steps);
            MotionEvent e = MotionEvent.obtain(t, t + ms * Math.min(i, steps) / steps, i == 0 ? MotionEvent.ACTION_DOWN : i > steps ? MotionEvent.ACTION_UP : MotionEvent.ACTION_MOVE, 200 + dx * k, 60 + dy * k, 0); v.dispatchTouchEvent(e); e.recycle(); }
    }
    @Test @Config(sdk = 35, qualifiers = "w411dp-h914dp-420dpi") public void pullingDownClosesAndAShortPullDoesNot() {
        MenuActivity m = openMenu("play,home,volume,camera"); settle(); Panel p = m.panel; assertTrue(p.getHeight() > 100);
        finger(p, 0, p.getHeight() * .2f, 10, 900); settle(); assertFalse(m.isFinishing()); assertEquals(0, p.getTranslationY(), .5);
        finger(p, 300, 20, 10, 300); settle(); assertFalse("sideways", m.isFinishing()); assertNull("no tile was pressed", started());
        finger(p, 0, p.getHeight() * .6f, 10, 900); settle(); assertTrue(m.isFinishing()); assertNull(started());
    }

    // --- design
    @Test public void designIsSavedAndReset() {
        Activity d = design();
        press(page(d), "Матовое стекло"); assertEquals("frost", look().style); assertEquals(100, look().transparency);
        press(page(d), "капля"); press(page(d), "В тёмной теме"); press(page(d), "оранжевый");
        Look k = look(); assertEquals("drop", k.shape); assertEquals("orange", k.toneDark); assertEquals("plain", k.toneLight);
        press(page(d), "Тема меню"); press(sheet(), "Тёмная"); assertTrue(look().dark(app));
        press(page(d), "Сбросить оформление"); press(sheet(), "Сбросить"); assertEquals("hyper", look().style); assertEquals("auto", look().theme);
    }
    void user(View v, String name, int to) { SeekBar b = bar(v, name); assertNotNull(name, b); b.setProgress(to); slide(b, to); ShadowLooper.idleMainLooper(); }
    /** Every slider of every style writes its value and changes what is drawn. */
    @Test public void everySliderOfEveryStyleWorks() {
        for (String st : Look.STYLES.keySet()) {
            Actions.prefs(app).edit().clear().putString("lang", "ru").putString("style", st).putInt("tintShare", 100).commit(); Activity d = design(); View p = page(d);
            if (st.equals("solid")) {
                user(p, "Размытие фона", 14); assertEquals(70, look().blur); assertEquals("blur is made visible", 70, look().tintShare); assertEquals(14, bar(p, "Плотность цвета").getProgress());
                user(p, "Плотность цвета", 20); assertEquals(100, look().tintShare); user(p, "Размытие под кнопками", 8); assertEquals(40, look().tileBlur); assertEquals(70, look().tintShare);
                user(p, "Непрозрачность всей панели", 16); user(p, "Плотность цвета", 20); user(p, "Размытие фона", 10); assertEquals("80% of the whole", 70, look().tintShare);
                user(p, "Зерно", 6); assertEquals(30, look().noise); user(p, "Непрозрачность всей панели", 10); assertEquals(50, look().opacity); assertNull(bar(p, "Прозрачность"));
                press(p, "без подложки"); assertNull(bar(p, "Размытие под кнопками"));
            } else { user(p, "Прозрачность", 6); assertEquals(30, look().transparency); assertNull(bar(p, "Плотность цвета")); }
            user(p, "Скругление углов", 5); assertEquals(10, look().radius); user(p, "Высота от низа", 33); assertEquals(33, look().height); user(p, "Скорость", 20); assertEquals(200, look().speed);
        }
    }
    @Test public void theOldAndroidStyleBecomesCustom() { Actions.prefs(app).edit().putString("style", "android").commit(); assertEquals("solid", Look.of(app).style); assertFalse(Look.STYLES.containsKey("android")); openMenu("play"); }
    @Test public void theBentEdgeFitsTheCorner() {
        for (float corner : new float[]{0, 26, 60, 115}) { float[] g = new float[42]; g[19] = 90; g[21] = 80; g[22] = 500; Glass.bend(g, corner); assertTrue(g[19] <= Math.max(20, corner)); assertTrue(g[19] <= 90); assertEquals(80 / 90f, g[21] / g[19], .001); }
    }
    @Test public void pressingTheSameStyleKeepsItsSettings() {
        Actions.prefs(app).edit().putString("style", "frost").putInt("transparency", 100).putInt("radius", 18).commit(); Activity d = design(); press(page(d), "Матовое стекло"); assertEquals(100, look().transparency); assertEquals(18, look().radius); assertFalse(Draft.dirty(app));
        press(page(d), "Стекло Xiaomi"); assertEquals("hyper", look().style); assertTrue(Draft.dirty(app));
    }
    @Test public void brokenDesignSettingsFallBack() {
        Actions.prefs(app).edit().putString("style", "neon").putString("shape", "").putString("toneDark", "x").putInt("radius", 999).putInt("height", -5).commit();
        Look k = Look.of(app); assertEquals("hyper", k.style); assertEquals("circle", k.shape); assertEquals("plain", k.toneDark); assertEquals(44, k.radius); assertEquals(0, k.height); openMenu("play");
    }
    @Test @Config(sdk = 35, qualifiers = "w411dp-h914dp-420dpi") public void panelIsAsTallAsItsTiles() {
        float d = app.getResources().getDisplayMetrics().density;
        int one = openMenu("play,home").panel.getLayoutParams().height, two = openMenu("play,home,volume,camera,net,bt").panel.getLayoutParams().height;
        assertTrue(one / d + "dp", one > 80 * d && one < 140 * d); assertTrue(two / d + "dp", two > one + 60 * d && two < 260 * d);
        int all = openMenu(String.join(",", Actions.ALL.keySet()) + ",app:com.a,app:com.b").panel.getLayoutParams().height; assertTrue(all <= 914 * .8 * d + 1);
        Actions.prefs(app).edit().putInt("height", 60).commit(); FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) openMenu(null).panel.getLayoutParams(); assertTrue(p.bottomMargin + p.height < 914 * d);
    }
    @Test public void solidColourIsChosenAndTyped() {
        Activity d = design(); press(page(d), "Свой стиль"); assertNull(find(page(d), "Прозрачность"));
        press(page(d), "#FFF1D0"); assertEquals(0xFFFFF1D0, look().solidLight); press(page(d), "В тёмной теме"); press(page(d), "Свой цвет");
        field(sheet()).setText("#12zz"); field(sheet()).setText("#336699"); press(sheet(), "Готово"); assertEquals(0xFF336699, look().solidDark); assertEquals(0xFFFFF1D0, look().solidLight);
        assertEquals(Integer.valueOf(0xFFABCDEF), ColorSheet.parse(" abcdef ")); assertNull(ColorSheet.parse("#12345")); assertNull(ColorSheet.parse(""));
    }
    @Test public void anySolidColourStaysReadable() {
        Look k = look(); k.setStyle("solid"); Random r = new Random(3);
        for (int i = 0; i < 3000; i++) { k.solidLight = k.solidDark = 0xFF000000 | r.nextInt(1 << 24); boolean dark = i % 2 == 0; k.toneLight = k.toneDark = new ArrayList<>(Look.TONES.keySet()).get(i % 6);
            assertTrue(Integer.toHexString(k.solidLight), contrast(k.text(dark), k.solidLight) >= 4.5); assertTrue(Integer.toHexString(k.solidLight), contrast(k.accent(app, dark), k.tile(app, dark)) >= 3); }
    }
    @Test public void everyIconSetIsComplete() {
        for (String[] set : Icons.SETS) for (String id : Actions.ALL.keySet()) { assertNotNull(app.getDrawable(Icons.of(set[0], id))); if (!set[0].equals("line")) assertNotEquals(id, Actions.ALL.get(id).icon, Icons.of(set[0], id)); }
        Activity d = design(); press(page(d), "Двухцветные"); assertEquals("duo", look().icons); openMenu(String.join(",", Actions.ALL.keySet()));
    }
    @Test public void designIsOpenedFromOnePlace() { int n = 0; for (String t : texts(page(settings()))) if (t.equals("Оформление меню")) n++; assertEquals(1, n); }
    static double lum(int c) { double r = 0; double[] w = {.2126, .7152, .0722}; int[] v = {c >> 16 & 255, c >> 8 & 255, c & 255};
        for (int i = 0; i < 3; i++) { double x = v[i] / 255.0; r += w[i] * (x <= .03928 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4)); } return r; }
    static double contrast(int a, int b) { double x = lum(a), y = lum(b); return (Math.max(x, y) + .05) / (Math.min(x, y) + .05); }
    @Test public void labelsStayReadableWithoutSystemGlass() {
        Look k = look();
        for (String st : Look.STYLES.keySet()) for (boolean dark : new boolean[]{false, true}) for (int bg : new int[]{0xFFFFFFFF, 0xFF000000}) {
            k.setStyle(st); k.transparency = 100; int seen = Look.mix(k.base(app, dark), bg, k.tint(dark));
            assertTrue(st + dark + " " + contrast(k.text(dark), seen), contrast(k.text(dark), seen) >= 4.5);
        }
    }
    /** Everything that can be pressed is at least 48dp and no text is smaller than 12sp. */
    void audit(View v, float density, String where) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v.hasOnClickListeners() && v.getWidth() > 0) assertTrue(where + " " + texts(v) + v.getContentDescription() + " " + v.getWidth() + "x" + v.getHeight(), v.getHeight() >= 47.5 * density && v.getWidth() >= 47.5 * density);
        if (v instanceof TextView) assertTrue(where + " " + texts(v), ((TextView) v).getTextSize() >= 11.9 * v.getResources().getDisplayMetrics().scaledDensity);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) audit(((ViewGroup) v).getChildAt(i), density, where);
    }
    @Test @Config(sdk = 35, qualifiers = "w411dp-h914dp-420dpi") public void sizesFollowTheGuidelines() {
        float d = app.getResources().getDisplayMetrics().density; Actions.prefs(app).edit().putString("double", "menu").commit();
        SettingsActivity s = settings(); audit(page(s), d, "settings"); audit(page(design()), d, "design");
        audit(page(Robolectric.buildActivity(AboutActivity.class).setup().get()), d, "about"); audit(page(openMenu(null)), d, "menu"); special(AppOpsManager.MODE_ALLOWED); music(true); blocks(true); audit(page(openMenu(null)), d, "menu with blocks"); audit(page(settings()), d, "settings with blocks"); special(AppOpsManager.MODE_IGNORED); audit(page(openMenu(null)), d, "no permission"); blocks(false);
        press(page(s), "Автоповорот"); audit(sheet(), d, "tile"); press(sheet(), "Закрыть"); press(page(s), "Язык"); audit(sheet(), d, "language"); press(sheet(), "Закрыть");
        press(page(s), "Добавить"); audit(sheet(), d, "picker");
    }

    void special(int mode) {
        ShadowAppOpsManager o = shadowOf(app.getSystemService(AppOpsManager.class));
        for (String op : new String[]{AppOpsManager.OPSTR_WRITE_SETTINGS, AppOpsManager.OPSTR_GET_USAGE_STATS})
            o.setMode(op, android.os.Process.myUid(), app.getPackageName(), mode);
    }
    /** Every action, tapped in the menu in random order, with and without the special permissions. */
    @Test public void everyMenuItemSurvivesRandomUse() {
        List<String> ids = new ArrayList<>(Actions.ALL.keySet()); ids.remove("menu"); ids.remove("tempus"); ids.add("app:com.a"); // no Tempus here, so no tile of it
        Random rnd = new Random(7);
        for (int round = 0; round < 20; round++) {
            boolean granted = round % 2 == 0;
            special(granted ? AppOpsManager.MODE_ALLOWED : AppOpsManager.MODE_IGNORED);
            shadowOf(app.getSystemService(NotificationManager.class)).setNotificationPolicyAccessGranted(granted);
            Collections.shuffle(ids, rnd);
            GridLayout g = grid(openMenu(String.join(",", ids)));
            assertEquals(ids.size(), g.getChildCount());
            for (int i = 0; i < ids.size(); i++) {
                ShadowToast.reset(); g.getChildAt(i).performClick(); settle();
                String t = ShadowToast.getTextOfLatestToast();
                assertFalse(ids.get(i) + " " + granted + ": " + t, t != null && t.startsWith("Не получилось"));
            }
        }
    }

    // --- the double tap on HyperOS 1 to 3
    @Test public void twoTapsInARowAreADouble() {
        Strip.Taps t = new Strip.Taps(); assertFalse(t.tap(1000, 5, 5, 100)); assertTrue(t.tap(1200, 5, 5, 100)); assertFalse("the third starts anew", t.tap(1300, 5, 5, 100));
    }
    @Test public void slowOrBrokenTapsAreNot() {
        Strip.Taps t = new Strip.Taps(); assertFalse(t.tap(1000, 5, 5, 100)); assertFalse(t.tap(1000 + Strip.Taps.GAP + 1, 5, 5, 100)); t.other(); assertFalse(t.tap(1600, 5, 5, 100));
    }
    /** A phone with the pill hidden sent every tap to the zone: one tap alone must never count. */
    @Test public void oneTapIsNeverADouble() { Strip.Taps t = new Strip.Taps(); for (int i = 0; i < 5; i++) assertFalse(t.tap(1000 + i * 3000, 5, 5, 100)); }
    @Test public void zoneSaysWhenItTakesTouchesFromApps() {
        assertFalse(Strip.on(app)); assertEquals(25, Strip.height(app)); assertFalse(Strip.overApps(app));
        Strip.height(app, 20); Strip.lift(app, 10); assertTrue(Strip.overApps(app)); Strip.reset(app); assertEquals(25, Strip.height(app)); assertEquals(0, Strip.lift(app));
        Settings.Global.putInt(app.getContentResolver(), "hide_gesture_line", 1); assertEquals(25, Strip.height(app)); assertTrue("without the pill there is no window of the launcher above", Strip.overApps(app));
    }
    /** "Save" on the menu page used to switch the zone off and reset its size. */
    @Test public void savingTheMenuKeepsTheZone() {
        Draft.of(app); ShadowSettings.setCanDrawOverlays(true); Strip.on(app, true); Strip.width(app, 300); Strip.height(app, 12);
        List<String> m = Actions.menu(Draft.of(app)); Collections.reverse(m); Actions.saveMenu(Draft.of(app), m); Draft.save(app);
        assertTrue(Strip.on(app)); assertEquals(300, Strip.width(app)); assertEquals(12, Strip.height(app)); assertEquals(m, Actions.menu(app));
        Draft.drop(app); assertTrue(Strip.on(app)); assertEquals(300, Strip.width(app));
    }
    @Test public void clockMayBeAskedForTimers() throws Exception {
        assertTrue(Arrays.asList(app.getPackageManager().getPackageInfo(app.getPackageName(), PackageManager.GET_PERMISSIONS).requestedPermissions).contains("com.android.alarm.permission.SET_ALARM"));
    }
    @Test public void stripRunsOnlyWhenOnAndAllowed() {
        ShadowSettings.setCanDrawOverlays(false); Strip.on(app, true); assertNull(shadowOf(app).getNextStartedService());
        ShadowSettings.setCanDrawOverlays(true); Strip.sync(app); assertEquals(Strip.class.getName(), shadowOf(app).getNextStartedService().getComponent().getClassName());
        Strip.on(app, false); assertNotNull(shadowOf(app).getNextStoppedService());
    }
    @Test public void stripScreenAndReportOpen() {
        Strip.on(app, true); Robolectric.buildActivity(ZoneActivity.class).setup().pause(); assertTrue(Report.text(app).contains("Strip: on"));
    }
    /** The same steps as the launcher of HyperOS 2 takes over this file. */
    @Test public void launcherOfHyperOs2CanReadTheGestureTarget() throws Exception {
        android.content.res.Resources r = app.getResources(); int id = r.getIdentifier("entity_config", "xml", app.getPackageName()); assertTrue(id != 0);
        android.content.res.XmlResourceParser p = r.getXml(id); int found = 0;
        for (int e = p.getEventType(); e != 1; e = p.next()) {
            if (e != 2 || !p.getName().equals("entity")) continue;
            assertEquals("VoiceAssistant", p.getAttributeValue(null, "entityType")); assertEquals("NavDoubleClick", p.getAttributeValue(null, "triggerType")); assertEquals("all", p.getAttributeValue(null, "regionType")); assertEquals("Service", p.getAttributeValue(null, "launchType"));
            assertTrue(r.getIdentifier(p.getAttributeValue(null, "title"), "string", app.getPackageName()) != 0);
            p.next(); assertEquals("launchParams", p.getName());
            assertEquals(app.getPackageName(), p.getAttributeValue(null, "packageName")); assertEquals(VoiceService.class.getName(), p.getAttributeValue(null, "className")); assertEquals(Intent.ACTION_ASSIST, p.getAttributeValue(null, "actionName")); found++;
        }
        assertEquals(1, found);
        assertTrue(app.getPackageManager().getApplicationInfo(app.getPackageName(), PackageManager.GET_META_DATA).metaData.getBoolean("xiaoai.supportGestureLineWakeUp"));
    }
    /** What that launcher sends: another spelling of the key than HyperOS 4 has. */
    @Test public void doubleTapOfHyperOs2IsRecognised() {
        tap(new Intent(Intent.ACTION_ASSIST).putExtra("triggerType", "NavDoubleClick").putExtra("triggerFrom", "MiuiHome").putExtra("voice_assist_start_from_key", "double_click_fullscreen_gesture_line"));
        assertEquals(CLAUDE, started().getComponent().getPackageName());
    }
    @Test public void doubleTapOfHyperOs2IsRecognisedByItsKeyAlone() {
        tap(new Intent().putExtra("voice_assist_start_from_key", "double_click_fullscreen_gesture_line")); assertEquals(CLAUDE, started().getComponent().getPackageName());
    }
    @Test public void panelIconIsHiddenUntilAskedFor() { assertFalse(PanelActivity.on(app)); PanelActivity.on(app, true); assertTrue(PanelActivity.on(app)); }
    @Test public void withoutTheNewGlassThePanelIsFrosted() {
        Look k = new Look(); k.reset(); assertEquals("hyper", k.style); assertEquals("frost", k.fit().style); k.setStyle("solid"); assertEquals("solid", k.fit().style);
    }

    // --- the checklist of 30.12.26: the first choice, the zone as a window, its screen, the report
    View content(Activity a) { return a.findViewById(android.R.id.content); }
    /** Whether some text on the screen begins so, clickable or not. */
    boolean shows(Activity a, String start) { for (String t : texts(content(a))) if (t.startsWith(start)) return true; return false; }
    SettingsActivity fresh() { Actions.prefs(app).edit().remove("double").commit(); return settings(); }
    ZoneActivity zone() { return Robolectric.buildActivity(ZoneActivity.class).setup().visible().get(); }
    Strip strip() { ShadowSettings.setCanDrawOverlays(true); Strip.on(app, true); return Robolectric.buildService(Strip.class).create().startCommand(0, 1).get(); }
    static void pass(long ms) { ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(ms)); }
    /** A finger goes down at x, stays for the given time and comes up moved by dx. */
    void touch(Strip s, float x, float dx, long hold) {
        long t = android.os.SystemClock.uptimeMillis(); s.view.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, 5, 0)); pass(hold);
        s.view.dispatchTouchEvent(MotionEvent.obtain(t, android.os.SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x + dx, 5, 0));
    }
    /** Whether the action of the double tap, an app here, was started since the last question. */
    boolean fired() { ShadowLooper.idleMainLooper(); boolean any = false; while (started() != null) any = true; return any; }

    @Test public void aNewInstallAsksWhatTheDoubleTapIsFor() {
        SettingsActivity a = fresh(); assertTrue(texts(content(a)).toString(), texts(content(a)).contains("Что открывать двойным тапом?"));
        assertNull("nothing is chosen for the user", Actions.prefs(app).getString("double", null));
    }
    @Test public void choosingThePanelLeadsToItsTiles() {
        SettingsActivity a = fresh(); press(content(a), "Панель с плитками"); assertEquals("menu", Actions.prefs(app).getString("double", null));
        assertFalse(texts(content(a)).contains("Что открывать двойным тапом?")); assertTrue(find(content(a), "Меню").isSelected());
    }
    @Test public void choosingOneActionOpensThePickerAndKeepsAskingUntilPicked() {
        SettingsActivity a = fresh(); press(content(a), "Одно приложение или действие"); assertNotNull(ShadowDialog.getLatestDialog()); assertTrue(ShadowDialog.getLatestDialog().isShowing());
        assertFalse(Actions.chosen(app)); assertTrue(texts(content(a)).contains("Что открывать двойным тапом?"));
    }
    @Test public void whoHasChosenIsNotAskedAgain() { assertFalse(texts(content(settings())).contains("Что открывать двойным тапом?")); }
    /** Case 27. */
    @Test public void beforeAnyChoiceTheDoubleTapOpensThePanel() {
        Actions.prefs(app).edit().remove("double").commit(); tap(gesture("NavDoubleClick")); assertEquals(MenuActivity.class.getName(), started().getComponent().getClassName());
    }

    /** The system starts the app by the gesture before anyone opened it: with no permission nothing may show, so it says where to go. */
    @Test public void aDoubleTapThatCannotShowThePanelSaysWhereToGo() {
        Actions.prefs(app).edit().remove("double").commit(); ShadowSettings.setCanDrawOverlays(false); ShadowToast.reset();
        tap(gesture("NavDoubleClick")); assertEquals("Открой Subter, чтобы закончить настройку", ShadowToast.getTextOfLatestToast());
        ShadowToast.reset(); tap(gesture("NavDoubleClick")); assertNull("said once", ShadowToast.getTextOfLatestToast());
    }
    @Test public void withThePermissionNothingIsSaid() { ShadowToast.reset(); overlay("home"); assertNull(ShadowToast.getTextOfLatestToast()); }
    @Test public void thePanelAsksForItsWindowOnTheFirstTab() {
        Actions.prefs(app).edit().putString("double", "menu").commit(); ShadowSettings.setCanDrawOverlays(false); SettingsActivity a = settings(); while (started() != null) { }
        press(content(a), "Поверх других приложений"); Intent i = started(); assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, i.getAction()); assertEquals("package:" + app.getPackageName(), i.getDataString());
        ShadowSettings.setCanDrawOverlays(true); assertNull(find(content(settings()), "Поверх других приложений"));
    }
    /** Case 59. */
    @Test public void twoLongPressesAreNotADoubleTap() { Strip s = strip(); fired(); touch(s, 50, 0, 400); pass(50); touch(s, 50, 0, 400); assertFalse(fired()); assertTrue(Report.text(app).contains("not a tap")); }
    /** Case 60: density is 1 here, so pixels are dp. */
    @Test public void aFingerMaySlipALittle() {
        Strip s = strip(); fired(); touch(s, 50, 10, 60); pass(120); touch(s, 50, 10, 60); assertTrue(fired());
        pass(1000); touch(s, 50, 20, 60); pass(120); touch(s, 50, 20, 60); assertFalse(fired());
    }
    /** Case 61. */
    @Test public void aSwipeBetweenTwoTapsBreaksTheDouble() { Strip s = strip(); fired(); touch(s, 50, 0, 60); pass(60); touch(s, 50, 40, 60); pass(60); touch(s, 50, 0, 60); assertFalse(fired()); }
    /** Case 62: Android lets the two taps of a double tap be 100dp apart. */
    @Test public void tapsAtTheTwoEndsOfTheZoneAreNotADouble() {
        Strip s = strip(); fired(); touch(s, 10, 0, 60); pass(120); touch(s, 300, 0, 60); assertFalse(fired());
        pass(120); touch(s, 310, 0, 60); assertTrue("the far tap was the first of a new pair", fired());
    }
    @Test public void aDoubleTapInTheZoneRunsTheActionOnce() { Strip s = strip(); fired(); touch(s, 50, 0, 60); pass(150); touch(s, 50, 0, 60); ShadowLooper.idleMainLooper(); assertEquals(CLAUDE, started().getComponent().getPackageName()); assertNull(started()); }
    /** Case 63. */
    @Test public void aThirdQuickTapLeavesThePanelOpen() {
        ShadowSettings.setCanDrawOverlays(true); Actions.prefs(app).edit().putString("menu", "home").commit(); Actions.run(app, "menu"); Menu m = Menu.live; assertNotNull(m);
        m.root.performClick(); assertFalse("a tap right after opening is the tail of the gesture", m.leaving);
        pass(450); m.root.performClick(); assertTrue("later a tap outside closes it as before", m.leaving);
    }
    /** Cases 65 and 66: the window is kept sideways, asleep, and wakes with the same size. */
    @Test public void sidewaysTheZoneSleepsAndComesBackAsItWas() {
        Strip.width(app, 300); Strip.height(app, 12); Strip s = strip(); View window = s.view; assertTrue(Strip.running()); assertEquals(300, s.at.width); assertEquals(12, s.at.height);
        RuntimeEnvironment.setQualifiers("+land"); s.onConfigurationChanged(app.getResources().getConfiguration()); assertFalse(Strip.running()); assertTrue((s.at.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0);
        RuntimeEnvironment.setQualifiers("+port"); s.onConfigurationChanged(app.getResources().getConfiguration()); assertTrue(Strip.running()); assertSame("the same window, so it stays under an open panel", window, s.view);
        assertEquals(300, s.at.width); assertEquals(12, s.at.height); assertEquals(0, s.at.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
    }
    /** Case 72: found on the phone, two quick taps on the space bar opened the panel. */
    @Test public void theZoneLiesUnderTheKeyboard() {
        int both = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM; assertEquals(both, strip().at.flags & both);
    }
    /** Case 78. */
    @Test public void brokenSizesOfTheZoneAreBroughtIntoBounds() {
        Actions.prefs(app).edit().putInt("stripWidth", 99999).putInt("stripHeight", -5).putInt("stripLift", 1000).commit();
        assertEquals(400, Strip.width(app)); assertEquals(12, Strip.height(app)); assertEquals(60, Strip.lift(app)); strip(); assertTrue(Strip.running());
    }
    /** Case 79. */
    @Config(qualifiers = "w360dp-h640dp-port-mdpi") @Test public void theZoneIsNeverWiderThanTheScreen() { Strip.width(app, 400); assertEquals(360, strip().at.width); }

    /** Case 22. */
    @Test public void withThePillHiddenTheGestureOfTheSystemIsNotCountedOn() {
        Settings.Secure.putString(app.getContentResolver(), "NavDoubleClick", "VoiceAssistant"); assertTrue(Strip.unneeded(app)); assertTrue(texts(content(settings())).contains("Здесь не нужен"));
        Settings.Global.putInt(app.getContentResolver(), "hide_gesture_line", 1); assertFalse(Strip.unneeded(app)); assertTrue(Strip.silenced(app));
        assertFalse(texts(content(settings())).contains("Здесь не нужен")); assertTrue(shows(zone(), "Полоска скрыта, и HyperOS двойной тап не передаёт"));
    }
    /** Cases 67 and 68. */
    @Test public void withoutThePermissionTheZoneSaysSoAndLeadsToIt() {
        ShadowSettings.setCanDrawOverlays(false); Strip.on(app, true); List<String> t = texts(content(settings())); assertTrue(t.toString(), t.contains("Нужно разрешение «Поверх других приложений»"));
        for (String x : t) assertFalse(x, x.startsWith("Включён, зона тапа"));
        ZoneActivity z = zone(); assertTrue(shows(z, "Без этого разрешения зоны не будет")); assertFalse("nothing is painted without the window", shows(z, "Пока открыт этот экран")); while (started() != null) { }
        press(content(z), "Поверх других приложений"); Intent i = started(); assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, i.getAction()); assertEquals("package:" + app.getPackageName(), i.getDataString());
    }
    /** Case 100. */
    @Config(qualifiers = "land") @Test public void sidewaysTheScreenDoesNotPromiseABlueZone() {
        ShadowSettings.setCanDrawOverlays(true); Strip.on(app, true); ZoneActivity z = zone(); assertFalse(shows(z, "Пока открыт этот экран")); assertTrue(shows(z, "В горизонтальном положении зона не работает"));
    }
    /** Case 85. */
    @Test public void theHintNamesTheIconAsTheLauncherDoes() {
        Actions.prefs(app).edit().putString("lang", "ru").commit(); assertTrue(shows(zone(), "Появится значок «" + app.getString(com.miui.voiceassist.R.string.panel_name) + "»"));
    }
    /** Case 98. */
    @Test public void zoneScreenKeepsTouchTargetsAndTextSizes() {
        ShadowSettings.setCanDrawOverlays(true); Strip.on(app, true); ZoneActivity z = zone(); float d = app.getResources().getDisplayMetrics().density, sp = app.getResources().getDisplayMetrics().scaledDensity; int[] seen = {0};
        java.util.function.Consumer<View>[] walk = new java.util.function.Consumer[1];
        walk[0] = v -> {
            if (v.getVisibility() != View.VISIBLE) return;
            if (v.isClickable()) { seen[0]++; assertTrue(v + " " + v.getWidth() + "x" + v.getHeight(), v.getHeight() >= 48 * d - 1 && v.getWidth() >= 48 * d - 1); }
            if (v instanceof TextView && ((TextView) v).length() > 0) assertTrue(((TextView) v).getText() + " " + ((TextView) v).getTextSize(), ((TextView) v).getTextSize() >= 12 * sp - .01f);
            if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) walk[0].accept(((ViewGroup) v).getChildAt(i));
        };
        walk[0].accept(content(z)); assertTrue("the rows were really measured: " + seen[0], seen[0] >= 6);
        assertEquals("Включено", String.valueOf(find(content(z), "Ловить двойной тап по полоске").getStateDescription())); assertEquals("Выключено", String.valueOf(find(content(z), "Отдельный значок панели").getStateDescription()));
    }
    /** Case 99. */
    @Test public void zoneScreenInEnglishHasNoRussian() {
        Actions.prefs(app).edit().putString("lang", "en").commit(); ShadowSettings.setCanDrawOverlays(false); Strip.on(app, true);
        for (String x : texts(content(zone()))) assertFalse(x, x.matches(".*[А-Яа-яЁё].*"));
        ShadowSettings.setCanDrawOverlays(true); Settings.Global.putInt(app.getContentResolver(), "hide_gesture_line", 1); Settings.Secure.putString(app.getContentResolver(), "NavDoubleClick", "VoiceAssistant");
        for (String x : texts(content(zone()))) assertFalse(x, x.matches(".*[А-Яа-яЁё].*"));
    }

    /** Case 80: a draft left by beta 1 holds its own stale copy of the zone settings. */
    @Test public void aDraftFromBetaOneDoesNotResetTheZone() {
        ShadowSettings.setCanDrawOverlays(true); Strip.on(app, true); Strip.width(app, 300); Strip.height(app, 12);
        Draft.of(app).edit().putBoolean("strip", false).putInt("stripWidth", 160).putInt("stripHeight", 25).commit();
        List<String> m = Actions.menu(Draft.of(app)); Collections.reverse(m); Actions.saveMenu(Draft.of(app), m); Draft.save(app);
        assertTrue(Strip.on(app)); assertEquals(300, Strip.width(app)); assertEquals(12, Strip.height(app)); assertEquals(m, Actions.menu(app));
    }
    /** Case 81. */
    @Test public void changingTheZoneDoesNotAskToSaveTheMenu() { Draft.drop(app); assertFalse(Draft.dirty(app)); Strip.width(app, 300); Strip.height(app, 40); Strip.lift(app, 10); assertFalse(Draft.dirty(app)); }
    /** Case 82. */
    @Test public void reportKeepsItsHeadAndTheLastSixtyEvents() {
        for (int i = 1; i <= 100; i++) Report.note("event " + i + "."); String r = Report.text(app);
        assertTrue(r.startsWith("Subter ")); assertTrue(r.contains("\nStrip: ")); assertTrue(r.contains("event 100.")); assertTrue(r.contains("event 41.")); assertFalse(r.contains("event 40."));
    }
    /** Case 83. */
    @Test public void reportDoesNotNameTheChosenApp() {
        Actions.prefs(app).edit().putString("double", "app:com.b").commit(); Strip s = strip(); touch(s, 50, 0, 60); pass(150); touch(s, 50, 0, 60); fired();
        String r = Report.text(app); assertTrue(r.contains("Double tap does: an app")); assertFalse(r, r.contains("com.b"));
    }
    /** Case 95. */
    @Test public void frostedInsteadOfGlassDoesNotRewriteTheChoice() {
        Actions.prefs(app).edit().putString("style", "liquid").commit(); assertEquals("frost", Look.of(app).fit().style); openMenu("play"); assertEquals("liquid", Look.of(app).style);
        Draft.drop(app); Look k = Look.of(Draft.of(app)); k.shape = "square"; k.save(Draft.of(app)); Draft.save(app); assertEquals("liquid", Look.of(app).style); assertEquals("square", Look.of(app).shape);
    }
    @Test public void changesOpenFromSettingsAndStartWithThisVersion() throws Exception {
        assertTrue(texts(page(settings())).contains("Что нового"));
        String manifest = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("AndroidManifest.xml")), java.nio.charset.StandardCharsets.UTF_8);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("versionName=\"([0-9.]+)").matcher(manifest); assertTrue(m.find());
        assertEquals("the newest entry is about the version being built", m.group(1), ChangesActivity.NOTES[0][0]);
        List<String> seen = texts(page(Robolectric.buildActivity(ChangesActivity.class).setup().get()));
        assertTrue(seen.contains("3.10 · 31.12.2026")); assertTrue(seen.contains("Первая публичная версия."));
        for (String[] n : ChangesActivity.NOTES) { assertEquals("every line has both languages: " + n[0], 0, n.length % 2); for (int k = 2; k < n.length; k++) assertTrue(n[k], n[k].split(" ").length <= 26); }
    }
    @Test public void tileSizesAreKeptAndSchemesSetThem() {
        SharedPreferences p = Actions.prefs(app); p.edit().putString("menu", "rotate,silent,camera,shade").commit();
        Actions.setSize(p, "rotate", 2); Actions.setSize(p, "camera", 4); assertEquals(2, (int) Actions.sizes(p).get("rotate")); assertEquals(4, (int) Actions.sizes(p).get("camera")); assertNull(Actions.sizes(p).get("silent"));
        Actions.setSize(p, "rotate", 1); assertNull("an ordinary tile is not written down", Actions.sizes(p).get("rotate"));
        Actions.scheme(app, p, "large"); assertEquals(4, (int) Actions.sizes(p).get("rotate")); assertEquals(2, (int) Actions.sizes(p).get("silent")); assertNull(Actions.sizes(p).get("shade"));
        Actions.scheme(app, p, "grid"); assertTrue(Actions.sizes(p).isEmpty());
        p.edit().putString("sizes", "rotate=7;;=2;camera=x").commit(); assertTrue("broken entries are ordinary tiles", Actions.sizes(p).isEmpty());
    }
    @Test public void wideTileIsACardWithItsStateAndTakesTwoColumns() {
        Actions.prefs(app).edit().putString("sizes", "rotate=2;camera=4").commit(); MenuActivity m = openMenu("rotate,silent,camera");
        assertTrue("a card lies on a plate of the material of the theme", ((ViewGroup) grid(m).getChildAt(0)).getChildAt(0) instanceof Plate);
        View wide = ((ViewGroup) grid(m).getChildAt(0)).getChildAt(1), plain = grid(m).getChildAt(1), large = ((ViewGroup) grid(m).getChildAt(2)).getChildAt(1); assertNull("no grey of its own under the card", wide.getBackground());
        assertTrue(((ViewGroup) wide).getChildAt(1) instanceof ViewGroup); assertTrue(((ViewGroup) plain).getChildAt(1) instanceof TextView);
        assertTrue("the card says whether the switch is on", texts(wide).contains("Включено") || texts(wide).contains("Выключено"));
        float d = app.getResources().getDisplayMetrics().density; assertTrue(wide.getMinimumHeight() >= 48 * d); assertTrue(large.getMinimumHeight() > 2 * wide.getMinimumHeight());
        assertEquals(2, wide.getTag(com.miui.voiceassist.R.id.size)); assertEquals(4, large.getTag(com.miui.voiceassist.R.id.size)); assertEquals(1, plain.getTag(com.miui.voiceassist.R.id.size));
    }
    @Test public void blocksAndTilesStandInTheChosenOrder() {
        assertEquals(java.util.Arrays.asList("MUSIC", "TILES", "VOLUME", "BRIGHTNESS", "STATUS", "TEMPUS"), Blocks.order(Actions.prefs(app)));
        Actions.prefs(app).edit().putString("order", "BRIGHTNESS,junk,VOLUME,BRIGHTNESS").commit();
        assertEquals("what is missing goes to the end, a repeat and rubbish are dropped", java.util.Arrays.asList("BRIGHTNESS", "VOLUME", "MUSIC", "TILES", "STATUS", "TEMPUS"), Blocks.order(Actions.prefs(app)));
        blocks(true); special(AppOpsManager.MODE_ALLOWED); MenuActivity m = openMenu("rotate"); List<String> seen = new ArrayList<>(); walk(page(m), seen);
        int bright = seen.indexOf("Яркость"), vol = seen.indexOf("Громкость"), tile = seen.indexOf("Автоповорот"); assertTrue(bright >= 0 && vol >= 0 && tile >= 0);
        assertTrue("brightness above volume above the tiles", bright < vol && vol < tile);
    }
    void walk(View v, List<String> out) { if (v.getContentDescription() != null) out.add(v.getContentDescription().toString()); if (v instanceof ViewGroup) for (int k = 0; k < ((ViewGroup) v).getChildCount(); k++) walk(((ViewGroup) v).getChildAt(k), out); }
    @Test public void orderIsChangedInSettingsWithArrows() {
        SettingsActivity a = settings(); View down = find(page(a), "Сейчас играет: ниже"); assertNotNull(down); down.performClick(); settle();
        assertEquals(java.util.Arrays.asList("TILES", "MUSIC", "VOLUME", "BRIGHTNESS", "STATUS", "TEMPUS"), Blocks.order(Draft.of(app)));
        assertFalse("the first line cannot go up", find(page(a), "Плитки: выше").isEnabled());
    }
    @Test public void holdingAnAppTileOpensItsPageOrAFloatingWindow() {
        MenuActivity m = openMenu("app:com.b"); grid(m).getChildAt(0).performLongClick(); settle(); Intent info = started();
        assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, info.getAction());
        Actions.prefs(app).edit().putString("hold", "float").commit(); assertTrue(Actions.holdFloats(app));
        m = openMenu("app:com.b"); grid(m).getChildAt(0).performLongClick(); settle(); Intent app2 = started();
        assertEquals("the app itself, not its settings page", "com.b", app2.getComponent().getPackageName()); assertNotEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app2.getAction());
        assertFalse(Actions.floating(app, "app:gone"));
    }
    @Test public void statusLineIsOffUntilAskedForAndShowsMemory() {
        Actions.prefs(app).edit().remove("block_STATUS").commit(); assertFalse(Blocks.Kind.STATUS.on(app));
        assertNull(find(page(openMenu("rotate")), "ОЗУ"));
        Blocks.Kind.STATUS.set(app, true); MenuActivity m = openMenu("rotate"); assertNotNull(find(page(m), "ОЗУ")); assertNotNull(find(page(m), "Хранилище")); assertNotNull(find(page(m), "ЦП"));
        int same = 0; for (String t : texts(page(m))) if (t.matches("[0-9,]+/[0-9,]+ ГБ")) same++; assertEquals("memory and storage are both said as used of total", 2, same);
        assertEquals("no core files here, so there is no load and no guess", -1f, Status.load(), 0f); assertEquals(-1f, Status.pace(), 0f); assertTrue(Float.isNaN(Status.heat()));
        assertTrue(Status.processor("cpu-1-0-0")); assertTrue(Status.processor("cpuss-2")); assertTrue(Status.processor("mtktscpu")); assertFalse("a sensor on the board, not on the chip", Status.processor("cpu_therm")); assertFalse(Status.processor("battery"));
    }
    private static android.database.MatrixCursor tempus(Object[]... rows) {
        android.database.MatrixCursor q = new android.database.MatrixCursor(new String[]{"id", "name", "state", "session_left_ms", "session_limit_ms", "day_left_ms", "day_limit_ms", "opens_at", "counting", "as_of"});
        for (Object[] r : rows) q.addRow(r); return q;
    }
    /** The state Tempus gives: the day limit may end first, a running group loses the seconds since the answer, a closed one says when it opens. */
    @Test public void groupsOfTempusAreReadAndSaidAsTimeLeftOrTimeOfOpening() {
        long now = 1_800_000_000_000L; Ui ui = new Ui(app);
        List<Limits.Group> g = Limits.rows(tempus(new Object[]{"g1", "Social", "open", 256000L, 300000L, null, null, null, 1, now - 6000},
                new Object[]{"g2", "YT Shorts", "open", 287000L, 300000L, 120000L, 900000L, null, 0, now}, new Object[]{"g3", "Games", "locked", 0L, 300000L, null, null, now + 3600000, 0, now},
                new Object[]{"g4", "News", "day_done", 0L, 300000L, 0L, 900000L, now + 7200000, 0, now}, new Object[]{"g5", "Old", "off", 300000L, 300000L, null, null, null, 0, now}));
        assertEquals(5, g.size()); assertEquals("six seconds have passed since the answer", "04:10", Limits.text(ui, g.get(0), now)); assertEquals("the day limit ends before the session", "02:00", Limits.text(ui, g.get(1), now));
        assertTrue(Limits.text(ui, g.get(2), now).startsWith("до ")); assertEquals("до завтра", Limits.text(ui, g.get(3), now)); assertEquals("выкл.", Limits.text(ui, g.get(4), now));
        assertEquals("1:00:00", Limits.clock(3600001)); assertEquals("00:00", Limits.clock(0)); assertEquals("as Tempus itself: the rest of a second is dropped", "04:26", Limits.clock(266903));
        android.database.MatrixCursor idle = tempus(); android.os.Bundle x = new android.os.Bundle(); x.putBoolean("working", false); idle.setExtras(x); assertNull("Tempus says it is not working", Limits.rows(idle));
        assertNull("a format this version does not know", Limits.rows(new android.database.MatrixCursor(new String[]{"id"})));
    }
    /** In the grid the monitor is a card across the panel; among large tiles it is the large block, and back. */
    @Test public void schemesMoveTheMonitorBetweenABlockAndATile() {
        SharedPreferences p = Actions.prefs(app); p.edit().putString("menu", "rotate,silent,shade,camera").remove("sizes").commit(); Blocks.Kind.STATUS.set(p, true); ShadowLooper.idleMainLooper();
        Actions.scheme(app, p, "large"); assertEquals("monitor", Actions.menu(p).get(0)); assertEquals(4, (int) Actions.sizes(p).get("monitor")); assertFalse("not shown twice", Blocks.Kind.STATUS.on(p));
        assertEquals(2, (int) Actions.sizes(p).get("rotate")); assertFalse("no Tempus here", Actions.menu(p).contains("tempus"));
        Actions.setSize(p, "monitor", 1); assertEquals("a list does not fit an ordinary tile", 2, (int) Actions.sizes(p).get("monitor"));
        Actions.scheme(app, p, "grid"); assertFalse(Actions.menu(p).contains("monitor")); assertTrue(Blocks.Kind.STATUS.on(p)); assertTrue(Actions.sizes(p).isEmpty());
        Blocks.Kind.STATUS.set(p, false);
    }
    /** A card stuck to the round buttons above it and hung far from the end of the panel: it looked shifted up. */
    @Test public void aCardKeepsItsDistanceFromTheButtonsAndFromTheEndOfThePanel() {
        SharedPreferences p = Actions.prefs(app); boolean sound = Blocks.Kind.VOLUME.on(p), shine = Blocks.Kind.BRIGHTNESS.on(p); p.edit().remove("order").commit(); Blocks.Kind.VOLUME.set(p, true); Blocks.Kind.BRIGHTNESS.set(p, true);
        Blocks.Kind.STATUS.set(app, true); Panel panel = openMenu("rotate").panel; View v = panel.held.status; assertTrue(((ViewGroup) v).getChildCount() > 0);
        panel.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        float d = app.getResources().getDisplayMetrics().density; assertEquals("below the buttons of the brightness", Math.round(8 * d), v.getPaddingTop()); assertEquals("the last block: the panel has its own edge", 0, v.getPaddingBottom());
        Blocks.Kind.STATUS.set(app, false); Blocks.Kind.VOLUME.set(p, sound); Blocks.Kind.BRIGHTNESS.set(p, shine);
    }
    /** A square panel must not hold round cards and slider tracks. */
    @Test public void innerCornersFollowThePanel() {
        SharedPreferences p = Actions.prefs(app); p.edit().putString("style", "frost").remove("radius").commit(); Look k = Look.of(p);
        assertEquals("at the radius of the style everything is as drawn", 18f, k.inner(18), .01f); k.radius = 44; assertEquals("a rounder panel does not swell them", 20f, k.inner(20), .01f);
        k.radius = 14; assertEquals("half as round", 9f, k.inner(18), .01f); k.radius = 0; assertEquals(0f, k.inner(18), 0f); assertEquals(0f, k.inner(20), 0f);
        p.edit().remove("style").commit();
    }
    @Test public void withoutTempusThereIsNoBlockAndNoSettingForIt() {
        assertFalse(Limits.installed(app)); assertTrue(Blocks.order(Actions.prefs(app)).contains("TEMPUS"));
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().get(); assertNull(find(s.findViewById(android.R.id.content), "Tempus"));
    }
    /** HyperOS over the home screen: the "back" swipe is started for the panel and then always called off. */
    @Test public void aBackSwipeCalledOffByTheSystemStillClosesThePanel() {
        ShadowSettings.setCanDrawOverlays(true); Actions.prefs(app).edit().putString("menu", "home").commit(); Actions.run(app, "menu"); Menu m = Menu.live; assertNotNull(m);
        m.swipe.onBackStarted(back(2)); m.swipe.onBackProgressed(back(300)); m.swipe.onBackProgressed(back(8)); m.swipe.onBackCancelled();
        assertFalse("the finger came back to the edge: the person changed their mind", m.leaving);
        m.swipe.onBackStarted(back(2)); m.swipe.onBackProgressed(back(300)); m.swipe.onBackCancelled();
        assertTrue("called off far from the edge: the system did it, not the person", m.leaving);
    }
    private static android.window.BackEvent back(float x) { return new android.window.BackEvent(x, 500, 0, android.window.BackEvent.EDGE_LEFT); }
    @Test public void inEnglishNoScreenShowsRussian() {
        Actions.prefs(app).edit().putString("lang", "en").putString("double", "menu").putString("sizes", "rotate=2;silent=4").commit(); blocks(true); special(AppOpsManager.MODE_ALLOWED); music(true);
        List<Activity> screens = new ArrayList<>(); screens.add(settings()); screens.add(openMenu("rotate,silent,camera,app:com.b"));
        for (Class<? extends Activity> c : java.util.Arrays.asList(AboutActivity.class, ChangesActivity.class, ZoneActivity.class, DesignActivity.class)) screens.add(Robolectric.buildActivity(c).setup().get());
        java.util.regex.Pattern ru = java.util.regex.Pattern.compile("[А-Яа-яЁё]");
        for (Activity a : screens) { List<String> seen = new ArrayList<>(texts(page(a))); walk(page(a), seen);
            for (String x : seen) if (!x.equals("Русский") && !x.equals("Песня") && !x.equals("Группа")) assertFalse(a.getClass().getSimpleName() + " shows Russian in English: " + x, ru.matcher(x).find()); }
    }
}
