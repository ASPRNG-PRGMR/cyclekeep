# Cyclekeep for Android · first iteration

A Kotlin/Jetpack Compose app that keeps health data offline on phones and tablets. It opens with an empty history. The first-run walkthrough highlights controls in the app. Tap a highlighted control or **Next** to advance, or use **Auto** to advance every five seconds. **Pause** stops automatic playback. The practice check-in is discarded. Replay it from **Info → How to use Cyclekeep**.

## Included

- Four tabs for **Cycles**, **History**, **Care** and **Settings**. The app opens on the calendar with today selected.
- Dated period starts and phase changes that carry across intervening calendar days, optional bleeding/spotting, symptoms and notes, editing, and confirmed deletion. Tap the calendar month to jump to an older date.
- Cycle-day counting only from a period start you explicitly logged. Next-period estimates become available after four completed cycles (five logged starts), using the median of the latest four to six intervals. No ovulation prediction or inferred diagnosis.
- Encrypted local storage with atomic replacement. The app reports a successful save only after the write completes; an unreadable history is never silently replaced with an empty one.
- Passphrase-protected portable backups through Android's document picker, validated restore previews, and one encrypted pre-restore copy for undoing a restore.
- Explicitly confirmed readable CSV export, light/dark/system appearance, reduced motion, and screenshots blocked by default.
- GitHub release checks on app open, an optional portable backup, an automatic encrypted temporary copy, and a user-approved signed APK install.
- Single-column layout. Tablets fit a portrait phone viewport at standard Android text size for previewing the same layout and content. Adjust the scale from 80% to 120% under Settings → Display zoom.

Laptop recovery uses manually exported backup files, with no network setup. The [standalone Wear OS demo](wear/README.md) uses sample data. Watch sync, background backup and a separate app lock are still planned. This is an early development build. Use the device screen lock, and keep a portable backup and its passphrase somewhere accessible without this device. Uninstalling or clearing app storage removes local records and the device key.

## Next-period reminders

Turn on **Developer mode** at the bottom of Settings. Its card moves to the top and shows the test controls. Exiting returns the card to the bottom, clears example notifications and cancels pending unlock tests.

Choose **Preview notifications** to try four fictional examples. **Send example** posts a temporary Android notification, even with an empty history. Tapping an example reopens its preview. It never adds a record or turns on scheduled reminders.

For personal history, enable **Cycle reminders**, allow notifications and select one or more times relative to the estimated date. The defaults are five and two days before, the estimated day, and two days afterward at 9 AM local time. You can also choose 2 PM or 7 PM. Cycles shows an in-app heads-up from five days before through two days after the estimate, even with notifications off.

