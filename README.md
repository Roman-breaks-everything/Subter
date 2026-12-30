# Subter

A quick actions panel for Xiaomi HyperOS. Double-tap the navigation pill at the bottom of the screen and the panel slides up over any app.

- No accessibility service
- No internet permission
- No dependencies, 220 KB
- English and Russian

![Double-tap the pill, the panel slides up over the app](screenshots/how.png)

![Four styles, light theme](screenshots/styles.png)

![Four styles, dark theme](screenshots/styles_dark.png)

## Compatibility

| HyperOS | Status |
|---|---|
| 4 | Works. Tested on a Xiaomi 14 Ultra (Android 17, EEA). |
| 1 | [Beta](#older-hyperos-beta). Tried on one Xiaomi 14 with the pill hidden. |
| 2 | [Beta](#older-hyperos-beta), not tested on a real device yet. |
| 3 | Not tested. |

Subter installs as `com.miui.voiceassist`, because HyperOS only sends the double tap to that package. It is not a Xiaomi app. If Xiaomi's voice assistant is already on your phone, Subter can't be installed.

## Features

- Double-tap the pill to open the panel, or to launch a single action or app directly.
- Tiles: home, previous app, app info, notification shade, quick settings, media controls, volume, ringer mode, Do Not Disturb, auto-rotate, auto-brightness, screen lock, Wi-Fi, Bluetooth, camera, timers, keyboard picker, voice assistant, and any installed app.
- Long-press a tile to open its system settings.
- Optional extras: now playing, volume and brightness sliders, dark theme and reading mode buttons.
- Close the panel by swiping it down, tapping outside, pressing back, or double-tapping the pill again.

## Customization

- Four styles: Soft glass, Liquid glass, Frosted glass, and Custom with your own color, blur, grain and opacity.
- App icons can be monochrome to match the tiles, muted, or full color.
- Icon sets, tile shape, corner radius, accent colors, panel height, animations.

![The panel at three heights](screenshots/height.png)

![Settings: tiles, style, colors, permissions](screenshots/app.png)

## Install

1. Download the APK from the [latest release](https://github.com/Roman-breaks-everything/Subter/releases/latest). Requires Android 14 or newer.
2. In the app's system settings, allow **Display over other apps** and, under **Other permissions**, opening windows while running in the background.
3. Open Subter and choose what the double tap opens: one app or the panel.
4. Double-tap the pill.

If nothing happens, run `adb shell settings get secure NavDoubleClick`. It should return `VoiceAssistant`.

## Older HyperOS (beta)

Use [3.10 beta 2](https://github.com/Roman-breaks-everything/Subter/releases/tag/v3.10-beta2). Beta 1 was tried on a Xiaomi 14 with HyperOS 1.0.14 and a hidden pill; beta 2 fixes what that run found. With the pill shown, and on HyperOS 2, nothing has been tested on a real device yet. The source is in the [`old-hyperos`](https://github.com/Roman-breaks-everything/Subter/tree/old-hyperos) branch.

### HyperOS 1

The launcher has no double-tap gesture, so Subter adds an invisible tap zone under the pill.

![Double-tap the pill, the panel slides up, the zone can be resized](screenshots/zone.png)

1. Install the beta. In the app's system settings, allow **Display over other apps** and, under **Other permissions**, opening windows while running in the background.
2. In Subter, go to Action → **Double tap on HyperOS 1–3** and turn it on. On the same screen, enable autostart and set the battery saver to “No restrictions”. Without autostart the zone is gone after a restart or a crash until you open Subter again; HyperOS may switch autostart off when the app is updated.
3. Double-tap the pill. While that screen is open, the zone is highlighted in blue, so you can test it right there.

Notes:

- System swipes for Home and Recents keep working.
- If the pill is hidden in HyperOS settings, the zone lies over the app: taps and scrolling inside it don't reach the app. Keep it small.
- On screens that hide overlays (banking apps, some system settings) the zone is hidden too, so the double tap doesn't work there.
- The zone is off in landscape.
- Soft and Liquid glass require HyperOS 4. The panel uses Frosted glass instead.
- While the zone is on, Android may ignore taps in some system dialogs, such as enabling an accessibility service. Turn the zone off for a moment.
- Android may keep a notification that Subter is displaying over other apps. Give Subter notification access and it hides it, or mute that notification.
- You can add a separate icon that opens the panel directly, for example for Quick ball.
- Not working? Tap **Copy the report** on that screen and paste it into an [issue](https://github.com/Roman-breaks-everything/Subter/issues).

### HyperOS 2

The launcher has its own double-tap gesture, and Subter registers as its target. Select Subter for the double tap in Settings → Home screen → System navigation. If the option isn't there, run `adb shell settings put secure NavDoubleClick VoiceAssistant`. The tap zone isn't needed.

## Permissions

Each permission is requested only when you add something that needs it.

| Permission | Used for |
|---|---|
| Display over other apps | the panel |
| Modify system settings | brightness, auto-brightness, auto-rotate |
| Notification access | now playing, latest notification, clearing notifications |
| Do Not Disturb access | Do Not Disturb, ringer mode, dark theme |
| Usage access | previous app, app info |
| Device admin | screen lock |

## Known limitations

- The glass effects use hidden HyperOS APIs. If a system update breaks them, the panel falls back to a solid color.
- While dark mode is on by the HyperOS schedule, apps can't turn it off, so the dark theme button opens the system setting instead.
- Apps can't toggle reading mode, so that button opens the system setting too.
- Banking apps and some system screens hide overlays. There the panel opens as a regular screen, slightly slower. Not tested with banking apps.

## Build

```
ANDROID_HOME=… JAVA_HOME=… KEY_PASS=… sh build.sh
```

No Gradle needed: Android platform 36, build-tools 37.0.0, JDK 17 or newer. A signing key is generated on the first run. To run the tests: `./gradlew testDebugUnitTest`.

## Credits

Icons: [Tabler Icons](https://tabler.io/icons) and [Phosphor Icons](https://phosphoricons.com) (MIT), [Material Symbols](https://fonts.google.com/icons) (Apache 2.0). License texts are in [`res/raw`](res/raw).

## License

[MIT](LICENSE)
