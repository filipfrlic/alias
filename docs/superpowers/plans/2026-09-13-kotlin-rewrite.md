# Alias Kotlin Rewrite Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the React Native "Alias" party word game with a native Kotlin + Jetpack Compose Android app targeting API 36, with the same rules, a modern animated redesign, offline operation, and a much larger Croatian word list.

**Architecture:** Single Gradle module. A pure-Kotlin domain layer (`domain/`) holds immutable models and a `GameEngine` of pure functions returning new `GameState` values. A thin data layer (`data/`) loads words from raw JSON resources and persists settings and the in-progress game with Preferences DataStore. The UI layer (`ui/`) is Jetpack Compose with Navigation Compose type-safe routes; a `GameViewModel` scoped to the game navigation graph owns the `GameState` and the round timer.

**Tech Stack:** Kotlin 2.4.20, AGP 9.4.0 (built-in Kotlin), Gradle 9.6.0, JDK 17 at `/opt/homebrew/opt/openjdk@17`, Compose BOM 2026.09.00 (Material 3), Navigation Compose 2.10.1, Lifecycle 2.11.0, DataStore Preferences 1.2.1, kotlinx-serialization-json 1.11.0, kotlinx-coroutines 1.11.0, core-splashscreen 1.2.0, JUnit 4 + kotlinx-coroutines-test for unit tests, Compose UI test for androidTest.

**Spec:** `docs/superpowers/specs/2026-09-13-kotlin-rewrite-design.md`

## Global Constraints

- Package / applicationId / namespace: `com.filipfrlic.alias`. App label: `Alias`.
- `compileSdk = 37` (Android 17, required by current AndroidX), `targetSdk = 36`, `minSdk = 24`.
- All user-facing text is Croatian and lives in `app/src/main/res/values/strings.xml`. No hard-coded UI strings in Kotlin.
- Zero `<uses-permission>` entries in the manifest.
- `domain/` package has no `android.*` or `androidx.*` imports.
- Every model that is persisted is `@Serializable` (kotlinx.serialization).
- Portrait only, dark theme only (no light palette).
- Build and test commands always run with `JAVA_HOME=/opt/homebrew/opt/openjdk@17` and the Gradle wrapper (`./gradlew`).
- Commit after every task with a conventional message. Do not push.
- Copy for buttons and labels (use exactly): `Nova igra`, `Nastavi igru`, `Timovi`, `Dodaj tim`, `Pokreni igru`, `Postavke`, `Bodovi za pobjedu`, `Trajanje runde`, `Težina riječi`, `Lako`, `Srednje`, `Teško`, `Miješano`, `Kazna za preskakanje`, `Spremi`, `Objašnjava`, `Pogađa`, `Kreni`, `Preskoči`, `Točno`, `Runda gotova`, `Nastavi`, `Igra je gotova!`, `Pobjednik`, `Nova igra (isti timovi)`, `Početni ekran`, `Ime tima`, `Igrač 1`, `Igrač 2`, `Tim`, `Odustani`, `Odustati od igre?`, `Napredak trenutne igre bit će izgubljen.`, `Da, odustani`, `Ne`.

---

## File map

```
alias/
  settings.gradle.kts, build.gradle.kts, gradle.properties, gradle/libs.versions.toml, gradle/wrapper/*
  app/build.gradle.kts, app/proguard-rules.pro
  app/src/main/AndroidManifest.xml
  app/src/main/kotlin/com/filipfrlic/alias/
    AliasApp.kt, MainActivity.kt
    di/AppContainer.kt
    domain/model/Models.kt              Difficulty, GameSettings, TeamDraft, Team, RoundWord, GamePhase, GameState, Word
    domain/engine/WordDeck.kt           build / draw
    domain/engine/GameEngine.kt         all rules
    domain/engine/Countdown.kt          countdownFlow
    data/words/WordParser.kt            JSON -> List<Word>
    data/words/WordRepository.kt        loads raw resources, filters by difficulty
    data/settings/SettingsRepository.kt
    data/game/GameStateRepository.kt
    ui/theme/Color.kt, Type.kt, Theme.kt, Motion.kt
    ui/components/GlowButton.kt, Stepper.kt, CountdownRing.kt, ScoreBoard.kt, Confetti.kt, WordCard.kt, TeamAvatar.kt
    ui/navigation/Routes.kt, AliasNavHost.kt
    ui/home/HomeScreen.kt, HomeViewModel.kt
    ui/setup/TeamSetupScreen.kt, SetupViewModel.kt, SettingsSheet.kt
    ui/game/GameViewModel.kt
    ui/game/turn/TurnIntroScreen.kt
    ui/game/play/PlayScreen.kt
    ui/game/review/RoundReviewScreen.kt
    ui/game/over/GameOverScreen.kt
  app/src/main/res/raw/words_hr_a.json, words_hr_b.json, words_hr_c.json
  app/src/main/res/font/fredoka.ttf
  app/src/main/res/values/strings.xml, colors.xml, themes.xml
  app/src/main/res/mipmap-*/ic_launcher*, drawable/ic_launcher_foreground.xml, ic_launcher_monochrome.xml, splash_logo.xml
  app/src/test/kotlin/com/filipfrlic/alias/...   mirrors main
  app/src/androidTest/kotlin/com/filipfrlic/alias/GameFlowTest.kt
  docs/release.md
```

---

### Task 0: Project bootstrap (done inline by the lead, needs empirical iteration with Gradle)

**Files:** everything under the root listed in the file map except sources; `AliasApp.kt`, `MainActivity.kt` with a "Hello" composable; `strings.xml` with all copy from Global Constraints.

**Produces:** a project where `./gradlew :app:testDebugUnitTest` and `./gradlew :app:assembleDebug` pass, with plugins `com.android.application`, `org.jetbrains.kotlin.plugin.compose`, `org.jetbrains.kotlin.plugin.serialization`, and dependencies from the Tech Stack wired through `gradle/libs.versions.toml`. A `test` source set with JUnit 4 and `kotlinx-coroutines-test`. `app/build.gradle.kts` reads release signing from `~/.gradle/gradle.properties` keys `ALIAS_STORE_FILE`, `ALIAS_STORE_PASSWORD`, `ALIAS_KEY_ALIAS`, `ALIAS_KEY_PASSWORD` and falls back to the debug config when they are absent (so release builds work locally without the keystore).

