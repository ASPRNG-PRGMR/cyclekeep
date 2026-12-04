# Cyclekeep

A private period tracker that keeps your history on your own devices, with a recoverable copy on your laptop.

**Status: native Android public preview, v0.2.2.** Cyclekeep keeps health history on the device in an Android app for phones and tablets in [`android/`](android/README.md). The earlier Python browser prototype remains available for interface exploration. Galaxy Watch 4 support is still planned. Laptop recovery uses manually exported files.

## Download

[Download v0.2.2](https://github.com/ASPRNG-PRGMR/cyclekeep/releases/tag/v0.2.2). Android 10 or newer is required. The release page includes the signed APK and checksums. Existing release installations update in place; exported backups protect history if you later need to reinstall.

## Android app

The app includes dated period starts and phase changes, an emoji calendar, optional daily bleeding and notes, history, Sumi-inspired navigation, encrypted local storage, backup/restore with optional passphrase protection, and optional readable CSV export. Mark a phase once and the calendar carries it forward until the next change; bleeding on intervening days is not assumed. It starts empty, offers next-period estimates after four completed recorded cycles, and makes no phase or ovulation predictions. Pattern preferences and an isolated developer sandbox are available in Settings. Update checks contact GitHub, and APK downloads start only when chosen; health history is never uploaded. There is no account or automatic cloud backup; a separate app lock is not included.

Build and install on the authorised wireless ADB device:

```bash
cd android
./build.sh --wireless 10.118.98.43:46031
```

Use the current address from `adb devices` if the port changes. See the [Android README](android/README.md) for build requirements, storage and recovery details, limits, and checks. The [intended application README](README-intended.md) describes the current scope and personal motivation.

Keep an encrypted export and its passphrase outside the device before depending on local history. This is an early development build, not a claim that every planned protection is complete.

## Run the historical browser prototype

This synthetic sketch predates the file-based backup direction. Its laptop sync controls are historical simulations, not planned features or real services. Android is the maintained app.

Use the existing virtual environment from the repository root:

```bash
source venv/bin/activate
python app.py
```

Open **http://127.0.0.1:8000**. Alternatively, run `venv/bin/python app.py` without activating the environment. Stop the server with `Ctrl+C`; use `python app.py --port 8001` if port 8000 is occupied.

Python 3.10 or newer is sufficient. The server uses only the standard library, so there are no runtime packages to install. Use a current browser with JavaScript enabled. HTML, CSS, icons, and JavaScript are served locally; no CDN or font service is needed.

### What you can try now

- Switch between phone, laptop, and round Galaxy Watch 4 previews.
- Navigate Today, Calendar, History, and Settings; browse months and edit or delete sample entries.
- Record sample flow, spotting, symptoms, and a note. The phone and laptop previews maintain separate in-memory copies.
- Turn **Laptop available** off, log a day, and try **Simulate sync now**. Turn it back on and sync to see a demo snapshot appear.
- Edit the same date on both previews to try explicit conflict resolution. Ordinary edits on different dates merge in the simulation.
- Queue light flow on the watch, undo it, or deliver it to the phone; syncing to the laptop is a separate step.
- Export readable sample JSON/CSV, preview a demo JSON restore, recover the phone preview from the laptop copy, and reset the sketch.
- Hide the illustrative phase overlay or reduce motion. The system reduced-motion preference is also respected.

The phone navigation borrows Sumi’s home-screen motion: a spring-driven moving bubble, a small selected-icon bounce, 200 ms colour changes, and a 0.94 press scale. The reference is `sumi/app/src/main/java/dev/noobiegg/sumi/ui/LibraryScreen.kt` and `AnimatedControls.kt` in the neighbouring Sumi repository. Cyclekeep reimplements that behaviour for the browser; it does not depend on Sumi or build Android code.

### Prototype boundaries

Use **fictional data only**. Edits, simulated device copies, watch queues, and snapshots live in JavaScript memory in the current tab. Refreshing or closing the page discards them. Downloads happen only when you select an export; exported JSON and CSV are real, readable files, without encryption. Imports are validated locally and are not uploaded to Python. Only Cyclekeep prototype JSON exports are supported for restore; CSV is a viewing format.

The Python server binds to `127.0.0.1`, serves an explicit set of assets plus synthetic seed data, and accepts no record writes. It does not serve the repository or the virtual environment. This is a local development server, not a deployment target: no network synchronization, accounts, encryption, persistent storage, native device integrations, or real backups have been implemented.

The cycle card is a fixed fictional day-12 illustration, anchored to the server’s local date when the page loads. Calendar phase markings are sample visual states, not calculated health predictions, and do not change when sample records are edited. This phase is for deciding how the interface should feel.

### Code layout and checks

```text
app.py                 Prototype entry point
cyclekeep/server.py    Read-only loopback server and asset allowlist
cyclekeep/demo.py      Synthetic calendar records
static/index.html      Preview shell, device frames, and dialogs
static/app.css         Layout, colour, typography, and motion preferences
static/app.js          Screen rendering, interactions, and Sumi-inspired spring
static/model.js        Date, validation, merge-support, and export helpers
tests/                 Server, fixture, data-model, and browser smoke checks
```

Run the Python checks with the same environment:

```bash
venv/bin/python -m unittest discover -s tests -v
```

The browser logic has dependency-free Node tests (Node 22 or newer):

```bash
node --test tests/model.test.mjs
```

An optional Chromium smoke test exercises the complete UI. It requires the `playwright` package and its Chromium browser, but neither is a runtime dependency. With the server running and Playwright available to Node:

```bash
node tests/browser.cjs
```

If Playwright is installed elsewhere, set `PLAYWRIGHT_MODULE` to its package directory. Set `CYCLEKEEP_TEST_URL` to test a different local port. The smoke test uses sample data, keeps its downloads in a temporary directory, and removes them afterwards.

## Why this exists

Losing a phone should not mean losing years of period history. This project started after someone very precious to me lost her previous tracking data.

Phones and watches are the main daily-use targets. The laptop is a place to keep backup files; no server, VPN or synchronization setup is needed. A native watch companion is still planned. See [product direction](README-intended.md).

## Backup and recovery

In Settings, choose **Export encrypted backup**, optionally enter a passphrase, and save the `.cyclekeep` file. Copy it to a laptop, external drive or another safe location. On a replacement Android phone, choose **Restore encrypted backup**, enter the same passphrase (or leave it empty), review the contents and restore. A local pre-restore copy allows undo.

Passphrases have no minimum length; empty and one-character values are accepted. A passwordless file uses the same envelope but provides no password-based privacy. Keep any chosen password separately accessible. Manual exports are snapshots: export again after changes you want to protect. CSV is readable daily history only, not full recovery.

Backups include daily logs, pain, pill schedules, taken/skipped logs and appointment notes. App appearance and usual cycle/period length preferences stay device-local. Local encryption does not replace the device screen lock or an independent backup.

## Care features

Open **Care & plans** from Today or Settings for configurable pill schedules, appointment notes and offline guides. Pill plans support inclusive start/end dates, a time, optional instructions and repeated taking/break days. Checklists let you mark taken, skipped or unrecorded on a selected day. These tools do not prescribe medication, book appointments or send background notifications.

Daily logs include an optional 0–10 pain score and duration. History can filter days with pain. Guidance explains when to seek medical help without inferring a diagnosis. Guides reference [NHS period pain](https://www.nhs.uk/symptoms/period-pain/), [CDC menstrual hygiene](https://www.cdc.gov/hygiene/about/menstrual-hygiene.html), [NHS periods](https://www.nhs.uk/conditions/periods/) and [FDA PCOS information](https://www.fda.gov/consumers/womens-health-topics/polycystic-ovary-syndrome-pcos).

The local `suggestions.txt` file stays ignored by Git.
