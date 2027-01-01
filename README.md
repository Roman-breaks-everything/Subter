# Subter: quick actions panel for Android and Xiaomi HyperOS

Double-tap the navigation pill (the gesture bar at the bottom of the screen), and a panel with quick settings, music and app shortcuts slides up over your app. Volume and brightness are right under your thumb.

- Your look: Xiaomi, liquid or frosted glass, or your own colors. Choose the tiles, their shape and the panel height.
- No accessibility service and no internet permission.
- Each permission is requested only when you add something that needs it.

**[Download the APK](https://github.com/Roman-breaks-everything/Subter/releases/latest)** · Android 14 or newer · works on HyperOS 4 and 1, not tested on HyperOS 2 and 3 · free, open source · English and Russian

**Before you install:** if Xiaomi's voice assistant is already on your phone, Subter can't be installed. [Why](#compatibility)

![Double-tap the pill, the panel slides up over the app](screenshots/how.png)

![Four styles, light theme](screenshots/styles.png)

![Four styles, dark theme](screenshots/styles_dark.png)

## Compatibility

| System | Status |
|---|---|
| HyperOS 4 | Works. Tested on a Xiaomi 14 Ultra (Android 17, EEA). |
| HyperOS 1 | Works with a [tap zone](#hyperos-1). Tested on a Xiaomi 14 (HyperOS 1.0.14, Android 14, EEA). |
| HyperOS 2 | Not tested. [How it should work](#hyperos-2). |
| HyperOS 3 | Not tested. |
| Other Android phones | Works with a [tap zone](#hyperos-1). Tested only in an emulator (plain Android 16). |

Using another phone? [Tell me how it works](https://github.com/Roman-breaks-everything/Subter/issues).

Subter installs as `com.miui.voiceassist`, because HyperOS only sends the double tap to that package. It is not a Xiaomi app. If Xiaomi's voice assistant is already on your phone, Subter can't be installed.

## Features

- Double-tap the pill to open the panel, or to launch a single action or app directly.
- Tiles: home, previous app, app info, notification shade, quick settings, media controls, volume, ringer mode, Do Not Disturb, auto-rotate, auto-brightness, screen lock, Wi-Fi, Bluetooth, camera, timers, keyboard picker, voice assistant, and any installed app.
- Tiles come in three sizes: regular, wide and large. Pick a ready layout or size each tile yourself.
- Long-press a tile to open its system settings. For app tiles you can switch this to opening the app in a floating window.
- Optional extras: now playing, volume and brightness sliders, dark theme and reading mode buttons, a system monitor (CPU load and temperature, memory, storage).
- If you use [Tempus](https://github.com/Roman-breaks-everything/tempus-screen-time) 5.15 or newer, the panel shows the time left in its groups.
- The system monitor and Tempus are cards across the panel. In the Large layout they become the large and the wide block.
- Put the tiles and the extras in any order.
- Close the panel by swiping it down, tapping outside, pressing back, or double-tapping the pill again.

![System monitor and Tempus as cards in the grid and as blocks among large tiles](screenshots/monitor.png)

## Customization

- Four styles: Xiaomi glass, Liquid glass, Frosted glass, and Custom with your own color, blur, grain and opacity.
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

## Older HyperOS

### HyperOS 1

The launcher has no double-tap gesture, so Subter adds an invisible tap zone under the pill.

![Double-tap the pill, the panel slides up, the zone can be resized](screenshots/zone.png)

1. Install Subter as described above.
2. In Subter, go to Action → **Double tap on HyperOS 1–3** and turn it on. On the same screen, enable autostart, or the zone won't come back after a restart.
3. Double-tap the pill. While that screen is open, the zone is highlighted in blue, so you can test it right there.

Notes:

- System swipes for Home and Recents keep working.
- If the pill is hidden in HyperOS settings, taps and scrolling inside the zone don't reach the app. Keep the zone small.
- The zone is off in landscape.
- With three-button navigation the zone under the buttons gets no taps. Turn on **Separate icon for the panel** on the same screen instead.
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
- The system monitor shows what the phone lets apps read. Where CPU load is hidden, it is estimated from core speeds and marked with `~`; where CPU sensors are hidden, the battery temperature is shown instead. Tested on a Xiaomi 14 Ultra.
- Banking apps and some system screens hide overlays. There the panel opens as a regular screen, slightly slower. Not tested with banking apps.

## Build

`sh build.sh` with `ANDROID_HOME`, `JAVA_HOME` and `KEY_PASS` set. Tests: `./gradlew testDebugUnitTest`.

## Credits

Icons: [Tabler Icons](https://tabler.io/icons) and [Phosphor Icons](https://phosphoricons.com) (MIT), [Material Symbols](https://fonts.google.com/icons) (Apache 2.0). License texts are in [`res/raw`](res/raw).

## License

[MIT](LICENSE)