Steps: create files, run build, fix until green, commit `chore: bootstrap Android project`.

---

### Task 1: Domain models and GameEngine (TDD)

**Files:**
- Create: `app/src/main/kotlin/com/filipfrlic/alias/domain/model/Models.kt`
- Create: `app/src/main/kotlin/com/filipfrlic/alias/domain/engine/WordDeck.kt`
- Create: `app/src/main/kotlin/com/filipfrlic/alias/domain/engine/GameEngine.kt`
- Test: `app/src/test/kotlin/com/filipfrlic/alias/domain/engine/GameEngineTest.kt`
- Test: `app/src/test/kotlin/com/filipfrlic/alias/domain/engine/WordDeckTest.kt`

**Interfaces produced (exact):**

```kotlin
package com.filipfrlic.alias.domain.model

import kotlinx.serialization.Serializable

@Serializable enum class Difficulty { EASY, MEDIUM, HARD, MIXED }

@Serializable data class GameSettings(
    val pointsToWin: Int = 50,
    val roundSeconds: Int = 60,
    val difficulty: Difficulty = Difficulty.MIXED,
    val skipPenalty: Boolean = false,
)

/** Word as loaded from resources. difficulty is 1, 2 or 3. */
data class Word(val text: String, val category: String, val difficulty: Int)

/** What the setup screen collects. Names may be blank. */
@Serializable data class TeamDraft(
    val id: String,
    val name: String = "",
    val player1: String = "",
    val player2: String = "",
)

@Serializable data class Team(
    val id: String,
    val name: String,
    val player1: String,
    val player2: String,
    val colorIndex: Int,          // 0..7, index into TeamColors
    val emoji: String,            // from TeamEmojis
    val score: Int = 0,
    val turnsPlayed: Int = 0,
    val explainerIsPlayer1: Boolean = true,
) {
    val explainer: String get() = if (explainerIsPlayer1) player1 else player2
    val guesser: String get() = if (explainerIsPlayer1) player2 else player1
}

@Serializable data class RoundWord(val word: String, val correct: Boolean)

@Serializable enum class GamePhase { TURN_INTRO, PLAYING, REVIEW, GAME_OVER }

@Serializable data class GameState(
    val teams: List<Team>,
    val settings: GameSettings,
    val currentTeamIndex: Int,
    val phase: GamePhase,
    val pool: List<String>,        // every word available in this game
    val deck: List<String>,        // remaining, already shuffled; drawn from the front
    val reshuffles: Int,           // how many times the deck was rebuilt
    val seed: Long,
    val currentWord: String?,
    val roundWords: List<RoundWord>,
) {
    val currentTeam: Team get() = teams[currentTeamIndex]
    val roundNumber: Int get() = teams.maxOf { it.turnsPlayed } + 1
}

val TeamEmojis: List<String> = listOf("🦊", "🐼", "🦁", "🐸", "🦄", "🐙", "🐯", "🐧")
```

```kotlin
package com.filipfrlic.alias.domain.engine

object WordDeck {
    /** Shuffles pool with random. */
    fun build(pool: List<String>, random: kotlin.random.Random): List<String>
    /** Returns (word, stateWithWordRemoved). Rebuilds the deck from pool when empty,
     *  using Random(seed + reshuffles + 1) and excluding words already in roundWords. */
    fun draw(state: GameState): Pair<String, GameState>
}

object GameEngine {
    /** Requires teams.size >= 2 and words non-empty, else IllegalArgumentException.
     *  Blank team name -> "Tim N" (1-based). Blank player -> "Igrač 1" / "Igrač 2".
     *  colorIndex = index % 8, emoji = TeamEmojis[index % 8]. Phase TURN_INTRO, team 0. */
    fun startGame(drafts: List<TeamDraft>, settings: GameSettings, words: List<String>, random: kotlin.random.Random): GameState
    /** TURN_INTRO -> PLAYING with roundWords empty and a drawn currentWord. */
    fun startTurn(state: GameState): GameState
    /** Records currentWord with the flag, draws the next word. Only valid in PLAYING. */
    fun markWord(state: GameState, correct: Boolean): GameState
    /** Records currentWord as correct=false, currentWord=null, phase REVIEW. */
    fun timeUp(state: GameState): GameState
    fun toggleReviewWord(state: GameState, index: Int): GameState
    /** correct count minus (skipped count if skipPenalty). */
    fun roundScore(state: GameState): Int
    /** Applies roundScore to current team (score floor 0), turnsPlayed+1, flips explainer,
     *  clears roundWords, moves to next team, sets phase GAME_OVER when isGameOver else TURN_INTRO. */
    fun applyReview(state: GameState): GameState
    /** All teams same turnsPlayed AND max score >= pointsToWin AND exactly one team has max. */
    fun isGameOver(teams: List<Team>, settings: GameSettings): Boolean
    /** Team with highest score; null if teams empty. Ties -> first in list (only used when GAME_OVER). */
    fun winner(state: GameState): Team?
    /** Same teams with score 0, turnsPlayed 0, explainer player1; new deck; phase TURN_INTRO team 0. */
    fun rematch(state: GameState, random: kotlin.random.Random): GameState
}
```

- [ ] **Step 1: Write failing tests** in `GameEngineTest.kt` (JUnit 4, `kotlin.random.Random(42)`):

