# Cyclekeep

A private period tracker that keeps your history on your own devices, with a recoverable copy on your laptop.

**Status: intended application.** This preserves the original project vision and motivation. The features and protections below are design requirements, not implemented guarantees. The current browser prototype and run instructions are documented in [README.md](README.md).

## Why this exists

Losing a phone should not mean losing years of period history. Keeping that history should not require handing intimate data to an app company either.

This project started after someone very precious to me lost her previous tracking data.

The aim is a simple app for women to record their periods, understand their own patterns, and keep control of where that information goes. Daily use should be straightforward even if the initial private sync setup needs some technical help.

## What the app should do

- Record period days, flow, spotting, and optional symptoms or notes. Make corrections easy.
- Show a readable calendar and past cycles, with small symbols as well as colour.
- Save entries on the phone immediately, including when there is no internet or the laptop is asleep.
- Sync with a laptop over a private Tailscale connection, automatically when available or with **Sync now**.
- Create versioned backups on the laptop after successful syncs that change data.
- Offer **Export backup**, **Export CSV**, and **Restore backup** without a subscription or developer account.
- Recover history on a replacement phone from the laptop or an exported backup.
- Support quick logging on a Galaxy Watch 4 without making the watch hold the full history.

No ads, analytics SDKs, sale of data, or compulsory symptom questionnaires. No partner access by default: the person tracking her periods controls access and exports.

## Devices and scope

| Device | Planned experience |
| --- | --- |
| Android phone | First mobile target: offline recording, calendar, sync, export, and restore. |
| Laptop | Private local web interface, sync service, and backup storage. First validate on Linux, then package and test for Windows and macOS. |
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

Use a transactional database for live records. JSON is the full, versioned interchange format; CSV is a convenient, readable export of selected records. Neither file should be used as a shared database that multiple devices overwrite.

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

Build and verify the intended application in this order: offline phone logging; manual backup and restore; private laptop sync with versioned backups; laptop editing; watch companion; optional estimates and additional platforms. Use synthetic data throughout development.

The detailed implementation plan is kept locally in `plan.md`, which is intentionally excluded from Git. This README retains the public project scope so the repository remains understandable without that file.

## Name

**Cyclekeep** — keeping cycle history, simply and privately. The repository name is `cyclekeep`.
