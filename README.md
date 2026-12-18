# MediaDock

An offline, native Android music-control dashboard and interactive charging screensaver for phones and tablets running Android 10 (API 29) or later. No device-brand lock-in, no music-provider SDKs, no backend, ads, analytics or internet permission.

## v0.2.0

- Responsive portrait and landscape layouts, with a side-by-side clock and player on wider displays.
- Optional live track title, artist and local media-session album artwork; live playback state and elapsed/remaining time; seeking if supported by the player.
- System media-key fallback and local media volume controls even without notification access. Remote casting/fixed-volume outputs may not follow local volume.
- Four themes: Midnight Glass, Champagne, Deep Ocean and Pure Night.
- Configurable clock, date (device locale/time format), battery/charging status, artwork, metadata, progress, volume and brightness controls.
- Window-only brightness (5–100%), automatic night dimming (10 PM–7 AM device local time), and optional subtle position shifting every minute to reduce persistent static imagery. This does not guarantee burn-in prevention.
- Manual full-screen dashboard for devices without native third-party screensavers. It keeps the display awake only while open; it does not replace the lock screen or start automatically on charge.

## Setup

1. Install the APK and open MediaDock. Use **Open dashboard** to test immediately, or **Open Android screensaver settings** to select MediaDock. Choose While charging, if available, and let the display time out (do not manually power off the screen).
2. For track info, play/pause state, artwork and seek, tap **Manage notification access** and enable MediaDock in Android settings. Android grants the listener broad notification access; MediaDock does not implement notification-content callbacks, store track history, or transmit data. It uses the enabled listener solely as authorization to obtain Android media sessions. If a sideloaded app is blocked by restricted settings, review Android App info > three-dot menu > Allow restricted settings, if available, before granting access. This is optional and only for a trusted build.
3. Start your preferred player, then open the dashboard or wait for the screensaver. Change themes and visible elements in MediaDock settings; reopen the dashboard to apply them.

## GitHub Actions (no Android Studio required)

From the existing repository root, extract the source ZIP over the existing files, preserving `.git`. Check `git status`, commit and push. The Build MediaDock APK workflow runs on main or manually from the Actions tab. Download artifact `MediaDock-APK`, unzip and install `MediaDock-v0.2.0.apk` on a compatible Android device.

The project retains `com.mediadock.app`, minSdk 29 and the original DreamService component, increases versionCode to 2, and uses JDK 17, Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21 and compile/target SDK 35. The workflow runs `assembleDebug lintDebug`. Debug builds are for testing, not Play Store distribution.

### Test signing and updates

A default GitHub-hosted debug keystore may change between runs. Android requires the same signing certificate for an in-place update. If v0.1 cannot be updated, uninstall it and install v0.2, then select the screensaver and re-grant optional notification access. App settings are reset on uninstall. To keep future test updates signed consistently, optionally supply an existing standard Android debug keystore as a repository Actions secret `MEDIADOCK_DEBUG_KEYSTORE_BASE64` (base64 encoded; standard alias `androiddebugkey`, passwords `android`). The workflow restores it privately to the runner. Do not commit the key or share it in chat. Production release signing is separate and not configured. If the v0.1 signing key is unavailable, it cannot be recreated.

## Device test checklist

- Test on a small phone in portrait and landscape, then on a tablet in both orientations; check large system font size and screen cutouts. Verify scrolling on compact screens and no clipping.
- Verify native screensaver registration, automatic start after timeout on charge, touch interaction, exit, lock-screen behavior and no unintended screen wake. Manufacturer settings may differ.
- Without notification access, check media keys, volume and mute. Grant access and check track title, artist, artwork, play/pause changes (including changes from another app or headphones), progress, seek, paused progress, switching music apps, no-session fallback and revocation. Some players do not provide metadata, duration, seek or accurate state.
- Verify all four themes, hide/show switches, saved settings, clock format/locale, battery and charging changes, window brightness/night mode, image shifting, rotation and idle behavior. Test local Bluetooth and speaker volume separately.
- Test manual dashboard mode on a phone without a screensaver setting, and verify normal display timeout returns after exit.

## Platform limitations

Android OEMs can omit or restrict native screensavers; all media commands and metadata depend on Android and the active player's supported media session capabilities. MediaDock does not bypass authentication. Album artwork is taken from the media session's bitmap only; no remote artwork URI is fetched. Unknown playback state uses a toggle icon. Non-seekable/live streams do not offer an active seek control. Brightness and screen behavior are device-dependent. Only a real device test can verify all of these.

This source is Android only. iPadOS/iOS would require a separate app and platform-appropriate features; public Apple APIs do not provide an Android-style third-party screensaver or a general cross-app media controller for arbitrary other players. No iPad/iPhone binary is included.

## Local build (optional)

With Gradle 8.9, JDK 17 and Android SDK 35 installed, run `gradle assembleDebug lintDebug`.