```kotlin
package com.filipfrlic.alias.domain.engine

import com.filipfrlic.alias.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {
    private val words = (1..30).map { "w$it" }
    private val drafts = listOf(
        TeamDraft("a", "Lisice", "Ana", "Bruno"),
        TeamDraft("b", "", "", ""),
    )
    private fun start(settings: GameSettings = GameSettings()) =
        GameEngine.startGame(drafts, settings, words, Random(42))

    @Test fun `startGame normalises blank names and assigns colours`() {
        val s = start()
        assertEquals("Lisice", s.teams[0].name)
        assertEquals("Tim 2", s.teams[1].name)
        assertEquals("Igrač 1", s.teams[1].player1)
        assertEquals("Igrač 2", s.teams[1].player2)
        assertEquals(0, s.teams[0].colorIndex); assertEquals(1, s.teams[1].colorIndex)
        assertEquals(TeamEmojis[1], s.teams[1].emoji)
        assertEquals(GamePhase.TURN_INTRO, s.phase)
        assertEquals(0, s.currentTeamIndex)
        assertNull(s.currentWord)
        assertEquals(words.toSet(), s.deck.toSet())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `startGame needs two teams`() { GameEngine.startGame(drafts.take(1), GameSettings(), words, Random(1)) }

    @Test fun `startTurn draws a word and enters PLAYING`() {
        val s = GameEngine.startTurn(start())
        assertEquals(GamePhase.PLAYING, s.phase)
        assertNotNull(s.currentWord)
        assertFalse(s.deck.contains(s.currentWord))
        assertTrue(s.roundWords.isEmpty())
    }

    @Test fun `markWord records and draws next without repeats`() {
        var s = GameEngine.startTurn(start())
        val seen = mutableListOf<String>()
        repeat(10) { seen += s.currentWord!!; s = GameEngine.markWord(s, it % 2 == 0) }
        assertEquals(10, s.roundWords.size)
        assertEquals(seen, s.roundWords.map { it.word })
        assertEquals(5, s.roundWords.count { it.correct })
        assertEquals(seen.size, seen.toSet().size)
        assertFalse(seen.contains(s.currentWord))
    }

    @Test fun `timeUp records current word as skipped and enters REVIEW`() {
        var s = GameEngine.startTurn(start())
        val last = s.currentWord!!
        s = GameEngine.timeUp(s)
        assertEquals(GamePhase.REVIEW, s.phase)
        assertNull(s.currentWord)
        assertEquals(RoundWord(last, false), s.roundWords.last())
    }

    @Test fun `toggleReviewWord flips the flag`() {
        var s = GameEngine.timeUp(GameEngine.markWord(GameEngine.startTurn(start()), true))
        assertTrue(s.roundWords[0].correct)
        s = GameEngine.toggleReviewWord(s, 0)
        assertFalse(s.roundWords[0].correct)
    }

    @Test fun `roundScore ignores skips without penalty and subtracts with penalty`() {
        var s = GameEngine.startTurn(start())
        s = GameEngine.markWord(s, true); s = GameEngine.markWord(s, true); s = GameEngine.markWord(s, false)
        s = GameEngine.timeUp(s) // adds one more skipped
        assertEquals(2, GameEngine.roundScore(s))
        val p = s.copy(settings = s.settings.copy(skipPenalty = true))
        assertEquals(0, GameEngine.roundScore(p))
    }

    @Test fun `applyReview scores, flips explainer, advances team, never below zero`() {
        var s = GameEngine.startTurn(start(GameSettings(skipPenalty = true)))
        s = GameEngine.markWord(s, false); s = GameEngine.timeUp(s)
        s = GameEngine.applyReview(s)
        assertEquals(0, s.teams[0].score)
        assertEquals(1, s.teams[0].turnsPlayed)
        assertFalse(s.teams[0].explainerIsPlayer1)
        assertEquals(1, s.currentTeamIndex)
        assertEquals(GamePhase.TURN_INTRO, s.phase)
        assertTrue(s.roundWords.isEmpty())
    }

    @Test fun `applyReview wraps to first team after last`() {
        var s = start()
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.startTurn(s)))
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.startTurn(s)))
        assertEquals(0, s.currentTeamIndex)
        assertEquals(2, s.roundNumber)
    }

    private fun team(id: String, score: Int, turns: Int) =
        Team(id, id, "p1", "p2", 0, "🦊", score, turns)

    @Test fun `isGameOver requires equal turns, target reached, unique leader`() {
        val st = GameSettings(pointsToWin = 10)
        assertFalse(GameEngine.isGameOver(listOf(team("a", 12, 2), team("b", 3, 1)), st))
        assertFalse(GameEngine.isGameOver(listOf(team("a", 9, 2), team("b", 3, 2)), st))
        assertFalse(GameEngine.isGameOver(listOf(team("a", 12, 2), team("b", 12, 2)), st))
        assertTrue(GameEngine.isGameOver(listOf(team("a", 12, 2), team("b", 3, 2)), st))
        assertTrue(GameEngine.isGameOver(listOf(team("a", 5, 1), team("b", 11, 1)), st))
    }

    @Test fun `applyReview sets GAME_OVER and winner`() {
        var s = start(GameSettings(pointsToWin = 1))
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.markWord(GameEngine.startTurn(s), true)))
        assertEquals(GamePhase.TURN_INTRO, s.phase) // team b has not played yet
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.startTurn(s)))
        assertEquals(GamePhase.GAME_OVER, s.phase)
        assertEquals("a", GameEngine.winner(s)!!.id)
    }

    @Test fun `rematch keeps teams and resets scores`() {
        var s = start(GameSettings(pointsToWin = 1))
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.markWord(GameEngine.startTurn(s), true)))
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.startTurn(s)))
        val r = GameEngine.rematch(s, Random(7))
        assertEquals(GamePhase.TURN_INTRO, r.phase)
        assertEquals(listOf("Lisice", "Tim 2"), r.teams.map { it.name })
        assertTrue(r.teams.all { it.score == 0 && it.turnsPlayed == 0 && it.explainerIsPlayer1 })
        assertEquals(0, r.currentTeamIndex)
        assertEquals(words.size, r.deck.size)
    }

    @Test fun `same seed gives same deck`() {
        val a = GameEngine.startGame(drafts, GameSettings(), words, Random(5))
        val b = GameEngine.startGame(drafts, GameSettings(), words, Random(5))
        assertEquals(a.deck, b.deck)
    }
}
```

And `WordDeckTest.kt`:

