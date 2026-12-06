// Alias web: screens and flow, mirroring the Android app (ui/ and GameViewModel.kt).
import * as E from './engine.js';
import { Phase, TEAM_COLORS } from './engine.js';
import { t, tp, setUiLang, uiLang, guessUiLang, guessWordLang, UI_LANGS, WORD_LANGUAGES } from './i18n.js';
import * as store from './storage.js';
import * as P from './platform.js';
import { burst } from './confetti.js';
import { h, icon, svg } from './dom.js';

// Testing only: ?fast=1 runs every clock ten times faster (a 30 s round lasts 3 s); ?speed=N sets
// any factor from 1 to 50.
const params = new URLSearchParams(location.search);
const TIME_SCALE = Math.min(50, Math.max(1, Number(params.get('speed')) || (params.get('fast') === '1' ? 10 : 1)));
const PRE_STEP_MS = 700 / TIME_SCALE;
const URGENT_SECONDS = 5;
const SWIPE_THRESHOLD = 120;
const FULL_TINT = 300;

const PLAY_URL = 'https://play.google.com/store/apps/details?id=com.filipfrlic.alias';
const playLink = (campaign) =>
  `${PLAY_URL}&referrer=utm_source%3Dweb%26utm_medium%3Dsite%26utm_campaign%3D${campaign}`;

const root = document.getElementById('app');

const app = {
  screen: 'home', // 'home' | 'setup' | 'game' (game screens follow game.phase)
  settings: { ...E.DEFAULT_SETTINGS },
  languages: [{ code: 'hr', name: 'Hrvatski' }],
  drafts: [],
  game: null,
  preCountdown: null,
};

let preTimer = null;
let clockTimer = null;
let play = null; // live element handles while the play screen is up
let lastScreen = null;
let draftSeq = 0;
const wordCache = new Map();

// ---------- boot ----------

function loadSettings() {
  const saved = store.loadSettings() || {};
  const s = { ...E.DEFAULT_SETTINGS, wordLanguage: guessWordLang(), ...saved };
  const clampStep = (v, r, d) =>
    Number.isFinite(v) ? Math.min(r.max, Math.max(r.min, Math.round(v / r.step) * r.step)) : d;
  s.pointsToWin = clampStep(s.pointsToWin, E.POINTS_RANGE, 50);
  s.roundSeconds = clampStep(s.roundSeconds, E.SECONDS_RANGE, 60);
  s.skipPenalty = !!s.skipPenalty;
  s.soundOn = s.soundOn !== false;
  s.customWords = Array.isArray(s.customWords) ? E.parseCustomWords(s.customWords.join('\n')) : [];
  s.customWordsOnly = !!s.customWordsOnly && s.customWords.length >= E.MIN_CUSTOM_WORDS_ONLY;
  return s;
}

async function loadLanguages() {
  try {
    const res = await fetch('words/index.json');
    if (!res.ok) throw new Error(res.statusText);
    const data = await res.json();
    const known = WORD_LANGUAGES.map((l) => l.code);
    const list = (data.languages || []).filter((l) => l && l.code && l.count > 0);
    list.sort((a, b) => (known.indexOf(a.code) + 99) % 99 - (known.indexOf(b.code) + 99) % 99);
    if (list.length) {
      app.languages = list.map((l) => ({
        code: l.code,
        name: WORD_LANGUAGES.find((w) => w.code === l.code)?.name || l.name || l.code,
      }));
    }
  } catch {
    /* offline on first load: keep the Croatian default */
  }
}

const resolveWordLang = (code) =>
  app.languages.some((l) => l.code === code) ? code : app.languages[0]?.code || 'hr';

async function loadWords(code) {
  if (wordCache.has(code)) return wordCache.get(code);
  const res = await fetch(`words/${code}.json`);
  if (!res.ok) throw new Error(`words ${code}: ${res.status}`);
  const list = (await res.json()).filter((w) => typeof w === 'string' && w.trim());
  if (!list.length) throw new Error(`words ${code}: empty`);
  wordCache.set(code, list);
  return list;
}

function savedGame() {
  const g = store.loadGame();
  return E.isValidState(g) && g.phase !== Phase.GAME_OVER ? g : null;
}

function boot() {
  const requested = params.get('lang');
  if (UI_LANGS.includes(requested)) store.saveUiLang(requested);
  setUiLang(UI_LANGS.includes(requested) ? requested : store.loadUiLang() || guessUiLang());
  app.settings = loadSettings();
  applyStaticLanguage();
  render();
  loadLanguages();
  if ('serviceWorker' in navigator && location.protocol !== 'file:') {
    navigator.serviceWorker.register('sw.js').catch(() => {});
  }
}

// ---------- navigation ----------

function currentScreen() {
  if (app.screen !== 'game' || !app.game) return app.screen === 'setup' ? 'setup' : 'home';
  return { TURN_INTRO: 'turn', PLAYING: 'play', REVIEW: 'review', GAME_OVER: 'over' }[app.game.phase];
}

/** One history entry sits above home while anything else is on screen, so the browser's back
 *  button behaves like Android's: it leaves setup, asks before abandoning a game. */
function enterApp() {
  if (history.state?.alias !== 'in') history.pushState({ alias: 'in' }, '');
}

