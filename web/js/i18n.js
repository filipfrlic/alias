// UI copy. Croatian and English mirror app/src/main/res/values{-hr,}/strings.xml; the web-only
// strings (store button, clipboard, iPhone hint …) follow the same voice.

const STRINGS = {
  hr: {
    tagline: 'Igra riječima',
    new_game: 'Nova igra',
    resume_game: 'Nastavi igru',
    teams: 'Timovi',
    add_team: 'Dodaj tim',
    start_game: 'Pokreni igru',
    settings: 'Postavke',
    points_to_win: 'Bodovi za pobjedu',
    round_duration: 'Trajanje runde',
    skip_penalty: 'Kazna za preskakanje',
    sound: 'Zvučni signali',
    word_language: 'Jezik riječi',
    custom_words: 'Vlastite riječi',
    custom_words_hint: 'Upišite svoje riječi ili pojmove, jedan po retku: imena, fore iz društva, gradivo za sat. Miješaju se s ugrađenim riječima.',
    custom_words_placeholder: 'teta Marija\nljetovanje na Visu\nfotosinteza',
    custom_words_only: 'Igraj samo s vlastitim riječima',
    custom_words_only_needs: 'Samo vlastite riječi (barem %1)',
    custom_words_count: { one: '%1 riječ', few: '%1 riječi', other: '%1 riječi' },
    save: 'Spremi',
    explains: 'Objašnjava',
    guesses: 'Pogađa',
    go: 'Kreni',
    skip: 'Preskoči',
    correct: 'Točno',
    round_over: 'Runda gotova',
    continue_: 'Nastavi',
    review_empty: 'Nijedna riječ nije odigrana.',
    game_over: 'Igra je gotova!',
    winner: 'Pobjednik',
    rematch: 'Nova igra (isti timovi)',
    home: 'Početni ekran',
    player_1: 'Igrač 1',
    player_2: 'Igrač 2',
    abandon_title: 'Odustati od igre?',
    abandon_message: 'Napredak trenutne igre bit će izgubljen.',
    abandon_confirm: 'Da, odustani',
    abandon_cancel: 'Ne',
    round_n: 'Runda %1',
    seconds_format: '%1 s',
    seconds_left: { one: '%1 sekunda', few: '%1 sekunde', other: '%1 sekundi' },
    default_team_name: 'Tim %1',
    cd_back: 'Natrag',
    cd_settings: 'Postavke',
    cd_remove_team: 'Ukloni tim %1',
    cd_abandon: 'Odustani',
    cd_decrease_points: 'Smanji bodove za pobjedu',
    cd_increase_points: 'Povećaj bodove za pobjedu',
    cd_decrease_seconds: 'Skrati trajanje runde',
    cd_increase_seconds: 'Produlji trajanje runde',
    share_result: 'Podijeli rezultat',
    result_winner: '🏆 Pobjednik partije Aliasa: %1!',
    result_no_winner: '🎉 Odigrali smo partiju Aliasa!',
    result_footer: 'Igrajte i vi, besplatno i bez oglasa: %1',
    // Web only
    get_app: 'Preuzmi Android aplikaciju',
    get_app_sub: 'Besplatno · bez oglasa · radi bez interneta',
    rules: 'Pravila igre',
    ui_language: 'Jezik sučelja',
    copied: 'Rezultat je kopiran – zalijepi ga u chat.',
    share_failed: 'Dijeljenje nije uspjelo.',
    ios_hint: 'Na iPhoneu: Dijeli → Dodaj na početni zaslon i Alias se otvara preko cijelog zaslona.',
    words_error: 'Riječi se nisu učitale. Provjeri vezu i pokušaj ponovno.',
    loading: 'Učitavanje…',
    team_name_label: 'Ime tima %1',
    player_label: '%1, tim %2',
    round_score_label: 'Točno u ovoj rundi: %1',
    word_label: 'Riječ: %1',
    swipe_hint: 'Povuci udesno za točno, ulijevo za preskoči.',
    review_toggle_label: '%1: %2. Dodirni za promjenu.',
    title: 'Alias online – igra riječima | Igraj besplatno u pregledniku',
  },
  en: {
    tagline: 'Word party game',
    new_game: 'New game',
    resume_game: 'Resume game',
    teams: 'Teams',
    add_team: 'Add team',
    start_game: 'Start game',
    settings: 'Settings',
    points_to_win: 'Points to win',
    round_duration: 'Round length',
    skip_penalty: 'Penalty for skipping',
    sound: 'Sound signals',
    word_language: 'Word language',
    custom_words: 'Your own words',
    custom_words_hint: 'Type your own words or phrases, one per line: names, inside jokes, today’s vocabulary. They are mixed in with the built-in words.',
    custom_words_placeholder: 'Aunt Mary\nsummer at the lake\nphotosynthesis',
    custom_words_only: 'Play with your own words only',
    custom_words_only_needs: 'Your own words only (at least %1)',
    custom_words_count: { one: '%1 word', other: '%1 words' },
    save: 'Save',
    explains: 'Explains',
    guesses: 'Guesses',
    go: 'Go',
    skip: 'Skip',
    correct: 'Correct',
    round_over: 'Round over',
    continue_: 'Continue',
    review_empty: 'No words were played.',
    game_over: 'Game over!',
    winner: 'Winner',
    rematch: 'Rematch (same teams)',
    home: 'Home',
    player_1: 'Player 1',
    player_2: 'Player 2',
    abandon_title: 'Quit the game?',
    abandon_message: 'This game’s progress will be lost.',
    abandon_confirm: 'Yes, quit',
    abandon_cancel: 'No',
    round_n: 'Round %1',
    seconds_format: '%1 s',
    seconds_left: { one: '%1 second', other: '%1 seconds' },
    default_team_name: 'Team %1',
    cd_back: 'Back',
    cd_settings: 'Settings',
    cd_remove_team: 'Remove team %1',
    cd_abandon: 'Quit',
    cd_decrease_points: 'Fewer points to win',
    cd_increase_points: 'More points to win',
    cd_decrease_seconds: 'Shorter rounds',
    cd_increase_seconds: 'Longer rounds',
    share_result: 'Share result',
    result_winner: '🏆 Alias winner: %1!',
    result_no_winner: '🎉 We just played a game of Alias!',
    result_footer: 'Play it too, free and without ads: %1',
    get_app: 'Get the Android app',
    get_app_sub: 'Free · no ads · works offline',
    rules: 'How to play',
    ui_language: 'Language',
    copied: 'Result copied – paste it into your chat.',
    share_failed: 'Couldn’t share.',
    ios_hint: 'On iPhone: Share → Add to Home Screen, and Alias opens full-screen.',
    words_error: 'Couldn’t load the words. Check your connection and try again.',
    loading: 'Loading…',
    team_name_label: 'Team %1 name',
    player_label: '%1, team %2',
    round_score_label: 'Correct this round: %1',
    word_label: 'Word: %1',
    swipe_hint: 'Swipe right for correct, left to skip.',
    review_toggle_label: '%1: %2. Tap to change.',
    title: 'Alias online – party word game | Play free in your browser',
  },
};

