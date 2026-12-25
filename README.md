# Cyclekeep

[![License: MIT OR Apache-2.0](https://img.shields.io/badge/license-MIT%20OR%20Apache--2.0-blue.svg)](#license)

A private period tracker that keeps your history on your own devices, with a recoverable copy on your laptop.

**Status: native Android public preview, v0.3.2.** Cyclekeep keeps health history on the device in an Android app for phones and tablets in [`android/`](android/README.md). A separate [Wear OS demo](android/wear/README.md) runs on the Galaxy Watch4 Classic with sample data. Laptop recovery uses manually exported files.

## Download

### Android phones and tablets

[Download v0.3.2](https://github.com/ASPRNG-PRGMR/cyclekeep/releases/tag/v0.3.2). Android 10 or newer is required. The release page includes the signed APK and checksums. If you have v0.2.2 or newer, you can update from **Settings → App updates**.

### Galaxy Watch4 Classic and Wear OS

1. On your computer, download the [watch APK](https://github.com/ASPRNG-PRGMR/cyclekeep/releases/download/watch-v0.1.0-demo/cyclekeep-watch-0.1.0-demo.apk) and [SHA256SUMS](https://github.com/ASPRNG-PRGMR/cyclekeep/releases/download/watch-v0.1.0-demo/SHA256SUMS).
2. Follow the [watch installation guide](android/wear/README.md#install-on-your-watch) to verify the download, pair the watch over Wi-Fi and install with ADB.
3. Open **Cyclekeep** on the watch. Swipe between Calendar, Check-in, Care and History. Turn the bezel to browse and double-tap to return to today.

**This is a standalone demo.** It uses fixed sample dates, resets when the activity is recreated and does not sync with the phone. The [watch source and screenshots](android/wear/) are in the Wear OS module.

## Android app

The app includes dated period starts and phase changes, an emoji calendar, optional daily bleeding and notes, history, Sumi-inspired navigation, encrypted local storage, backup/restore with optional passphrase protection, and optional readable CSV export. Mark a phase once and the calendar carries it forward until the next change; bleeding on intervening days is not assumed. It starts empty, offers next-period estimates after four completed recorded cycles, and makes no phase or ovulation predictions. Pattern preferences and an isolated developer sandbox are available in Settings. Update checks contact GitHub, and APK downloads start only when chosen; health history is never uploaded. There is no account or automatic cloud backup; a separate app lock is not included.

You can opt into next-period notifications and a daily check-in window separately. The window appears over other apps after the first unlock of the day. Enable Developer mode in Settings to test either feature with example dates.

Build and install on the authorised wireless ADB device:

```bash
cd android
./build.sh --wireless 10.118.98.43:46031
```

Use the current address from `adb devices` if the port changes. See the [Android README](android/README.md) for build requirements, storage and recovery details, limits, and checks. The [intended application README](README-intended.md) describes the current scope and personal motivation.

Keep an encrypted export and its passphrase outside the device before depending on local history. This is an early development build, not a claim that every planned protection is complete.

## Why this exists

Losing a phone should not mean losing years of period history. This project started after someone very precious to me lost her previous tracking data.

Phones and watches are the main daily-use targets. The laptop is a place to keep backup files; no server, VPN or synchronization setup is needed. Watch-to-phone sync is planned. See [product direction](README-intended.md).

## Backup and recovery

In Settings, choose **Export encrypted backup**, optionally enter a passphrase, and save the `.cyclekeep` file. Copy it to a laptop, external drive or another safe location. On a replacement Android phone, choose **Restore encrypted backup**, enter the same passphrase (or leave it empty), review the contents and restore. A local pre-restore copy allows undo.

Passphrases have no minimum length; empty and one-character values are accepted. A passwordless file uses the same envelope but provides no password-based privacy. Keep any chosen password separately accessible. Manual exports are snapshots: export again after changes you want to protect. CSV is readable daily history only, not full recovery.

Backups include daily logs, pain, pill schedules, taken/skipped logs and appointment notes. App appearance and usual cycle/period length preferences stay device-local. Local encryption does not replace the device screen lock or an independent backup.

## Care features

Open **Care** for configurable pill schedules, appointment notes and offline guides. In **Cycles**, select a date and tap **Pills & plans** to open its checklist. Pill plans support inclusive start/end dates, a time, optional instructions and repeated taking/break days. Checklists let you mark taken, skipped or unrecorded on a selected day. These tools do not prescribe medication, book appointments or send background notifications.

Daily logs include an optional 0–10 pain score and duration. History can filter days with pain. Guidance explains when to seek medical help without inferring a diagnosis. Guides reference [NHS period pain](https://www.nhs.uk/symptoms/period-pain/), [CDC menstrual hygiene](https://www.cdc.gov/hygiene/about/menstrual-hygiene.html), [NHS periods](https://www.nhs.uk/conditions/periods/) and [FDA PCOS information](https://www.fda.gov/consumers/womens-health-topics/polycystic-ovary-syndrome-pcos).

The local `suggestions.txt` file stays ignored by Git.

## License

You may use Cyclekeep’s own code and documentation under either the
[MIT License](LICENSE-MIT) or the [Apache License, Version 2.0](LICENSE-APACHE).
Third-party components, including the Gradle wrapper and Android libraries,
retain their own licenses.

`SPDX-License-Identifier: MIT OR Apache-2.0`

Unless you explicitly state otherwise, contributions you intentionally submit
for inclusion in Cyclekeep are available under both licenses, with no additional terms.
