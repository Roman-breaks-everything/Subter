# Subter

A panel of quick actions for Xiaomi HyperOS. Double tap the navigation pill at the bottom of the screen and it slides up over whatever app you are in. *Subter* is Latin for “underneath”.

No accessibility service. No internet permission: nothing leaves the phone. No third-party libraries, 220 KB. English and Russian UI.

<p>
  <img src="screenshots/soft.png" width="200">
  <img src="screenshots/liquid.png" width="200">
  <img src="screenshots/frosted.png" width="200">
  <img src="screenshots/custom.png" width="200">
</p>
<p>
  <img src="screenshots/soft_dark.png" width="200">
  <img src="screenshots/liquid_dark.png" width="200">
  <img src="screenshots/frosted_dark.png" width="200">
  <img src="screenshots/custom_dark.png" width="200">
</p>

Left to right: Soft glass, Liquid glass, Frosted glass, Custom.

## Read this first

- **It is made for one phone.** Written and tested on a Xiaomi 14 Ultra with HyperOS 4 (Android 17, EEA firmware). Other phones and versions may work, but nobody has checked.
- **It takes the place of Xiaomi's voice assistant.** HyperOS sends the double tap on the pill only to the package `com.miui.voiceassist`, so Subter is installed under that name. It is not a Xiaomi app and is not connected with Xiaomi. If Xiaomi's assistant is on your phone, Subter will not install over it.
- The glass is drawn by HyperOS itself through hidden system methods. An update of the system may break it; then the panel falls back to a plain dense colour.

## What it does

- **Double tap on the pill** opens the panel, or runs any single action or app you choose instead.
- **Tiles:** home, previous app, app info, notification shade, quick settings, latest notification, clear notifications, play and pause, next and previous track, volume, ringer mode, Do Not Disturb, auto-rotate, auto brightness, screen lock, Wi-Fi and mobile data, Bluetooth, camera, timers, keyboard picker, voice assistant, and any installed app.
- **Hold a tile** to open the system settings of the same thing.
- **Next to the tiles:** the current track with pause and skip, a volume slider, a brightness slider with auto brightness, dark theme and reading mode.
- **Close it** by pulling it down, tapping outside, going back, or double tapping the pill again. It also closes by itself when you go home or to Recents, and never gets a card there.

## How it looks

- **Four styles:** Soft, Liquid and Frosted glass, and Custom with its own colour, colour strength, background blur, blur under the buttons, grain and opacity.
- **App icons in one colour,** so that they match the other tiles. Muted and full-colour icons are there too, for all apps or for one.
- Four icon sets, tile shape, corner radius, colours for the light and the dark theme, height on the screen, six ways to appear and their speed.
- Changes wait until you press Save; “Show menu” tries them out first.

<p>
  <img src="screenshots/menu.png" width="200">
  <img src="screenshots/design.png" width="200">
  <img src="screenshots/design_more.png" width="200">
  <img src="screenshots/settings.png" width="200">
</p>

## Install

1. Download the APK from the [latest release](https://github.com/Roman-breaks-everything/Subter/releases/latest) and install it. Android 14 or newer.
2. In the app's page in Settings, allow **Display over other apps** and, under **Other permissions**, opening windows while running in the background. Without them the double tap has nothing to open the panel with.
3. Double tap the pill. If nothing happens, check that HyperOS sends the gesture to the assistant: `adb shell settings get secure NavDoubleClick` should answer `VoiceAssistant`. It was so on the test phone from the start.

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

- **Dark theme:** the button can only darken. While the dark theme is on by the HyperOS schedule, apps may not turn it off, so the button opens the system screen instead.
- **Reading mode:** HyperOS does not let apps switch it; the button opens its screen.
- **Protected screens** (banks, some system settings) hide windows of other apps. There the panel opens as an ordinary screen, a little later. This was checked in system settings, not in banking apps.

## Build

```
ANDROID_HOME=… JAVA_HOME=… KEY_PASS=… sh build.sh
```

`build.sh` makes the APK without Gradle: Android platform 36, build-tools 37.0.0, JDK 17 or newer. It creates a signing key on the first run. Gradle is used only for the tests:

```
./gradlew testDebugUnitTest
```

The code is still in the package `com.pilltap`, after the app's first name.

## Icons

[Tabler Icons](https://tabler.io/icons) and [Phosphor Icons](https://phosphoricons.com) under the MIT licence, [Material Symbols](https://fonts.google.com/icons) under Apache 2.0. The licence texts are in [`res/raw`](res/raw) and in the app under Settings → About.

## License

[MIT](LICENSE). The icons keep their own licences, see above.
