// Port of the Android app's domain layer (GameEngine.kt, WordDeck.kt, Models.kt).
// Pure functions over plain JSON-serialisable objects, so a game survives in localStorage as-is.

export const TEAM_EMOJIS = ['🦊', '🐼', '🦁', '🐸', '🦄', '🐙', '🐯', '🐧'];
export const TEAM_COLORS = ['#8B5CF6', '#38BDF8', '#34D399', '#FBBF24', '#FB7185', '#F472B6', '#A3E635', '#22D3EE'];

export const Phase = Object.freeze({
  TURN_INTRO: 'TURN_INTRO',
  PLAYING: 'PLAYING',
  REVIEW: 'REVIEW',
  GAME_OVER: 'GAME_OVER',
});

export const DEFAULT_SETTINGS = Object.freeze({
  pointsToWin: 50,
  roundSeconds: 60,
  skipPenalty: false,
  soundOn: true,
  wordLanguage: 'hr',
  customWords: [],
  customWordsOnly: false,
});

export const POINTS_RANGE = { min: 10, max: 200, step: 5 };
export const SECONDS_RANGE = { min: 30, max: 180, step: 10 };
export const MIN_TEAMS = 2;

// Own words (CustomWords.kt).
/** Fewest own words that make a game on their own; below this they are only mixed in. */
export const MIN_CUSTOM_WORDS_ONLY = 10;
export const MAX_CUSTOM_WORD_LENGTH = 40;
export const MAX_CUSTOM_WORDS = 1000;

/** One per line (commas and semicolons also split), trimmed, inner whitespace collapsed, blanks and
 *  over-long entries dropped, case-insensitive duplicates removed keeping the first. */
export function parseCustomWords(text) {
  return distinctCaseInsensitive(
    String(text)
      .split(/[\n,;]/)
      .map((w) => w.trim().replace(/\s+/g, ' '))
      .filter((w) => w.length > 0 && w.length <= MAX_CUSTOM_WORD_LENGTH),
  ).slice(0, MAX_CUSTOM_WORDS);
}

/** Own words mixed into the built-in list, or alone when asked for and there are enough. */
export function buildWordPool(builtIn, custom, customOnly) {
  if (customOnly && custom.length >= MIN_CUSTOM_WORDS_ONLY) return custom.slice();
  return distinctCaseInsensitive([...builtIn, ...custom]);
}

