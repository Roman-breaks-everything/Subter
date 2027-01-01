package com.pilltap;

import android.app.*;
import android.app.admin.DevicePolicyManager;
import android.app.usage.*;
import android.content.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Process;
import android.provider.*;
import android.util.Log;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;
import com.miui.voiceassist.R;
import java.util.*;

/** Every action works without an accessibility service. "app:<package>" launches an app. */
final class Actions {
    enum Need { NONE, SETTINGS, DND, USAGE, NOTES, ADMIN }

    static final class Info {
        final int icon; final Need need; final String ru, en, aboutRu, aboutEn;
        Info(int icon, Need need, String ru, String en, String aboutRu, String aboutEn) {
            this.icon = icon; this.need = need; this.ru = ru; this.en = en; this.aboutRu = aboutRu; this.aboutEn = aboutEn;
        }
    }

    static final Map<String, Info> ALL = new LinkedHashMap<>();
    private static void add(String id, int icon, Need n, String ru, String en, String aboutRu, String aboutEn) {
        ALL.put(id, new Info(icon, n, ru, en, aboutRu, aboutEn));
    }
    static {
        add("menu", R.drawable.ic_layout_grid, Need.NONE, "Меню с плитками", "Tile menu",
                "Показывает панель с действиями и приложениями, которые ты выбрал", "Shows a panel with the actions and apps you picked");
        add("home", R.drawable.ic_home, Need.NONE, "Главный экран", "Home screen",
                "Сворачивает всё и показывает рабочий стол", "Minimises everything and shows the home screen");
        add("prev", R.drawable.ic_arrow_back_up, Need.USAGE, "Прошлое приложение", "Previous app",
                "Открывает то, чем ты пользовался перед текущим", "Opens the app you used before this one");
        add("info", R.drawable.ic_info_circle, Need.USAGE, "Сведения о приложении", "App info",
                "Системная страница открытого приложения: память, разрешения, остановка", "System page of the open app: storage, permissions, force stop");
        add("shade", R.drawable.ic_arrow_bar_down, Need.NONE, "Шторка уведомлений", "Notification shade",
                "Опускает уведомления, не надо тянуться к верху экрана", "Pulls down notifications without reaching for the top");
        add("qs", R.drawable.ic_adjustments_horizontal, Need.NONE, "Быстрые настройки", "Quick settings",
                "Опускает панель с Wi-Fi, яркостью и другими кнопками", "Pulls down the panel with Wi-Fi, brightness and other buttons");
        add("last", R.drawable.ic_bell, Need.NOTES, "Последнее уведомление", "Latest notification",
                "Сразу переходит туда, куда ведёт самое свежее уведомление", "Goes straight to where the newest notification leads");
        add("clear", R.drawable.ic_bell_x, Need.NOTES, "Очистить уведомления", "Clear notifications",
                "Убирает все, кроме закреплённых", "Removes all except pinned ones");
        add("play", R.drawable.ic_player_pause, Need.NONE, "Пауза и пуск", "Pause and play",
                "Останавливает музыку или видео, повторное нажатие продолжает", "Pauses music or video, press again to resume");
        add("next", R.drawable.ic_player_track_next, Need.NONE, "Следующий трек", "Next track",
                "Переключает музыку вперёд", "Skips forward");
        add("back", R.drawable.ic_player_track_prev, Need.NONE, "Предыдущий трек", "Previous track",
                "Переключает музыку назад", "Skips back");
        add("volume", R.drawable.ic_volume, Need.NONE, "Громкость", "Volume",
                "Выводит системный ползунок громкости, как от боковой кнопки", "Shows the system volume slider, like the side key");
        add("silent", R.drawable.ic_device_mobile_vibration, Need.DND, "Режим звонка", "Ringer mode",
                "Переключает по кругу: звук, вибрация, без звука", "Cycles through sound, vibrate and silent");
        add("dnd", R.drawable.ic_moon, Need.DND, "Не беспокоить", "Do not disturb",
                "Включает или выключает режим. Проходит только важное", "Turns the mode on or off. Only priority alerts get through");
        add("rotate", R.drawable.ic_device_mobile_rotated, Need.SETTINGS, "Автоповорот", "Auto-rotate",
                "Включает или выключает поворот экрана вслед за телефоном", "Turns screen rotation on or off");
        add("autobright", R.drawable.ic_brightness_auto, Need.SETTINGS, "Автояркость", "Auto brightness",
                "Включает или выключает подстройку яркости под освещение", "Turns automatic brightness on or off");
        add("lock", R.drawable.ic_lock, Need.ADMIN, "Блокировка экрана", "Screen lock",
                "Гасит экран. После этого Android попросит код, отпечаток не подойдёт", "Turns the screen off. Android will then ask for your PIN, not a fingerprint");
        add("net", R.drawable.ic_wifi, Need.NONE, "Wi-Fi и мобильная сеть", "Wi-Fi and mobile data",
                "Открывает окно с переключателями. Сам ничего не включает: Android не разрешает", "Opens a window with the switches. Android does not let apps flip them");
        add("bt", R.drawable.ic_bluetooth, Need.NONE, "Bluetooth", "Bluetooth",
                "Открывает настройки: подключить наушники, колонку, часы", "Opens settings to connect headphones, a speaker or a watch");
        add("camera", R.drawable.ic_camera, Need.NONE, "Камера", "Camera",
                "Запускает камеру в режиме фото", "Starts the camera in photo mode");
        add("monitor", R.drawable.ic_cpu, Need.NONE, "Системный монитор", "System monitor",
                "Показывает загрузку и температуру процессора, память и хранилище", "Shows processor load and temperature, memory and storage");
        add("tempus", R.drawable.ic_hourglass, Need.NONE, "Tempus", "Tempus",
                "Показывает, сколько времени осталось в группах Tempus, и открывает его", "Shows the time left in the groups of Tempus and opens it");
        add("timer", R.drawable.ic_hourglass, Need.NONE, "Таймеры", "Timers",
                "Открывает таймеры в приложении «Часы»", "Opens timers in the Clock app");
        add("keyboard", R.drawable.ic_keyboard, Need.NONE, "Выбор клавиатуры", "Keyboard picker",
                "Показывает список клавиатур, если их несколько", "Shows the list of keyboards if you have several");
        add("assist", R.drawable.ic_microphone, Need.NONE, "Голосовой помощник", "Voice assistant",
                "Запускает помощника, выбранного в настройках Android", "Starts the assistant chosen in Android settings");
    }
    /** Russian name, English name, then the actions of the group. */
    static final String[][] GROUPS = {
            {"Переходы", "Navigation", "home", "prev", "info"},
            {"Уведомления и быстрые кнопки", "Notifications and toggles", "shade", "qs", "last", "clear"},
            {"Музыка и звук", "Music and sound", "play", "next", "back", "volume", "silent", "dnd"},
            {"Экран", "Screen", "rotate", "autobright", "lock"},
            {"Связь", "Connections", "net", "bt"},
            {"Инструменты", "Tools", "camera", "timer", "keyboard", "assist"},
            {"Сведения", "Readings", "monitor", "tempus"}};
    /** Tiles that show something; "monitor" does nothing when tapped. */
    static boolean shows(String id) { return id.equals("monitor") || id.equals("tempus"); }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("p", Context.MODE_PRIVATE); }

    static String title(Context c, String id) {
        if (id.startsWith("app:")) try {
            return c.getPackageManager().getApplicationLabel(
                    c.getPackageManager().getApplicationInfo(id.substring(4), 0)).toString();
        } catch (Exception e) { return id.substring(4); }
        Info i = ALL.get(id); return i == null ? "—" : Lang.t(c, i.ru, i.en);
    }
    static String about(Context c, String id) {
        Info i = ALL.get(id); return i == null ? Lang.t(c, "Открывает приложение", "Opens the app") : Lang.t(c, i.aboutRu, i.aboutEn);
    }
    /** Null for an action that is not a switch. The ringer counts as on when it is not at its usual sound. */
    static Boolean state(Context c, String id) {
        switch (id) {
            case "rotate": return Settings.System.getInt(c.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) == 1;
            case "autobright": return Modes.auto(c);
            case "dnd": return c.getSystemService(NotificationManager.class).getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL;
            case "silent": return c.getSystemService(AudioManager.class).getRingerMode() != AudioManager.RINGER_MODE_NORMAL;
            default: return null;
        }
    }
    static String ringer(Context c) {
        int m = c.getSystemService(AudioManager.class).getRingerMode();
        return m == AudioManager.RINGER_MODE_NORMAL ? Lang.t(c, "Звук включён", "Sound on") : m == AudioManager.RINGER_MODE_VIBRATE ? Lang.t(c, "Вибрация", "Vibrate") : Lang.t(c, "Без звука", "Silent");
    }
    static Need need(String id) { Info i = ALL.get(id); return i == null ? Need.NONE : i.need; }
    static boolean missing(Context c, String id) { return !granted(c, need(id)); }
    static String needName(Context c, Need n) {
        switch (n) {
            case SETTINGS: return Lang.t(c, "Изменение настроек системы", "Modify system settings");
            case DND: return Lang.t(c, "Доступ к режиму «Не беспокоить»", "Do Not Disturb access");
            case USAGE: return Lang.t(c, "Доступ к истории использования", "Usage access");
            case NOTES: return Lang.t(c, "Доступ к уведомлениям", "Notification access");
            default: return Lang.t(c, "Администратор устройства", "Device admin");
        }
    }
    /** Until the first choice the double tap opens the panel: it works on any phone, whatever is installed. */
    static String doubleTap(Context c) { return prefs(c).getString("double", "menu"); }
    static boolean chosen(Context c) { return prefs(c).contains("double"); }
    static List<String> menu(Context c) { return menu(prefs(c)); }
    static List<String> menu(SharedPreferences p) {
        List<String> r = new ArrayList<>();
        // Skips blanks and actions that a newer or older version does not know.
        for (String id : p.getString("menu", "app:com.anthropic.claude,prev,shade,rotate,silent,camera").split(","))
            if ((id.startsWith("app:") || ALL.containsKey(id)) && !r.contains(id)) r.add(id);
        return r;
    }
    static void saveMenu(SharedPreferences p, List<String> m) { p.edit().putString("menu", String.join(",", m)).apply(); }
    /** Sizes of the tiles that are not ordinary: 2 is wide (two columns), 4 is large (two by two). */
    static Map<String, Integer> sizes(SharedPreferences p) {
        Map<String, Integer> r = new HashMap<>();
        for (String s : p.getString("sizes", "").split(";")) { int i = s.lastIndexOf('='); if (i > 0) try { int n = Integer.parseInt(s.substring(i + 1)); if (n == 2 || n == 4) r.put(s.substring(0, i), n); } catch (NumberFormatException e) { /* a broken entry is an ordinary tile */ } }
        for (String id : menu(p)) if (shows(id) && !r.containsKey(id)) r.put(id, 2); // a list of readings needs at least a wide tile
        return r;
    }
    static void setSize(SharedPreferences p, String id, int size) {
        Map<String, Integer> m = sizes(p); if (size == 2 || size == 4) m.put(id, size); else m.remove(id);
        StringBuilder s = new StringBuilder(); for (String k : menu(p)) if (m.containsKey(k)) s.append(s.length() > 0 ? ";" : "").append(k).append('=').append(m.get(k));
        p.edit().putString("sizes", s.toString()).apply();
    }
    /** Ready layouts: all ordinary; two wide and four ordinary in turn; one large with two wide beside it, the rest ordinary. */
    static void scheme(Context c, SharedPreferences p, String name) {
        List<String> m = menu(p); SharedPreferences.Editor e = p.edit();
        // The monitor and Tempus are cards across the panel in the grid, and the large and the wide block among the large tiles.
        boolean large = name.equals("large"), tempus = Limits.installed(c);
        if (large) {
            if (Blocks.Kind.TEMPUS.on(p) && tempus || m.contains("tempus")) { m.remove("tempus"); m.add(0, "tempus"); e.putBoolean("block_TEMPUS", false); }
            if (Blocks.Kind.STATUS.on(p) || m.contains("monitor")) { m.remove("monitor"); m.add(0, "monitor"); e.putBoolean("block_STATUS", false); }
        } else {
            if (m.remove("monitor")) e.putBoolean("block_STATUS", true);
            if (m.remove("tempus")) e.putBoolean("block_TEMPUS", true);
        }
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < m.size(); i++) {
            int n = name.equals("blocks") ? (i % 6 < 2 ? 2 : 1) : large ? (i == 0 ? 4 : i < 3 ? 2 : 1) : 1;
            if (n != 1) s.append(s.length() > 0 ? ";" : "").append(m.get(i)).append('=').append(n);
        }
        e.putString("menu", String.join(",", m)).putString("sizes", s.toString()).apply();
    }

    static boolean granted(Context c, Need n) {
        switch (n) {
            case SETTINGS: return Settings.System.canWrite(c);
            case DND: return c.getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
            case USAGE: return c.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
            case NOTES: return c.getSystemService(NotificationManager.class)
                    .isNotificationListenerAccessGranted(new ComponentName(c, Notes.class));
            case ADMIN: return c.getSystemService(DevicePolicyManager.class).isAdminActive(new ComponentName(c, Admin.class));
            default: return true;
        }
    }

    static Intent request(Context c, Need n) {
        Uri me = Uri.parse("package:" + c.getPackageName());
        switch (n) {
            case SETTINGS: return new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, me);
            case DND: return new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
            case USAGE: return new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            case NOTES: return new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            default: return new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(c, Admin.class));
        }
    }

    static void run(Context c, String id) {
        Log.i("PillTap", "action " + id);
        try {
            Info i = ALL.get(id);
            if (i != null && !granted(c, i.need)) {
                toast(c, Lang.t(c, "Нужно разрешение: ", "Permission needed: ") + needName(c, i.need));
                open(c, request(c, i.need));
            } else perform(c, id);
        } catch (Exception e) {
            Log.w("PillTap", "action failed " + id, e);
            toast(c, Lang.t(c, "Не получилось: ", "Failed: ") + title(c, id));
        }
    }

    /** Holding a tile: the system screen of the same feature. The first screen this phone has is opened. */
    static void settings(Context c, String id) {
        Log.i("PillTap", "settings " + id);
        for (Intent i : settingsOf(c, id)) try { open(c, i); return; } catch (ActivityNotFoundException | SecurityException e) { Log.i("PillTap", "no screen " + i); }
        toast(c, Lang.t(c, "Не получилось открыть настройки", "Could not open settings"));
    }
    static List<Intent> settingsOf(Context c, String id) {
        List<Intent> r = new ArrayList<>();
        if (id.startsWith("app:")) r.add(details(id.substring(4)));
        else switch (id) {
            case "menu": r.add(new Intent(c, SettingsActivity.class)); break;
            case "home": r.add(new Intent(Settings.ACTION_HOME_SETTINGS)); break;
            case "prev": case "info": r.add(new Intent(Settings.ACTION_APPLICATION_SETTINGS)); break;
            case "shade": case "qs": case "last": case "clear": r.add(new Intent("android.settings.NOTIFICATION_SETTINGS")); break;
            case "play": case "next": case "back": case "volume": case "silent": r.add(new Intent(Settings.ACTION_SOUND_SETTINGS)); break;
            case "dnd": r.add(new Intent("android.settings.ZEN_MODE_SETTINGS")); r.add(new Intent(Settings.ACTION_SOUND_SETTINGS)); break;
            case "rotate": r.add(new Intent(Settings.ACTION_AUTO_ROTATE_SETTINGS)); r.add(new Intent(Settings.ACTION_DISPLAY_SETTINGS)); break;
            case "x_dark": r.add(new Intent().setClassName("com.android.settings", "com.android.settings.display.DarkModeActivity")); r.add(new Intent("android.settings.DARK_THEME_SETTINGS")); r.add(new Intent().setClassName("com.android.settings", "com.android.settings.Settings$DarkThemeSettingsActivity")); r.add(new Intent(Settings.ACTION_DISPLAY_SETTINGS)); break;
            case "x_read": r.add(new Intent().setClassName("com.android.settings", "com.android.settings.display.ScreenPaperModeActivity")); r.add(new Intent(Settings.ACTION_DISPLAY_SETTINGS)); break;
            case "autobright": r.add(new Intent(Settings.ACTION_DISPLAY_SETTINGS)); break;
            case "lock": r.add(new Intent(Settings.ACTION_SECURITY_SETTINGS)); break;
            case "net": r.add(new Intent(Settings.ACTION_WIFI_SETTINGS)); break;
            case "bt": r.add(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); break;
            case "keyboard": r.add(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)); break;
            case "assist": r.add(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)); break;
            case "camera": of(c, exact(c, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "com.android.camera"), r); break;
            case "timer": of(c, new Intent(AlarmClock.ACTION_SHOW_TIMERS), r); break;
            case "tempus": r.add(details(Limits.APP)); break;
            case "monitor": r.add(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)); r.add(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)); break;
        }
        r.add(new Intent(Settings.ACTION_SETTINGS)); return r;
    }
    private static Intent details(String pkg) { return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)); }
    /** The same request, addressed to this app if it can answer: otherwise Android asks which of several to open. */
    private static Intent exact(Context c, Intent i, String pkg) {
        if (pkg == null) return i;
        Intent one = new Intent(i).setPackage(pkg); return c.getPackageManager().resolveActivity(one, 0) == null ? i : one;
    }
    /** The assistant chosen in Android settings. Google refuses ACTION_VOICE_COMMAND from other apps, so it is asked by name. */
    private static String assistant(Context c) {
        try { ComponentName n = ComponentName.unflattenFromString(String.valueOf(Settings.Secure.getString(c.getContentResolver(), "assistant"))); return n == null ? null : n.getPackageName(); }
        catch (RuntimeException e) { Log.w("PillTap", "assistant unknown", e); return null; }
    }
    /** The page of the app that answers this request. */
    private static void of(Context c, Intent what, List<Intent> r) {
        android.content.pm.ResolveInfo i = c.getPackageManager().resolveActivity(what, 0);
        if (i != null && !i.activityInfo.packageName.equals("android")) r.add(details(i.activityInfo.packageName));
    }

    private static void perform(Context c, String id) throws Exception {
        AudioManager audio = c.getSystemService(AudioManager.class);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (id.startsWith("app:")) { openApp(c, id.substring(4)); return; }
        switch (id) {
            case "menu": Overlay.show(c, null); break;
            case "home": open(c, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); break;
            case "prev": { List<String> r = recent(c);
                if (r.size() > 1) openApp(c, r.get(1)); else toast(c, Lang.t(c, "Прошлого приложения нет", "No previous app")); break; }
            case "info": { List<String> r = recent(c);
                if (!r.isEmpty()) open(c, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + r.get(0)))); break; }
            case "shade": statusBar(c, "expandNotificationsPanel"); break;
            case "qs": statusBar(c, "expandSettingsPanel"); break;
            case "last": if (Notes.live == null || !Notes.live.openLatest()) toast(c, Lang.t(c, "Уведомлений нет", "No notifications")); break;
            case "clear": if (Notes.live != null) Notes.live.cancelAllNotifications(); break;
            case "lock": c.getSystemService(DevicePolicyManager.class).lockNow(); break;
            case "play": key(audio, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); break;
            case "next": key(audio, KeyEvent.KEYCODE_MEDIA_NEXT); break;
            case "back": key(audio, KeyEvent.KEYCODE_MEDIA_PREVIOUS); break;
            case "volume": audio.adjustVolume(AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI); break;
            case "silent": { int m = audio.getRingerMode();
                int next = m == AudioManager.RINGER_MODE_NORMAL ? AudioManager.RINGER_MODE_VIBRATE
                        : m == AudioManager.RINGER_MODE_VIBRATE ? AudioManager.RINGER_MODE_SILENT : AudioManager.RINGER_MODE_NORMAL;
                audio.setRingerMode(next);
                toast(c, next == 2 ? Lang.t(c, "Звук включён", "Sound on") : next == 1 ? Lang.t(c, "Вибрация", "Vibrate") : Lang.t(c, "Без звука", "Silent")); break; }
            case "dnd": { boolean on = nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
                nm.setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_ALL
                        : NotificationManager.INTERRUPTION_FILTER_PRIORITY);
                toast(c, on ? Lang.t(c, "Не беспокоить: выключено", "Do not disturb: off") : Lang.t(c, "Не беспокоить: включено", "Do not disturb: on")); break; }
            case "rotate": flip(c, Settings.System.ACCELEROMETER_ROTATION, Lang.t(c, "Автоповорот", "Auto-rotate")); break;
            case "autobright": flip(c, Settings.System.SCREEN_BRIGHTNESS_MODE, Lang.t(c, "Автояркость", "Auto brightness")); break;
            case "net": open(c, new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)); break;
            case "bt": open(c, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); break;
            case "keyboard": c.getSystemService(InputMethodManager.class).showInputMethodPicker(); break;
            case "assist": open(c, exact(c, new Intent(Intent.ACTION_ASSIST), assistant(c))); break;
            case "timer": open(c, new Intent(AlarmClock.ACTION_SHOW_TIMERS)); break;
            case "tempus": { Intent i = Limits.open(c); if (i != null) open(c, i); break; }
            case "monitor": break;
            case "camera": open(c, exact(c, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "com.android.camera")); break;
            default: toast(c, Lang.t(c, "Действие не выбрано", "No action chosen"));
        }
    }

    /** Apps by last use, newest first, without the launcher and PillTap itself. */
    private static List<String> recent(Context c) {
        long now = System.currentTimeMillis();
        UsageEvents events = c.getSystemService(UsageStatsManager.class).queryEvents(now - 6 * 3600_000L, now);
        LinkedHashSet<String> order = new LinkedHashSet<>();
        UsageEvents.Event e = new UsageEvents.Event();
        while (events.getNextEvent(e)) if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
            order.remove(e.getPackageName()); order.add(e.getPackageName());
        }
        List<String> r = new ArrayList<>(order); Collections.reverse(r);
        String home = c.getPackageManager().resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0).activityInfo.packageName;
        r.removeIf(p -> p.equals(home) || p.equals(c.getPackageName())
                || c.getPackageManager().getLaunchIntentForPackage(p) == null);
        return r;
    }

    private static void flip(Context c, String key, String name) {
        int v = Settings.System.getInt(c.getContentResolver(), key, 0) == 0 ? 1 : 0;
        Settings.System.putInt(c.getContentResolver(), key, v);
        toast(c, name + (v == 1 ? Lang.t(c, ": включено", ": on") : Lang.t(c, ": выключено", ": off")));
    }

    private static void statusBar(Context c, String method) throws Exception {
        Object bar = c.getSystemService("statusbar");
        bar.getClass().getMethod(method).invoke(bar);
    }

    private static void key(AudioManager a, int code) {
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }

    private static void openApp(Context c, String pkg) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) toast(c, Lang.t(c, "Приложение не установлено", "The app is not installed")); else open(c, i);
    }

    static void open(Context c, Intent i) { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    /** What holding a tile of an app does: "info" opens its system page, "float" opens the app in a floating window. */
    static boolean holdFloats(Context c) { return prefs(c).getString("hold", "info").equals("float"); }
    /** Opens the app in a window over what is on the screen. Where the system has no such windows the app simply opens. False when the app is gone. */
    static boolean floating(Context c, String id) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(id.substring(4)); if (i == null) return false;
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics(); int w = (int) (m.widthPixels * .86f), h = (int) (m.heightPixels * .6f), l = (m.widthPixels - w) / 2, t = (int) (m.heightPixels * .14f);
        android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic(); o.setLaunchBounds(new android.graphics.Rect(l, t, l + w, t + h));
        android.os.Bundle b = o.toBundle(); b.putInt("android.activity.windowingMode", 5); // the setter of the free window mode is hidden from apps, its key in the options is read all the same
        try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), b); } catch (RuntimeException e) { open(c, i); }
        return true;
    }
    static void toast(Context c, String s) { Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_SHORT).show(); }
}