export const UI_LANGS = ['hr', 'en'];

/** Autonyms, shown as-is in every UI language (WordLanguage.kt). Order = the app's picker order. */
export const WORD_LANGUAGES = [
  { code: 'hr', name: 'Hrvatski' },
  { code: 'sr', name: 'Srpski' },
  { code: 'sl', name: 'Slovenščina' },
  { code: 'en', name: 'English' },
];

let current = 'hr';

export function setUiLang(lang) {
  current = UI_LANGS.includes(lang) ? lang : 'en';
  document.documentElement.lang = current;
}

export const uiLang = () => current;

function primaryLanguages() {
  const list = navigator.languages?.length ? navigator.languages : [navigator.language || 'en'];
  return list.map((l) => String(l).toLowerCase().split(/[-_]/)[0]);
}

/** Regional languages get the Croatian UI for now; everything else English. */
export function guessUiLang() {
  const first = primaryLanguages()[0];
  return ['hr', 'bs', 'sr', 'sl', 'cnr', 'me'].includes(first) ? 'hr' : 'en';
}

/** WordLanguage.guess without the country signal, which browsers do not expose. */
export function guessWordLang() {
  const first = primaryLanguages()[0];
  if (['hr', 'bs', 'cnr'].includes(first)) return 'hr';
  if (first === 'sr') return 'sr';
  if (first === 'sl') return 'sl';
  return 'en';
}

function pluralCategory(n, lang) {
  if (lang === 'hr') {
    const m10 = n % 10;
    const m100 = n % 100;
    if (m10 === 1 && m100 !== 11) return 'one';
    if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return 'few';
    return 'other';
  }
  return n === 1 ? 'one' : 'other';
}

function format(template, args) {
  return template.replace(/%(\d)/g, (_, i) => String(args[Number(i) - 1] ?? ''));
}

export function t(key, ...args) {
  const value = STRINGS[current][key] ?? STRINGS.en[key] ?? key;
  return format(value, args);
}

export function tp(key, n) {
  const forms = STRINGS[current][key];
  return format(forms[pluralCategory(n, current)] ?? forms.other, [n]);
}
