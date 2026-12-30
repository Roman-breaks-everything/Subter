# Subter

A panel of quick actions for Xiaomi HyperOS. Double tap the navigation pill, the thin line at the very bottom of the screen, and the panel slides up over whatever app you are in. *Subter* is Latin for “underneath”.

No accessibility service, no internet permission, no third-party libraries. 220 KB, English and Russian.

![Double tap the bar at the bottom of the screen, the panel slides up over the app](screenshots/how.png)

![Four styles in the light theme: Soft glass, Liquid glass, Frosted glass, Custom](screenshots/styles.png)

![The same four styles in the dark theme](screenshots/styles_dark.png)

The phones are drawn; the panels and the settings in them are real screenshots.

## Which phones

| System | State |
|---|---|
| HyperOS 4 | Works. Written and tested on a Xiaomi 14 Ultra, Android 17, EEA firmware. |
| HyperOS 2 | Beta, not tried on a phone yet. See [Older HyperOS](#older-hyperos-beta). |
| HyperOS 1 | Beta, not tried on a phone yet. See [Older HyperOS](#older-hyperos-beta). |
| HyperOS 3, other phones | Nobody has checked. |

Subter takes the place of Xiaomi's voice assistant: HyperOS sends the double tap only to the package `com.miui.voiceassist`, so Subter is installed under that name. It is not a Xiaomi app and is not connected with Xiaomi. If Xiaomi's assistant is on your phone, Subter will not install over it.

## HyperOS 1 to 3 (beta)

This branch, `old-hyperos`, is for older systems. **Nothing here has been tried on such a phone yet**: it is built from what the launchers of HyperOS 1 and 2 do in their code. On HyperOS 4 the beta was checked and works as 3.9 does.

**HyperOS 2.** Its launcher has a double tap on the pill of its own and takes the target from a file inside the package `com.miui.voiceassist`; Subter now ships that file. Look for the double tap of the full screen indicator in Settings → Home screen → System navigation and choose Subter there. If there is no such setting, run once `adb shell settings put secure NavDoubleClick VoiceAssistant`. The zone described below is then not needed. HyperOS 3 has not been looked at.

**HyperOS 1.** The launcher has no double tap on the pill, so Subter catches it itself:

1. Allow **Display over other apps**, then open Action → **Double tap on HyperOS 1–3** and switch it on. Allow autostart and choose “No restrictions” for the battery there too, or HyperOS will stop it.
2. Subter keeps an invisible zone under the pill. The launcher's own window lies above it, so swipes for Home and Recents stay with the system; it passes short taps down, and Subter counts them. In landscape the zone is taken away.
3. Width, height and distance from the edge can be changed; the zone is painted while its settings are open. With the pill hidden in HyperOS the zone is higher by default, and its upper part takes touches from apps.
4. There can be a separate icon that opens the panel at once, for example for the Quick ball.
5. Soft and Liquid glass need HyperOS 4. Here the panel is frosted, with the blur of HyperOS 3 or of Android itself.
6. While the zone is on, Android may refuse taps in a few of its own dialogs, such as switching on an accessibility service ("an app is obscuring a permission request"). Switch the zone off for that moment.
7. If something fails, **Copy the report** on the same screen and attach it to an issue. It holds the phone model, system version, zone settings and the last touches in the zone.

## What it does

- **Double tap on the pill** opens the panel, or runs any single action or app you choose instead.
- **Tiles:** home, previous app, app info, notification shade, quick settings, latest notification, clear notifications, play and pause, next and previous track, volume, ringer mode, Do Not Disturb, auto-rotate, auto brightness, screen lock, Wi-Fi and mobile data, Bluetooth, camera, timers, keyboard picker, voice assistant, and any installed app.
- **Hold a tile** to open the system settings of the same thing.
- **Next to the tiles:** the current track with pause and skip, a volume slider, a brightness slider with auto brightness, dark theme and reading mode.
- **Close it** by pulling it down, tapping outside, going back, or double tapping the pill again. It also closes when you go home or to Recents, and never gets a card there.

## How it looks

- **Four styles:** Soft, Liquid and Frosted glass, and Custom with its own colour, blur, grain and opacity.
- **App icons in one colour,** so that they match the other tiles. Muted and full-colour icons are there too, for all apps or for one.
- Four icon sets, tile shape, corner radius, colours for the light and the dark theme, six ways to appear and their speed.
- Changes wait until you press Save; “Show menu” tries them out first.

You choose how high the panel stands:

![The panel at three heights: at the bottom, in the middle, higher up](screenshots/height.png)

![The settings: tiles, glass, colours and motion, permissions](screenshots/app.png)

## Install

1. Download the APK from the [latest release](https://github.com/Roman-breaks-everything/Subter/releases/latest) and install it. Android 14 or newer.
2. On the app's page in Settings, allow **Display over other apps** and, under **Other permissions**, opening windows while running in the background.
3. Double tap the pill. If nothing happens, `adb shell settings get secure NavDoubleClick` should answer `VoiceAssistant`.

## Older HyperOS (beta)

Take [3.10 beta 1](https://github.com/Roman-breaks-everything/Subter/releases/tag/v3.10-beta1) instead of the latest release. It is built from what the launchers of HyperOS 1 and 2 do in their code and **has not been tried on those systems yet**. On HyperOS 4 it works as 3.9 does. The code is in the branch [`old-hyperos`](https://github.com/Roman-breaks-everything/Subter/tree/old-hyperos).

### HyperOS 1

The launcher has no double tap on the pill, so Subter catches it itself.

![Double tap the pill over an invisible zone, the panel slides up, the zone can be resized](screenshots/zone.png)

1. Install the beta and allow **Display over other apps**.
2. Open Subter → Action → **Double tap on HyperOS 1–3** and switch it on. Allow autostart and choose “No restrictions” for the battery on the same screen, or HyperOS will stop it.
3. Double tap the pill. While that screen is open, the zone is painted blue, so you can try it right there.

Good to know:

- If the pill is hidden in the settings of HyperOS, the zone is a little higher, and its upper part takes touches from apps. Make it lower if that gets in the way.
- In landscape the zone is taken away.
- Soft and Liquid glass need HyperOS 4. Here the panel is frosted.
- While the zone is on, Android may refuse taps in a few of its own dialogs, such as switching on an accessibility service. Switch the zone off for that moment.
- A separate icon that opens the panel at once can be switched on, for example for the Quick ball.
- If the panel does not open, press **Copy the report** on the same screen and attach the text to an [issue](https://github.com/Roman-breaks-everything/Subter/issues). It holds the phone model, the system version, the zone settings and the last touches in the zone.

### HyperOS 2

The launcher has its own double tap on the pill, and Subter registers as its target. Choose Subter for the double tap in Settings → Home screen → System navigation. If there is no such setting, run once `adb shell settings put secure NavDoubleClick VoiceAssistant`. The zone is not needed.

## Permissions

Subter asks for each one when you pick something that needs it; the rest works without them.

| Permission | What for |
|---|---|
| Display over other apps | the panel itself |
| Modify system settings | brightness, auto brightness, auto-rotate |
| Notification access | the current track, latest notification, clearing notifications |
| Do Not Disturb access | Do Not Disturb, ringer mode, dark theme |
| Usage access | previous app, app info |
| Device admin | screen lock |

## Known limits

- **Glass:** HyperOS draws it itself through hidden system methods. If an update of the system breaks them, the panel falls back to a plain dense colour.
- **Dark theme:** the button can only darken. While the dark theme is on by the HyperOS schedule, apps may not turn it off, so the button opens the system screen instead.
- **Reading mode:** HyperOS does not let apps switch it; the button opens its screen.
- **Protected screens** (banks, some system settings) hide windows of other apps. There the panel opens as an ordinary screen, a little later. This was checked in system settings, not in banking apps.

## Build

```
ANDROID_HOME=… JAVA_HOME=… KEY_PASS=… sh build.sh
```

`build.sh` makes the APK without Gradle: Android platform 36, build-tools 37.0.0, JDK 17 or newer. It creates a signing key on the first run. Gradle is used only for the tests: `./gradlew testDebugUnitTest`.

## Icons

[Tabler Icons](https://tabler.io/icons) and [Phosphor Icons](https://phosphoricons.com) under the MIT licence, [Material Symbols](https://fonts.google.com/icons) under Apache 2.0. The licence texts are in [`res/raw`](res/raw) and in the app under Settings → About.

## License

[MIT](LICENSE). The icons keep their own licences, see above.
