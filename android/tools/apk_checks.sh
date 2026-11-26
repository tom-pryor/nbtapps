# SPDX-License-Identifier: LicenseRef-PolyForm-Strict-1.0.0
# Required Notice: Copyright (c) 2026 Tom Pryor - NBTApps (https://github.com/tom-pryor/nbtapps)
# What build_release.sh and sign.sh both do to an APK, what build_release.sh and sign_play.sh do to the Play build's
# app bundle, and what sign.sh does with a release's notes, sourced by them (`. tools/apk_checks.sh`). Needs `here`
# (the android folder) and `me` (the script's name, for its messages) to be set first.

package=com.nbtapps.store

fail() {
    echo "$me: $*" >&2
    exit 1
}

# Sets `tools` to the newest build-tools of the Android SDK: ANDROID_HOME, or sdk.dir in local.properties.
find_tools() {
    sdk=${ANDROID_HOME:-}
    if [ -z "$sdk" ] && [ -f "$here/local.properties" ]; then
        sdk=$(sed -n 's/^sdk\.dir=//p' "$here/local.properties")
    fi
    [ -n "$sdk" ] && [ -d "$sdk/build-tools" ] ||
        fail "no Android SDK: set ANDROID_HOME, or sdk.dir in local.properties"
    tools=$(ls -d "$sdk"/build-tools/*/ | sort -V | tail -n 1)
    for tool in aapt2 apksigner zipalign; do
        [ -x "$tools/$tool" ] || fail "no $tool in $tools"
    done
}

# apksigner, without the JDK's warning that its crypto library loads native code.
apksigner() {
    "$tools/apksigner" -J-enable-native-access=ALL-UNNAMED "$@"
}

# Reads APK as a phone would and sets name, code, version and min_sdk from it. Fails unless it is this app, with
# a release's version, not debuggable, and aligned as Android needs.
check_apk() {
    badging=$("$tools/aapt2" dump badging "$1") || fail "aapt2 can't read $1"
    name=$(printf '%s\n' "$badging" | sed -n "s/^package:.* name='\([^']*\)'.*/\1/p")
    code=$(printf '%s\n' "$badging" | sed -n "s/^package:.* versionCode='\([^']*\)'.*/\1/p")
    version=$(printf '%s\n' "$badging" | sed -n "s/^package:.* versionName='\([^']*\)'.*/\1/p")
    min_sdk=$(printf '%s\n' "$badging" | sed -n "s/^minSdkVersion:'\([0-9]*\)'.*/\1/p")
    [ "$name" = "$package" ] || fail "$1 is the package '$name', not $package"
    printf '%s\n' "$code" | grep -Eqx '[1-9][0-9]*' || fail "the version code of $1 is not a number: '$code'"
    printf '%s\n' "$version" | grep -Eqx '[0-9]+\.[0-9]+\.[0-9]+' ||
        fail "the version of $1 is not a release's: '$version'"
    [ -n "$min_sdk" ] || fail "could not read the lowest Android API level of $1"
    case $badging in
        *application-debuggable*) fail "$1 is debuggable" ;;
    esac
    "$tools/zipalign" -c -P 16 4 "$1" > /dev/null || fail "$1 is not aligned"
}

# Fails if APK asks for a permission the app's update of itself needs: the Play build has none of them (its
# manifest, app/src/play/AndroidManifest.xml, takes them out), since Play updates it.
check_no_self_update() {
    perms=$("$tools/aapt2" dump permissions "$1") || fail "aapt2 can't read the permissions of $1"
    for perm in REQUEST_INSTALL_PACKAGES UPDATE_PACKAGES_WITHOUT_USER_ACTION; do
        if printf '%s\n' "$perms" | grep -q "android\.permission\.$perm'"; then
            fail "$1 asks for $perm, which only the GitHub build's update of itself needs"
        fi
    done
}

