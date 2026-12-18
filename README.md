# MediaDock

A minimal interactive Android screensaver for the Lenovo Tab M11 (TB330FU) and other compatible Android 10+ devices.

## Version 0.1.0

- Previous, play/pause toggle and next track via Android system media keys.
- Media volume slider, percentage and mute/unmute via AudioManager.
- Clock using the device's time format, dark dimmed interface, portrait and landscape layout, exit button.
- Android handles screensaver activation when idle and charging, if configured in Settings.
- No Internet permission, analytics, notification access, accessibility service, media library access or music-app integrations. The app does not read playback state or song metadata.

## Build an APK using GitHub Actions

1. Upload all files to the repository root, including the hidden `.github` directory.
2. Push to the `main` branch. The `Build MediaDock APK` workflow runs automatically. It can also be launched manually from the Actions tab.
3. Open the completed workflow run and download the `MediaDock-APK` artifact. Unzip it to obtain `MediaDock-v0.1.0.apk`.
4. Transfer the APK to the tablet, open it, and allow installation from that source if Android requests it. No root or USB debugging is required.

The workflow uses JDK 17, Gradle 8.9, Android Gradle Plugin 8.7.3, Kotlin 2.0.21, and Android API 35. No local Android installation or Gradle wrapper is required for CI. The build is debug-signed, not a production release. Debug keys on cloud runners can change between runs; uninstall the old test APK before installing an update if Android reports a signature mismatch. Re-select the screensaver after reinstalling.

## Set up and test on the tablet

1. Open MediaDock and tap Open screensaver settings. If this does not work, search Settings for Screen saver.
2. Select MediaDock as the screensaver and set it to start while charging, if the option is available.
3. Start music in your usual app, connect the charger, then wait for the display timeout. Do not turn the display off using the power button; that may skip the screensaver. The system preview can be used for a quick preliminary check.
4. Check play/pause, previous and next. Check the volume slider and mute. Press the physical volume buttons and confirm the slider follows them. Tap Exit and confirm it leaves the screensaver. Test both portrait and landscape and repeat with each music app you use.

## Known limitations

- Some device manufacturers restrict third-party screensavers or their interaction. Actual behavior on the Lenovo tablet has not yet been tested.
- Android chooses the recipient of system media key events. Commands are not guaranteed for every app, playback mode, or lock-screen policy. Some apps may restart a track instead of skipping backward. Media volume is local system media volume and may not control remote casting targets or fixed-volume outputs.
- The middle button is always a play/pause toggle; it does not display the player's state. The clock is optional for future customization, not currently configurable.
- The OS manages charging activation, timing and dimming. MediaDock does not bypass device authentication or keep the screen on outside the screensaver.

## Local build (optional)

With Gradle 8.9, JDK 17 and the required Android SDK packages installed, run `gradle assembleDebug lintDebug`.
