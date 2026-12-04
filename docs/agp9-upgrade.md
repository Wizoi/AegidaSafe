# Upgrade to Android Gradle Plugin 9 (Dec 4)

Play recommended AGP 9 on 0.4.4 (finding #197; the resource-shrinking half was done in 0.4.5). Kevin asked to do the deferred
projects (Dec 4) and approved the one new artifact, `androidx.hilt:hilt-lifecycle-viewmodel-compose` (Google moved
`hiltViewModel()` there in androidx.hilt 1.3.0). Plan by an Opus 5.5 high review, read-only, every version checked on the real
repositories Dec 4. Finding #203. Rollback point: git tag `pre-agp9`.

## Target versions

| Item | Now | Target | Why |
|---|---|---|---|
| AGP | 8.13.2 | 9.5.3 | latest stable (9.6 is alpha) |
| Gradle | 8.13 | 9.9.3 | AGP 9.5 needs 9.6.0+ |
| Kotlin | 2.0.20 | 2.3.21 | Dagger 2.60.1 is built with it; 2.5.0 is two days old |
| KSP | 2.0.20-1.0.25 | 2.3.14 | KSP2; no longer tied to the Kotlin version |
| Dagger/Hilt | 2.50 | 2.60.1 | 2.59+ needed for AGP 9 |
| androidx.hilt | 1.1.0 | 1.3.0 (+ hilt-lifecycle-viewmodel-compose) | first to target KSP2 |
| Room | 2.6.1 | 2.8.4 | KSP2 from 2.7.0; room-ktx is now empty |
| Gradle Play Publisher | 3.12.0 | 4.1.2 | 4.0 supports AGP 9 |
| mockk | 1.13.12 | 1.14.9 | reads Kotlin 2.3 classes |
| detekt | 1.23.8 | stays | 2.0 is alpha; the plain `detekt` task should keep working (to confirm by building) |
| Compose BOM | 2024.04.00 | 2026.06.01 (own step) | 2026.12.00 needs compileSdk 37, a separate decision |

## What changes in this repo

- AGP 9 compiles Kotlin itself: remove the `kotlin-android` plugin (root, app, platform, store, noisy fixture) and `kotlinOptions`.
- `android.onlyEnableUnitTestForTheTestedBuildType` now defaults to true, which would silently drop `testReleaseUnitTest` and
  `ReleaseManifestPolicyTest` (the check that debug seeds never ship). Keep it running and add a check that it ran.
- R8 is stricter (`strictFullModeForKeepRules`, repackaging, `*Annotation*`): walk the release build on the emulator.
- `gradle.properties`: `optimizedResourceShrinking` and `useAndroidX` become defaults; `android.nonTransitiveRclass` is misspelled and does nothing today.
- Library test targetSdk defaults to compileSdk; test classpaths are no longer pinned by constraints.
- Room 2.7+: generated code is Kotlin; `git diff store/schemas` must stay empty.
- androidx.hilt 1.3.0 pulls in newer Compose UI and lifecycle; the catalog says so explicitly.
- New lint checks fail the build (warningsAsErrors) until fixed; unknown ids in lint.xml fail too.

## Risks to the shipped app and how each is checked

- Hilt worker factory under KSP2: a test, written first, that `HiltWorkerFactory` creates `DailyCheckWorker`.
- R8 strict mode: release build walked on the emulator (setup, contact picker, Home, My settings, daily check, listener); mapping archived.
- Room: `UpgradeWithDataTest` and the migration tests; 0.4.6 installed on the emulator, then upgraded in place.
- Hilt graph: `HiltGraphTest`. Rules: full mutation run. Signing: `jarsigner -verify`. Feed: `:feedtool:test` before push (the
  versions file triggers build-feed.yml).

## Steps (each in a worktree; full build before each commit)

0. Findings row, the worker-factory test and the release-unit-test check; tag `pre-agp9`.
1. Kotlin 2.3 toolchain on AGP 8.13.2: Kotlin, KSP 2.3.14, Room 2.8.4, androidx.hilt 1.3.0 + new artifact, Dagger 2.57.2, mockk.
2. AGP 9.5.3 + Gradle 9.9.3 + Dagger 2.60.1 + GPP 4.1.2 together (GPP 4 and Hilt 2.59+ need AGP 9).
3. Compose BOM 2026.06.01 with explicit lifecycle and activity versions.
4. Docs: the versions comment (no longer matches SmugView; SmugView can follow this plan later), code-health, PUBLISH.

#198 stays decided: androidx.activity 1.13.0 still calls the deprecated window colour methods (EdgeToEdgeApi29 and 35).