```kotlin
package com.filipfrlic.alias.domain.engine

import com.filipfrlic.alias.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class WordDeckTest {
    private fun state(deck: List<String>, pool: List<String>, roundWords: List<RoundWord> = emptyList()) = GameState(
        teams = emptyList(), settings = GameSettings(), currentTeamIndex = 0, phase = GamePhase.PLAYING,
        pool = pool, deck = deck, reshuffles = 0, seed = 1L, currentWord = null, roundWords = roundWords,
    )

    @Test fun `build is a permutation`() {
        val pool = (1..50).map { "w$it" }
        val deck = WordDeck.build(pool, Random(3))
        assertEquals(pool.toSet(), deck.toSet()); assertEquals(pool.size, deck.size); assertNotEquals(pool, deck)
    }

    @Test fun `draw takes from the front`() {
        val (w, s) = WordDeck.draw(state(listOf("x", "y"), listOf("x", "y")))
        assertEquals("x", w); assertEquals(listOf("y"), s.deck)
    }

    @Test fun `draw reshuffles when empty and skips words from this round`() {
        val pool = listOf("a", "b", "c")
        val (w, s) = WordDeck.draw(state(emptyList(), pool, listOf(RoundWord("a", true))))
        assertTrue(w == "b" || w == "c")
        assertEquals(1, s.reshuffles)
        assertEquals(1, s.deck.size)
        assertFalse(s.deck.contains("a"))
    }
}
```

- [ ] **Step 2:** Run `JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:testDebugUnitTest --tests 'com.filipfrlic.alias.domain.*'` and confirm compilation failure.
- [ ] **Step 3:** Implement `Models.kt`, `WordDeck.kt`, `GameEngine.kt` exactly to the interfaces above. Implementation notes: `startGame` seeds `seed = random.nextLong()` before building the deck; `draw` on empty deck builds from `pool - roundWords.map{it.word}` using `Random(state.seed + state.reshuffles + 1)`; if that filtered pool is empty, use the full pool.
- [ ] **Step 4:** Run tests, all pass.
- [ ] **Step 5:** Commit `feat(domain): game models, deck and engine`.

---

### Task 2: Countdown flow

**Files:**
- Create: `app/src/main/kotlin/com/filipfrlic/alias/domain/engine/Countdown.kt`
- Test: `app/src/test/kotlin/com/filipfrlic/alias/domain/engine/CountdownTest.kt`

**Produces:**
```kotlin
package com.filipfrlic.alias.domain.engine
/** Emits totalSeconds immediately, then one value per tickMillis down to and including 0, then completes. */
fun countdownFlow(totalSeconds: Int, tickMillis: Long = 1_000L): kotlinx.coroutines.flow.Flow<Int>
```

- [ ] **Step 1:** Test with `runTest` and `toList()`: `countdownFlow(3).toList() == [3,2,1,0]`; `countdownFlow(0).toList() == [0]`; with `testScheduler.currentTime` check that collecting `countdownFlow(2)` advances virtual time by 2000 ms.
- [ ] **Step 2:** Run, fails. **Step 3:** Implement with `flow { emit(total); for (i in total-1 downTo 0) { delay(tickMillis); emit(i) } }`. **Step 4:** Pass. **Step 5:** Commit `feat(domain): countdown flow`.

---

### Task 3a / 3b / 3c: Croatian word lists (three independent tasks)

**Files:**
- 3a creates `app/src/main/res/raw/words_hr_a.json` with categories: `životinje`, `hrana i piće`, `kuća i dom`, `promet`, `priroda i vrijeme`, `odjeća i moda`.
- 3b creates `app/src/main/res/raw/words_hr_b.json` with categories: `sport i igre`, `zanimanja`, `glazba i umjetnost`, `tehnologija`, `mjesta i građevine`, `tijelo i zdravlje`, `škola i znanost`, `blagdani i običaji`, `Hrvatska`.
- 3c creates `app/src/main/res/raw/words_hr_c.json` with categories: `glagoli`, `pridjevi`, `apstraktni pojmovi`, `svakodnevica` (everyday objects and situations not covered elsewhere).

**Format (exact):**
```json
[
  {"w": "automobil", "c": "promet", "d": 1},
  {"w": "kružni tok", "c": "promet", "d": 2}
]
```

**Rules for every list:**
- At least 520 entries per file (target 550 to 650). Distribution per file: roughly 40 % d=1, 40 % d=2, 20 % d=3. File 3c: 25 % d=1, 40 % d=2, 35 % d=3.
- Correct Croatian standard spelling with diacritics (č ć đ š ž), lowercase except proper nouns (e.g. `Zagreb`, `Božić`). Nouns in nominative singular, verbs in infinitive, adjectives in masculine singular.
- No duplicates inside the file (case-insensitive) and no near duplicates (singular and plural of the same word count as duplicates).
- Avoid the other files' categories to minimise cross-file duplicates; cross-file duplicates are removed by the lead in Task 4 using the validation test output.
- No offensive, sexual, political or brand-name words. Nothing longer than 20 characters.
- Multi-word entries allowed (max 3 words) when they are a single concept (`kružni tok`, `dnevni boravak`).
- File 3a must include every usable word from the old list that fits its categories (old list is in `~/projects/react-native-alias/data/words-cro.ts`); same for 3b (professions, car parts, places). Fix old spelling errors (`kemik` → `kemičar`, `sijalica` → `žarulja`, `reditelj` → `redatelj`, `pijaca` → `tržnica`, `baštovan` → `vrtlar`, `sekretar` → `tajnik`; drop `apoteka` in favour of `ljekarna`).

**Validation:** the file must be valid JSON (`python3 -c 'import json,sys; json.load(open(sys.argv[1]))' <file>`), and a Python check for duplicates and count must pass before commit:

```bash
python3 - app/src/main/res/raw/words_hr_a.json <<'PY'
import json,sys,collections
d=json.load(open(sys.argv[1]))
ws=[e["w"].strip().lower() for e in d]
dups=[w for w,c in collections.Counter(ws).items() if c>1]
assert not dups, dups
assert all(e["d"] in (1,2,3) for e in d)
assert all(e["w"]==e["w"].strip() and len(e["w"])<=20 for e in d)
print(len(d), collections.Counter(e["d"] for e in d), collections.Counter(e["c"] for e in d))
PY
```

Commit each: `content: Croatian word list A|B|C`.

---

### Task 4: Data layer

