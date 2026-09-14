# Alias: Kotlin rewrite design

Date: 2026-09-13
Status: approved 2026-09-13; implemented on branch `kotlin-rewrite` (2026-09-14)

## 1. Why

Google Play requires target API 36 by 1 Nov 2026. The current app
(`~/projects/react-native-alias`, Expo 52 / RN 0.76, targets API 34) will be
replaced by a native Kotlin + Jetpack Compose app living in this repo
(`~/projects/alias`). Only Android matters now. The RN project stays untouched
as a reference and as the source of the upload keystore.

## 2. What the current app does (reference behaviour)

Croatian-language party word game. Screens, in flow order:

1. **Home** ("Nova igra").
2. **Teams** (`Timovi`): add / remove teams, each with team name, player 1,
   player 2. Gear icon opens **Settings** modal: points to win (default 50),
   round time in seconds (default 60). Start needs at least 2 teams.
3. **Turn intro** (`Igra: <tim>`): who explains (`Objašnjava`), who guesses
   (`Odgovara`), scoreboard. "Pokreni rundu".
4. **Play**: countdown, one word at a time, "Preskoči" / "Točno". When the
   timer ends the word on screen is recorded as skipped.
5. **Round review** (`Runda gotova`): points this round, list of words with a
   switch to flip correct / skipped. "Nastavi".
6. **Game over** (`Igra je gotova!`): winner is the team with most points.
   "Povratak" resets everything.

Rules encoded in the Zustand store:

- Teams take turns round-robin. Inside a team the explainer alternates
  player 1 / player 2 each turn.
- Game ends only after a full round (every team has played the same number of
  turns) and at least one team has reached the target.
- Ties go to the first team in the list (no tiebreak).
- Settings and game state live in memory only; killing the app loses them.

Known defects in the original, all fixed by the rewrite:

- Random index uses `words.length + 1`, so the word can be `undefined`.
- Word list has 372 entries but only 356 unique; words repeat across rounds
  within a game; distribution is skewed (about 100 professions, 40 car parts).
- Empty team / player names are allowed and rendered as empty strings.
- Manifest requests INTERNET, storage and SYSTEM_ALERT_WINDOW permissions the
  app never uses.

## 3. Product decisions

Kept identical:

- Package name `com.filipfrlic.alias`, app name "Alias".
- Croatian UI. Strings live in `res/values/strings.xml` so a second language
  is possible later.
- Team structure (name + 2 players), round-robin turns, alternating explainer,
  round review with per-word toggles, target-points win condition, offline,
  no accounts, no analytics, no permissions at all.
- Portrait only, dark theme only.

Changed or added (each is small and in the spirit of the original):

| Area | Decision |
|---|---|
| Settings persistence | Preferences DataStore. Survive restarts. |
| Game persistence | In-progress game saved to DataStore as JSON after every state change. Home shows "Nastavi igru" when one exists. |
| Skip penalty | New setting "Kazna za preskakanje" (skip = -1). **Off by default** so existing behaviour is preserved. |
| Tiebreak | Game continues with extra rounds until a single leader has reached the target. |
| Word pool | New list of at least 1,500 unique Croatian words with category and difficulty (lako / srednje / teško / miješano). Deck is shuffled once per game; no word repeats until the deck is exhausted. |
| Names | Empty team name defaults to "Tim N", empty player to "Igrač 1/2". Each team gets a colour and an emoji avatar. |
| Play input | Buttons plus swipe gestures (right = točno, left = preskoči). |
| Pre-round countdown | 3-2-1 overlay before the timer starts. |
| Haptics | A confirming `LongPress` pulse on correct / skip and a lighter `TextHandleMove` tick each second during the last 5 seconds. Uses `HapticFeedback`, no VIBRATE permission needed. (Mapping chosen during implementation: the mark is the event worth a firm confirmation; the countdown ticks stay subtle.) |
| Game over | "Nova igra (isti timovi)" and "Početni ekran". |

Explicitly out of scope: sound effects, custom word packs, multi-language
word lists, iOS, online features, tablets/landscape layouts.

## 4. Approaches considered

1. **Kotlin + Jetpack Compose, single module (chosen).** Native, best
   animation toolkit, smallest code for this app size, Material 3 out of the
   box, easy to test the engine as pure Kotlin.
2. Kotlin + XML Views + MotionLayout. Mature but far more code per animation;
   no advantage for a new app.
3. Kotlin Multiplatform + Compose Multiplatform. Keeps iOS possible, but adds
   toolchain and build complexity for a benefit that is not wanted now. The
   domain layer is written as pure Kotlin with no Android imports, so moving
   it to KMP later is a mechanical change.

## 5. Tech stack

- Kotlin 2.x, Gradle Kotlin DSL, version catalog, AGP 8.x.
- `compileSdk 37` (Android 17; required by current AndroidX), `targetSdk 36`,
  `minSdk 24` (matches the Expo app so no current installer is dropped).
- Jetpack Compose with Material 3, Navigation Compose with type-safe
  serializable routes, `SharedTransitionLayout` for shared elements.