function goHome() {
  stopTimers();
  app.screen = 'home';
  app.game = null;
  P.releaseWakeLock();
  render();
  if (history.state?.alias === 'in') history.back();
}

window.addEventListener('popstate', () => {
  if (history.state?.alias === 'in') return;
  switch (currentScreen()) {
    case 'setup':
      closeDialogs();
      app.screen = 'home';
      render();
      break;
    case 'turn':
    case 'play':
      history.pushState({ alias: 'in' }, '');
      if (!document.querySelector('dialog[open]')) confirmAbandon();
      break;
    case 'review':
      history.pushState({ alias: 'in' }, '');
      break;
    case 'over':
      app.game = null;
      app.screen = 'home';
      render();
      break;
    default:
      break;
  }
});

function closeDialogs() {
  document.querySelectorAll('dialog[open]').forEach((d) => d.close());
}

// ---------- render ----------

const VIEWS = { home: homeView, setup: setupView, turn: turnView, play: playView, review: reviewView, over: overView };

function render() {
  const screen = currentScreen();
  if (screen !== 'play') play = null;
  document.body.dataset.screen = screen;
  const view = VIEWS[screen]();
  // Fade only when the screen changes, not when the same screen redraws (add or remove a team).
  if (lastScreen !== screen) view.classList.add('screen-enter');
  root.replaceChildren(view);
  if (lastScreen !== null && lastScreen !== screen) {
    window.scrollTo(0, 0);
    const target = view.querySelector('[data-focus]');
    target?.focus({ preventScroll: true });
  }
  lastScreen = screen;
  if (screen === 'over') requestAnimationFrame(() => burst(view));
}

function applyStaticLanguage() {
  document.title = t('title');
  document.querySelectorAll('[data-ui-lang]').forEach((el) => {
    el.hidden = el.dataset.uiLang !== uiLang();
  });
}

// ---------- shared pieces ----------

function glowButton(label, onClick, { variant = 'primary', disabled = false, cls = '' } = {}) {
  return h(
    'button',
    { type: 'button', class: `btn btn-${variant} ${cls}`, onclick: onClick, disabled },
    h('span', { class: 'btn-label' }, label),
  );
}

function iconButton(name, label, onClick, cls = '') {
  return h('button', { type: 'button', class: `icon-btn ${cls}`, 'aria-label': label, title: label, onclick: onClick }, icon(name));
}

function avatar(team, size) {
  return h(
    'span',
    { class: 'avatar', style: `--size:${size}px;--team:${TEAM_COLORS[team.colorIndex % 8]}`, 'aria-hidden': 'true' },
    team.emoji,
  );
}

function storeCta(campaign) {
  if (P.isIos()) {
    return P.isStandalone() ? null : h('p', { class: 'ios-hint' }, t('ios_hint'));
  }
  return h(
    'a',
    { class: 'store-btn', href: playLink(campaign), target: '_blank', rel: 'noopener' },
    icon('android', 26),
    h('span', { class: 'store-text' }, h('span', { class: 'store-label' }, t('get_app')), h('span', { class: 'store-sub' }, t('get_app_sub'))),
  );
}

const rulesHref = () => (uiLang() === 'hr' ? 'pravila.html' : 'en/rules.html');

function toast(message) {
  document.querySelectorAll('.toast').forEach((el) => el.remove());
  const el = h('div', { class: 'toast', role: 'status' }, message);
  document.body.append(el);
  setTimeout(() => el.remove(), 3200);
}

function showDialog(dlg) {
  document.body.append(dlg);
  dlg.addEventListener('close', () => dlg.remove());
  // A tap on the backdrop (the dialog element itself, outside its content box) dismisses.
  dlg.addEventListener('click', (e) => {
    if (e.target === dlg) dlg.close();
  });
  dlg.showModal();
}

function scoreBoard(teams, highlightId, target) {
  return h(
    'ol',
    { class: 'scoreboard' },
    teams.map((team) => {
      const color = TEAM_COLORS[team.colorIndex % 8];
      const pct = target > 0 ? Math.min(100, (team.score / target) * 100) : 0;
      return h(
        'li',
        { class: `score-row${team.id === highlightId ? ' is-current' : ''}`, style: `--team:${color}` },
        avatar(team, 40),
        h(
          'span',
          { class: 'score-main' },
          h('span', { class: 'score-name' }, team.name),
          h('span', { class: 'bar', 'aria-hidden': 'true' }, h('span', { class: 'bar-fill', style: `--w:${pct}%` })),
        ),
        h('span', { class: 'score-value' }, String(team.score)),
      );
    }),
  );
}

// ---------- home ----------

function homeView() {
  const resumable = savedGame();
  return h(
    'div',
    { class: 'screen home' },
    h('div', { class: 'topbar topbar-end' }, langSwitch()),
    h(
      'div',
      { class: 'home-hero' },
      h('h1', { class: 'wordmark', tabindex: '-1', 'data-focus': '' }, 'Alias'),
      h('p', { class: 'tagline' }, t('tagline')),
    ),
    h(
      'div',
      { class: 'home-actions' },
      resumable && glowButton(t('resume_game'), () => resume(resumable), { variant: 'ghost', cls: 'enter' }),
      glowButton(t('new_game'), openSetup, { cls: 'enter enter-2' }),
      h('div', { class: 'enter enter-3 home-extra' }, storeCta('home'), h('a', { class: 'text-link', href: rulesHref() }, icon('book', 20), t('rules'))),
    ),
  );
}