**Files:**
- Create: `data/words/WordParser.kt`, `data/words/WordRepository.kt`, `data/settings/SettingsRepository.kt`, `data/game/GameStateRepository.kt`
- Test: `app/src/test/kotlin/com/filipfrlic/alias/data/words/WordParserTest.kt`, `WordListValidationTest.kt`, `data/settings/SettingsRepositoryTest.kt`, `data/game/GameStateRepositoryTest.kt`

**Produces (exact):**
```kotlin
package com.filipfrlic.alias.data.words
object WordParser { fun parse(json: String): List<Word> }   // kotlinx.serialization, keys w/c/d

interface WordSource { fun readAll(): List<String> }         // raw JSON strings, one per file
class RawResourceWordSource(private val context: android.content.Context, private val resIds: List<Int>) : WordSource

class WordRepository(private val source: WordSource) {
    /** Loads and caches all words (distinct by text, case-insensitive). */
    suspend fun all(): List<Word>
    /** MIXED -> all; EASY -> d==1; MEDIUM -> d in 1..2; HARD -> d in 2..3. Returns texts. */
    suspend fun forDifficulty(difficulty: Difficulty): List<String>
}

package com.filipfrlic.alias.data.settings
class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<GameSettings>
    suspend fun update(transform: (GameSettings) -> GameSettings)
}

package com.filipfrlic.alias.data.game
class GameStateRepository(private val dataStore: DataStore<Preferences>) {
    val saved: Flow<GameState?>          // null when none or unparsable
    suspend fun save(state: GameState)
    suspend fun clear()
}
```

- [ ] **Step 1: Tests.** `WordParserTest`: parses two entries; rejects malformed JSON (throws). `WordListValidationTest`: reads the three files from `File("src/main/res/raw")` (module dir is the working dir for unit tests), asserts total >= 1500, no cross-file duplicates (case-insensitive, trimmed), every `d` in 1..3, every `c` non-blank, >= 300 words per difficulty, and prints per-category counts. `SettingsRepositoryTest` and `GameStateRepositoryTest`: use `PreferenceDataStoreFactory.create(scope = TestScope(UnconfinedTestDispatcher()), produceFile = { File(tmpDir, "t.preferences_pb") })` with a `TemporaryFolder` rule; settings default equals `GameSettings()`, update persists, game round-trips a `GameState` built with `GameEngine.startGame`, clear returns null.
- [ ] **Step 2:** Run, fail. **Step 3:** Implement. Settings stored as four preference keys (`points_to_win`, `round_seconds`, `difficulty`, `skip_penalty`). Game stored as one string key `game_json` using `Json { ignoreUnknownKeys = true }`, and `saved` catches `SerializationException` and returns null. **Step 4:** Pass. If `WordListValidationTest` finds cross-file duplicates, remove them from the file whose category is a worse fit. **Step 5:** Commit `feat(data): word, settings and game repositories`.

---

### Task 5: Theme, fonts, motion tokens

**Files:** `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`, `Motion.kt`, `res/font/fredoka.ttf` (download `https://github.com/google/fonts/raw/main/ofl/fredoka/Fredoka%5Bwdth,wght%5D.ttf`), `res/values/colors.xml`, `res/values/themes.xml`.

**Produces (exact):**
```kotlin
package com.filipfrlic.alias.ui.theme
object AliasColors {
    val Background = Color(0xFF0F0A1E); val Surface = Color(0xFF1A1233); val SurfaceHigh = Color(0xFF261B47)
    val Primary = Color(0xFF7C3AED); val PrimaryGlow = Color(0xFFA78BFA)
    val Correct = Color(0xFF34D399); val Skip = Color(0xFFFB7185)
    val OnBackground = Color(0xFFF5F3FF); val Muted = Color(0xFFB8B0D0)
}
val TeamColors: List<Color>   // 8 saturated hues: violet, sky, mint, amber, coral, pink, lime, cyan
val FredokaFamily: FontFamily  // weights 400, 600, 700 via FontVariation.Settings
val AliasTypography: Typography // displayLarge 64sp Fredoka 700, displayMedium 44sp, headlineMedium 28sp, titleLarge 22sp Fredoka 600, body from system sans
@Composable fun AliasTheme(content: @Composable () -> Unit)  // MaterialTheme with darkColorScheme built from AliasColors
object Motion {
    const val Fast = 150; const val Normal = 300; const val Slow = 500
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    fun <T> bouncy(): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
}
```
`themes.xml`: `Theme.Alias` (parent `android:Theme.Material.NoActionBar`, windowBackground `@color/background`) and `Theme.Alias.Splash` (parent `Theme.SplashScreen`, `windowSplashScreenBackground` `@color/background`, `windowSplashScreenAnimatedIcon` `@drawable/splash_logo`, `postSplashScreenTheme` `@style/Theme.Alias`). `splash_logo.xml`: a simple vector "A" glyph placeholder replaced in Task 15.

- [ ] Steps: create, `./gradlew :app:compileDebugKotlin` green, add a `@Preview` composable `ThemePreview` showing typography samples. Commit `feat(ui): theme, fonts and motion tokens`.

---

### Task 6: Shared components

**Files:** `ui/components/GlowButton.kt`, `Stepper.kt`, `CountdownRing.kt`, `ScoreBoard.kt`, `Confetti.kt`, `WordCard.kt`, `TeamAvatar.kt`.

