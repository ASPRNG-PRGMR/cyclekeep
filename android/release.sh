#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
: "${JAVA_HOME:?Set JAVA_HOME to a compatible JDK (17–24).}"
export PATH="$JAVA_HOME/bin:$PATH"
signing_dir="${CYCLEKEEP_SIGNING_DIR:-${XDG_DATA_HOME:-$HOME/.local/share}/cyclekeep/signing}"
build_tools="$ANDROID_HOME/build-tools/36.0.0"
[[ -f "$signing_dir/release.p12" && -f "$signing_dir/password" ]] || {
    echo "Release key missing. See RELEASING.md; do not generate a replacement for an existing release key." >&2
    exit 1
}

case "${1:-}" in
    "") module=app; prefix=""; suffix="" ;;
    --watch) module=wear; prefix="watch-"; suffix="-demo" ;;
    *) echo "Usage: $0 [--watch]" >&2; exit 2 ;;
esac
./gradlew ":${module}:testReleaseUnitTest" ":${module}:lintRelease" ":${module}:assembleRelease" --console=plain
output="$module/build/outputs/apk/release"
version=$(python3 -c 'import json, sys; print(json.load(open(sys.argv[1]))["elements"][0]["versionName"])' "$output/output-metadata.json")
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+"${suffix}"$ ]] || { echo "Unexpected release version: $version" >&2; exit 1; }
artifact_dir="../artifacts/releases/${prefix}v$version"
mkdir -p "$artifact_dir"
unsigned="$output/$module-release-unsigned.apk"
apk="cyclekeep-${prefix}$version.apk"
"$build_tools/zipalign" -c -P 16 4 "$unsigned"
"$build_tools/apksigner" sign --ks "$signing_dir/release.p12" --ks-type PKCS12 \
    --ks-key-alias cyclekeep-release --ks-pass "file:$signing_dir/password" \
    --v4-signing-enabled false \
    --out "$artifact_dir/$apk" "$unsigned"
"$build_tools/apksigner" verify --verbose --print-certs "$artifact_dir/$apk"
(cd "$artifact_dir" && sha256sum "$apk" > SHA256SUMS)
echo "Release files: $artifact_dir/$apk and $artifact_dir/SHA256SUMS"
