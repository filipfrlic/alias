# Alias growth plan (written 2026-12-05)

Goal: **more people playing Alias.** Measured as weekly new installs and, behind that, rated reviews
and store-listing conversion, all read from Play Console (the app keeps its no-tracking promise, so
there is no in-app analytics; see "Measurement").

## Where we start

| Fact | Consequence |
| --- | --- |
| 2.0.0 (100) live since 2026-09-14, ~7 installs, **0 ratings** | No social proof on the listing; Play ranks unrated apps low. |
| Croatian only (UI, words, listing) | Addressable market is ~4 M speakers, and only those who search in Croatian. |
| Android only | iPhone owners at the table (≈25–30 % in HR) cannot host a game. |
| Listing refreshed (title "Alias – Igra riječima", Game → Word) | ASO basics are done; next ASO lever is *more locales*, not more keywords. |
| No ads, no account, offline, no tracking | Real differentiator against the multi-language competitors; keep it. |
| 1,823 hand-written Croatian words, 19 categories | Good for a few evenings; regular groups will start seeing repeats. |
| Party game: one phone, 4–8 people at the table | **Every game is a demo to 3–7 non-users.** This is the cheapest channel we have and the app does nothing with it today. |

Competitors (App Store / Play): *Alias Words* (Azikus — hr, sl, de, en, …), *Alias: Party word
game* (20+ languages, 15k words, ads), *Moderni Alias* (hr/en, iOS), Tactic's official *Mobile
Alias*. They win on languages and word count; we can win on quality of the Croatian content, polish,
and no ads, and then match them on languages in the region.

**Season:** today is 5 December. Christmas, New Year's Eve and the holiday family gatherings are the
single biggest party-game window of the year. Anything shipped before ~20 December catches it.

## Strategy in one line

Turn every game night into acquisition (share, QR, review prompt), make the game better at a loud
table (sound), ship that before the holidays, then multiply the market with regional languages,
then go beyond the Play Store (web page, web version, iOS).

## Phase 1 — "Blagdansko izdanje" 2.1, ship by ~15 December

Each item is chosen for *installs per hour of work*.

1. **Show the app to the table (QR + share link).** A "Pozovi prijatelje" action on Home and Game
   Over opens a sheet with a big QR code of the Play URL (scannable across a table) and a share
   button (WhatsApp/Viber/Messenger via the Android share sheet). The QR is generated at build time
   into a vector drawable, so no library, no network, no tracking.
2. **Share the result.** Game Over gets "Podijeli rezultat": a text like
   "🏆 Lisice pobjeđuju 52 : 38 u Aliasu! Igrajte i vi: <link>". Group chats after a party are where
   the next host decides what to play.
3. **Ask for a rating at the high point.** Play In-App Review API after a finished game (not the
   first one: from the second completed game on; Play enforces its own quota). Going from 0 to 10+
   ratings is the largest single conversion improvement available on the listing.
4. **Sound for a loud room.** Ticks in the last five seconds and a buzzer when time runs out, using
   `ToneGenerator` (no assets). Toggle in settings, default on. Today only the explainer feels the
   haptics; the guessers and the other team cannot tell time is up.
5. **Holiday and content refresh.** +300–400 new words: winter/Christmas/New Year
   (`blagdani i običaji`, `zima`), plus thin categories (`tehnologija` 37, `blagdani` 42,
   `sport i igre` 65). Gives the release a reason to exist in the release notes and the listing.
6. **Release** 2.1.0 via `scripts/release.sh` (internal track first, which also exercises the
   never-run upload path, then production), with holiday release notes.
7. **Play Console (manual, the owner):** add a *Promotional content* (LiveOps) card "Blagdanska
   igra za cijelu obitelj" for 15 Dec – 6 Jan, and a store-listing experiment on the first
   screenshot (play screen vs. winner screen).

## Phase 2 — Regional languages, January–February 2027

The biggest multiplier: Alias is a household name across the former Yugoslavia, where competitors'
word lists are machine-quality.

1. **Architecture:** a game language independent of the phone's UI language (a "Jezik riječi"
   setting), word files per language `words_<lang>_*.json`, UI strings per Android locale,
   `localeFilters` extended. Saved games keep the language they started with.
2. **Languages, in order:** Serbian (Latin, ekavian, ~7 M), Bosnian/Montenegrin (ijekavian; mostly
   shares the Croatian list with a lexical pass: *vlak/voz*, *kruh/hljeb*, months…), Slovenian
   (~2 M, close to HR market), then English (huge but crowded; important for the diaspora and for
   English teachers, see below), then German (diaspora in DE/AT/CH and a big market of its own).
   Each list needs a native-speaker review pass before release.
3. **One localized Play listing per language** (title, short/full description, screenshots
   re-rendered by `store/compose.py` in that language). Play search is per locale: without a
   listing in `sr`, Serbian users mostly never see the app.

## Phase 3 — Beyond the Play Store, spring 2027

