# Releasing the app

GitHub Actions builds a release and the maintainer signs it, on their own machine. The release key is never on
GitHub, nor seen by Gradle: the release build is always unsigned, and `tools/sign.sh` signs it with `apksigner`,
which asks for the key's password.

The build is reproducible: CI's APK and one built here from the same commit are the same file, byte for byte. A
published APK is that file with the signature added, so anyone can check that it is CI's build of the tagged
commit (`tools/compare_apks.py`).

## A release, step by step

1. Raise `appVersion` in `app/build.gradle.kts` (major.minor.patch; a phone takes an update only when the version
   rises) and merge it to main. The version code follows from it.
2. Tag the merged commit and push the tag:

   ```
   git tag android-v0.4.1 <commit>
   git push origin android-v0.4.1
   ```

3. The workflow **Android release** runs the tests with the real agent and the check of the app's list of
   licences (`checkLicences`), builds the unsigned APK (`tools/build_release.sh`), and makes a draft release of
   the tag holding `nbtapps-<version>-unsigned.apk` and its SHA-256. It refuses a tag that is not `android-v` +
   `appVersion`.
4. Optionally, build the same commit here and keep it for the comparison:

   ```
   git switch --detach android-v0.4.1
   tools/build_release.sh
   ```

5. Write the release's notes, what is new for the user, in a file outside the repo, one note on each line. They
   are what the release on GitHub, the app and the changelog say of it, so they keep to the catalogue's rule for
   notes: no blank line, none over 200 characters, no control character. The app shows them to everyone who
   updates to the release: in a sheet the first time they open the app after the update, and under About,
   What's new. So they are written for the user, not for a developer. `tools/sign.sh` publishes no release on
   GitHub without them; a release that the catalogue records with no notes, as one signed with `--from` and no
   `--notes` would be, shows no sheet.
6. Sign and publish:

   ```
   tools/sign.sh 0.4.1 --notes ~/notes-0.4.1.txt --compare release/nbtapps-0.4.1-unsigned.apk   # or without --compare
   ```

   It checks the notes first, before it looks at the key or GitHub, and refuses a file that breaks the rule. It
   downloads the draft's APK and checks it against its SHA-256, checks the APK (this app, that version, not
   debuggable, aligned, unsigned), with `--compare` requires your build to be the same bytes, signs it (schemes v2
   and v3, the entries left as they are), and checks the signature: it verifies, one signer, the release
   certificate. It leaves `release/nbtapps-<version>.apk`, `release/release.json` and a copy of the notes,
   `release/notes.txt`. Then it shows the text the release will have on GitHub: the notes under "What's new", a
   link to the changelog, and below a line the build and what was signed. It asks before it adds the APK to the
   draft and publishes it with that text. Nothing on GitHub changes until you say yes.
7. Record the release in the catalogue repo from `release/release.json`, which takes the notes from
   `release/notes.txt` beside it (`tools/nbtcat.py set-app`). Write the changelog into this repo from there
   (`tools/nbtcat.py changelog --out ../nbtapps-mono/CHANGELOG.md`) and commit it here, then publish the catalogue.
   Phones see the release the next time they fetch the catalogue: when the app starts, when it comes to the front
   or a package's page is opened with a copy that is at least 30 minutes old, and when the list is pulled down.

`tools/sign.sh VERSION --from FILE` signs an unsigned APK you have here and leaves GitHub out: for a trial, or if
GitHub is not to be used. `--notes` is optional there; without it no `release/notes.txt` is left, and one from an
earlier run is removed.

[CHANGELOG.md](../CHANGELOG.md) at the top of this repo holds every release of the app, the agent and the plugin.
It is made in the catalogue repo from the notes recorded there, and never edited by hand.

## Google Play

The app is on Google Play too, as the Play build: the build type `play`, from the same sources, with the same
application id and version as the GitHub build. Play updates it, so it never updates itself: it has no permission
to install apps, no receiver for Android's answer to an install, and no card that offers an update, since the
catalogue names a release before Play's review of it is done (`src/play/` in place of `src/github/`). Copy
diagnostics says `Build: play`, and About gives GitHub for the source and issues only.

Play signs what phones get with the app signing key it keeps (Play App Signing). What is uploaded is signed here
with the upload key, which only proves to Play that the upload is yours. Unless Play signs with the release key,
the two builds are signed with different keys, and a phone goes from one to the other only by uninstalling.

A release goes to Play after it is out on GitHub:

1. Release it on GitHub first, as above. `tools/build_release.sh`, in the workflow and here, builds the Play
   build's app bundle beside the APK, unsigned: `release/nbtapps-<version>-play-unsigned.aab` and its SHA-256. It
   checks the Play build's APK too, as a phone would read it: unsigned, and without `REQUEST_INSTALL_PACKAGES` or
   `UPDATE_PACKAGES_WITHOUT_USER_ACTION`. The workflow keeps the bundle with its run for two weeks, as the artifact
   `nbtapps-<version>-play-unsigned`, and never adds it to the release on GitHub.
2. Sign the bundle with the upload key:

   ```
   tools/sign_play.sh 0.4.1 --compare release/nbtapps-0.4.1-play-unsigned.aab   # or without --compare
   ```

   It downloads the artifact of the workflow's last successful run for the tag and checks the bundle against its
   SHA-256, checks that it is an unsigned bundle of this app, with `--compare` requires your build of the same
   commit (step 4 above) to be the same bytes, or the same but for the order of some lines in R8's map of the
   obfuscated names (R8 does not always write them in the same order; the map goes to Play, for crash reports, and
   never to a phone), signs it with `jarsigner`, which asks for the key store's password, checks the signature
   (it verifies, one signer), and prints the upload certificate's SHA-256. It leaves
   `release/nbtapps-<version>-play.aab`. `--from FILE` signs a bundle you have here and leaves GitHub out. The
   bundle's version is not read out of it, which would take `bundletool`, a tool this repo does not use: it is
   trusted from the name of the run's artifact and the SHA-256 the run wrote. The Console shows the version code
   of the upload; look at it before you go on.
3. In the Play Console, upload `release/nbtapps-<version>-play.aab` to the internal testing track by hand. As the
   release's notes, paste those of the release on GitHub, `release/notes.txt`, which `tools/sign.sh` left. The
   Console takes at most 500 characters; where they are longer, shorten them there and not in the file. They never
   mention Play: the same notes are shown in the app, on GitHub and in the changelog, whichever build the user has,
   and `tools/sign.sh` refuses notes that speak of Google Play, the Play Store or the Play build. Try the internal
   track's copy on a phone.
4. Promote the release to production. Play reviews it first, so it may come out on Play hours or days after
   GitHub.

Packages wait for Play: a package version whose `requires.app` is app X is not promoted to stable until X is live
on Play, not only on GitHub. Until then a phone with the Play build cannot have X, and its catalogue would offer
it a version that the app cannot install.

What's new after an update through Play: the Play build never keeps the notes before an update, as the GitHub build
does when it updates itself, so it shows those the catalogue gives, and only while the catalogue still names the
version Play installed. Where GitHub is a release further on by the time Play updates the phone, that update shows
no What's new; the changelog still has its notes.

## A dry run

**Android release** can be run by hand (the Actions tab, or `gh workflow run android-release.yml --ref BRANCH`):
it runs the tests and the licence check, builds and checks the APK and the Play bundle, and keeps both with the
run for two weeks, without a release. A pull request that changes the workflow or the build's scripts runs it the same way.

## The key

The key is made once, and every release is signed with it:

```
keytool -genkeypair -keystore ~/.config/nbtapps/keys/android-release.jks -alias nbtapps \
    -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=NBTApps"
```

`~/.config/nbtapps/keys/android-release.properties` (or the file `NBTAPPS_SIGNING` names) says where it is:

```
storeFile=android-release.jks
keyAlias=nbtapps
```

`storeFile` is a path from the properties file's folder, or a whole path. The file holds no password:
`tools/sign.sh` refuses one there, and `apksigner` asks for it. The store is PKCS12, which is encrypted with that
password.

The certificate's SHA-256 is `843dd6519def36860dfff183634424753b00a059846d6e2662ba608bff04d587`; `tools/sign.sh`
refuses to leave an APK signed with any other.

Keep a copy of the key, and its password, somewhere else. Android takes an update only from the key the installed
app was signed with: if the key is lost, no installed app can be updated again, and users have to uninstall and
install anew.

## The upload key

The Play build's upload key is made once too, and kept beside the release key, never in GitHub:

```
keytool -genkeypair -keystore ~/.config/nbtapps/keys/play-upload.jks -alias upload \
    -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=NBTApps upload"
```

`tools/sign_play.sh` takes it from there, with the alias `upload`, or from where `NBTAPPS_UPLOAD_KEYSTORE` and
`NBTAPPS_UPLOAD_ALIAS`, or its `--keystore FILE` and `--alias NAME`, say. No password is given to it: `jarsigner`
asks for the store's. With Play App Signing, the key the first upload is signed with becomes the app's upload key;
after that the Console shows its certificate's SHA-256 under App signing, which is the one `tools/sign_play.sh`
prints. Keep a copy of it, and its password, somewhere else as well. A lost upload key is not the end of the app on
Play, as the release key would be on GitHub: Play can be asked to take a new one, which takes time.