- ViewModel + `StateFlow`, coroutines. No DI framework; one hand-written
  `AppContainer`.
- DataStore (Preferences for settings, JSON via kotlinx.serialization for the
  saved game).
- `core-splashscreen`, edge-to-edge, predictive back enabled.
- R8 minify + resource shrinking for release.
- Tests: JUnit 5 + kotlinx-coroutines-test for the engine and repositories;
  Compose UI tests for the main flow.

## 6. Architecture

```
app/src/main/kotlin/com/filipfrlic/alias/
  AliasApp.kt                 Application; builds AppContainer
  MainActivity.kt             single Activity, splash, edge-to-edge
  di/AppContainer.kt          manual wiring of repositories and factories

  domain/                     pure Kotlin, no Android imports
    model/                    Team, Player, GameSettings, Difficulty,
                              RoundWord, TurnState, GameState, GamePhase
    engine/GameEngine.kt      startGame, nextWord, markWord, endTurn,
                              toggleReviewWord, applyReview, isGameOver,
                              winner, rematch
    engine/WordDeck.kt        filtered + shuffled, seeded Random, no repeats
    engine/TurnTimer.kt       coroutine countdown emitting remaining seconds

  data/
    words/WordRepository.kt   loads res/raw/words_hr.json once, caches
    settings/SettingsRepository.kt   Preferences DataStore
    game/GameStateRepository.kt      JSON DataStore, save / load / clear

  ui/
    theme/                    Color, Type, Theme, Motion (durations, easings)
    components/               GlowButton, TeamCard, ScoreBoard,
                              CountdownRing, WordCard, Confetti, Stepper
    navigation/               Routes.kt, AliasNavHost.kt (transitions)
    home/                     HomeScreen, HomeViewModel
    setup/                    TeamSetupScreen, SetupViewModel, SettingsSheet
    game/                     GameViewModel (shared by the game graph)
    game/turn/                TurnIntroScreen
    game/play/                PlayScreen
    game/review/              RoundReviewScreen
    game/over/                GameOverScreen

app/src/main/res/raw/words_hr.json
app/src/main/res/font/                  bundled OFL fonts
app/src/test/                           engine, deck, repositories, word list
app/src/androidTest/                    happy-path UI flow
```

Data flow: screens observe a single `GameViewModel.state: StateFlow<GameState?>`
scoped to the Activity (one game at a time; `abandon()` clears it on every exit). Every user action calls one engine
function that returns a new immutable `GameState`; the ViewModel stores it and
`GameStateRepository` persists it. Navigation is driven by `GameState.phase`.

### Engine rules, stated precisely

- `startGame(teams, settings, words, seed)`: requires 2+ teams, normalises
  empty names, assigns colours, builds the deck, sets phase `TurnIntro` for
  team 0 with explainer = player 1.