1. **Landing page** (GitHub Pages / Cloudflare Pages): "Alias – pravila igre", printable rules,
   sample word lists, Play badge. Ranks for "alias pravila", "igre za druženje", "igre za tulum",
   which people search *before* they look in a store.
2. **Web version** (same rules, same word lists, PWA) at e.g. `alias.<domain>`: instant play from a
   link, works on iPhones, every screen carries "Igraj u aplikaciji". It is also the cheapest path
   to iOS users.
3. **iOS app** via Compose Multiplatform (engine and data layer are already platform-free Kotlin);
   only if the web version shows iPhone demand.

## Phase 4 — Depth and retention (ongoing, after 2.1)

- **Own words** ("Vlastite riječi"): add inside jokes, names, class vocabulary. Huge for parties and
  the reason teachers adopt it.
- **Themed packs** chosen per game: Djeca (easy, for families), Za odrasle (party), Film i serije,
  Hrvatska. Free; a pack picker is also natural listing material ("Igra za djecu").
- **Classroom mode** for language teachers (Croatian as a foreign language, diaspora schools,
  English in Croatian schools): bigger fonts, no score pressure, own words. Teachers are a channel —
  one teacher, thirty families.
- **Rules from the board game**: the "last word" steal at time-out (all teams can guess), solo
  "everyone guesses" mode for odd player counts.
- Home-screen widget / app shortcut "Brza igra" with last teams.

## Off-product (the owner, with drafts from Claude)

- Post in r/croatia, local Facebook groups (roditelji, studenti, teambuilding), and to a few Croatian
  family/board-game Instagram accounts; a short screen-recorded clip of a round is the asset.
- Ask friends who already play to rate it (only honest ratings; no incentives, which Play forbids).
- Teachers: a one-page PDF "Alias na satu hrvatskog/engleskog".

## Measurement

No SDK, no tracking (it is in the listing and it is a selling point). Weekly, from Play Console:
store listing visitors → installers (conversion), acquisition by source (search / explore /
external), search terms, ratings count and average, uninstalls, ANR/crash rate in Vitals.
Targets: 2.1 → first 10 ratings by mid-January; Phase 2 → ≥5× weekly installs by end of February.

## Risks

- **Trademark:** "Alias" is a registered mark of Tactic Games. Many Play apps use it, but a
  complaint could force a rename. The title already carries a generic descriptor ("Igra riječima");
  keep that, and keep a fallback brand in mind before investing in paid promotion.
- **Word quality** in new languages decides reviews; never ship a list without native review.
- **Play review delays** around the holidays: submit 2.1 by ~15 December.

## Status

- [x] Branch pushed, PR #1 opened to `main`, stale agent worktrees removed (2026-12-05)
- [x] Phase 1 items 1–5 built, tested (76 unit + instrumented game flow) and verified on the
      emulator in debug and minified release builds (2026-12-05)
- [x] 2.1.0 (versionCode 101) on the **internal** track via `scripts/release.sh` — first real run
      of the upload pipeline
- [x] 2.1.0 (101) promoted to production at 100 % by the owner (2026-12-05); pending Play review
- [ ] **Owner:** Phase 1 item 7 (LiveOps card, screenshot experiment); listing copy in
      `store/listing.md` now says "više od 2200 riječi" — paste the updated full description
- [x] Phase 2 (2026-12-06): word-language setting (default from SIM/network country, then UI
      language), word lists for Serbian (2,339), Slovenian (2,207) and English (1,928), UI in
      English (default), Croatian, Serbian and Slovenian, per-app language on Android 13+,
      store listings and release notes for all four in `store/metadata` / `store/release-notes`
- [x] Phase 4 item "own words" shipped in 2.2 (mixed in, or alone from 10 words)
- [x] Phase 3 item 2: web version in `web/` (PWA, four languages, own words, rules pages for
      search), deployed by `.github/workflows/pages.yml` on pushes to `main`
- [x] 2.2.0 (versionCode 102) on the **internal** track
- [x] 2.2.1 (versionCode 103) on the **internal** track: 2.2.0 plus always-light system-bar icons
      (they vanished on phones in light mode) (2026-12-06)
- [x] 2.2.1 (103) promoted to production at 100 % (2026-12-06); pending Play review
- [x] Four store listings (en-US, hr, sl, sr) plus hr screenshots/feature graphic sent for review
      (2026-12-06). Play's listing code for Croatian is `hr`, not `hr-HR` (release notes take either)
- [ ] **Owner:** Settings → Pages → Source "GitHub Actions", then merge PR #1 to deploy the web version
- [ ] **Owner:** native-speaker review of the Serbian and Slovenian lists (uncertain entries are
      listed in `store/listings/sr.md` and `store/listings/sl.md`)
- [x] Localized screenshots and feature graphics per listing language (`store/metadata/<locale>/images`)
- [ ] Next: Bosnian/Montenegrin
      UI strings, German, teacher outreach one-pager
