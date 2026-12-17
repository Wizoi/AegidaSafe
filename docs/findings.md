# Findings

This file lists **open** findings only: each still needs work, a check on a real phone, or a decision by Kevin, and its status says what is needed and who acts. Closed findings are in [findings-finished.md](findings-finished.md). A row moves there when it is closed, with its number kept; a new finding takes the next number after the highest in either file (114 at the split, Oct 14).

Every review finding, bug and surprise gets a numbered row here **before** it is fixed. A finding that
lives only in a conversation gets lost and decided twice.

Each row says: what was seen, the premise checked (with a count for any "all" or "none" claim), the test
that failed first, and the commit.

| # | Date | Found by | Finding | Premise checked | Test that failed first | Commit / status |
|---|---|---|---|---|---|---|
| 1 | 2026-10-08 | design | Samsung may put Aegida to sleep after about 3 unopened days (docs only, not yet seen on a device) | From documentation, not run | - | Open: needs a multi-day check on a real Samsung (3, 7 and 16 days unopened; build-plan phase 5): does Aegida keep checking with its foreground notice and listener? Who: Kevin, with a Galaxy he owns or Mom's phone. Until then the guardian's "hasn't checked in" note (#23) is the backstop |
| 2 | 2026-10-08 | design | Samsung Auto Blocker "Maximum restrictions" hides links in messages, so link checks would have nothing to check (docs only) | From documentation, not run | - | Open: needs an unmanaged Galaxy on One UI 6+ with Auto Blocker on Maximum restrictions: does a link in a message still reach Aegida? Who: Kevin, with a real Samsung (build-plan phase 5). If links are hidden, then code: Home must not read as "no known problems found" for link checks |
| 11 | 2026-10-08 | Samsung Remote Test Lab | On the lab phone the Auto Blocker package is **disabled** (`enabled=2`) and the phone is managed by Knox Guard (`com.samsung.android.kgclient` device admin). Auto Blocker is absent from Security and privacy and from More security settings, so the lab **cannot test Auto Blocker** | `dumpsys package` (enabled state), `dumpsys device_policy`, walked both Settings pages | - | Open: the Auto Blocker on/off settings diff still needs an unmanaged Galaxy on One UI 6+ (samsung-validation-options.md option C; the S25 lab phone in #106 had Auto Blocker switched off by the lab's own app). Until then Aegida records only what she says (#89, #95). Who: Kevin, with a real Samsung (build-plan phase 5) |

## From #42 on

Same idea as above, with one result column: how it was checked, what changed, and the status.

| # | Date | Context | Finding | Result: how it was checked, what changed, status |
|---|---|---|---|---|
| 206 | 2026-12-17 | Sign-in approval guard (docs/scenarios/sign-in-requests.md) | Built and checked on the JVM only: the Android SDK could not be downloaded where it was written, so `:platform` (`CallWatch`, `AndroidSnapshotter`) and `:app` (DI, `AegidaApp`, `AdviceLines`) were not compiled or run. Not seen on a phone: real T-Life, Google, Samsung account and bank prompt shapes (SI25), whether Android 16 hides their words from a listener (SI26), a WhatsApp call reading as a call (SI24), Samsung (SI27). Play Data safety: "during a phone call" in a note may need a Calls entry (privacy-and-data.md) | JVM: core 196, detectors 157, alerts 292, guards 57 pass; 12 new mutation checks each turn a test red. Final review (Dec 17) fixes: US towns only by state code ("Moscow, Russia, RU" is foreign), an unreadable sound mode no longer ends a call, the website-channel check reuses `WebsiteSites`, countries read once; rows SI46-SI50 added. Open: build `:app` and `:platform` (Kevin or CI), run the emulator with a posted "Is this you signing in?" notice during a call, capture real prompts on Kevin's Pixel (SI24-SI26), decide the Data safety question. Who: Kevin |
| 207 | 2026-12-17 | Final review of #206 | The advice sentences for a hidden sign-in request live in `core/text/SignInAdvice.kt`, not in `Texts`, so `UnusedTextsTest` does not see them (CLAUDE.md: user strings live in Problem/Texts) | Kept there on purpose for now: `Texts.kt` is at 349 of its 350-line limit and `FileSizeTest` forbids new exceptions, and a nested object cannot be split into another file. Each sentence is used and checked word for word by `SignInScenariosTest#theAdviceSaysHangUpAndHowToSignInYourself`. Open: widen `UnusedTextsTest` to every file in `core/text` (or split `Texts`), then move them. Who: next change to `Texts` |