- `nextWord()`: draws from the deck; when the deck is empty, reshuffles the
  whole pool (excluding the current round's words).
- `markWord(correct: Boolean)`: appends `RoundWord(word, correct)`, draws the
  next word.
- `timeUp()`: appends the visible word as not correct, phase `Review`.
- `toggleReviewWord(index)`: flips the flag.
- `applyReview()`: score += correct count, minus skipped count if penalty on
  (score never drops below 0); team turn count += 1; explainer alternates;
  advances to the next team; then evaluates the end condition.
- End condition: every team has the same turn count, max score >= target, and
  exactly one team holds the max. Otherwise phase `TurnIntro` for the next
  team.
- `rematch()`: same teams, scores and turn counts reset, new shuffled deck.

## 7. Visual design and motion

Direction: bold, playful, high contrast. Keep the brand purple from the icon.

- Palette: background deep ink `#0F0A1E`, surface `#1A1233`, primary
  electric violet `#7C3AED` with a lighter `#A78BFA` for glow, correct mint
  `#34D399`, skip coral `#FB7185`, text `#F5F3FF` / `#B8B0D0`. Team colours:
  a fixed set of 8 saturated hues.
- Typography: bundled OFL display font Fredoka (rounded, matches the icon's
  wordmark); body text uses the platform sans (Inter was dropped to save 900 KB). Words in play render at 56 to 72 sp with
  auto-shrink for long words.
- Signature component `GlowButton`: rounded pill, rotating conic gradient
  border drawn with `Brush.sweepGradient` inside `drawBehind` (replaces the
  470 KB gradient PNG), spring press-scale to 0.94, optional glow shadow.
- Motion tokens in one file: fast 150 ms, normal 300 ms, slow 500 ms;
  emphasized easing; springs `Spring.DampingRatioMediumBouncy`.

Per screen:

1. **Home**: wordmark springs in (scale 0.8 to 1), buttons slide up with a
   40 ms stagger. "Nastavi igru" card fades in when a saved game exists.
2. **Teams**: `LazyColumn` with `animateItem` for add / remove. New card
   grows in and its name field takes focus. Delete shrinks and fades. Start
   button disabled with a hint until 2 teams exist. Settings is a
   `ModalBottomSheet` with steppers (points 10 to 200 step 5, time 30 to 180
   step 10), difficulty chips, skip-penalty switch.
3. **Turn intro**: background tinted with the team colour, team name scales
   in, explainer / guesser rows slide in, scoreboard bars animate to width.
   "Kreni" triggers a 3-2-1 overlay (each digit pops with a spring) then
   navigates to Play.
4. **Play**: `CountdownRing` arc around the seconds; last 5 seconds the ring
   pulses red and haptics tick. Word uses `AnimatedContent`: on correct the
   word flies up and right tinted mint, on skip down and left tinted coral,
   the next word slides in from below. Round score chip uses a number-roll
   animation. Swipe gestures drag the word card with rotation and colour
   feedback before committing.
5. **Review**: score counts up from 0 on entry. Word rows stagger in; toggle
   chips morph between correct / skipped colours and the total updates with
   the roll animation.
6. **Game over**: podium bars grow from 0 with springs, winner name scales in,
   Canvas confetti burst for 3 seconds (custom particle system, no library).

Screen transitions: horizontal slide + fade forward, reverse on back.
(A shared-element transition of the team name from Turn intro into Play was
planned but dropped: the 3-2-1 overlay already bridges the two screens.)

## 8. Word list

- `words_hr.json`: array of `{ "w": "...", "c": "kategorija", "d": 1|2|3 }`.
- Target at least 1,500 unique entries across roughly 18 categories:
  životinje, hrana i piće, kuća i dom, promet, priroda i vrijeme, sport,
  zanimanja, glazba i umjetnost, odjeća, tehnologija, mjesta, tijelo i
  zdravlje, škola i znanost, blagdani i običaji, glagoli, pridjevi, apstraktni
  pojmovi, Hrvatska (gradovi, hrana, kultura).
- Difficulty: 1 everyday nouns, 2 less common nouns and verbs, 3 abstract
  nouns, adjectives, idioms.
- A unit test asserts: no duplicates (case and diacritic aware), no leading or
  trailing whitespace, every entry has a valid category and difficulty, at
  least 300 words per difficulty.
- The 356 usable words from the old list are kept and re-categorised.

## 9. Release plan

1. **Upload key.** The RN app was built by EAS with Play App Signing, so the
   upload keystore is in Expo's credential store, not on disk. Run
   `eas credentials -p android` inside `~/projects/react-native-alias` and
   download the keystore and passwords. If that fails, use Play Console >
   Setup > App integrity > "Request upload key reset". Store the keystore
   outside git; reference it from `~/.gradle/gradle.properties`.
2. **Version.** EAS auto-incremented `versionCode` remotely, so the local
   Gradle value (1) is meaningless. Read the current production
   `versionCode` in Play Console and set the new one higher. Proposed
   `versionName 2.0.0`.
3. Build `./gradlew bundleRelease`, upload to Internal testing, install on a
   real device, play at least one full game, then promote to Production.
4. Store listing: new screenshots, unchanged Data safety form (no data
   collected), remove the permission declarations.
5. Keep a `docs/release.md` with the exact commands.

## 10. Implementation phases

Each phase ends with passing tests and a runnable app.

0. Bootstrap: Android project in this repo, version catalog, theme skeleton,
   empty NavHost, release signing config reading from properties.
1. Domain (TDD): models, `GameEngine`, `WordDeck`, `TurnTimer`. 100 % of rules
   in section 6 covered by unit tests.
2. Data: word JSON with validation test, `WordRepository`,
   `SettingsRepository`, `GameStateRepository`.
3. Design system: colours, fonts, `GlowButton`, `Stepper`, `CountdownRing`,
   `ScoreBoard`, `Confetti`, motion tokens, with `@Preview`s.
4. Screens in flow order with navigation and transitions, one commit per
   screen: Home, Teams + Settings sheet, Turn intro, Play, Review, Game over.
5. Polish: process-death restore, predictive back, keyboard insets on Teams,
   haptics, shared element, accessibility labels and TalkBack pass.
6. Release: icon (same wordmark style, adds a monochrome layer), splash, R8,
   signing, Internal testing, Production.

## 11. Testing

- Unit: engine (turn order, alternating explainer, penalty, end condition,
  tiebreak, rematch, deck exhaustion, seeded determinism), repositories with
  in-memory DataStore, word list validation.
- UI (androidTest): one end-to-end flow with two teams and a 5 second round,
  asserting the review and game-over screens.
- Manual checklist before each release: rotation locked, back behaviour on
  every screen, kill and relaunch mid-round, TalkBack on Play.

## 12. Open questions for the owner (defaults applied if unanswered)

1. Skip penalty as an optional setting, default off. OK?
2. Tiebreak by extra rounds instead of "first team wins". OK?
3. `minSdk 24`. OK, or raise to 26?
4. Fonts Fredoka + Inter. Any preference?
5. Do you still have access to the EAS account (filipfrlic@gmail.com) to
   download the upload keystore?
