# Cyclekeep

A private period tracker that keeps your history on your own devices, with a recoverable copy on your laptop.

**Status: first native Android iteration, v0.1.** Cyclekeep now has an offline Android app for phones and tablets in [`android/`](android/README.md). The earlier Python browser prototype remains available for interface exploration. Laptop sync and Galaxy Watch 4 support are still planned.

## Android app

The first version includes daily logging, explicit period-start dates, an emoji calendar, history, Sumi-inspired navigation, encrypted local storage, passphrase-protected backup/restore, and optional readable CSV export. It starts empty, offers next-period estimates after four completed recorded cycles, and makes no phase or ovulation predictions. Pattern preferences and an isolated developer sandbox are available in Settings. There is no network permission, account, or automatic cloud backup; it does not yet implement Tailscale sync or a separate app lock.

Build and install on the authorised wireless ADB device:

```bash
cd android
./build.sh --wireless 10.118.98.43:46031
```

Use the current address from `adb devices` if the port changes. See the [Android README](android/README.md) for build requirements, storage and recovery details, limits, and checks. The [intended application README](README-intended.md) preserves the original vision and personal motivation.

Keep an encrypted export and its passphrase outside the device before depending on local history. This is an early development build, not a claim that every planned protection is complete.

## Run the browser prototype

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

The Python server binds to `127.0.0.1`, serves an explicit set of assets plus synthetic seed data, and accepts no record writes. It does not serve the repository or the virtual environment. This is a local development server, not a deployment target: no Tailscale connection, reverse proxy, accounts, encryption, persistent storage, native device integrations, or real backups have been implemented.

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

Losing a phone should not mean losing years of period history. Keeping that history should not require handing intimate data to an app company either.
This project started after someone very precious to me lost her previous tracking data.
The aim is a simple app for women to record their periods, understand their own patterns, and keep control of where that information goes. Daily use should be straightforward even if the initial private sync setup needs some technical help.

## Intended application

- Record period days, flow, spotting, and optional symptoms or notes. Make corrections easy.
- Show a readable calendar and past cycles, with small symbols as well as colour.
- Save entries on the phone immediately, including when there is no internet or the laptop is asleep.
- Sync with a laptop over a private Tailscale connection, automatically when available or with **Sync now**.
- Create versioned backups on the laptop after successful syncs that change data.
- Offer **Export backup**, **Export CSV**, and **Restore backup** without a subscription or developer account.
- Recover history on a replacement phone from the laptop or an exported backup.
- Support quick logging on a Galaxy Watch 4 without making the watch hold the full history.

No ads, analytics SDKs, sale of data, or compulsory symptom questionnaires. No partner access by default: the person tracking her periods controls access and exports.

## Device direction

Phones and watches are the primary daily-use targets. The laptop is a private backup and recovery destination, not the main tracking interface. Phone readability and simple daily logging take priority over tablet or desktop layouts.

Android phones and tablets now have the first native iteration. Laptop sync, the watch companion, and iPhone support remain planned; the browser prototype still simulates those device interactions.

| Device | Planned experience |
| --- | --- |
| Android phone / tablet | Offline recording, calendar, encrypted export, and restore implemented in the first iteration. Private sync remains planned. |
| Laptop | Private backup, sync and recovery service. First validate on Linux, then package and test for Windows and macOS. |
| Galaxy Watch 4 | Native Wear OS companion for quick entries, a minimal daily view, and a visible pending-sync state. |
| iPhone | Later milestone. Validate local storage, background restrictions, and recovery separately before claiming support. |

