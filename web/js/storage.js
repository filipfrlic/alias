// localStorage wrappers. Every access is guarded: private modes and full quotas must never break
// a game night, they only cost the resume feature.

const KEYS = {
  settings: 'alias.settings.v1',
  game: 'alias.game.v1',
  ui: 'alias.ui.v1',
};

function read(key) {
  try {
    const raw = localStorage.getItem(key);
    return raw == null ? null : JSON.parse(raw);
  } catch {
    return null;
  }
}

function write(key, value) {
  try {
    if (value == null) localStorage.removeItem(key);
    else localStorage.setItem(key, JSON.stringify(value));
  } catch {
    /* quota or disabled storage: play on without persistence */
  }
}

export const loadSettings = () => read(KEYS.settings);
export const saveSettings = (s) => write(KEYS.settings, s);
export const loadGame = () => read(KEYS.game);
export const saveGame = (g) => write(KEYS.game, g);
export const clearGame = () => write(KEYS.game, null);
export const loadUiLang = () => read(KEYS.ui);
export const saveUiLang = (lang) => write(KEYS.ui, lang);
