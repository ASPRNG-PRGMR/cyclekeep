#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

build_only=false
serial="${ANDROID_SERIAL:-}"
wireless=""
while (($#)); do
    case "$1" in
        --build-only) build_only=true; shift ;;
        --serial|--wireless)
            option="$1"
            [[ $# -ge 2 && -n "$2" ]] || { echo "$option needs a device address or serial." >&2; exit 2; }
            serial="$2"
            if [[ "$option" == --wireless ]]; then wireless="$2"; fi
            shift 2 ;;
        --help|-h)
            echo "Usage: ./build.sh [--build-only] [--serial SERIAL | --wireless IP:PORT]"
            exit 0 ;;
        *) echo "Unknown option: $1" >&2; exit 2 ;;
    esac
done

export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
java_candidates=("${CYCLEKEEP_JAVA_HOME:-${JAVA_HOME:-}}" /usr/lib/jvm/java-21-openjdk /usr/lib/jvm/java-17-openjdk /opt/st/STM32CubeMX/jre)
compatible_java=""
for candidate in "${java_candidates[@]}"; do
    [[ -n "$candidate" && -x "$candidate/bin/java" && -x "$candidate/bin/javac" ]] || continue
    version=$("$candidate/bin/java" -version 2>&1 | sed -n '1s/.*version "\([0-9][0-9]*\).*/\1/p')
    if [[ "$version" =~ ^[0-9]+$ ]] && ((version >= 17 && version <= 24)); then compatible_java="$candidate"; break; fi
done
[[ -n "$compatible_java" ]] || { echo "Set CYCLEKEEP_JAVA_HOME to a JDK 17–24 installation." >&2; exit 1; }
export JAVA_HOME="$compatible_java"
adb="$ANDROID_HOME/platform-tools/adb"
if [[ "$build_only" == false ]]; then
    [[ -x "$adb" ]] || { echo "Install Android SDK platform-tools first." >&2; exit 1; }
    if [[ -n "$wireless" ]]; then "$adb" connect "$wireless"; fi
    if [[ -z "$serial" ]]; then
        mapfile -t devices < <("$adb" devices | awk 'NR > 1 && $2 == "device" { print $1 }')
        [[ ${#devices[@]} -eq 1 ]] || { echo "Choose an authorised device with --serial or --wireless." >&2; exit 1; }
        serial="${devices[0]}"
    fi
    [[ $("$adb" -s "$serial" get-state) == device ]] || { echo "Device is not ready: $serial" >&2; exit 1; }
fi
./gradlew :app:assembleDebug --console=plain
apk=app/build/outputs/apk/debug/app-debug.apk
if [[ "$build_only" == false ]]; then
    "$adb" -s "$serial" install -r "$apk"
    "$adb" -s "$serial" shell am start -n dev.noobiegg.cyclekeep/.MainActivity
fi
echo "APK: $PWD/$apk"
