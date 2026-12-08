# Play listing: search and conversion (Dec 3)

Status: done (Kevin, Dec 3: "lets get this all done"; no A/B testing). Reviewed by Opus 5.5 high; its corrections are in the
text below and in the listing files.

Kevin asked for research on Google Play store optimization and a better title, short description, full description and
screenshots. Aegida is public on Play since 0.4.4 (Nov 24). This file holds the research, the proposal and what needs Kevin.

## What the rules and research say

Google's own pages (read Dec 3):
- Limits: title 30, short description 80, full description 4,000 characters. At least four phone screenshots of at least 1080 px
  make an app eligible for Play's recommendation formats; the long side may be at most 2.3 times the short side
  ([preview assets](https://support.google.com/googleplay/android-developer/answer/9866151)).
- Not allowed: ranking or price claims ("best", "#1", "top", "new", "free" in the title, "no ads" in the title), emojis, ALL
  CAPS, repeated special characters, keyword lists, anonymous testimonials, comparisons with other apps, calls to action such as
  "download now" ([metadata policy](https://support.google.com/googleplay/android-developer/answer/9898842),
  [best practices](https://support.google.com/googleplay/android-developer/answer/13393723)).
- Recommended: a unique title; a short description that gives the biggest benefit and does not repeat the screenshots; a full
  description written in everyday language whose first few sentences carry the message, because "users may only read the first
  few sentences"; real app screens in the first three screenshots; taglines on screenshots at most 20% of the image, large text,
  no device frames, a clean status bar; alt text of up to 140 characters per screenshot; a feature graphic whose focal point is
  centred and that does not repeat the icon ([best practices](https://support.google.com/googleplay/android-developer/answer/13393723),
  [preview assets](https://support.google.com/googleplay/android-developer/answer/9866151)).
- Published apps can A/B test the icon, feature graphic, screenshots and (per language) descriptions, with up to two variants;
  the title cannot be tested ([A/B tests](https://support.google.com/googleplay/android-developer/answer/12053285)). Up to 50
  custom store listings can target search keywords ([custom listings](https://support.google.com/googleplay/android-developer/answer/9867158)).
  Up to five tags ([category and tags](https://support.google.com/googleplay/android-developer/answer/9859673)).

Industry guides (vendor blogs; their weightings are estimates, not Google's): the title carries the most search weight, brand
plus one main phrase is the common pattern; the full description is indexed, so the words people search for should appear
naturally, never repeated; ratings, installs and keeping users matter more than any single field
([admiral.media](https://admiral.media/google-play-aso/), [asoagency.io](https://asoagency.io/blogs/google-play-store-listing-optimization),
[theionproject.com](https://theionproject.com/blog/google-play-aso-guide-2026/)). Screenshots: one idea each, a short caption
about what the person gets, the strongest first ([apptweak.com](https://www.apptweak.com/en/aso-blog/how-to-optimize-your-app-screenshots),
[launchshots.com](https://www.launchshots.com/blog/google-play-screenshot-requirements)).

Similar apps use "scam texts", "scam detector", "phishing", "seniors" and "loved ones" (search of Play and App Store listings, Dec 3).

What this means for Aegida: the title says only "Aegida", a word nobody searches for; the full description spends its first line
on how to say the name; it never mentions spying apps, remote-control apps or the website filter, which Aegida has; the
screenshots have no captions and only four are shown; the feature graphic repeats the icon on the left.

Aegida's own rules still apply to every word: never "safe", "secure", "protect(s/ed)", "guarantee", "100%"; nothing that is not
built; plain words; "the owner" on public pages that speak about her (the listing speaks to "you", as today). PlayListingTest
checks the limits and the banned words.

## Proposal

### Title (Kevin decides, A1)
Options (all within 30, no banned words):
- **Chosen: "Aegida: Senior Scam Alerts" (26).** It says what Aegida does (it alerts). The review found "Scam Help" can read as a
  helpline or as help getting money back, to someone who was just scammed. Her home screen still says "Aegida".
- "Aegida: Scam Help for Seniors" (29).
- "Aegida: Scam Alerts for Family" (30).
- Keep "Aegida" (today; decisions K3 said revisit after production).

### Short description (A2)
"Spots links in scam texts and fake virus alerts. Can tell family you choose." (76). It keeps "scam texts" for search without
claiming Aegida reads a scam text that has no link, and "alerts", not "pop-ups": Aegida sees websites' notifications, not
pop-ups inside a page (review).

### Full description (A3)
Now in `app/src/main/play/listings/en-US/full-description.txt` (3,878 characters; the draft was removed). Changes from today:
- The first two sentences say what Aegida looks out for, in the words people search for, and who it is for ("older adults and the families who help them").
- A new list "What Aegida looks out for" names what is built and was missing: remote-control apps, known spying apps, new special access, the optional website filter, and that links are checked against a list updated every day and for look-alikes of banks, delivery companies and government offices.
- The pronunciation moves to the last line ("Aegida (say it AY-gih-dah) is free."), as PlayListingTest requires it somewhere.
- Everything else (For families, You stay in charge, what the phone asks, what Aegida does not do, a helper not a promise) stays.

### Screenshots (A4)
Six phone screenshots at 1080 x 2160: real screens from the emulator, a caption band of 400 px (18.5%) in Aegida's teal with a
short cream caption, no device frame, a clean status bar. Made by a script from committed raw captures, so they can be redone.

| # | File | Caption | Alt text (for Play Console, 140 max) |
|---|---|---|---|
| 1 | 1-fake-website-alerts | Hides fake virus alerts that websites send | Aegida's Home: a website was sending warnings that are not real, Aegida hid them, and names the website |
| 2 | 2-new-apps | Asks about apps from outside the Play Store | Aegida asks about a new app added from outside the Play Store: was that you? It names the app and when |
| 3 | 3-nothing-found | Says so when it finds nothing | Aegida's Home: your phone looks good, checked today, no known problems found, and a Call a guardian button |
| 4 | 4-what-you-will-see | Explains what to expect, in big words | The last setup page: Aegida works quietly, and what a notice from Aegida looks like |
| 5 | 5-one-person-you-trust | If you choose, tells one person you trust | The setup step that asks whether Aegida may tell your guardian about serious problems |
| 6 | 6-what-your-family-sees | What your family sees in the free ntfy app | The free ntfy app on a family member's phone with two short notes from Aegida about Ruth's phone (Kevin, Dec 7) |
| 7 | 7-five-minute-setup | Set up in about five minutes | Aegida's welcome screen with a big Let's go button |

Captured on the emulator Dec 3 (raw files in `design/store-screenshots/raw`): the website is a made-up
`phone-alert-check.example` serving the popup-spam fixture, the app a made-up "Lucky Spin Wheel" fixture; the Home capture is
from Nov 13. Screenshot 6 (Dec 7) is the free ntfy app (F-Droid 1.25.2) on the emulator, subscribed through the invitation's
link to a throwaway channel, showing the two real notes Aegida sent (the website's name masked as designed). A scam-link screenshot was dropped: it would have shown a real scam address unmasked (review).

Must never: a real person's data, a real bank or brand, a state the app cannot reach, red, "safe".

### Feature graphic (A5)
1024 x 500, teal: the name and one line centred ("Scam help in plain words"), with a small Home screen on the right instead of
the icon tile, so it does not repeat the icon. Made by `scripts/make-launcher-icon.py` as today.

### Also
- Tags (Play Console, Dec 3): House & home, Parenting, Privacy & security (already set) and Tools (added). Four, not five: the
  rest of Google's list would call Aegida something it is not (Remote control, Text messaging) or put it among unrelated peers
  (Communication). There are no tags for scams, seniors or families. Category stays House & Home (not changed).
- Alt text: the Play Console asset editor (Dec 3) has only a name and organizer tags, which Google says are never shown, and no
  alt text field; the six lines above are kept for when the field is offered. Gradle Play Publisher cannot set them either.
- No A/B tests (Kevin).
- Ratings: the Rate button (0.4.5) is the main lever on ranking; nothing else is added.

## Kevin decides
- A1 title, A2-A5 the words and pictures (public text needs his approval before publishing).
