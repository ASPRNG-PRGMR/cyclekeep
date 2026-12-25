# Cyclekeep for Wear OS

[Download the signed watch APK](https://github.com/ASPRNG-PRGMR/cyclekeep/releases/download/watch-v0.1.0-demo/cyclekeep-watch-0.1.0-demo.apk) · [Release notes and checksums](https://github.com/ASPRNG-PRGMR/cyclekeep/releases/tag/watch-v0.1.0-demo)

Standalone native demo for the Galaxy Watch4 Classic, based on the Cycle ring
in Cyclekeep Watch Studio. It uses the studio's fixed sample calendar. Today
is 22 December 2026, day 16 of the sample cycle. Entries and the estimate
are examples. Changes reset when the activity is recreated. The module has
no phone connection, persistent health records, notifications or network access.

| Calendar | Check-in | Care | History |
| --- | --- | --- | --- |
| ![Cycle ring with phase markers](screenshots/calendar.png) | ![Symptoms and phase choices](screenshots/check-in.png) | ![Sample pill checklist](screenshots/care.png) | ![Six previous cycle lengths](screenshots/history.png) |

## Install on your watch

You need a Wear OS watch running Android API 30 or later and a computer
with [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools).
The demo was tested on a Galaxy Watch4 Classic with a 450 × 450 screen.
The phone app is optional.

### 1. Download and verify

Save [cyclekeep-watch-0.1.0-demo.apk](https://github.com/ASPRNG-PRGMR/cyclekeep/releases/download/watch-v0.1.0-demo/cyclekeep-watch-0.1.0-demo.apk)
and [SHA256SUMS](https://github.com/ASPRNG-PRGMR/cyclekeep/releases/download/watch-v0.1.0-demo/SHA256SUMS)
in the same folder. Open a terminal there and make sure `adb version` works.
Choose the command for your computer.

| Platform | Command |
| --- | --- |
| Linux | `sha256sum -c SHA256SUMS` |
| macOS | `shasum -a 256 -c SHA256SUMS` |
| Windows PowerShell | `Get-FileHash .\cyclekeep-watch-0.1.0-demo.apk -Algorithm SHA256` |

On Windows compare the hash with the value in SHA256SUMS. Stop if the
checksum does not match.

### 2. Connect over Wi-Fi

Menu names vary by watch software version. See [Samsung’s developer mode guide](https://developer.samsung.com/health/sensor/guide/device-settings.html)
and [Android’s wireless ADB guide](https://developer.android.com/tools/adb#connect-to-a-device-over-wi-fi).

1. Connect the watch and computer to the same Wi-Fi network. If the watch
   already appears as `device` in `adb devices -l`, go straight to [Install and launch](#3-install-and-launch).
2. On the Galaxy Watch, open **Settings → About watch → Software information** (or **Software**)
   and tap **Software version** repeatedly until Developer options appear.
   Enable **ADB debugging** and **Wireless debugging** under Developer options.
3. On the Wireless debugging screen choose **Pair new device**. Run
   `adb pair WATCH_IP:PAIRING_PORT` using the address on the pairing screen,
   then enter the pairing code when prompted.
4. Return to the main Wireless debugging screen. Run
   `adb connect WATCH_IP:CONNECTION_PORT` with the address shown there.
   The connection port can differ from the pairing port.

### 3. Install and launch

Run `adb devices -l`. Replace `WATCH_SERIAL` in both commands with the first
field from the **watch** row. This selects the watch even when a phone or
tablet is connected.

```sh
adb -s WATCH_SERIAL install -r cyclekeep-watch-0.1.0-demo.apk
adb -s WATCH_SERIAL shell am start -n dev.noobiegg.cyclekeep.wear/.RingActivity
```

Look for `Success` after installation. You can also open **Cyclekeep** from
the watch app drawer. Turn off wireless debugging when finished.

If ADB reports `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, an existing development
build may have a different signature. To switch, uninstall only the
**watch demo** using the watch app drawer, then retry the install command.
This clears the watch demo's data. Leave the phone app installed.

## Try the four screens

Swipe left or right through four screens. The last screen wraps to the first.
Double-tap anywhere to return to today.

- **Calendar** — Turn the bezel to change dates or touch and drag the rim.
  Tap the center to switch between day details and cycle totals. Colored
  ticks follow sample phase entries. Small dots mark symptoms.
- **Check-in** — Choose Symptoms or Phase. Turn the bezel to move the outline
  and tap a tile to toggle it. Save applies the draft and × discards it.
  Future dates offer a shortcut to today.
- **Care** — Turn the bezel through the sample pill, visit and next period.
  Mark the pill taken or undo it. View date opens the corresponding calendar day.
- **History** — Turn the bezel or tap a bar to select a previous cycle.
  View opens its first day.

## Build from source

This directory is the `:wear` Gradle module. It shares the wrapper and build
configuration in [android/](../README.md). From the repository root with
JDK 17–24, Android SDK 36.1 and Build Tools 36.0.0 installed, run

```sh
cd android
./gradlew :wear:testDebugUnitTest :wear:lintDebug :wear:assembleDebug
adb -s WATCH_SERIAL install -r wear/build/outputs/apk/debug/wear-debug.apk
```

Use the serial from `adb devices -l`. Debug and release builds use different
signatures. See [Wear OS release instructions](../RELEASING.md#wear-os-demo)
for the signed build.

Liberation Sans and Liberation Serif are bundled under the
[SIL Open Font License](src/main/assets/licenses/Liberation-OFL.txt).