**Produces (exact signatures):**
```kotlin
@Composable fun GlowButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, variant: GlowVariant = GlowVariant.Primary)
enum class GlowVariant { Primary, Correct, Skip, Ghost }
// Pill, height 56.dp, full width by default. Border: 3.dp ring drawn in drawBehind with Brush.sweepGradient(listOf(color, transparent, color)) rotated by an infiniteTransition angle 0..360 over 4000 ms linear. Press: scale to 0.94 with Motion.bouncy() using interactionSource.collectIsPressedAsState. Ghost variant: no ring, outlined. Disabled: alpha 0.4, no rotation.

@Composable fun Stepper(value: Int, onValueChange: (Int) -> Unit, range: IntRange, step: Int, label: String, format: (Int) -> String = { it.toString() }, modifier: Modifier = Modifier)
// Row: label, minus button, value text with AnimatedContent (slide up when increasing, down when decreasing), plus button. Buttons disabled at range ends.

@Composable fun CountdownRing(secondsLeft: Int, totalSeconds: Int, modifier: Modifier = Modifier, urgent: Boolean = secondsLeft <= 5)
// Canvas arc from 12 o'clock, sweep = fraction * 360 animated with animateFloatAsState(tween(950, LinearEasing)) so it moves smoothly between ticks. Track SurfaceHigh, progress PrimaryGlow, urgent -> Skip colour and a scale pulse 1f..1.06f via infiniteTransition. Number in the centre, displayMedium, with AnimatedContent slide.

@Composable fun ScoreBoard(teams: List<Team>, highlightTeamId: String?, target: Int, modifier: Modifier = Modifier)
// One row per team: TeamAvatar, name, horizontal bar filled score/target animated with animateFloatAsState(Motion.bouncy()), score number. Highlighted row has SurfaceHigh background.

@Composable fun TeamAvatar(team: Team, size: Dp = 40.dp, modifier: Modifier = Modifier)  // circle in TeamColors[team.colorIndex] with emoji

@Composable fun Confetti(trigger: Boolean, modifier: Modifier = Modifier, durationMillis: Int = 3000)
// When trigger becomes true, spawn 120 particles at top centre with random velocity, colour from TeamColors, gravity, rotation; drive with withFrameNanos in a LaunchedEffect; draw rectangles on Canvas; stop after durationMillis.

@Composable fun WordCard(word: String, tint: Color, offsetX: Float, modifier: Modifier = Modifier)
// Rounded 28.dp card, Surface colour blended toward tint by min(1, abs(offsetX)/300) , rotation = offsetX/40 degrees, auto-shrinking text: start at 64.sp and reduce until it fits on max 2 lines (use onTextLayout hasVisualOverflow loop).
```

- [ ] Steps: create each component with a `@Preview`; `./gradlew :app:compileDebugKotlin` green; add a `ComponentsGalleryPreview`. Commit `feat(ui): shared animated components`.

---

### Task 7: App wiring, routes, ViewModels, NavHost skeleton

**Files:** `di/AppContainer.kt`, `AliasApp.kt`, `MainActivity.kt`, `ui/navigation/Routes.kt`, `ui/navigation/AliasNavHost.kt`, `ui/home/HomeViewModel.kt`, `ui/setup/SetupViewModel.kt`, `ui/game/GameViewModel.kt`; tests `ui/game/GameViewModelTest.kt`, `ui/setup/SetupViewModelTest.kt`.

**Produces (exact):**
```kotlin
class AppContainer(context: Context) {
    val wordRepository: WordRepository; val settingsRepository: SettingsRepository; val gameStateRepository: GameStateRepository
    val random: kotlin.random.Random
}
class AliasApp : Application() { lateinit var container: AppContainer }

@Serializable object HomeRoute; @Serializable object SetupRoute; @Serializable object GameGraphRoute
@Serializable object TurnIntroRoute; @Serializable object PlayRoute; @Serializable object ReviewRoute; @Serializable object GameOverRoute

class HomeViewModel(gameRepo: GameStateRepository) : ViewModel() { val hasSavedGame: StateFlow<Boolean> }

class SetupViewModel(settingsRepo: SettingsRepository) : ViewModel() {
    val teams: StateFlow<List<TeamDraft>>          // starts with two empty drafts
    val settings: StateFlow<GameSettings>
    val canStart: StateFlow<Boolean>               // teams.size >= 2
    fun addTeam(); fun removeTeam(id: String); fun updateTeam(id: String, name: String? = null, player1: String? = null, player2: String? = null)
    fun updateSettings(transform: (GameSettings) -> GameSettings)   // writes through to repo
}

class GameViewModel(wordRepo, settingsRepo, gameRepo, random) : ViewModel() {
    val state: StateFlow<GameState?>
    val secondsLeft: StateFlow<Int>
    val preCountdown: StateFlow<Int?>     // 3,2,1 then null
    suspend fun newGame(drafts: List<TeamDraft>)        // loads settings + words, startGame, save
    suspend fun resume(): Boolean                       // loads saved; false if none
    fun beginTurn()     // preCountdown 3..1 (700 ms each), then GameEngine.startTurn, then collect countdownFlow(roundSeconds) into secondsLeft; on 0 -> timeUp
    fun markWord(correct: Boolean)
    fun toggleReviewWord(index: Int)
    fun continueAfterReview()   // applyReview; save; if GAME_OVER clear the saved game
    fun rematch()
    fun abandon()               // clear saved game, state = null
}
```
Every state change is persisted with `gameRepo.save` (except GAME_OVER which clears). `AliasNavHost` registers all routes with placeholder `Text` screens, forward transition `slideInHorizontally { it / 3 } + fadeIn`, back `slideOutHorizontally { it / 3 } + fadeOut`, and `GameGraphRoute` as a nested `navigation<GameGraphRoute>(startDestination = TurnIntroRoute)` whose `GameViewModel` is obtained with `viewModel(navController.getBackStackEntry(GameGraphRoute))`. `MainActivity` installs the splash screen, calls `enableEdgeToEdge()`, wraps in `AliasTheme`, and locks portrait via manifest `android:screenOrientation="portrait"`.

- [ ] Tests (JVM, `runTest`, fakes for repositories via in-memory DataStore from Task 4 and a `FakeWordSource`): `GameViewModel.newGame` produces TURN_INTRO and saves; `beginTurn` with `roundSeconds = 2` reaches REVIEW after advancing time; `continueAfterReview` on game over clears the repo; `SetupViewModel.addTeam/removeTeam/canStart`. Use `Dispatchers.setMain(StandardTestDispatcher())`.
- [ ] Build, tests green, app launches on emulator showing placeholder Home. Commit `feat(app): container, routes, view models and nav skeleton`.

---

### Task 8: Home screen

**Files:** `ui/home/HomeScreen.kt`; modify `AliasNavHost.kt` to use it.