The Galaxy Watch 4 runs Wear OS. The first watch design assumes a paired Android phone and does not assume a Tailscale client is available on the watch. [Samsung device guidance](https://www.samsung.com/us/support/answer/ANS10003348/)

## A calendar that is easy to read

Use a quiet visual style, readable text, and optional emoji. Colour should help, but never carry the meaning alone.

| Calendar meaning | Suggested symbol | Display rule |
| --- | --- | --- |
| Recorded menstruation | 🩸 | Marks days the user actually logged bleeding. Distinguish spotting in the details. |
| Estimated follicular phase | 🌱 | Optional phase overlay with an “Estimated” label. |
| Estimated ovulation | 🌼 | A flower with an estimate label; never a claim that ovulation occurred. |
| Estimated luteal phase | 🍃 | Optional phase overlay with an “Estimated” label. |

Start with recorded period days. Add phase estimates only after their limitations and behaviour have been reviewed. The four calendar labels are a simplified presentation: menstruation occurs during the follicular phase, and ovulation separates the follicular and luteal phases. [UCSF cycle overview](https://crh.ucsf.edu/about-fertility/normal-menstrual-cycle)

Recorded entries take visual priority over estimates. Estimated dates need an outline or another distinct marker as well as text. Include a legend, screen-reader labels, and an option to hide phase symbols or all estimates. Avoid attaching mood, productivity, or personality assumptions to phases.

Dates alone cannot confirm ovulation. This app is for recording and personal reference, not diagnosis or contraception; it must never label days as “safe” for unprotected sex. [NHS fertility-awareness guidance](https://www.nhs.uk/contraception/methods-of-contraception/natural-family-planning/)

## How private sync should work

```text
Galaxy Watch 4 ⇄ Paired Android app ⇄ Private Tailscale connection
                    local storage                  ⇅
                                       Laptop: HTTPS reverse proxy
                                                   ⇅
                                       Local sync service + database
                                                   ↓
                                       Versioned encrypted backups

Laptop browser ⇄ Local application
Manual export → A location chosen by the user
```

Use **Tailscale Serve** as the initial reverse proxy. It exposes a local service inside the tailnet and respects its access rules. Keep the application service bound to loopback, require application authentication as well, and allow only approved devices. Do not enable public Funnel access or router port forwarding. [Tailscale Serve](https://tailscale.com/docs/features/tailscale-serve), [Funnel access model](https://tailscale.com/docs/features/tailscale-funnel)

The laptop can be switched off between syncs. The phone keeps changes locally and shows what is still waiting. “Saved on phone,” “Synced to laptop,” and “Backup created” are separate states. Watch entries also distinguish delivery to the phone from backup on the laptop.

The watch transport needs a privacy check before implementation. Android's Wear OS Data Layer can route through Google servers when Bluetooth is unavailable; it is not a guaranteed Bluetooth-only path. The proposed design uses encrypted application payloads and clearly explains this dependency before watch sync is enabled. [Android Data Layer documentation](https://developer.android.com/training/wearables/data/overview)

## Backups and exports

The first Android iteration keeps an encrypted JSON snapshot with atomic replacement. A transactional database is planned before multi-device sync. JSON is the full, versioned interchange format inside encrypted backups; CSV is a convenient, readable export. Neither file should be used as a shared database that multiple devices overwrite.

- **Automatic backup:** an encrypted JSON snapshot on the laptop after each successful sync batch that changes records, with older versions retained.
- **Manual backup:** the same complete backup format, available from the phone or laptop. Show whether any device still has unsynced entries.
- **Readable export:** plain JSON or CSV only when deliberately selected. Explain that anyone with the file can read it. CSV is not a complete restore format.
- **Recovery:** preview and validate a backup before restoring. Keep the existing history until the restore succeeds.

A second encrypted copy on a user-chosen external drive protects against losing the laptop too. Sync can propagate deletions, so it is not a substitute for backups. Show the last successful backup time and make a restore practice run part of setup.

## What “safe” means here

The planned baseline is encrypted transport, protected local storage, encrypted backups, device revocation, minimal permissions, and no health data in logs or notifications by default. Keep recovery credentials outside the phone so losing it does not also lose the only way to unlock a backup.

The laptop is a trusted endpoint: it can read records when the application is unlocked. A shared computer needs a separate protected OS account. Network encryption cannot protect an unlocked device from someone using it, and revoking a lost device cannot erase data it already holds.

Self-hosted storage still has infrastructure dependencies. Tailscale supplies network coordination, and the watch integration uses Google Play services. Document their metadata and transport behaviour; do not promise that no third party is involved. Use neutral device names because HTTPS certificate names can appear in public certificate transparency logs. [Tailscale HTTPS documentation](https://tailscale.com/docs/how-to/set-up-https-certificates)

## Development direction

The Python browser simulation established the interface and Sumi-inspired motion. The first Kotlin/Compose Android iteration adds persistent offline logging and manual encrypted backup and restore. Next, validate the app on the Samsung tablet and exercise recovery with synthetic records, then develop private laptop sync with versioned backups, laptop editing, and the watch companion. Those later protections remain requirements rather than guarantees of the current app.

The detailed implementation plan is kept locally in `plan.md`, which is intentionally excluded from Git. This README retains the public project scope so the repository remains understandable without that file.

## Name

**Cyclekeep** — keeping cycle history, simply and privately. The repository name is `cyclekeep`.