function langSwitch() {
  return h(
    'div',
    { class: 'lang-switch', role: 'group', 'aria-label': t('ui_language') },
    UI_LANGS.map((code) =>
      h(
        'button',
        {
          type: 'button',
          lang: code,
          'aria-pressed': String(code === uiLang()),
          'aria-label': code === 'hr' ? 'Hrvatski' : 'English',
          onclick: () => {
            setUiLang(code);
            store.saveUiLang(code);
            applyStaticLanguage();
            render();
            root.querySelector(`.lang-switch [lang="${code}"]`)?.focus();
          },
        },
        code.toUpperCase(),
      ),
    ),
  );
}

function resume(saved) {
  app.game = E.restoreForResume(saved);
  app.screen = 'game';
  enterApp();
  P.holdWakeLock();
  render();
}

// ---------- setup ----------

const newDraft = () => ({ id: `t${Date.now().toString(36)}${draftSeq++}`, name: '', player1: '', player2: '' });

function openSetup() {
  app.drafts = [newDraft(), newDraft()];
  app.screen = 'setup';
  enterApp();
  render();
  // Warm the word list while names are typed.
  loadWords(resolveWordLang(app.settings.wordLanguage)).catch(() => {});
}

function setupView() {
  const canRemove = app.drafts.length > E.MIN_TEAMS;
  const cards = app.drafts.map((d, i) => {
    const color = TEAM_COLORS[i % 8];
    const field = (key, placeholder, label, extra = {}) =>
      h('input', {
        class: 'field',
        type: 'text',
        value: d[key],
        placeholder,
        'aria-label': label,
        maxlength: 30,
        autocomplete: 'off',
        autocapitalize: 'words',
        spellcheck: 'false',
        enterkeyhint: 'next',
        oninput: (e) => {
          d[key] = e.target.value;
        },
        ...extra,
      });
    return h(
      'li',
      { class: `team-card${d.id === app.addedDraftId ? ' is-new' : ''}`, style: `--team:${color}` },
      h(
        'div',
        { class: 'team-card-row' },
        h('span', { class: 'team-dot', 'aria-hidden': 'true' }, String(i + 1)),
        field('name', t('default_team_name', i + 1), t('team_name_label', i + 1), { 'data-team-name': '' }),
        canRemove && iconButton('delete', t('cd_remove_team', i + 1), () => removeTeam(d.id), 'muted'),
      ),
      h(
        'div',
        { class: 'team-card-row' },
        field('player1', t('player_1'), t('player_label', t('player_1'), i + 1)),
        field('player2', t('player_2'), t('player_label', t('player_2'), i + 1)),
      ),
    );
  });
  const startBtn = glowButton(t('start_game'), () => startGame(startBtn));
  const view = h(
    'div',
    { class: 'screen setup glow-top' },
    h(
      'header',
      { class: 'topbar' },
      iconButton('back', t('cd_back'), goHome),
      h('h2', { class: 'title', tabindex: '-1', 'data-focus': '' }, t('teams')),
      iconButton('settings', t('cd_settings'), openSettings),
    ),
    h('ol', { class: 'scroll team-list' }, cards),
    h('div', { class: 'bottom-actions' }, glowButton(t('add_team'), addTeam, { variant: 'ghost' }), startBtn),
  );
  // Enter moves through the fields like the app's IME "next" action.
  view.addEventListener('keydown', (e) => {
    if (e.key !== 'Enter' || !e.target.matches('input.field')) return;
    e.preventDefault();
    const fields = [...view.querySelectorAll('input.field')];
    const next = fields[fields.indexOf(e.target) + 1];
    if (next) next.focus();
    else e.target.blur();
  });
  return view;
}

function addTeam() {
  const draft = newDraft();
  app.drafts.push(draft);
  app.addedDraftId = draft.id;
  render();
  app.addedDraftId = null;
  const names = root.querySelectorAll('[data-team-name]');
  const last = names[names.length - 1];
  last?.closest('li')?.scrollIntoView({ block: 'nearest', behavior: P.prefersReducedMotion() ? 'auto' : 'smooth' });
  last?.focus({ preventScroll: true });
}

function removeTeam(id) {
  if (app.drafts.length <= E.MIN_TEAMS) return;
  app.drafts = app.drafts.filter((d) => d.id !== id);
  render();
}

async function startGame(btn) {
  btn.disabled = true;
  btn.querySelector('.btn-label').textContent = t('loading');
  const s = app.settings;
  const customAlone = s.customWordsOnly && s.customWords.length >= E.MIN_CUSTOM_WORDS_ONLY;
  let builtIn = [];
  try {
    builtIn = await loadWords(resolveWordLang(s.wordLanguage));
  } catch {
    // Own words alone still make a game offline; anything else needs the list.
    if (!customAlone) {
      btn.disabled = false;
      btn.querySelector('.btn-label').textContent = t('start_game');
      toast(t('words_error'));
      return;
    }
  }
  const words = E.buildWordPool(builtIn, s.customWords, s.customWordsOnly);
  const defaults = { teamName: (n) => t('default_team_name', n), player1: t('player_1'), player2: t('player_2') };
  app.game = E.startGame(app.drafts, { ...s, wordLanguage: resolveWordLang(s.wordLanguage) }, words, defaults);
  store.saveGame(app.game);
  app.screen = 'game';
  P.holdWakeLock();
  render();
}