# Fails unless NOTES holds a release's notes as the catalogue repo takes them (tools/nbtcat.py set-app): UTF-8
# text, one note on each line, at least one, no blank line, none over 200 characters and no control character.
# The bytes that continue a UTF-8 character are taken out before awk counts, in the C locale, so that it counts
# characters whatever the locale is. The notes are the same for every build and are shown in the app, on GitHub and
# in the changelog, so they never name Google Play: a line with "Google Play", "Play Store" or "Play build", in
# any case, is refused.
check_notes() {
    [ -f "$1" ] || fail "no notes file $1"
    [ -s "$1" ] || fail "$1 is empty: it holds the release's notes, one on each line"
    iconv -f UTF-8 -t UTF-8 "$1" > /dev/null 2>&1 || fail "$1 is not UTF-8 text"
    why=$(LC_ALL=C tr -d '\200-\277' < "$1" | LC_ALL=C awk '
        /[[:cntrl:]]/ { print "line " NR " has a control character"; exit }
        /^[[:space:]]*$/ { print "line " NR " is blank"; exit }
        length($0) > 200 { print "line " NR " is " length($0) " characters, over 200"; exit }')
    [ -z "$why" ] || fail "$1: $why. The catalogue takes one note on each line, of at most 200 characters"
    play=$(LC_ALL=C grep -inE '(^|[^[:alnum:]])(google[[:space:]-]+play|play[[:space:]-]+(store|build))' "$1" | head -n 1 | cut -d : -f 1)
    [ -z "$play" ] || fail "$1: line $play speaks of Google Play, the Play Store or the Play build. The notes are the same for every build and say nothing of Play"
}

# Prints NOTES as a Markdown list, each note on one line with the characters that Markdown could read as more than
# text escaped, as tools/nbtcat.py changelog in the catalogue repo escapes them.
notes_list() {
    awk 1 "$1" | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//' -e 's/[][\`*_<>#~|$&]/\\&/g' \
        -e 's/^\([-+]\)/\\\1/' -e 's/^\([0-9][0-9]*\)\([.)]\)/\1\\\2/' -e 's/^/- /'
}

# Prints the text of a release on GitHub: what is new, from NOTES, a link to the changelog, and then DRAFT (a file
# holding the draft's text) without its line that says it is not published yet, and what was signed: FILE, its
# SHA-256 and the certificate's.
release_body() {
    echo "## What's new"
    notes_list "$1"
    echo
    echo "Every release: https://github.com/tom-pryor/nbtapps/blob/main/CHANGELOG.md"
    echo
    echo "---"
    echo
    grep -v '^Not published yet' "$2" | cat -s
    echo "$3 SHA-256: \`$4\`"
    echo
    echo "Signed with the release certificate, SHA-256 \`$5\`."
}

# Fails unless APK has no signature at all, as what CI and build_release.sh make. apksigner then looks for the
# oldest kind, v1, and finds no MANIFEST.MF; anything else it says (a signature, a broken one, or an error of its
# own) is not an unsigned APK.
check_unsigned() {
    said=$(apksigner verify "$1" 2>&1) && fail "$1 is signed already"
    case $said in
        *"ERROR: Missing META-INF/MANIFEST.MF"*) ;;
        *) fail "$1 is not an unsigned APK, apksigner says: $said" ;;
    esac
}

# Fails unless BUNDLE is an app bundle (.aab) of this app with the one module, base: a zip with the bundle's
# BundleConfig.pb, and a manifest for base that names the package. That manifest is in aapt2's protobuf form, which
# only bundletool reads in full, so the name is looked for in its bytes and nothing else is read from it.
check_bundle() {
    python3 -I - "$1" "$package" <<'PY' || fail "$1 is not an app bundle of $package"
import sys, zipfile
try:
    with zipfile.ZipFile(sys.argv[1]) as bundle:
        names = set(bundle.namelist())
        ok = {"BundleConfig.pb", "base/manifest/AndroidManifest.xml"} <= names
        ok = ok and sys.argv[2].encode() in bundle.read("base/manifest/AndroidManifest.xml")
except (OSError, zipfile.BadZipFile):
    ok = False
sys.exit(0 if ok else 1)
PY
}

# Whether the app bundles A and B are two builds of the same commit, as tools/compare_apks.py says it of two APKs.
# Exit 0: the same bytes. Exit 3: the same files with the same bytes but for R8's map of the obfuscated names, which
# Play keeps to read crash reports with and which never goes to a phone: it has the same classes, each with the same
# lines under it, and the same map id, and only its hash line and the order of some lines differ. R8 writes the lines of its Compose entries in an order
# that changes from one build to the next, while the code it makes stays the same. Exit 1: anything else.
compare_bundles() {
    python3 -I - "$1" "$2" <<'PY'
import sys, zipfile
MAP = "BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map"

def entries(path):
    with zipfile.ZipFile(path) as bundle:
        return {info.filename: bundle.read(info) for info in bundle.infolist()}

def some(names):
    names = sorted(names)
    return ", ".join(names[:20]) + (f" and {len(names) - 20} more" if len(names) > 20 else "")

# The map as a set of classes, each its line and the lines under it: an indented line (a member, or a note on one)
# or a note that starts the line, as R8 writes one under a class. The lines before the first class are one more.
def classes(text):
    blocks = [[b""]]
    for line in text.split(b"\n"):
        if not line or line.startswith(b"# pg_map_hash:"):
            continue
        if line[:1] in (b" ", b"#"):
            blocks[-1].append(line)
        else:
            blocks.append([line])
    return sorted([block[0]] + sorted(block[1:]) for block in blocks)

try:
    with open(sys.argv[1], "rb") as a, open(sys.argv[2], "rb") as b:
        if a.read() == b.read():
            sys.exit(0)
    a, b = entries(sys.argv[1]), entries(sys.argv[2])
except (OSError, zipfile.BadZipFile) as e:
    print(f"can't read a bundle: {e}")
    sys.exit(1)
if a.keys() != b.keys():
    print("files in one only:", some(a.keys() ^ b.keys()))
    sys.exit(1)
differ = [name for name in a if a[name] != b[name]]
if not differ:
    print("the same files with the same bytes, put together differently (their order, or the ZIP's own fields)")
    sys.exit(1)
if differ != [MAP] or classes(a[MAP]) != classes(b[MAP]):
    print("files that differ:", some(differ))
    sys.exit(1)
sys.exit(3)
PY
}

# Fails unless BUNDLE, an app bundle (.aab), has no signature at all, as build_release.sh makes it. An app bundle
# is signed as a JAR is, with jarsigner, which comes with the JDK.
check_unsigned_bundle() {
    command -v jarsigner > /dev/null || fail "no jarsigner: it comes with the JDK"
    said=$(jarsigner -verify "$1" 2>&1) || fail "jarsigner can't read $1: $said"
    case $said in
        *"jar is unsigned"*) ;;
        *) fail "$1 is not an unsigned bundle, jarsigner says: $said" ;;
    esac
}
