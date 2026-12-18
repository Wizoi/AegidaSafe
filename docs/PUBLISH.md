# Publishing Aegida to Google Play

Same flow as SmugView (Gradle Play Publisher, listing in the repo), with Aegida's rules on top. **Every task that talks to
Play needs Kevin's explicit yes first, every time** (CLAUDE.md). A rejected upload can still burn its versionCode.

## One-time setup (done = ticked)
- [x] Play Console app created, `com.aegida.app` (permanent), Free.
- [x] Upload key made, kept in OneDrive `AppKeys\aegida-upload.jks`; Play App Signing holds the real key.
- [x] `~/.gradle/gradle.properties` has `AEGIDA_UPLOAD_STORE_FILE`, `_STORE_PASSWORD`, `_KEY_ALIAS`, `_KEY_PASSWORD`
      (never in the repo). Without them `bundleRelease` makes an unsigned bundle.
- [x] First bundle (versionCode 1, 0.1.0) uploaded by hand to **Internal testing**.
- [x] **Service account for Gradle Play Publisher** (same account as SmugView, checked read-only Oct 8). In Play Console: Users and permissions, invite a Google Cloud service
      account (create it in the Cloud project linked under Setup, API access) and give it release permissions for this app.
      Keep its JSON key **outside the repo** (OneDrive `App Keys`, next to the upload key) and name it in
      `~/.gradle/gradle.properties`: `AEGIDA_PLAY_SERVICE_ACCOUNT=<folder outside the repo>/play-service-account.json`.
      `NoSecretsTest` scans the whole folder, so a key copied into the repo fails the build (finding #68).
- [ ] Privacy policy at a public URL (host `docs/privacy-and-data.md`, for example on GitHub Pages) and the Play Console
      forms: Data safety, content rating, ads (none), target audience (adults), app access (no login; a reviewer cannot pair a
      guardian, so give the demo path), `QUERY_ALL_PACKAGES`, notification-listener and foreground-service (`specialUse`)
      declarations.
- [x] Ask Play Developer Support about automatic consented alerts before any release beyond the closed test: decided not to ask for now (decisions, Oct 9; draft in `play-support-question.md`). Revisit before an open or production release.

## Where things live
| What | Where |
| :-- | :-- |
| Title, short and full description | `app/src/main/play/listings/en-US/*.txt` (limits 30 / 80 / 4000) |
| Icon 512x512, feature graphic 1024x500, six phone screenshots 1080x2160 | `.../graphics/icon` by `python -I scripts/make-launcher-icon.py` from `design/logo`; the feature graphic and the captioned screenshots by `python -I scripts/make-store-images.py` from the emulator captures in `design/store-screenshots/raw` (docs/play-listing-aso.md) |
| Phone screenshots (2 to 8) | `.../graphics/phone-screenshots/` (real captures from the emulator, see below) |
| Release notes | `app/src/main/play/release-notes/en-US/<versionCode>.txt` (500 chars) |
| Launcher icon in the app | `app/src/main/res/mipmap-anydpi`, `drawable/ic_launcher_foreground.xml` (same script) |
| R8 mapping per version | `release-mappings/<versionCode>/mapping.txt` (git-ignored; keep a copy in OneDrive) |

`PlayListingTest` (in `:app`) fails the build when a limit is broken, a word like "safe" or "protected" slips into the store
text, an image has the wrong size, or the current versionCode has no release notes. `ManifestPolicyTest` fails if the app has
no launcher icon.

## Cutting a release
1. Bump `versionCode` (always a new number, never reused) and `versionName` in `app/build.gradle.kts`.
2. Write `release-notes/en-US/<versionCode>.txt`: plain words, what changed for Mom. **Kevin approves the exact text first** (print it
   in the conversation and wait; the earlier "go" for the release does not cover the notes). Versions: new versionCode every time,
   versionName in 0.0.1 steps for small changes (0.3.0, 0.3.1, ...).
3. A Room schema change needs a tested Migration, asked first (CLAUDE.md).
4. Full gate: `./gradlew build` (check for `BUILD SUCCESSFUL`), the guard tests, `python scripts/mutation-check.py`.
5. Build the bundle **without** `-PlocalBuild`: `./gradlew :app:bundleRelease`. Check it is signed:
   `"$JAVA_HOME/bin/jarsigner" -verify app/build/outputs/bundle/release/app-release.aab` says "jar verified".
6. **Ask Kevin**, then upload:
   ```powershell
   $env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"
   ./gradlew publishReleaseBundle                      # sign, bundle, notes, upload straight to production
   ./gradlew publishListing                            # text, images and notes only, no new build
   ```
   Releases go to **production only** (Kevin, Dec 18): internal, alpha, open testing (beta) and External Testing are all paused, so
   the plugin's default track is `production`. `publishReleaseBundle` always uploads a new bundle and needs a never-used versionCode.
   Play reviews the release before it reaches anyone; check Publishing overview in the Console for "Changes in review".
7. Check the device side **before** step 6: the emulator release walk and Kevin's Pixel with the `-PlocalBuild` build (there is
   no test track to install from). After release, update the Pixel from Play to check the update path. Add what you see to
   `findings.md`.

Play also refuses to save any listing change without a contact email ("This app does not have a contact email address set"); it lives in
`app/src/main/play/contact-email.txt` and is uploaded with the app details. A bare `BUILD SUCCESSFUL` from `publishReleaseListing` can mean an
empty draft was saved when the upload step was skipped as up to date: add `--rerun` and read back with `bootstrapReleaseListing`.

`bootstrapReleaseListing` shows what is live but **overwrites local listing files**. Run `git status` straight after and
`git restore` anything it clobbered.

## Screenshots
Real captures from the emulator (API 36 Play image, 1080x2400), light theme, 100% font, one per screen Mom sees: welcome, home
with "no known problems found", a warning with its plain-words fix, history, my settings. No real names or numbers on screen (use the
fixture owner). Look at each before committing (CLAUDE.md: both themes, 200% font are checked separately, the store gets the
normal one).

## After a build-tool change (AGP, Gradle, Kotlin, R8)
Unit tests run without R8, so walk the release build on the emulator: install the previous release APK, set it up, install the new
release over it, then force the jobs (`adb shell cmd jobscheduler run -f com.aegida.app <id>`) and ask WorkManager for its state
(`adb shell am broadcast -a androidx.work.diagnostics.REQUEST_DIAGNOSTICS -p com.aegida.app`). Any `WM-` error in logcat stops the
release (finding #204: R8 strict mode broke WorkManager in the AGP 9 release build).

## Track notes
- **All testing tracks are paused (Dec 18, Kevin: "a production app now").** Internal (last 0.4.8), alpha (0.4.7), open testing
  (beta, 0.4.4) and External Testing (0.4.6) are paused; External Testing's Google Group was removed. Play does not let you delete
  a testing track (a custom closed track can only be renamed), so paused with no testers is as far as it goes. Resuming one needs
  Kevin's yes and a new release on it (a paused track still holds an old build).
- Internal, closed (alpha), open (beta) and production are tracks of one app: the same signing key, so a tester moves between them
  with an in-place update. A tester cannot go to a lower versionCode without uninstalling.
- A personal Play account made after Nov 2023 needs a closed test with 12 opted-in testers for 14 days before it can ask for
  production.
- `External Testing` was a second closed track (Nov 6) for the paid Testers Community group, used to earn production access. Paused
  Dec 4 (Kevin: the testers are no longer needed now that Aegida is public); releases no longer go there. Its testers keep their copy
  and get updates from production.