// ---------- settings sheet ----------

function openSettings() {
  const s = app.settings;
  const update = (patch) => {
    Object.assign(app.settings, patch);
    store.saveSettings(app.settings);
  };
  const languages = app.languages;
  const langPicker =
    languages.length > 1 &&
    h(
      'fieldset',
      { class: 'chips' },
      h('legend', null, t('word_language')),
      h(
        'div',
        { class: 'chip-row' },
        languages.map((l) =>
          h(
            'label',
            { class: 'chip-option', lang: l.code },
            h('input', {
              type: 'radio',
              name: 'word-language',
              value: l.code,
              checked: resolveWordLang(s.wordLanguage) === l.code,
              onchange: () => {
                update({ wordLanguage: l.code });
                loadWords(l.code).catch(() => {});
              },
            }),
            h('span', null, l.name),
          ),
        ),
      ),
    );
  const dlg = h(
    'dialog',
    { class: 'sheet', 'aria-labelledby': 'settings-title' },
    h(
      'form',
      { method: 'dialog', class: 'sheet-body' },
      h('h2', { id: 'settings-title', class: 'sheet-title' }, t('settings')),
      langPicker,
      stepper(t('points_to_win'), s.pointsToWin, E.POINTS_RANGE, String, t('cd_decrease_points'), t('cd_increase_points'), (v) =>
        update({ pointsToWin: v }),
      ),
      stepper(
        t('round_duration'),
        s.roundSeconds,
        E.SECONDS_RANGE,
        (v) => t('seconds_format', v),
        t('cd_decrease_seconds'),
        t('cd_increase_seconds'),
        (v) => update({ roundSeconds: v }),
      ),
      switchRow(t('skip_penalty'), s.skipPenalty, (v) => update({ skipPenalty: v })),
      switchRow(t('sound'), s.soundOn, (v) => update({ soundOn: v })),
      customWordsRow(),
      h('button', { type: 'submit', class: 'btn btn-primary' }, h('span', { class: 'btn-label' }, t('save'))),
    ),
  );
  showDialog(dlg);
}

/** "Vlastite riječi · 12 ›" — opens the editor (SettingsSheet.kt CustomWordsRow). */
function customWordsRow() {
  const count = h('span', { class: 'row-count' }, app.settings.customWords.length ? String(app.settings.customWords.length) : '');
  const row = h(
    'button',
    { type: 'button', class: 'nav-row', onclick: () => openCustomWords(count) },
    h('span', { class: 'row-label' }, t('custom_words')),
    count,
    h('span', { class: 'chevron', 'aria-hidden': 'true' }, '›'),
  );
  return row;
}

/** Full-screen editor, one word per line (CustomWordsDialog.kt). Saving writes the parsed list. */
function openCustomWords(countEl) {
  const s = app.settings;
  const area = h('textarea', {
    class: 'field words-area',
    'aria-label': t('custom_words'),
    'aria-describedby': 'custom-hint',
    placeholder: t('custom_words_placeholder'),
    autocapitalize: 'none',
    spellcheck: 'false',
  });
  area.value = s.customWords.join('\n');
  const counter = h('p', { class: 'muted small', 'aria-live': 'polite' });
  const only = h('input', { type: 'checkbox', role: 'switch', class: 'switch', checked: s.customWordsOnly });
  const onlyLabel = h('span', { class: 'row-label' });
  const sync = () => {
    const parsed = E.parseCustomWords(area.value);
    const canAlone = parsed.length >= E.MIN_CUSTOM_WORDS_ONLY;
    counter.textContent = tp('custom_words_count', parsed.length);
    onlyLabel.textContent = canAlone ? t('custom_words_only') : t('custom_words_only_needs', E.MIN_CUSTOM_WORDS_ONLY);
    only.disabled = !canAlone;
    if (!canAlone) only.checked = false;
    return parsed;
  };
  area.addEventListener('input', sync);
  sync();
  const dlg = h(
    'dialog',
    { class: 'fullscreen', 'aria-labelledby': 'custom-title' },
    h(
      'form',
      {
        method: 'dialog',
        class: 'fullscreen-body',
        onsubmit: () => {
          const parsed = sync();
          s.customWords = parsed;
          s.customWordsOnly = only.checked && parsed.length >= E.MIN_CUSTOM_WORDS_ONLY;
          store.saveSettings(s);
          countEl.textContent = parsed.length ? String(parsed.length) : '';
        },
      },
      h(
        'header',
        { class: 'topbar' },
        h('button', { type: 'button', class: 'icon-btn', 'aria-label': t('cd_back'), title: t('cd_back'), onclick: () => dlg.close() }, icon('back')),
        h('h2', { id: 'custom-title', class: 'title title-start' }, t('custom_words')),
      ),
      h('p', { id: 'custom-hint', class: 'muted' }, t('custom_words_hint')),
      area,
      counter,
      h('label', { class: 'switch-row' }, onlyLabel, only),
      h('button', { type: 'submit', class: 'btn btn-primary' }, h('span', { class: 'btn-label' }, t('save'))),
    ),
  );
  document.body.append(dlg);
  dlg.addEventListener('close', () => dlg.remove());
  dlg.showModal();
  area.focus();
}

