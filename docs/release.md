# Releasing Alias

Alias 2.0 is the native Kotlin rewrite of the Expo/React Native app that already ships on Google
Play as `com.filipfrlic.alias`. It is an **update to the existing listing**, not a new app, so it
has to be signed with the same key the Expo builds were signed with. Getting that key out of EAS
is step 1 and only has to be done once per machine.

---

## 0. Prerequisites

| Thing | Why |
| --- | --- |
| JDK 17 at `/opt/homebrew/opt/openjdk@17` | AGP 9.4 / Kotlin 2.4 toolchain. Every Gradle command below sets `JAVA_HOME` explicitly. |
| The upload keystore (see step 1) | Play rejects an AAB signed with anything else. |
| Play Console access to `com.filipfrlic.alias` | To read the live `versionCode` and to upload. `scripts/release.sh` does both through the service-account key described in §5. |

### Android Studio is too old — build from the command line

The Android Studio installed on this machine is **2022.3 (Giraffe)**, which tops out at AGP 8.1.
This project is on **AGP 9.4**, so Studio will refuse to sync it ("Android Gradle Plugin requires a
newer version of Android Studio"). Every command in this document is therefore a CLI command and
works fine without Studio. If you want the IDE back, update Android Studio to a version that
supports AGP 9.4 — nothing in the project has to change.

---

## 1. Get the upload keystore out of EAS (once per machine)

The signing key lives in Expo's credential store, attached to the old project:

```bash
cd ~/projects/react-native-alias
eas credentials -p android
```

In the interactive menu:

1. Pick the **production** build profile.
2. Choose **Keystore: Manage everything needed to build your project**.
3. Choose **Download existing keystore**.

EAS writes a `.jks` into the current directory and prints the **keystore password**, **key alias**
and **key password**. Write all three down — they are not recoverable from the file.

Move the keystore somewhere outside every git repo and lock it down:

```bash
mkdir -p ~/keystores
mv ~/projects/react-native-alias/*.jks ~/keystores/alias-upload.jks
chmod 600 ~/keystores/alias-upload.jks
```

> `.gitignore` already ignores `*.jks` / `*.keystore`, but keep the file out of the working tree
> anyway. If it is ever lost, Play's *upload key reset* is the only way back — and it needs a
> support ticket.

## 2. Point Gradle at it

The build script reads four Gradle properties and **never** reads a keystore path from the repo.
Put them in your **global** `~/.gradle/gradle.properties` (not the project's):

```properties
ALIAS_STORE_FILE=/Users/filipfrlic/keystores/alias-upload.jks
ALIAS_STORE_PASSWORD=<keystore password from EAS>
ALIAS_KEY_ALIAS=<key alias from EAS>
ALIAS_KEY_PASSWORD=<key password from EAS>
```

Use an absolute path. `app/build.gradle.kts` checks that the file exists; when it does not, the
release build **falls back to the debug signing key** so a release build still works locally. That
fallback is for testing only — an AAB signed with the debug key is rejected by Play. Confirm which
key was used before uploading:

```bash
~/Library/Android/sdk/build-tools/37.0.0-rc2/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

The DN should be the Expo-generated certificate. `CN=Android Debug` means the properties above are
missing or the path in `ALIAS_STORE_FILE` does not resolve, and the build silently fell back.
(`keytool -printcert -jarfile` prints nothing here: the APK is signed with the v2/v3 scheme only
and has no v1 JAR signature for keytool to read.)

## 3. Set the versionCode

`versionName` is `2.0.0`, hard-coded in `app/build.gradle.kts`. `versionCode` is **not** — it is
read from the `ALIAS_VERSION_CODE` property in the project's `gradle.properties`, so a release bump
is a one-line change and never touches the build script:

```properties
# gradle.properties
ALIAS_VERSION_CODE=100
```

Find the number to use in **Play Console → Alias → Test and release → Production → Releases**: open
the latest release and read the version code of the AAB in it (the Expo builds used
`appVersionSource: remote`, so EAS was incrementing it and the local repo never knew the value).
Set `ALIAS_VERSION_CODE` to **that number + 1**. It only ever goes up; Play rejects a reused or
lower code.

You can also pass it per-build without editing the file:

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:bundleRelease -PALIAS_VERSION_CODE=101
```

## 4. Build

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:bundleRelease
```

Output: **`app/build/outputs/bundle/release/app-release.aab`** — this is the file you upload.

For an APK you can sideload onto a device to smoke-test the exact release code (R8, resource
shrinking and all):

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

The release build type has `isMinifyEnabled = true` and `isShrinkResources = true`. The R8 rules
that matter live in `app/proguard-rules.pro` and keep kotlinx.serialization's generated
`$$serializer` classes and `Companion` objects — without them the saved game in DataStore fails to
deserialise **only in release builds**, which is exactly the bug you do not want to find in
production. If you change anything under `domain/model`, sideload the release APK and check that a
game survives being backgrounded before you ship.

The debug build type carries `applicationIdSuffix = ".debug"`, so a debug build and the store build
can sit on the same device at once.

### Before you upload

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:testDebugUnitTest :app:lintRelease
```

and, with a device or emulator attached, the end-to-end flow:

```bash
JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:connectedDebugAndroidTest
```

`GameFlowTest` plays a whole turn — team setup, a 30 s round, three correct words, the review
screen, the handover to the second team — and takes about a minute of wall clock because it sits
through the real round timer.

### Keep the deobfuscation mapping

Play needs the R8 mapping file to symbolicate crash reports. Upload
`app/build/outputs/mapping/release/mapping.txt` alongside the AAB (Play Console →
**App bundle explorer → Downloads → ReTracing**, or let the Play Console prompt you when it notices
the bundle is obfuscated). Keep a copy per released version code; without it, stack traces in
Android vitals are unreadable.

---

## 5. Ship it

### The short way: `scripts/release.sh`

```bash
scripts/release.sh --rollout 0.2      # staged rollout to 20 % of users on production
scripts/release.sh                    # …or straight to 100 %
scripts/release.sh --track internal   # internal-testing track first
scripts/release.sh --dry-run          # build and verify the signature, upload nothing
```

The script asks Play for the highest `versionCode` on any track and builds one above it (pass
`--version-code N` to override), runs `:app:bundleRelease`, refuses to continue unless the bundle
is signed with the upload key (SHA-1 `CE:F7:…:7A:E9`), then hands the AAB, the R8 `mapping.txt`
and the release notes in `store/release-notes/` (one file per language, max 500 characters) to
`scripts/play_upload.py`, which talks to the Play Developer API and commits the release. On
success it writes the shipped `versionCode` back into `gradle.properties` — commit that.

`play_upload.py` runs under `uv` and pulls its two dependencies itself. It authenticates as the
service account `alias-service-account@alias-424922.iam.gserviceaccount.com` (Google Cloud
project `alias-424922`, which already has the Play Developer API enabled and the account granted
*Release to production* on the app in Play Console → Users and permissions). The key file lives at
`~/keystores/alias-play-service-account.json` (chmod 600, never in the repo; `*.json` is not
git-ignored so keep it out of the tree). To mint a new key: Cloud Console → IAM → Service
accounts → *Alias service account* → Keys → Add key → JSON. `ALIAS_PLAY_CREDENTIALS` overrides the
path.

A staged rollout stays at its fraction until you raise it in Play Console → Production →
*Manage rollout*; the script does not do that step. Watch Android vitals for a day first.

### Recommended: internal first, then promote the same build

```bash
scripts/release.sh --track internal                                   # build, upload, test on a phone
uv run scripts/play_upload.py promote --from internal --to production # same versionCode, same notes
uv run scripts/play_upload.py promote --rollout 0.2                   # …or as a staged rollout
```

`promote` copies the release on the source track (its versionCodes, name and release notes) onto
the target track, so production gets exactly the bundle that was tested, not a rebuild. Before
promoting, install the internal build from the Play Store on a real phone (join the internal test
in Play Console → Testing → Internal testing) and play one round: R8 only runs on release builds,
and 2.1.0's first release build failed on a missing-class warning that debug builds never see.

### The manual way

1. **Play Console → Test and release → Testing → Internal testing → Create new release.**
2. Upload `app-release.aab`. If the signing key is wrong, Play says so here, before anything is
   visible to anyone.
3. Release notes in Croatian, under 500 characters — paste `store/release-notes/hr-HR.txt`.
4. Roll it out to the internal testers and **install it from Play on a real device**. Walk this
   checklist — every line is something no automated test on this project covers:
   - the launcher icon and the splash screen;
   - the Croatian text is not clipped anywhere;
   - an in-progress game survives being backgrounded;
   - **kill the process on the round review screen, relaunch, resume → the review screen comes
     back with the words on it** (`adb shell am force-stop com.filipfrlic.alias`, reopen, tap
     "Nastavi igru"). A saved review used to resume onto a dead turn intro;
   - **press back during the "3, 2, 1" → nothing happens** (no exit, no abandon dialog, and the
     round still starts on time afterwards).
5. When it looks right, **Promote release → Production**. Start a **staged rollout** (20 % is a
   sensible first step) and watch Android vitals for a day before going to 100 %.

Because 2.0 replaces the whole app, an existing player's saved game from 1.x does **not** carry
over — the old app stored its state in React Native's AsyncStorage and the rewrite reads DataStore.
That is a fresh start, not a crash, but it is worth a line in the release notes if anyone asks.

---

## 6. Store listing

The rewrite changes what the app looks like, not what it does or what it can reach.

- **Permissions** — nothing the listing has to show. `app/src/main/AndroidManifest.xml` declares no
  `<uses-permission>` at all. The *merged* manifest contains exactly one,
  `com.filipfrlic.alias.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which androidx.core adds to
  every app and which the same app defines with `protectionLevel="signature"` — it grants access to
  nothing outside the app and Play does not surface it to users. Verify after any dependency bump:
  ```bash
  ~/Library/Android/sdk/build-tools/37.0.0-rc2/aapt2 dump badging \
    app/build/outputs/apk/release/app-release.apk | grep uses-permission
  ```
  If anything other than that one line appears, the Play listing and this document both have to be
  updated.
- **Data safety** — **unchanged**. Nothing leaves the device: no analytics, no crash SDK, no
  network code of any kind. Everything the app stores (settings and the in-progress game) is local
  DataStore. The existing "no data collected / no data shared" declaration still holds, but Play
  asks you to re-confirm the form on a major release — walk through it and submit it as-is.
- **Screenshots, icon, feature graphic** — these **do** need replacing. Every screen was
  redesigned, so the 1.x screenshots no longer show the app anyone will install. Everything is
  prepared under `store/`: framed 1080×1920 phone screenshots and the
  1024×500 feature graphic in `store/metadata/<locale>/images/`, the 512×512 icon, and the listing copy with upload order in
  `store/listing.md`. The unframed captures in `store/raw/` were taken from the release build on
  a Pixel 7 Pro emulator at its native 1440×3120 (19.5:9) with a demo-mode status bar. Do not
  force `wm size` to 9:16 — the squat display made the phone in the framed shots look wrong;
  `compose.py` scales whichever aspect it is given to fit the 1080×1920 canvas.
  ```bash
  adb shell wm size reset
  adb shell settings put global sysui_demo_allowed 1
  adb shell am broadcast -a com.android.systemui.demo -e command enter
  adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200
  adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
  adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e fully true
  adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile hide
  adb exec-out screencap -p > store/raw/hr/01-home.png
  ```
  (`-e command exit` puts the status bar back.) `python3 store/compose.py` rebuilds every framed
  asset from `store/raw/`, so recapture only the screens that changed.
- **App name / short description** — the live title is `Alias` and the short description is
  `Alias - Igra riječima`. `store/listing.md` proposes the new title `Alias – Igra riječima`, a
  rewritten short and full description, and moving the category from *Zabava* (app) to
  *Igre → Riječi*.

---

## Appendix: regenerating the launcher and splash artwork

The icon foreground, its monochrome (themed-icon) layer and the splash logo are all the same
"Alias" wordmark, set in **Fredoka at `wght=700`** and converted to outlines so the launcher does
not need the font. They are generated, not drawn by hand:

1. In a throwaway virtualenv: `pip install fonttools uharfbuzz`.
2. Instantiate `app/src/main/res/font/fredoka.ttf` at `wght=700, wdth=100` with
   `fontTools.varLib.instancer`.
3. Shape the string `Alias` with HarfBuzz against that instance so kerning and advances are real,
   then draw each glyph through `fontTools.pens.svgPathPen.SVGPathPen` wrapped in a `TransformPen`
   carrying the glyph's pen position.
4. Measure the true bounding box with a `BoundsPen`, then re-run the outlines through a transform
   that flips Y (font units are y-up, VectorDrawable is y-down) and scales the wordmark so its
   bounding-box **diagonal** exactly fills the safe circle. That is 66 dp on the 108 dp adaptive
   icon canvas, and 192 dp — two thirds — on the 288 dp splash canvas.

The resulting files:

| File | Canvas | Used by |
| --- | --- | --- |
| `res/drawable/ic_launcher_background.xml` | 108 dp | adaptive icon background, flat `#6A21D1` |
| `res/drawable/ic_launcher_foreground.xml` | 108 dp | adaptive icon foreground, and the Android 13+ themed icon — a `<monochrome>` layer is drawn from its alpha alone, and the foreground is already opaque paths on transparency |
| `res/drawable/splash_logo.xml` | 288 dp | `windowSplashScreenAnimatedIcon` |

`res/mipmap-*/ic_launcher*.png` are the legacy raster icons and are only used on **API 24–25**,
which predate adaptive icons. Leave them alone unless the brand changes.
