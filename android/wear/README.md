# Cyclekeep for Wear OS

Standalone native demo for the Galaxy Watch4 Classic, based on the Cycle ring
in Cyclekeep Watch Studio. It uses the studio's fixed sample calendar. Today
is 22 December 2026, day 16 of the sample cycle. Entries and the estimate
are examples. Changes reset when the activity is recreated. The module has
no phone connection, persistent health records, notifications or network access.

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

From the android directory, with a watch selected by ADB serial, run

```sh
./gradlew :wear:testDebugUnitTest :wear:lintDebug :wear:assembleDebug
adb -s "$WATCH_SERIAL" install -r wear/build/outputs/apk/debug/wear-debug.apk
adb -s "$WATCH_SERIAL" shell am start -n dev.noobiegg.cyclekeep.wear/.RingActivity
```

Liberation Sans and Liberation Serif are bundled under the
[SIL Open Font License](src/main/assets/licenses/Liberation-OFL.txt).
