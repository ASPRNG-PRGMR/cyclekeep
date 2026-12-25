# Android releases

The build copies [LICENSE-MIT](../LICENSE-MIT) and [LICENSE-APACHE](../LICENSE-APACHE) into `assets/licenses/` in each APK. Verify both files match the repository copies before publishing.

Public APKs use a dedicated release signing key and are not debuggable. Keep the same key for all updates to `dev.noobiegg.cyclekeep`.

Release certificate SHA-256 (v0.2.0 onward): `fe803cbda07df65ffad4be4409892d7bf42105fb63e3ec378eb785aa401e51e2`.

The signing directory defaults to `$XDG_DATA_HOME/cyclekeep/signing` (or `$HOME/.local/share/cyclekeep/signing`). Override it with `CYCLEKEEP_SIGNING_DIR`. It contains `release.p12`, with alias `cyclekeep-release`, and a `password` file containing the keystore/key password. The directory should have mode 700 and both files mode 600. These files are local credentials, never release assets or repository files. Keep a secure independent copy of the directory; losing the key prevents signing compatible updates.

With `JAVA_HOME` pointing to JDK 17–24 and `ANDROID_HOME` to the Android SDK, run:

```bash
./android/release.sh
```

This runs release unit tests and lint, builds and checks APK alignment, signs with the existing key, verifies signatures, and writes an APK and SHA256SUMS into the ignored `artifacts/releases/vVERSION/` directory. It deliberately stops if the signing key is missing rather than silently creating a different identity. Only the APK and checksum file are uploaded.

Before publishing, update `versionCode` and `versionName`, review release notes, inspect the APK manifest for `debuggable` and permissions, and smoke-test on an isolated installation. Commit and push the release source, tag that exact commit, and publish the GitHub release with its matching APK and checksums. Use a concise title such as `Cyclekeep v0.2.2`, with details and preview status in the release body. Publish an installable update as a full GitHub release so the app's `/releases/latest` check can find it. Never overwrite a published tag or asset to change an existing release.

## Development-build migration

Existing developer-installed APKs have a different signing identity. Android cannot install a release APK over them. Do not uninstall or clear storage automatically: doing so removes local history and its device key. Users should first export a backup from the development build, keep it outside the phone, and verify that it restores on a separate test device. They can then replace the development installation and restore into the release build. Sandbox records have their own export and do not include personal history. Future release-to-release upgrades can install in place using the same signing key and a higher version code.

## Wear OS demo

Run `./android/release.sh --watch` from the repository root with the same
SDK, JDK and signing environment. The script builds only `:wear` and writes
the signed APK and SHA256SUMS to `artifacts/releases/watch-vVERSION/`.
The demo uses `dev.noobiegg.cyclekeep.wear` and versions such as `0.1.0-demo`.
Increment its version code and name in `wear/build.gradle.kts` for each upload.

Use a separate `watch-vVERSION` tag and publish as a GitHub **prerelease**
with `--latest=false`. Keep the latest stable release reserved for the
phone and tablet updater. Check the download links in both READMEs and
verify the published assets against the local SHA256SUMS.
