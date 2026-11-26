#!/bin/sh
# SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
# Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
# Signs the Google Play build's app bundle with the upload key, on this machine, for the Play Console: the key is
# never on GitHub. Play signs what it hands to phones with the app signing key it keeps (Play App Signing); the
# upload key only proves to Play that an upload is the maintainer's. Uploading is done by hand, in the Console.
#
#   tools/sign_play.sh VERSION [--compare FILE]               the bundle of the Android release workflow's run
#                                                              for the tag android-vVERSION
#   tools/sign_play.sh VERSION --from FILE [--compare FILE]   an unsigned bundle here; GitHub is left out
#
# From GitHub: finds the last run of the Android release workflow for the tag android-vVERSION that succeeded,
# downloads its artifact nbtapps-VERSION-play-unsigned (gh run download; it is kept for two weeks), and checks the
# bundle against the SHA-256 beside it. Then, either way:
#   - checks the bundle: an app bundle of this app, not signed yet
#   - with --compare, requires FILE, a bundle of the same commit made here (tools/build_release.sh), to be the
#     same bytes, or the same but for the order of some lines in R8's map of the obfuscated names, which R8 does
#     not write in the same order every time and which Play keeps for crash reports (compare_bundles in
#     tools/apk_checks.sh)
#   - signs it with jarsigner and the upload key; jarsigner asks for the key store's password, which is never
#     given on the command line
#   - checks the signature: jarsigner -verify, and one signer; prints the upload certificate's SHA-256, which the
#     Console shows under App signing as the upload key's
#   - leaves release/nbtapps-VERSION-play.aab
#
# The bundle's version is not read out of it: its manifest is in a form only bundletool reads in full, and
# bundletool is not used here. From GitHub the version is the one the workflow run named the artifact for, a run of
# the tag android-vVERSION, which refuses a tag that is not the app's version, and the bytes are those whose SHA-256
# that run wrote beside them. With --from it is the caller's word, which --compare holds to a build made here. The
# Console shows the version code of what was uploaded before it is sent out to anyone.
#
# The upload key: the key store and the key's alias in it, from --keystore FILE and --alias NAME, or else from
# NBTAPPS_UPLOAD_KEYSTORE and NBTAPPS_UPLOAD_ALIAS, or else ~/.config/nbtapps/keys/play-upload.jks and the alias
# upload: beside the release key, never in GitHub. android/RELEASING.md says how it is made.
set -eu
here=$(cd "$(dirname "$0")/.." && pwd)
out="$here/release"
me=sign_play.sh
. "$here/tools/apk_checks.sh"

usage() {
    echo "usage: tools/sign_play.sh VERSION [--from FILE] [--compare FILE] [--keystore FILE] [--alias NAME]" >&2
    exit 2
}

[ $# -ge 1 ] || usage
want=$1
shift
from=
compare=
store=${NBTAPPS_UPLOAD_KEYSTORE:-"$HOME/.config/nbtapps/keys/play-upload.jks"}
alias=${NBTAPPS_UPLOAD_ALIAS:-upload}
while [ $# -gt 0 ]; do
    case $1 in
        --from) [ $# -ge 2 ] || usage; from=$2; shift 2 ;;
        --compare) [ $# -ge 2 ] || usage; compare=$2; shift 2 ;;
        --keystore) [ $# -ge 2 ] || usage; store=$2; shift 2 ;;
        --alias) [ $# -ge 2 ] || usage; alias=$2; shift 2 ;;
        *) usage ;;
    esac
done
printf '%s\n' "$want" | grep -Eqx '[0-9]+\.[0-9]+\.[0-9]+' || fail "not a version: '$want'"
tag="android-v$want"
[ -z "$compare" ] || [ -f "$compare" ] || fail "no file $compare to compare with"
[ -f "$store" ] || fail "no upload key store at $store: android/RELEASING.md says how it is made"
[ -n "$alias" ] || fail "no alias of the upload key"
for tool in jarsigner keytool; do
    command -v "$tool" > /dev/null || fail "no $tool: it comes with the JDK"
done
mkdir -p "$out"

if [ -n "$from" ]; then
    [ -f "$from" ] || fail "no file $from"
    unsigned=$from
else
    command -v gh > /dev/null || fail "no gh: a bundle from GitHub needs the GitHub CLI"
    run=$(cd "$here" && gh run list --workflow android-release.yml --branch "$tag" --event push --status success \
        --limit 1 --json databaseId --jq '.[0].databaseId // empty') ||
        fail "could not list the runs of the Android release workflow"
    [ -n "$run" ] || fail "no run of the Android release workflow for $tag succeeded: push the tag, and let it run"
    file="nbtapps-$want-play-unsigned.aab"
    dir="$out/play"
    mkdir -p "$dir"
    rm -f "$dir/$file" "$dir/$file.sha256"
    (cd "$here" && gh run download "$run" --name "nbtapps-$want-play-unsigned" --dir "$dir") ||
        fail "could not download the artifact nbtapps-$want-play-unsigned of the run $run: a run keeps it for two weeks, and a run of a commit before the Play build has none"
    [ -f "$dir/$file" ] && [ -f "$dir/$file.sha256" ] || fail "the run $run's artifact has no $file and $file.sha256"
    (cd "$dir" && sha256sum --check --quiet "$file.sha256") ||
        fail "the run's bundle is not the file its SHA-256 names"
    unsigned="$dir/$file"
    echo "The bundle of the run $run of the Android release workflow for $tag"
fi

check_bundle "$unsigned"
check_unsigned_bundle "$unsigned"

if [ -n "$compare" ]; then
    same=0
    compare_bundles "$compare" "$unsigned" || same=$?
    case $same in
        0) echo "$compare is the same bytes" ;;
        3) echo "$compare is the same bytes but for the order of lines in R8's map, which goes to Play only" ;;
        *) fail "$compare and $unsigned are not the same build: is it a build of the same commit?" ;;
    esac
fi

# jarsigner asks for the store's password on the terminal. An app bundle is signed as a JAR is; Play takes the
# signature schemes jarsigner makes with an RSA or EC key.
signed="$out/nbtapps-$want-play.aab"
rm -f "$signed"
echo "Signing $unsigned with the key $alias in $store"
jarsigner -keystore "$store" -signedjar "$signed" "$unsigned" "$alias" || fail "jarsigner could not sign"

said=$(jarsigner -verify "$signed" 2>&1) || fail "the signed bundle's signature does not verify: $said"
case $said in
    *"jar verified."*) ;;
    *) fail "the signed bundle's signature does not verify, jarsigner says: $said" ;;
esac
signers=$(python3 -I -c '
import re, sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as bundle:
    print(sum(1 for n in bundle.namelist() if re.fullmatch(r"META-INF/[^/]+\.(RSA|DSA|EC)", n)))
' "$signed") || fail "could not read the signed bundle"
[ "$signers" = 1 ] || fail "the signed bundle has $signers signers, not one"
check_bundle "$signed"
cert=$(keytool -printcert -jarfile "$signed" | sed -n 's/^[[:space:]]*SHA256: \([0-9A-F:]*\)$/\1/p' | head -n 1)
[ -n "$cert" ] || fail "could not read the upload certificate of the signed bundle"

size=$(wc -c < "$signed" | tr -d ' ')
echo
echo "Play bundle $want, signed with the upload key, $size bytes"
echo "  $signed"
echo "  SHA-256 $(sha256sum "$signed" | cut -d ' ' -f 1)"
echo "  upload certificate SHA-256 $cert"
echo "Upload it in the Play Console by hand: android/RELEASING.md says how."