function stepper(label, initial, range, fmt, decLabel, incLabel, onChange) {
  let value = initial;
  const out = h('output', { class: 'stepper-value', 'aria-live': 'polite' }, fmt(value));
  const dec = iconButton('remove', decLabel, () => set(value - range.step), 'tonal');
  const inc = iconButton('add', incLabel, () => set(value + range.step), 'tonal');
  function sync() {
    // aria-disabled rather than disabled, so focus stays on the button at either end of the range.
    dec.setAttribute('aria-disabled', String(value <= range.min));
    inc.setAttribute('aria-disabled', String(value >= range.max));
  }
  function set(next) {
    const clamped = Math.min(range.max, Math.max(range.min, next));
    if (clamped === value) return;
    const dir = clamped > value ? 'up' : 'down';
    value = clamped;
    out.textContent = fmt(value);
    out.dataset.dir = dir;
    out.classList.remove('roll');
    void out.offsetWidth;
    out.classList.add('roll');
    sync();
    onChange(value);
  }
  sync();
  return h('div', { class: 'stepper', role: 'group', 'aria-label': label }, h('span', { class: 'row-label' }, label), dec, out, inc);
}

function switchRow(label, checked, onChange) {
  return h(
    'label',
    { class: 'switch-row' },
    h('span', { class: 'row-label' }, label),
    h('input', { type: 'checkbox', role: 'switch', class: 'switch', checked, onchange: (e) => onChange(e.target.checked) }),
  );
}

// ---------- turn intro ----------

function turnView() {
  const g = app.game;
  const team = E.currentTeam(g);
  const color = TEAM_COLORS[team.colorIndex % 8];
  return h(
    'div',
    { class: 'screen turn', style: `--team:${color}` },
    h(
      'div',
      { class: 'scroll' },
      h(
        'div',
        { class: 'topbar' },
        h('span', { class: 'pill' }, t('round_n', E.roundNumber(g))),
        iconButton('close', t('cd_abandon'), confirmAbandon, 'muted'),
      ),
      h(
        'div',
        { class: 'turn-hero' },
        h('span', { class: 'pop' }, avatar(team, 88)),
        h('h2', { class: 'team-name pop', tabindex: '-1', 'data-focus': '' }, team.name),
        h('p', { class: 'role-row slide-in' }, h('span', { class: 'role-label' }, t('explains')), ' ', h('strong', null, E.explainer(team))),
        h('p', { class: 'role-row slide-in delay-1' }, h('span', { class: 'role-label' }, t('guesses')), ' ', h('strong', null, E.guesser(team))),
      ),
      scoreBoard(g.teams, team.id, g.settings.pointsToWin),
    ),
    h('div', { class: 'bottom-actions' }, glowButton(t('go'), beginTurn, { cls: 'go-btn' })),
  );
}

function beginTurn() {
  const g = app.game;
  if (!g || g.phase !== Phase.TURN_INTRO || preTimer) return;
  if (g.settings.soundOn) P.unlockAudio();
  P.holdWakeLock();
  const screen = root.querySelector('.screen');
  screen.querySelectorAll('button').forEach((b) => (b.disabled = true));
  const digit = h('span', { class: 'pre-digit' });
  const scrim = h('div', { class: 'scrim', role: 'status', 'aria-live': 'assertive' }, digit);
  screen.append(scrim);
  let n = 3;
  const show = () => {
    digit.textContent = String(n);
    digit.classList.remove('bump');
    void digit.offsetWidth;
    digit.classList.add('bump');
  };
  show();
  preTimer = setInterval(() => {
    n -= 1;
    if (n >= 1) {
      show();
      return;
    }
    clearInterval(preTimer);
    preTimer = null;
    if (app.game !== g || g.phase !== Phase.TURN_INTRO) return;
    app.game = E.startTurn(g);
    store.saveGame(app.game);
    render();
    startClock();
  }, PRE_STEP_MS);
}

// ---------- play ----------

const RING_R = 54;
const RING_C = 2 * Math.PI * RING_R;

