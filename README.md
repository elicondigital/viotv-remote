# VioTV

VioTV (`dev.tvhome.remote`) is a fast, ad-free Android phone remote and companion app for Android TV and Google TV. It uses **Android TV Remote Protocol v2** over local Wi-Fi. ADB and Accessibility are not required.

The companion TV launcher lives at [https://github.com/elicondigital/viotv-launcher](https://github.com/elicondigital/viotv-launcher).

## Features

- Automatic mDNS Wi-Fi TV discovery (`_androidtvremote2._tcp`) with a manual IP fallback
- One-time 6-character PIN TLS pairing, then auto-reconnect
- Single-screen ergonomic remote layout with no scrolling on standard phones
- D-pad and a tap-to-OK swipe trackpad
- Vertical TV-style volume rocker, plus mute and power in the top bar
- Full media controls and quick app launch shortcuts with custom deep links
- Native phone keyboard IME typing into TV text fields
- Dual voice search: native TV mic PCM streaming, plus phone voice-to-text dictation
- GitHub Releases update check with in-app APK download and install
- Extensible `CompanionClient` hook for `viotv-launcher`

## New in v1.2.1

- Clearing VioTV from Recents now disconnects the TV session and removes the sticky keep-alive notification
- Home, app switching, and screen lock still keep the remote connected while you watch TV

## New in v1.2.0

- Sticky foreground notification while connected, with Play/Pause, Mute, volume, and Disconnect actions
- Quick Settings tile that shows the connected TV name and opens VioTV
- Phone hardware volume buttons can control TV volume while the remote is open
- Share a link from another app and open it on the TV
- Paste the phone clipboard into the focused TV text field
- Optional auto-pause when an incoming phone call rings
- Sleep timer for 15, 30, 45, or 60 minutes, shown on the remote and in the notification
- Remote Options sheet, opened from the Connected status pill, keeps the main remote uncluttered

Some TV apps draw a custom on-screen keyboard and ignore the system IME. If typed text does not appear, focus the field on the TV first or use the D-pad to enter characters.

## Pairing

1. Connect the phone and the TV to the same Wi-Fi network.
2. Open VioTV and pick a discovered TV, or enter the TV IP address.
3. Type the 6-character PIN shown on the TV.
4. After pairing, VioTV reconnects automatically the next time the app opens.

## Remote Options

Tap the Connected pill to open Remote Options. From there you can toggle hardware volume, enable auto-pause on incoming calls, start a sleep timer, and add the Quick Settings tile.

Hardware volume is on by default. Auto-pause on call is off by default and asks for phone state permission only when you turn it on.

## Updates

On launch, VioTV checks the latest GitHub Release. If a newer `vX.Y.Z` build is available, a slim banner offers an in-app download and install. Allow installs from VioTV if Android asks, then tap Update again.

## Building from source

Requirements: JDK 17 or newer and an Android SDK with API 35.

```bash
./gradlew test
./gradlew assembleDebug
```

Debug builds use the default Android debug signing config, so a fresh clone can build without extra setup.

Optional release signing reads `keystore.properties` or these environment variables:

- `VIOTV_KEYSTORE_PATH`
- `VIOTV_KEYSTORE_PASSWORD`
- `VIOTV_KEY_ALIAS`
- `VIOTV_KEY_PASSWORD`

Copy `keystore.properties.example` to `keystore.properties` and fill in your own values. PKCS12 stores (`.p12`) are supported. If no release keystore is configured, `assembleRelease` falls back to debug signing.

```bash
./gradlew assembleRelease
```

## License

MIT License. Copyright (c) 2026 Elicon Digital. See [LICENSE](LICENSE).
