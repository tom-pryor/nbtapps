#!/bin/sh
# SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
# Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
# Builds the app as it goes to users, unsigned: runs the unit tests and the check of the app's list of licences
# against the libraries of the release and Play builds (checkLicences), builds the minified release and the
# Google Play build, checks them, and leaves four files in release/:
#
#   nbtapps-<version>-unsigned.apk               the app, which no phone installs until tools/sign.sh has signed it
#   nbtapps-<version>-unsigned.apk.sha256        its SHA-256, as sha256sum writes it
#   nbtapps-<version>-play-unsigned.aab          the Play build as an app bundle, for Google Play once
#                                                tools/sign_play.sh has signed it with the upload key
#   nbtapps-<version>-play-unsigned.aab.sha256   its SHA-256
#
#   tools/build_release.sh
#
# The Play build is built as an APK too, only to be checked as a phone would read it: this app, a release's
# version, unsigned, and with none of the permissions of the GitHub build's update of itself. That APK is not kept.
#
# The Android release workflow on GitHub runs this script for a release, so a build here of the same commit is
# the same file, byte for byte: tools/compare_apks.py says so, and tools/sign.sh --compare requires it. The bundle
# is the same too but for R8's map of the obfuscated names, which goes to Play only and whose lines R8 does not
# always write in the same order: tools/sign_play.sh --compare requires that (compare_bundles in apk_checks.sh).
# The version is `appVersion` in app/build.gradle.kts. No key is used: android/RELEASING.md says how a release is
# signed.
set -eu
here=$(cd "$(dirname "$0")/.." && pwd)
out="$here/release"
me=build_release.sh
. "$here/tools/apk_checks.sh"

find_tools

# There is no unit-test task for the release build: the tests run against the debug build of the same sources.
# checkLicences reads the runtime classpaths of the release and Play builds, so a release cannot be built with a
# list of licences that does not fit their libraries.
(cd "$here" && ./gradlew :app:testDebugUnitTest :app:checkLicences :app:assembleRelease :app:assemblePlay :app:bundlePlay)

apk="$here/app/build/outputs/apk/release/app-release-unsigned.apk"
[ -f "$apk" ] || fail "the build left no unsigned APK at $apk"
check_unsigned "$apk"
check_apk "$apk"
release_version=$version
release_code=$code

play_apk="$here/app/build/outputs/apk/play/app-play-unsigned.apk"
[ -f "$play_apk" ] || fail "the build left no unsigned Play APK at $play_apk"
check_unsigned "$play_apk"
check_apk "$play_apk"
check_no_self_update "$play_apk"
[ "$version" = "$release_version" ] && [ "$code" = "$release_code" ] ||
    fail "the Play build is version $version ($code), the release build $release_version ($release_code)"
bundle="$here/app/build/outputs/bundle/play/app-play.aab"
[ -f "$bundle" ] || fail "the build left no Play bundle at $bundle"
check_bundle "$bundle"
check_unsigned_bundle "$bundle"

mkdir -p "$out"
file="nbtapps-$version-unsigned.apk"
cp "$apk" "$out/$file"
(cd "$out" && sha256sum "$file" > "$file.sha256")
size=$(wc -c < "$out/$file" | tr -d ' ')
play_file="nbtapps-$version-play-unsigned.aab"
cp "$bundle" "$out/$play_file"
(cd "$out" && sha256sum "$play_file" > "$play_file.sha256")
play_size=$(wc -c < "$out/$play_file" | tr -d ' ')

echo
echo "release $version (version code $code), unsigned, $size bytes"
echo "  $out/$file"
echo "  SHA-256 $(cut -d ' ' -f 1 "$out/$file.sha256")"
echo "Play bundle, unsigned, $play_size bytes"
echo "  $out/$play_file"
echo "  SHA-256 $(cut -d ' ' -f 1 "$out/$play_file.sha256")"
