# Cyclekeep for Wear OS

Standalone design demo tested on the 450 × 450 Galaxy Watch 4 Classic.
The sample cycle places today on day 11 of 28. Pink marks sample flow days.
The outlined dot follows the selected date. Dim ticks are after the selection.

Turn the bezel or touch the rim to browse. Tap Today to return. Log flow
toggles today's mark and changes to Undo flow. Changes live only in the
activity and reset when it is recreated. There is no prediction, persistent
health record, network access or phone connection.

From the android directory, with a watch selected by ADB serial, run

```sh
./gradlew :wear:assembleDebug
adb -s "$WATCH_SERIAL" install -r wear/build/outputs/apk/debug/wear-debug.apk
adb -s "$WATCH_SERIAL" shell am start -n dev.noobiegg.cyclekeep.wear/.RingActivity
```