function playView() {
  const g = app.game;
  const team = E.currentTeam(g);
  const color = TEAM_COLORS[team.colorIndex % 8];
  const progress = svg('circle', { class: 'ring-progress', cx: 60, cy: 60, r: RING_R, 'stroke-dasharray': RING_C, 'stroke-dashoffset': 0 });
  const ringSvg = svg('svg', { viewBox: '0 0 120 120', 'aria-hidden': 'true' });
  ringSvg.append(svg('circle', { class: 'ring-track', cx: 60, cy: 60, r: RING_R }), progress);
  const number = h('span', { class: 'ring-number' }, String(g.settings.roundSeconds));
  const ring = h('div', { class: 'ring', role: 'timer', 'aria-label': tp('seconds_left', g.settings.roundSeconds), style: `--tick:${950 / TIME_SCALE}ms` }, ringSvg, number);
  const scoreNum = h('span', { class: 'chip-value' }, String(E.roundScore(g)));
  const scoreChip = h('span', { class: 'score-chip', role: 'status', 'aria-label': t('round_score_label', E.roundScore(g)) }, icon('check', 18), scoreNum);
  const stack = h('div', { class: 'card-stack', 'aria-live': 'polite' });
  const area = h('div', { class: 'card-area' }, stack);
  const hint = g.roundWords.length === 0 && E.roundNumber(g) === 1 ? h('p', { class: 'swipe-hint' }, t('swipe_hint')) : null;
  const skipBtn = glowButton(t('skip'), () => mark(false, -FULL_TINT), { variant: 'skip' });
  const correctBtn = glowButton(t('correct'), () => mark(true, FULL_TINT), { variant: 'correct' });
  const view = h(
    'div',
    { class: 'screen play', style: `--team:${color}` },
    h('h2', { class: 'sr-only', tabindex: '-1', 'data-focus': '' }, `${team.name} – ${t('round_n', E.roundNumber(g))}`),
    h('div', { class: 'play-header' }, h('span', { class: 'team-badge' }, avatar(team, 28), h('span', null, team.name)), scoreChip),
    ring,
    area,
    hint,
    h('div', { class: 'play-actions' }, skipBtn, correctBtn),
  );
  play = { ring, progress, number, scoreNum, scoreChip, stack, area, hint, card: null };
  play.card = wordCard(g.currentWord);
  stack.append(play.card);
  fitWord(play.card);
  attachSwipe(area);
  return view;
}

function wordCard(word) {
  return h(
    'div',
    { class: 'word-card', 'aria-label': t('word_label', word) },
    h('span', { class: 'word-tint', 'aria-hidden': 'true' }),
    h('span', { class: 'word-text', lang: app.game?.settings.wordLanguage || 'hr' }, word),
  );
}

/** Shrinks the word from 64 px in 4 px steps until it fits on two lines without breaking inside
 *  a word (WordCard.kt), never below 28 px. */
function fitWord(card) {
  const text = card.querySelector('.word-text');
  requestAnimationFrame(() => {
    if (!text.isConnected) return;
    let size = 64;
    text.style.overflowWrap = 'normal';
    for (;;) {
      text.style.fontSize = `${size}px`;
      const lines = Math.round(text.getBoundingClientRect().height / (size * 1.1));
      const overflow = text.scrollWidth > text.clientWidth + 1;
      if ((!overflow && lines <= 2) || size <= 28) break;
      size -= 4;
    }
    if (text.scrollWidth > text.clientWidth + 1) text.style.overflowWrap = 'anywhere';
  });
}

function setCardOffset(card, dx, animate) {
  card.style.transition = animate ? '' : 'none';
  card.style.transform = dx ? `translateX(${dx}px) rotate(${dx / 40}deg)` : '';
  card.style.setProperty('--tint', dx < 0 ? 'var(--skip)' : 'var(--correct)');
  card.style.setProperty('--t', String(Math.min(1, Math.abs(dx) / FULL_TINT)));
}

function attachSwipe(area) {
  let startX = null;
  let dx = 0;
  let pointer = null;
  area.addEventListener('pointerdown', (e) => {
    if (!play?.card || e.button > 0) return;
    pointer = e.pointerId;
    startX = e.clientX;
    dx = 0;
    area.setPointerCapture(pointer);
  });
  area.addEventListener('pointermove', (e) => {
    if (e.pointerId !== pointer || startX == null || !play?.card) return;
    dx = Math.max(-600, Math.min(600, e.clientX - startX));
    setCardOffset(play.card, dx, false);
  });
  const end = (e, cancelled) => {
    if (e.pointerId !== pointer || startX == null) return;
    startX = null;
    pointer = null;
    if (!play?.card) return;
    if (!cancelled && Math.abs(dx) > SWIPE_THRESHOLD) {
      mark(dx > 0, Math.sign(dx) * Math.max(Math.abs(dx), FULL_TINT));
    } else {
      setCardOffset(play.card, 0, true);
    }
    dx = 0;
  };
  area.addEventListener('pointerup', (e) => end(e, false));
  area.addEventListener('pointercancel', (e) => end(e, true));
}

function mark(correct, fromOffset) {
  const g = app.game;
  if (!g || g.phase !== Phase.PLAYING || !play) return;
  app.game = E.markWord(g, correct);
  store.saveGame(app.game);
  P.vibrate(30);
  const old = play.card;
  const reduced = P.prefersReducedMotion();
  if (old) {
    if (reduced) old.remove();
    else {
      setCardOffset(old, fromOffset, false);
      old.classList.add('leaving');
      const w = old.offsetWidth;
      const hgt = old.offsetHeight;
      const x = correct ? fromOffset + w : fromOffset - w;
      const y = correct ? -hgt / 2 : hgt / 2;
      const anim = old.animate(
        [
          { transform: `translateX(${fromOffset}px) rotate(${fromOffset / 40}deg)`, opacity: 1 },
          { transform: `translate(${x}px, ${y}px) rotate(${x / 40}deg)`, opacity: 0 },
        ],
        { duration: 300, easing: 'cubic-bezier(.2,0,0,1)', fill: 'forwards' },
      );
      anim.onfinish = () => old.remove();
    }
  }
  play.card = wordCard(app.game.currentWord);
  if (!reduced) play.card.classList.add('entering');
  play.stack.append(play.card);
  fitWord(play.card);
  const score = E.roundScore(app.game);
  play.scoreNum.textContent = String(score);
  play.scoreChip.setAttribute('aria-label', t('round_score_label', score));
  play.scoreNum.classList.remove('roll');
  void play.scoreNum.offsetWidth;
  play.scoreNum.classList.add('roll');
  play.hint?.remove();
  play.hint = null;
}