The personal estimate needs five logged starts. Future reminders follow the median estimate. Android can delay [inexact alarms](https://developer.android.com/develop/background-work/services/alarms) and controls whether a banner appears. If needed, allow pop-ups for the **Cycle reminders** notification category in Android settings. The app requests that Android hide alerts on the lock screen. An unlocked phone can show dates and period information.

**Log start** opens today's check-in for review. Save explicitly or cancel. **In 2 hours** defers a reminder when there is enough time left today. **Dismiss** closes that alert. Changing a start replaces future alarms, and the receiver checks encrypted personal history again before posting. The device rebuilds the schedule after reboot or a clock change. Test history never schedules alerts. The schedule preferences stay on this device.

### Daily window

**Settings → Next period → First unlock of the day** is independent of the timed reminders. Allow **Appear on top** for the installed app when Android prompts.

In **Settings → Developer mode**, **Preview daily window** shows the card using sandbox history. **Test on next unlock** takes a snapshot of the sandbox estimate and displays it once on the next unlock, even if the personal daily window is off or already appeared today. This test requires **Appear on top** and leaves the personal schedule unchanged. To cancel, tap **Cancel unlock test** or exit developer mode.

The optional [foreground service](https://developer.android.com/develop/background-work/services/fgs/service-types#special-use) listens for Android’s [user-present broadcast](https://developer.android.com/reference/android/content/Intent#ACTION_USER_PRESENT). It checks the wake transition for up to 32 seconds because some devices clear the lock screen shortly after the first screen-on event. Its ongoing notification includes **Stop**, which turns off this feature. The app requests a restart after reboot and app replacement. Force-stopping the app or restricting background operation may prevent delivery. Reopen the app to resume if the switch is still on.

After the first unlock it observes each local day, the app reads the encrypted personal store and opens a themed window over the current app. It displays the personal estimate if available and a check-in prompt otherwise. Someone looking at your unlocked screen may see the estimate. The window closes on screen off, dismissal, opening the app or after one minute. A device-local day marker avoids repeats. The window does not store a log of unlock times, send data or create period records.

## Pattern settings and developer mode

In **Care → Your pattern**, set usual period length (1–14 days) and cycle length (15–90 days). Defaults are five and 28 days; these are editable preferences, not a diagnosis. The calendar marks expected period days with ◇, separately from recorded bleeding. These markers stop at the preferred duration or an explicit no-bleeding/spotting entry; they never create records or appear as observed bleeding in exports. Pattern preferences remain device-local and are not included in portable history backups.

In personal mode, a new start within the preferred period duration of an existing start is blocked in the form and save layer, including backdated entries. Edit the original start to correct its date. Before the expected next cycle, a new start requires explicit early-period confirmation. Existing starts remain editable so old mistakes can be corrected. Existing histories and imports are not silently rewritten. Cycle phases cannot be confirmed from dates, so a new real period is never blocked until four inferred phases have elapsed.

In **Cycles**, swipe sideways or use the arrows to change months. Tap the month heading to jump to a different month and year. Tap **Today** or double-tap a day to return to the current date. **Calendar key** explains the symbols.

Select a date and tap **Log this day** or **Edit this day** for the full check-in. Save to return to that date, or go back to discard unsaved changes. Scroll down the calendar page to see that day’s **Pills & plans**, your current cycle overview and recent check-ins. Tapping **Pills & plans** opens the checklist for the selected date.

**Settings → Developer mode** switches to a separate encrypted test store. Use **Load six sample cycles** for seven starts, all bleeding levels and symptoms, or **Reset test history** for the empty state. Developer mode allows past and future dates (1900–9999) and bypasses duplicate/early period-start guards. Future entries persist and can be exported and restored in the sandbox; personal-mode import still rejects future records. Logging, deletion, CSV, encrypted export, restore and undo operate on that store while the visible test banner is present. Test exports are real files; the banner and sandbox copy explain their context. Exit returns to personal history. Developer mode starts off after a process restart; test records persist separately. Period/cycle preferences changed in the sandbox return to their personal values on exit. Appearance and screenshot settings remain global.

**Next-period experiment.** Cycles explains the estimate, keeps a passed date visible and, after six estimates can be replayed, shows the median absolute difference from logged starts. This comparison uses the current records, including any corrections. Personal history always uses the median. In developer mode, turn on **Settings → Developer mode → Learn from test cycles** and try **Replace test history with 20 alternating cycles**. This replaces the sandbox records and care plans. The network can adjust the median by up to four days after 14 completed cycles if it beats the median by at least one day on average over six past comparisons without increasing the worst miss. Only the switch is saved locally. See [the forecast experiment](../NN.md#experiment-results) for results, limits and offline tablet tests.

Mark the first day of a period once; it begins the menstruation label. Mark each later phase change once: 🌱 Follicular, 🌼 Ovulation, or 🍃 Luteal. The calendar and week strip carry the last marked phase through intervening days until the next change or period start, without creating daily records or assuming bleeding. You can revisit any day to add optional flow, pain, symptoms and notes. Selecting **No change** on an edited day removes its explicit phase marker; the previous phase may then carry through. Phases are self-reported labels, not calculated or confirmed phases. Next-period timing is an estimate for personal reference, not contraception. The implementation deliberately avoids inferring ovulation from calendar dates; see [NHS fertility-awareness guidance](https://www.nhs.uk/contraception/methods-of-contraception/natural-family-planning/).

## Build and install

For a published release, open **Settings → App updates** and choose **Update now**. You can export a portable backup from the update dialog or proceed directly. Cyclekeep downloads and verifies the signed APK, then saves and verifies an encrypted temporary copy before handing off to Android. Reopen Cyclekeep after installation to see the history check. If the live history differs, the app keeps the copy and offers to restore it. The temporary copy stays inside app storage, so keep a portable backup outside the app if you might need to reinstall.

Open this `android/` directory as a project in Android Studio. The project uses AGP 8.13.2, Kotlin 2.2.20, Gradle 8.13, Android SDK 36.1, Build-Tools 36.0.0, and a JDK compatible with Gradle 8.13 (17–24). The minimum Android API level is 29. Dependency versions match the working Sumi setup where practical.

From this directory:

```bash
./build.sh --wireless 10.118.98.43:46031
```

Wireless debugging must already be paired and authorised. The address/port can change; use the currently connected address from `adb devices`. Use `--serial SERIAL` for an already connected device, or `--build-only` to create an APK without installing it. The script uses `adb install -r` to preserve app data.

The script looks for a compatible JDK, including the JDK bundled with the local STM32CubeMX installation. Set `CYCLEKEEP_JAVA_HOME` for another JDK, and `ANDROID_HOME` if the SDK is not at `~/Android/Sdk`.

That script creates a debug APK at `app/build/outputs/apk/debug/app-debug.apk`. Public downloads are separately signed release APKs built with [`release.sh`](release.sh); see [release instructions](RELEASING.md). Package: `dev.noobiegg.cyclekeep`. Keep the release signing identity for updates. A debug APK cannot update a release installation in place.

## Storage and backup details

New history writes use JSON version 3 with optional phase markers and care records; existing version 1 and 2 histories and backups remain readable. The encrypted backup envelope remains version 1. The live history is versioned JSON encrypted with AES-256-GCM using an Android Keystore key. It lives under the app's `noBackupFilesDir`. `AtomicFile` provides atomic replacement; operations are serialised before state is updated. This version rewrites the encrypted snapshot per change rather than maintaining a database. The current limits are 10,000 entries, 500 characters per note, and 8 MB of encoded history.

Local keys are device-bound and are not exported. The app has internet permission only for GitHub release checks and user-requested APK downloads. It has no broad storage permission, analytics, or external scripts. Android cloud backup and device-transfer rules exclude app data. These are app configuration controls, not a promise about every device vendor's implementation. [Android backup rules](https://developer.android.com/identity/data/autobackup)

Portable `.cyclekeep` backup version 1 is a binary envelope:

| Field | Size / value |
| --- | --- |
| Magic and version | Four bytes: `43 4b 42 01` |
| Random salt | 16 bytes |
| Random GCM nonce | 12 bytes |
| Ciphertext and authentication tag | Encrypted UTF-8 JSON, followed by a 16-byte GCM tag |

The backup key is derived using PBKDF2-HMAC-SHA256, 600,000 iterations, and a 256-bit output. The header is authenticated as associated data. All encryption and derivation use standard JCA primitives; no custom cipher is implemented. The file envelope is project-specific and has not undergone an independent security audit. [Android Keystore key configuration](https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec)

Backup passphrases have no minimum length: empty and one-character values are accepted. The confirmation must match when exporting. Leave the restore passphrase empty for a backup exported without a password. The existing encrypted envelope is retained even for an empty passphrase, which provides no password-based privacy. Passphrases are not saved by the app; there is no recovery service or developer key. Import validates size, format version, dates, duplicate dates, flow levels, symptoms, and note lengths before enabling replacement. A wrong passphrase or damaged backup leaves history unchanged. Restore keeps one encrypted pre-restore copy on the same device; this is not an independent backup, and it remains until consumed or replaced by another restore.

CSV files contain explicitly saved dates, flow, period starts, symptoms, notes, and phase markers; carried calendar days are not extra rows. Quoting and formula-prefix neutralisation protect ordinary spreadsheet use. CSV is not accepted as a full restore format. Document providers may offer cloud locations; the user chooses the destination, and the app cannot control what that provider does with the chosen file. A completed export reports a write, not a verified long-term backup.

The app relies on the device screen lock and trusted unlocked OS session. Keystore encryption does not stop someone who can open the unlocked app, and a debug build can be inspected through authorised ADB. Screenshot blocking uses `FLAG_SECURE` and can be explicitly disabled in Settings for design feedback. Unsaved entry dialogs are not persisted across activity recreation; saved entries are.

If local history cannot be decrypted, the first version stops edits and offers Retry. It does not automatically repair or overwrite the file. Preserve app storage before recovery work. An exported backup can still be restored into a fresh installation; never uninstall without a separately verified backup.

## Checks

With `JAVA_HOME` pointing to a compatible JDK and `ANDROID_HOME` set:

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
./gradlew :app:connectedDebugAndroidTest
```

Storage device tests use separate synthetic files and keys, covering encrypted persistence, authenticated tamper rejection, pre-restore recovery, and portable restoration into a fresh device-key namespace. The record-flow test requires an empty history, saves a synthetic entry, recreates the activity, edits the entry, and deletes it. The navigation smoke test cancels its entry form without saving. Run these only on a test installation: navigation briefly allows screenshots and writes screen captures into the app's own external-files `ui-checks` directory, then restores screenshot protection. No network transmission is involved.

First-build verification: five JVM tests and four Android instrumentation tests passed; the debug APK built and Android lint completed with no errors. Navigation was checked in phone and tablet-sized API 37 emulator layouts, with visual inspection of the captured screens. The physical Samsung tablet disconnected from wireless ADB before installation, so installation and testing on that device remain pending. Full document-provider export/restore and vendor-specific behaviour still need device verification.

Before relying on any history, practice exporting and restoring a synthetic entry, keeping the backup and passphrase outside the tablet. Full phone loss, interrupted external-provider writes, and broad vendor backup behaviour need further testing beyond this first iteration.

Update verification (2 December 2026): nine JVM tests passed; debug build and lint completed with no errors (seven existing warnings). A sandbox-only instrumentation test passed on the connected Samsung tablet, covering duplicate-start rejection, emoji/calendar navigation and restoration of unchanged personal history when leaving developer mode. Synthetic screenshots were inspected. Full document-picker recovery remains a manual check; the new test does not export or import personal records.

Calendar/developer follow-up verification: ten JVM tests passed, lint reported zero errors, and the updated sandbox device test passed on the tablet. It opens a previous recorded month, logs a future start through the calendar, reloads it from encrypted storage, permits consecutive/early test starts, and confirms personal history remains unchanged on exit.

Phase/calendar verification: eleven JVM tests passed, including every phase through JSON/CSV and legacy v1 imports. Android lint completed with zero errors. The tablet sandbox test passed dropdown year/month jumps, adjacent navigation, swipe up/down, double-tap return, selecting every phase, and saving/reloading a future phase-labelled entry without modifying personal history. Calendar screenshots were visually inspected.

History supports combined flow, phase and period-start filters plus case-insensitive notes/symptom search and a clear-filters action. The Android navigation area inherits the bottom bar background without a contrast scrim. The cycle number is kept inside its ring; captions and dates sit outside.

Today/history polish verification (3 December 2026): twelve JVM tests passed and lint reported zero errors. The sandbox device test passed inline Today save, history search/clear/phase filtering, cycle navigation, phase persistence, and return to unchanged personal history. The tablet Today screenshot was inspected for ring containment, card layout, clock/gear navigation icons and the matching gesture bar.

Phone readability pass: verified on Samsung Galaxy S24 FE (SM-S721B), including app screenshots of Today, Cycles, History and Settings, light/dark appearance, and a 150% font-scale composition. Main text is 16–18sp, supporting text 14sp, selectable chips at least 48dp tall, and Save today at least 52dp tall. Optional daily details expand without discarding saved values. Calendar rows and navigation height accommodate larger text. The large-text view scrolls instead of shrinking labels. No Wear OS app or watch-device verification is included in this pass. Laptop use is scoped to backup/recovery.

## Care plans and pain (December 2026)

**Care** (also available from Cycles and Settings) provides pill schedules, appointment notes and offline beginner/hygiene guides. Plans have inclusive start/end dates, a reference time, prescribed instructions, and configurable taking/break days. A daily plan uses zero break days. Taken/skipped logs can be changed or cleared on past days; developer mode also permits future checklist dates. Editing a plan retains its past logs, including logs outside the revised schedule. Deleting a plan confirms removal of its associated logs. Appointments support date, time, questions/notes, completion, editing and deletion. These are on-screen tools with no notification scheduling or clinic booking.

Daily entries support an optional pain score (0–10) and duration. Zero means explicitly no pain; an unset score means unrecorded. Severe scores or an ongoing duration display care guidance without diagnosing endometriosis. History has a combined **With pain** filter; CSV includes score and duration. Care guides are bundled offline, with external primary-source links.

Snapshot format v3 includes care plans, pill logs and appointments in the same encrypted atomic file as daily logs. Exports, restore previews and pre-restore undo include the full snapshot. Versions 1 and 2 remain readable; restoring an older file replaces care data with an empty care history, disclosed in the preview. CSV only includes daily logs, not care plans. Personal-mode backups reject future observations (including pill logs); future plans and appointments are allowed. Developer samples include fictional pills and a visit; all care changes stay in the sandbox until exit.

Care limits: 200 pill plans, 20,000 pill logs and 1,000 appointments within the existing 8 MB snapshot cap. Schedule/name/date/time, cross-reference and duplicate validation applies before saves and imports. UI preferences remain device-local.

Care-feature verification: 20 JVM tests pass, including legacy imports, complete encrypted snapshot round-trips, repeat boundaries across leap days, future-observation restrictions, malformed numbers and pain validation. Build and lint pass with zero lint errors and seven existing dependency/target warnings. The Samsung tablet passed three storage tests and two backup-option tests. The care UI test passed on both the S24 FE and tablet: pain persistence, pill create/edit/taken/skipped/clear, appointment completion, reload, full restore/undo, future sandbox doses and unchanged personal data on exit. Care screens were captured and inspected at normal and 150% text size; the existing phone layout test also passed. The calendar/developer regression passed on the S24 FE after reconnecting wireless ADB. Document-provider failure/recovery scenarios remain beyond these tests; restore testing used a synthetic local file through the content resolver.