function distinctCaseInsensitive(list) {
  const seen = new Set();
  return list.filter((w) => {
    const key = w.toLowerCase();
    if (seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}

/** Small, fast, seedable PRNG (mulberry32). Returns floats in [0, 1). */
export function seededRandom(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function randomSeed() {
  if (globalThis.crypto?.getRandomValues) return globalThis.crypto.getRandomValues(new Uint32Array(1))[0];
  return Math.floor(Math.random() * 4294967296);
}

/** Fisher-Yates on a copy. */
export function shuffled(list, random) {
  const out = list.slice();
  for (let i = out.length - 1; i > 0; i--) {
    const j = Math.floor(random() * (i + 1));
    [out[i], out[j]] = [out[j], out[i]];
  }
  return out;
}

export const currentTeam = (state) => state.teams[state.currentTeamIndex];
export const roundNumber = (state) => Math.min(...state.teams.map((t) => t.turnsPlayed)) + 1;
export const explainer = (team) => (team.explainerIsPlayer1 ? team.player1 : team.player2);
export const guesser = (team) => (team.explainerIsPlayer1 ? team.player2 : team.player1);

/** Returns [word, stateWithWordRemoved]. Rebuilds the deck from the pool when it runs dry,
 *  seeded by seed + reshuffles + 1 and excluding words already drawn this round. */
export function drawWord(state) {
  if (state.deck.length > 0) {
    return [state.deck[0], { ...state, deck: state.deck.slice(1) }];
  }
  const excluded = new Set(state.roundWords.map((w) => w.word));
  const filtered = state.pool.filter((w) => !excluded.has(w));
  const source = filtered.length ? filtered : state.pool;
  const rebuilt = shuffled(source, seededRandom((state.seed + state.reshuffles + 1) >>> 0));
  return [rebuilt[0], { ...state, deck: rebuilt.slice(1), reshuffles: state.reshuffles + 1 }];
}

/**
 * drafts: [{id, name, player1, player2}], names may be blank.
 * defaults: {teamName(n), player1, player2} — localised fallbacks for blank names.
 */
export function startGame(drafts, settings, words, defaults, random = Math.random) {
  if (drafts.length < MIN_TEAMS) throw new Error('startGame requires at least two teams');
  if (!words.length) throw new Error('startGame requires a non-empty word list');
  const teams = drafts.map((d, i) => ({
    id: d.id,
    name: d.name.trim() || defaults.teamName(i + 1),
    player1: d.player1.trim() || defaults.player1,
    player2: d.player2.trim() || defaults.player2,
    colorIndex: i % 8,
    emoji: TEAM_EMOJIS[i % 8],
    score: 0,
    turnsPlayed: 0,
    explainerIsPlayer1: true,
  }));
  return {
    teams,
    settings: { ...settings },
    currentTeamIndex: 0,
    phase: Phase.TURN_INTRO,
    pool: words,
    deck: shuffled(words, random),
    reshuffles: 0,
    seed: randomSeed(),
    currentWord: null,
    roundWords: [],
  };
}

/** TURN_INTRO -> PLAYING with an empty round and a drawn word. */
export function startTurn(state) {
  check(state.phase === Phase.TURN_INTRO, 'startTurn requires TURN_INTRO');
  const [word, drawn] = drawWord(state);
  return { ...drawn, phase: Phase.PLAYING, currentWord: word, roundWords: [] };
}

/** Records the word on screen with the verdict and draws the next one. */
export function markWord(state, correct) {
  check(state.phase === Phase.PLAYING && state.currentWord != null, 'markWord requires PLAYING');
  const recorded = { ...state, roundWords: [...state.roundWords, { word: state.currentWord, correct }] };
  const [next, drawn] = drawWord(recorded);
  return { ...drawn, currentWord: next };
}

/** The word on screen when the clock hits zero counts as missed. */
export function timeUp(state) {
  check(state.phase === Phase.PLAYING && state.currentWord != null, 'timeUp requires PLAYING');
  return {
    ...state,
    roundWords: [...state.roundWords, { word: state.currentWord, correct: false }],
    currentWord: null,
    phase: Phase.REVIEW,
  };
}

export function toggleReviewWord(state, index) {
  return {
    ...state,
    roundWords: state.roundWords.map((w, i) => (i === index ? { ...w, correct: !w.correct } : w)),
  };
}

/** Correct count minus (skipped count if skipPenalty). */
export function roundScore(state) {
  const correct = state.roundWords.filter((w) => w.correct).length;
  const skipped = state.roundWords.length - correct;
  return state.settings.skipPenalty ? correct - skipped : correct;
}

/** Banks the round (team score floors at 0), flips the explainer, hands over to the next team. */
export function applyReview(state) {
  check(state.phase === Phase.REVIEW, 'applyReview requires REVIEW');
  const score = roundScore(state);
  const teams = state.teams.map((t, i) =>
    i === state.currentTeamIndex
      ? {
          ...t,
          score: Math.max(0, t.score + score),
          turnsPlayed: t.turnsPlayed + 1,
          explainerIsPlayer1: !t.explainerIsPlayer1,
        }
      : t,
  );
  return {
    ...state,
    teams,
    currentTeamIndex: (state.currentTeamIndex + 1) % teams.length,
    roundWords: [],
    phase: isGameOver(teams, state.settings) ? Phase.GAME_OVER : Phase.TURN_INTRO,
  };
}

/** Every team has played the same number of turns, the top score reached the target, and exactly
 *  one team holds it. A tie at the top plays on. */
export function isGameOver(teams, settings) {
  if (!teams.length) return false;
  const sameTurns = teams.every((t) => t.turnsPlayed === teams[0].turnsPlayed);
  const max = Math.max(...teams.map((t) => t.score));
  const leaders = teams.filter((t) => t.score === max).length;
  return sameTurns && max >= settings.pointsToWin && leaders === 1;
}

export function winner(state) {
  if (!state.teams.length) return null;
  const max = Math.max(...state.teams.map((t) => t.score));
  return state.teams.find((t) => t.score === max);
}

/** Same teams, scores reset, fresh deck, team 0 starts. */
export function rematch(state, random = Math.random) {
  return {
    ...state,
    teams: state.teams.map((t) => ({ ...t, score: 0, turnsPlayed: 0, explainerIsPlayer1: true })),
    currentTeamIndex: 0,
    phase: Phase.TURN_INTRO,
    deck: shuffled(state.pool, random),
    reshuffles: 0,
    seed: randomSeed(),
    currentWord: null,
    roundWords: [],
  };
}

/** A round interrupted mid-play cannot be resumed fairly, so it rewinds to its turn intro. */
export function restoreForResume(saved) {
  if (saved.phase === Phase.PLAYING) {
    return { ...saved, phase: Phase.TURN_INTRO, roundWords: [], currentWord: null };
  }
  return saved;
}

/** Loose shape check so a corrupted or outdated save never crashes the app. */
export function isValidState(s) {
  return (
    s && Array.isArray(s.teams) && s.teams.length >= MIN_TEAMS && Array.isArray(s.pool) && s.pool.length > 0 &&
    Array.isArray(s.deck) && Array.isArray(s.roundWords) && Object.values(Phase).includes(s.phase) &&
    Number.isInteger(s.currentTeamIndex) && s.currentTeamIndex >= 0 && s.currentTeamIndex < s.teams.length &&
    s.settings && typeof s.settings.pointsToWin === 'number' && typeof s.settings.roundSeconds === 'number'
  );
}

function check(cond, msg) {
  if (!cond) throw new Error(msg);
}