function setSeconds(s, total) {
  if (!play) return;
  play.number.textContent = String(s);
  play.ring.setAttribute('aria-label', tp('seconds_left', s));
  play.progress.setAttribute('stroke-dashoffset', String(RING_C * (1 - Math.max(0, Math.min(1, s / total)))));
  play.ring.classList.toggle('urgent', s <= URGENT_SECONDS);
}

function startClock() {
  stopClock();
  const g = app.game;
  const total = g.settings.roundSeconds;
  const unit = 1000 / TIME_SCALE;
  const t0 = performance.now();
  let last = total;
  setSeconds(total, total);
  const log = TIME_SCALE > 1 ? (window.__aliasClock = []) : null; // debug runs only
  log?.push(['start', Math.round(t0), total]);
  // Wall-clock based, so a throttled background tab cannot stretch the round.
  clockTimer = setInterval(() => {
    const s = Math.max(0, total - Math.floor((performance.now() - t0) / unit));
    if (s === last) return;
    log?.push([Math.round(performance.now()), s]);
    last = s;
    setSeconds(s, total);
    const soundOn = app.game?.settings.soundOn;
    if (s >= 1 && s <= URGENT_SECONDS) {
      if (soundOn) P.playTick();
      P.vibrate(15);
    }
    if (s === 0) {
      stopClock();
      if (soundOn) P.playTimeUp();
      P.vibrate([120, 80, 120]);
      if (app.game?.phase === Phase.PLAYING) {
        closeDialogs();
        app.game = E.timeUp(app.game);
        store.saveGame(app.game);
        render();
      }
    }
  }, 50);
}

function stopClock() {
  if (clockTimer) clearInterval(clockTimer);
  clockTimer = null;
}

function stopTimers() {
  stopClock();
  if (preTimer) clearInterval(preTimer);
  preTimer = null;
}

document.addEventListener('keydown', (e) => {
  if (currentScreen() !== 'play' || document.querySelector('dialog[open]') || e.altKey || e.ctrlKey || e.metaKey) return;
  if (e.key === 'ArrowRight') {
    e.preventDefault();
    mark(true, FULL_TINT);
  } else if (e.key === 'ArrowLeft') {
    e.preventDefault();
    mark(false, -FULL_TINT);
  }
});

// ---------- review ----------

function reviewView() {
  const g = app.game;
  const team = E.currentTeam(g);
  const scoreEl = h('span', { class: 'review-score-value' }, '0');
  const rows = g.roundWords.map((w, i) => {
    const toggle = h('button', {
      type: 'button',
      class: `toggle ${w.correct ? 'is-correct' : 'is-skip'}`,
      role: 'switch',
      'aria-checked': String(w.correct),
      'aria-label': w.word,
      onclick: () => toggleWord(i, toggle, scoreEl),
    }, w.correct ? t('correct') : t('skip'));
    return h('li', { class: 'review-row', style: `--i:${Math.min(i, 11)}` }, h('span', { class: 'review-word' }, w.word), toggle);
  });
  const view = h(
    'div',
    { class: 'screen review' },
    h('h2', { class: 'title', tabindex: '-1', 'data-focus': '' }, t('round_over')),
    h('div', { class: 'review-score', 'aria-live': 'polite' }, scoreEl),
    h('div', { class: 'review-team' }, avatar(team, 28), h('span', null, team.name)),
    h('p', { class: 'muted small' }, t('round_n', E.roundNumber(g))),
    rows.length ? h('ul', { class: 'scroll review-list' }, rows) : h('p', { class: 'review-empty' }, t('review_empty')),
    h('div', { class: 'bottom-actions' }, glowButton(t('continue_'), continueAfterReview)),
  );
  countUp(scoreEl, E.roundScore(g));
  return view;
}

function countUp(el, target) {
  if (P.prefersReducedMotion() || target === 0) {
    el.textContent = String(target);
    return;
  }
  const start = performance.now();
  const ease = (x) => 1 - Math.pow(1 - x, 4);
  el.dataset.counting = '1';
  const step = (now) => {
    if (el.dataset.counting !== '1') return;
    const p = Math.min(1, (now - start) / 800);
    el.textContent = String(Math.round(target * ease(p)));
    if (p < 1) requestAnimationFrame(step);
    else delete el.dataset.counting;
  };
  requestAnimationFrame(step);
}

function toggleWord(index, toggle, scoreEl) {
  const g = app.game;
  if (!g || g.phase !== Phase.REVIEW) return;
  const before = E.roundScore(g);
  app.game = E.toggleReviewWord(g, index);
  store.saveGame(app.game);
  const w = app.game.roundWords[index];
  toggle.className = `toggle ${w.correct ? 'is-correct' : 'is-skip'}`;
  toggle.setAttribute('aria-checked', String(w.correct));
  toggle.textContent = w.correct ? t('correct') : t('skip');
  const after = E.roundScore(app.game);
  delete scoreEl.dataset.counting;
  scoreEl.textContent = String(after);
  scoreEl.dataset.dir = after > before ? 'up' : 'down';
  scoreEl.classList.remove('roll');
  void scoreEl.offsetWidth;
  scoreEl.classList.add('roll');
}