Signature: `@Composable fun HomeScreen(hasSavedGame: Boolean, onNewGame: () -> Unit, onResume: () -> Unit)`.
Layout: full-height `Column`, background `AliasColors.Background` with two soft radial glows (`Brush.radialGradient` Primary at 20 % alpha, top-left and bottom-right). Wordmark "Alias" in `displayLarge` Fredoka 700 with a subtle `PrimaryGlow` text shadow. Below it the tagline string `Igra riječima` in Muted. Entrance: wordmark `scaleIn(initialScale = 0.8f, Motion.bouncy()) + fadeIn`, buttons `slideInVertically { it / 2 } + fadeIn` with 80 ms stagger via `AnimatedVisibility` and `delay`. Buttons: `GlowButton("Nova igra")` and, when `hasSavedGame`, `GlowButton("Nastavi igru", variant = Ghost)` above it. `onNewGame` navigates to `SetupRoute`; `onResume` calls `GameViewModel.resume()` inside the game graph (NavHost navigates to `GameGraphRoute` with an argument-free route and the graph entry composable calls `resume()` in a `LaunchedEffect` when `state == null`).
Commit `feat(ui): home screen`.

---

### Task 9: Team setup screen and settings sheet

**Files:** `ui/setup/TeamSetupScreen.kt`, `ui/setup/SettingsSheet.kt`; modify `AliasNavHost.kt`.

`@Composable fun TeamSetupScreen(vm: SetupViewModel, onBack: () -> Unit, onStart: (List<TeamDraft>) -> Unit)`.
Layout: top bar with back icon, title `Timovi`, settings icon (`Icons.Rounded.Settings`) opening `SettingsSheet`. `LazyColumn` of team cards using `Modifier.animateItem()`; each card: `TeamAvatar`-style colour dot with index, `OutlinedTextField` for `Ime tima` (placeholder `Tim N`), row with two fields `Igrač 1` / `Igrač 2`, delete icon button (hidden when only 2 teams). Adding a team appends and requests focus on its name field (`FocusRequester` + `LaunchedEffect(teams.size)`), list scrolls to the end. Bottom: `GlowButton("Dodaj tim", variant = Ghost)` and `GlowButton("Pokreni igru", enabled = canStart)`. Keyboard: `Modifier.imePadding()` on the column, `windowSoftInputMode` stays `adjustResize`.
`SettingsSheet`: `ModalBottomSheet` with title `Postavke`, `Stepper(Bodovi za pobjedu, 10..200 step 5)`, `Stepper(Trajanje runde, 30..180 step 10, format = "$it s")`, `SingleChoiceSegmentedButtonRow` for `Težina riječi` with `Lako / Srednje / Teško / Miješano`, `Switch` row `Kazna za preskakanje`, `GlowButton("Spremi")` that hides the sheet. Changes write through immediately via `vm.updateSettings`.
`onStart` -> NavHost calls `gameViewModel.newGame(drafts)` then navigates to `GameGraphRoute` with `popUpTo(HomeRoute)`.
Commit `feat(ui): team setup and settings sheet`.

---

### Task 10: Turn intro screen with 3-2-1 overlay

**Files:** `ui/game/turn/TurnIntroScreen.kt`; modify `AliasNavHost.kt`.

`@Composable fun TurnIntroScreen(state: GameState, preCountdown: Int?, onBegin: () -> Unit, onAbandon: () -> Unit)`.
Background: `Background` with a top radial glow in `TeamColors[team.colorIndex]` at 35 % alpha. Top: small `Runda N` chip, close icon that opens an `AlertDialog` (`Odustati od igre?` / `Napredak trenutne igre bit će izgubljen.` / `Da, odustani` / `Ne`), on confirm `onAbandon` -> Home. Centre: `TeamAvatar(size 88.dp)` then team name in `displayMedium` (scaleIn bouncy), two rows `Objašnjava` + explainer, `Pogađa` + guesser sliding in from left with 100 ms stagger. Below: `ScoreBoard(teams, highlight = current, target)`. Bottom: `GlowButton("Kreni")`. When `preCountdown != null` show a full-screen scrim with the digit in `displayLarge`, each digit `AnimatedContent` with `scaleIn(0.5f, bouncy) + fadeIn`. When the phase becomes `PLAYING`, NavHost navigates to `PlayRoute`.
Commit `feat(ui): turn intro screen`.

---

### Task 11: Play screen

**Files:** `ui/game/play/PlayScreen.kt`; modify `AliasNavHost.kt`.

`@Composable fun PlayScreen(state: GameState, secondsLeft: Int, onMark: (Boolean) -> Unit)`.
Layout: team colour glow at top, `CountdownRing(secondsLeft, settings.roundSeconds)` 120.dp at top centre, round score chip at top right showing `GameEngine.roundScore(state)` with a number-roll `AnimatedContent` (slide up on increase, down on decrease). Centre: the word inside `WordCard` wrapped in `AnimatedContent(targetState = currentWord)` with `transitionSpec` depending on the last mark: correct -> exit `slideOutHorizontally { it } + slideOutVertically { -it/2 } + fadeOut` tinted Correct, skip -> exit `slideOutHorizontally { -it } + slideOutVertically { it/2 } + fadeOut` tinted Skip; enter always `slideInVertically { it / 3 } + fadeIn + scaleIn(0.9f)`. Swipe: `Modifier.pointerInput` with `detectHorizontalDragGestures`; an `Animatable` offsetX drives `WordCard(offsetX)`; on drag end if `|offsetX| > 120.dp` call `onMark(offsetX > 0)` else animate back with `Motion.bouncy()`. Buttons row at bottom: `GlowButton("Preskoči", variant = Skip)` and `GlowButton("Točno", variant = Correct)` side by side. Haptics: `LocalHapticFeedback.current.performHapticFeedback(HapticFeedbackType.LongPress)` on every mark; in `LaunchedEffect(secondsLeft)` when `secondsLeft in 1..5` perform `HapticFeedbackType.TextHandleMove`. Back press during play opens the same abandon dialog as Task 10 (`BackHandler`). When the phase becomes `REVIEW`, NavHost navigates to `ReviewRoute` with `popUpTo(TurnIntroRoute)`.
Commit `feat(ui): play screen with swipe and animations`.

