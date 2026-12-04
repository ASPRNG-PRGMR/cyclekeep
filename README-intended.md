# Cyclekeep · product direction

Losing a phone should not mean losing years of period history. This project started after someone very precious to me lost her previous tracking data.

Cyclekeep should make daily recording comfortable, keep intimate information under the user’s control, and make recovery straightforward.

## Daily use

Phones and watches are the main targets. Android phones and tablets have an offline native app today; a Wear OS companion is a future milestone. Laptop use is for keeping backup files and recovery, with no server or private network setup required.

- Record bleeding, spotting, period starts, optional phase labels, pain, symptoms and notes.
- Revisit dates in a readable calendar and filter past records.
- Keep customizable prescribed pill schedules and taken/skipped checklists.
- Keep appointment dates and questions, and read short offline guides.
- Make text and touch targets comfortable on phones, including larger system font sizes.
- Provide a separate developer sandbox to try every feature without changing personal history.

Phase labels are self-reported. Estimates must be clearly distinguished from observations. Cyclekeep does not diagnose conditions, confirm ovulation, recommend medicines or identify days safe for unprotected sex.

## Simple file-based recovery

1. Save daily records on the phone, offline.
2. Export a portable `.cyclekeep` backup from Settings.
3. Choose any passphrase, including one character, or leave it empty for no password. With no password, the file has no password-based privacy.
4. Copy the file to a laptop, external drive or another location the user controls. Keep any chosen passphrase accessible without the phone.
5. On a replacement Android device, preview and restore the file. Keep a pre-restore copy locally for undo.

The laptop stores the backup file; it needs no Cyclekeep service, VPN or synchronization setup. Backups are manual snapshots, so later changes need a new export. CSV is an optional readable export of daily records, not a complete recovery format.

Local records are encrypted with a device-held key. There are no accounts, analytics or automatic uploads. The user controls where Android’s document picker saves a file. Device screen lock and a separate copy remain essential to recovery; clearing app storage removes the local records and key.

## Future work

A native watch companion should support quick logging and show whether an entry has reached the paired phone. Its transport and privacy behavior need explicit implementation and verification before support is claimed. Watch-to-phone delivery would be separate from exporting a backup.

Background reminders, a separate app lock and iPhone support are not implemented. The browser prototype is a historical synthetic interface sketch; its simulated device synchronization is not part of the current product plan.

No ads, compulsory questionnaires, sale of data or partner access by default. The person recording her history controls what is shared.