function continueAfterReview() {
  const g = app.game;
  if (!g || g.phase !== Phase.REVIEW) return;
  app.game = E.applyReview(g);
  if (app.game.phase === Phase.GAME_OVER) {
    store.clearGame();
    P.releaseWakeLock();
  } else {
    store.saveGame(app.game);
  }
  render();
}

// ---------- game over ----------

function overView() {
  const g = app.game;
  const win = E.winner(g);
  const ranked = [...g.teams].sort((a, b) => b.score - a.score);
  const max = Math.max(...ranked.map((x) => x.score));
  const columns = ranked.slice(0, 4);
  const rest = ranked.slice(4);
  return h(
    'div',
    { class: 'screen over' },
    h(
      'div',
      { class: 'over-content' },
      h('h2', { class: 'title', tabindex: '-1', 'data-focus': '' }, t('game_over')),
      win &&
        h(
          'div',
          { class: 'winner', style: `--team:${TEAM_COLORS[win.colorIndex % 8]}` },
          h('p', { class: 'muted' }, t('winner')),
          h('div', { class: 'pop winner-pop' }, h('span', { class: 'winner-glow' }, avatar(win, 96)), h('p', { class: 'winner-name' }, win.name)),
        ),
      h(
        'ol',
        { class: 'podium' },
        columns.map((team, i) => {
          const frac = max > 0 ? team.score / max : 0;
          return h(
            'li',
            { class: 'podium-col', style: `--team:${TEAM_COLORS[team.colorIndex % 8]};--h:${Math.max(6, Math.round(160 * frac))}px;--i:${i}` },
            h('span', { class: 'podium-stage' }, avatar(team, 40), h('span', { class: 'podium-bar', 'aria-hidden': 'true' })),
            h('span', { class: 'podium-score' }, String(team.score)),
            h('span', { class: 'podium-name' }, team.name),
          );
        }),
      ),
      rest.length > 0 &&
        h(
          'ol',
          { class: 'rank-list', start: '5' },
          rest.map((team, i) =>
            h('li', { class: 'rank-row', style: `--i:${i + 4}` }, h('span', { class: 'rank-no' }, `${i + 5}.`), avatar(team, 28), h('span', { class: 'rank-name' }, team.name), h('span', { class: 'rank-score' }, String(team.score))),
          ),
        ),
    ),
    h(
      'div',
      { class: 'over-actions' },
      h('button', { type: 'button', class: 'text-btn', onclick: () => shareResult(g) }, icon('share', 20), t('share_result')),
      storeCta('gameover'),
      glowButton(t('rematch'), rematch),
      glowButton(t('home'), goHome, { variant: 'ghost' }),
    ),
  );
}

function siteUrl() {
  return new URL('./', location.href).href;
}

async function shareResult(g) {
  const win = E.winner(g);
  const headline = win ? t('result_winner', win.name) : t('result_no_winner');
  const lines = [...g.teams].sort((a, b) => b.score - a.score).map((x) => `${x.emoji} ${x.name} – ${x.score}`).join('\n');
  const text = `${headline}\n\n${lines}\n\n${t('result_footer', siteUrl())}`;
  if (navigator.share) {
    try {
      await navigator.share({ text });
      return;
    } catch (e) {
      if (e?.name === 'AbortError') return;
    }
  }
  try {
    await navigator.clipboard.writeText(text);
    toast(t('copied'));
  } catch {
    const area = h('textarea', { class: 'sr-only', readonly: '' });
    area.value = text;
    document.body.append(area);
    area.select();
    let ok = false;
    try {
      ok = document.execCommand('copy');
    } catch {
      ok = false;
    }
    area.remove();
    toast(ok ? t('copied') : t('share_failed'));
  }
}

function rematch() {
  const g = app.game;
  if (!g || g.phase !== Phase.GAME_OVER) return;
  app.game = E.rematch(g);
  store.saveGame(app.game);
  P.holdWakeLock();
  render();
}

// ---------- abandon ----------

function confirmAbandon() {
  if (preTimer || document.querySelector('dialog.confirm')) return;
  const cancel = h('button', { type: 'button', class: 'text-btn', autofocus: true, onclick: () => dlg.close() }, t('abandon_cancel'));
  const dlg = h(
    'dialog',
    { class: 'confirm', 'aria-labelledby': 'abandon-title', 'aria-describedby': 'abandon-msg' },
    h('h2', { id: 'abandon-title' }, t('abandon_title')),
    h('p', { id: 'abandon-msg' }, t('abandon_message')),
    h(
      'div',
      { class: 'dialog-actions' },
      cancel,
      h('button', { type: 'button', class: 'text-btn danger', onclick: () => { dlg.close(); abandon(); } }, t('abandon_confirm')),
    ),
  );
  showDialog(dlg);
}

function abandon() {
  stopTimers();
  store.clearGame();
  goHome();
}

boot();
