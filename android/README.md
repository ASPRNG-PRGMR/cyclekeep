# Cyclekeep for Android · first iteration

An offline Kotlin/Jetpack Compose app for phones and tablets, initially built for the available Samsung Galaxy Tab S10 FE+ (SM-X620). It opens with an empty history. The Python browser prototype remains a separate interface sketch in the repository root.

## Included

- Today, Calendar, History, and Your data screens with the spring-driven navigation bubble and press feedback inspired by Sumi.
- Daily bleeding/spotting, explicit period-start marking, optional symptoms and notes, editing, and confirmed deletion. Tap the calendar month to jump to an older date.
- Cycle-day counting only from a period start you explicitly logged. No period-date or ovulation predictions, fictional entries, or inferred diagnoses.
- Encrypted local storage with atomic replacement. The app reports a successful save only after the write completes; an unreadable history is never silently replaced with an empty one.
- Passphrase-protected portable backups through Android's document picker, validated restore previews, and one encrypted pre-restore copy for undoing a restore.
- Explicitly confirmed readable CSV export, light/dark/system appearance, reduced motion, and screenshots blocked by default.
- Adaptive tablet layout and a compact phone layout.

There is no Tailscale/laptop sync, watch app, background backup, reminder system, or separate app lock yet. This is an early development build. Use the device screen lock, and keep a portable backup and its passphrase somewhere accessible without this device. Uninstalling or clearing app storage removes local records and the device key.

## Build and install

Open this `android/` directory as a project in Android Studio. The project uses AGP 8.13.2, Kotlin 2.2.20, Gradle 8.13, Android SDK 36.1, Build-Tools 36.0.0, and a JDK compatible with Gradle 8.13 (17–24). The minimum Android API level is 29. Dependency versions match the working Sumi setup where practical.

From this directory:

```bash
./build.sh --wireless 10.118.98.43:37931
```

Wireless debugging must already be paired and authorised. The address/port can change; use the currently connected address from `adb devices`. Use `--serial SERIAL` for an already connected device, or `--build-only` to create an APK without installing it. The script uses `adb install -r` to preserve app data.

The script looks for a compatible JDK, including the JDK bundled with the local STM32CubeMX installation. Set `CYCLEKEEP_JAVA_HOME` for another JDK, and `ANDROID_HOME` if the SDK is not at `~/Android/Sdk`. No Python virtual environment is involved in native Android builds; the existing `venv` still runs the browser prototype.

The APK is `app/build/outputs/apk/debug/app-debug.apk`. Package: `dev.noobiegg.cyclekeep`. The first iteration is debug-signed, not a production distribution build; future updates must retain the same signing identity to update in place.

## Storage and backup details

The live history is versioned JSON encrypted with AES-256-GCM using an Android Keystore key. It lives under the app's `noBackupFilesDir`. `AtomicFile` provides atomic replacement; operations are serialised before state is updated. This small first version rewrites the encrypted snapshot per change rather than maintaining a database. The current limits are 10,000 entries, 500 characters per note, and 8 MB of encoded history.

Local keys are device-bound and are not exported. The app has no internet permission, broad storage permission, analytics, or external scripts. Android cloud backup and device-transfer rules exclude app data. These are app configuration controls, not a promise about every device vendor's implementation. [Android backup rules](https://developer.android.com/identity/data/autobackup)

Portable `.cyclekeep` backup version 1 is a binary envelope:

| Field | Size / value |
| --- | --- |
| Magic and version | Four bytes: `43 4b 42 01` |
| Random salt | 16 bytes |
| Random GCM nonce | 12 bytes |
| Ciphertext and authentication tag | Encrypted UTF-8 JSON, followed by a 16-byte GCM tag |

The backup key is derived using PBKDF2-HMAC-SHA256, 600,000 iterations, and a 256-bit output. The header is authenticated as associated data. All encryption and derivation use standard JCA primitives; no custom cipher is implemented. The file envelope is project-specific and has not undergone an independent security audit. [Android Keystore key configuration](https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec)

Backup passphrases require at least 12 characters and confirmation. They are not saved by the app. They are needed on every restore; there is no recovery service or developer key. Import validates size, format version, dates, duplicate dates, flow levels, symptoms, and note lengths before enabling replacement. A wrong passphrase or damaged backup leaves history unchanged. Restore keeps one encrypted pre-restore copy on the same device; this is not an independent backup, and it remains until consumed or replaced by another restore.

CSV files contain readable dates, flow, period starts, symptoms, and notes. Quoting and formula-prefix neutralisation protect ordinary spreadsheet use. CSV is not accepted as a full restore format. Document providers may offer cloud locations; the user chooses the destination, and the app cannot control what that provider does with the chosen file. A completed export reports a write, not a verified long-term backup.

The app relies on the device screen lock and trusted unlocked OS session. Keystore encryption does not stop someone who can open the unlocked app, and a debug build can be inspected through authorised ADB. Screenshot blocking uses `FLAG_SECURE` and can be explicitly disabled in Your data for design feedback. Unsaved entry dialogs are not persisted across activity recreation; saved entries are.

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