---

### Task 12: Round review screen

**Files:** `ui/game/review/RoundReviewScreen.kt`; modify `AliasNavHost.kt`.

`@Composable fun RoundReviewScreen(state: GameState, onToggle: (Int) -> Unit, onContinue: () -> Unit)`.
Top: title `Runda gotova`, team avatar + name. Score: large number `GameEngine.roundScore(state)` that counts up from 0 on first composition (`Animatable` 0f -> score over 800 ms Emphasized) and afterwards uses the number-roll `AnimatedContent` when toggles change. List: `LazyColumn` of `roundWords` with `animateItem`, each row word text + a `FilterChip` style toggle showing `Točno` (Correct colour) or `Preskoči` (Skip colour) with `animateColorAsState`; rows enter with a 40 ms stagger fade+slide on first show. Bottom: `GlowButton("Nastavi")`. `onContinue` -> `continueAfterReview()`, then NavHost navigates to `GameOverRoute` when phase is `GAME_OVER`, else `TurnIntroRoute`, both with `popUpTo(GameGraphRoute) { inclusive = false }` so the back stack inside the game is one screen deep. `BackHandler` on this screen does nothing (review must be confirmed).
Commit `feat(ui): round review screen`.

---

### Task 13: Game over screen

**Files:** `ui/game/over/GameOverScreen.kt`; modify `AliasNavHost.kt`.

`@Composable fun GameOverScreen(state: GameState, onRematch: () -> Unit, onHome: () -> Unit)`.
`Confetti(trigger = true)` overlay for 3 s. Title `Igra je gotova!`, label `Pobjednik`, winner avatar 96.dp + name in `displayMedium` with `scaleIn(bouncy)`. Podium: teams sorted by score descending, each with a vertical bar whose height animates from 0 with `Motion.bouncy()` and 120 ms stagger, height proportional to score / max score, avatar on top, score under. Buttons: `GlowButton("Nova igra (isti timovi)")` -> `rematch()` then navigate `TurnIntroRoute`; `GlowButton("Početni ekran", Ghost)` -> `abandon()` then navigate `HomeRoute` with `popUpTo(HomeRoute) { inclusive = true }` and re-navigate to `HomeRoute`. `BackHandler` -> same as home button.
Commit `feat(ui): game over screen with podium and confetti`.

---

### Task 14: Polish

- Process death: on entering `GameGraphRoute` with `state == null`, call `resume()`; if false navigate to Home. Verify by `adb shell am kill com.filipfrlic.alias` mid-round and relaunching: the app lands on the turn intro of the same team with the same scores (the in-progress round is discarded; `resume()` resets phase PLAYING to TURN_INTRO with roundWords cleared and currentWord null).
- Predictive back: `android:enableOnBackInvokedCallback="true"` on `<application>`.
- Insets: every screen root uses `Modifier.fillMaxSize().background(...).safeDrawingPadding()`; the bottom sheet and Play screen verified on the emulator with gesture navigation.
- Accessibility: `contentDescription` for every icon button (`Natrag`, `Postavke`, `Ukloni tim`, `Odustani`); `CountdownRing` has `semantics { contentDescription = "$secondsLeft sekundi" }`; word card `semantics { liveRegion = LiveRegionMode.Polite }`.
- Timer robustness: `beginTurn` cancels any previous timer job; `GameViewModel` uses `viewModelScope`.
- Run `./gradlew :app:lintDebug` and fix errors.
Commit `chore: polish, insets, accessibility, restore`.

---

### Task 15: Icon, splash, release config, UI test, docs

- Adaptive icon: `ic_launcher_background.xml` solid `#6A21D1` (sample the old icon), `ic_launcher_foreground.xml` vector with the "Alias" wordmark rendered as paths (export from the Fredoka font using `fonttools`: `pip3 install fonttools` then a short script producing SVG path data, converted to Android vector), `ic_launcher_monochrome.xml` same paths in white. Reuse the old PNG mipmaps from `~/projects/react-native-alias/android/app/src/main/res/mipmap-*` as fallback for API 24-25.
- Splash: `splash_logo.xml` = the wordmark vector.
- `proguard-rules.pro`: keep rules for kotlinx.serialization (`-keepclassmembers class ** { *** Companion; }`, `-keepclasseswithmembers class ** { kotlinx.serialization.KSerializer serializer(...); }`, `-keep,includedescriptorclasses class com.filipfrlic.alias.**$$serializer { *; }`). Release build type: `isMinifyEnabled = true`, `isShrinkResources = true`.
- `androidTest/GameFlowTest.kt` with `createAndroidComposeRule<MainActivity>()`: tap `Nova igra`, fill two team names, open settings and set round to 30 s via stepper minus presses (3 presses from 60), save, `Pokreni igru`, `Kreni`, wait for the 3-2-1, tap `Točno` three times, `waitUntil(timeoutMillis = 40_000) { onAllNodesWithText("Runda gotova").fetchSemanticsNodes().isNotEmpty() }`, assert score `3` is displayed, tap `Nastavi`, assert the second team's intro shows.
- `docs/release.md`: exact steps for downloading the EAS keystore (`cd ~/projects/react-native-alias && eas credentials -p android`), where to put it, the `~/.gradle/gradle.properties` keys, reading the current versionCode in Play Console, `JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew :app:bundleRelease`, output path `app/build/outputs/bundle/release/app-release.aab`, internal testing then production.
- `versionName = "2.0.0"`, `versionCode` read from `gradle.properties` key `ALIAS_VERSION_CODE` (default 100) so it can be bumped without editing the build script.
Commit `chore: icon, splash, release config, UI test and release docs`.

---

## Execution order and parallelism

1. Task 0 (lead, inline).
2. Parallel: Task 1+2 (one agent), Task 3a, 3b, 3c (three agents), Task 5 (one agent).
3. Parallel: Task 4, Task 6.
4. Task 7.
5. Parallel: Tasks 8, 9, 10, 11, 12, 13 (each agent edits only its own screen file plus its own `composable<Route>` block in `AliasNavHost.kt`; the lead resolves conflicts).
6. Task 14, then Task 15.
