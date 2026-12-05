# Google Play listing — Alias, English (en-US)

Ready to paste into Play Console → *Grow* → *Store presence* → *Main store listing* → *Manage
translations* → English (United States). Adapted from the Croatian listing in `store/listing.md`,
not translated line by line. Character limits are Play's; counts are in brackets and were measured
with Python's `len()` on the text inside each code block (the en dash counts as one character).

## App title (max 30)

```
Alias – Party Word Game
```
[23] "Party word game" is the phrase English-speaking players actually search for; "Alias" alone
is ambiguous (TV series, email aliases). Same en dash as the Croatian title.

## Short description (max 80)

```
Explain the word, your team guesses, the clock ticks. No ads, no internet.
```
[74] Same shape as the Croatian one: the game loop in one breath, then the differentiator.

## Full description (max 4000)

```
Alias is a party word game for two or more teams. One player explains a word without saying it, and their teammates race to guess it before time runs out. Every correct guess is a point – the first team to reach the target score wins.

It's perfect for parties, family get-togethers, birthdays, road trips and game nights – any time you want a game with no board, no cards and no setup. All you need is one phone passed around the table.

HOW TO PLAY
• Split into teams of two – as many teams as you like.
• When it's your team's turn, one player explains and the other guesses.
• Describe the word any way you want, but don't say it, spell it, translate it or use part of it.
• Tap "Correct" for every word your team gets, or "Skip" if it's too tricky.
• After each round, review the words and fix anything that was marked by mistake.
• The first team to reach the winning score takes the game.

WHAT'S INSIDE
• More than 1,900 English words in 20 categories: animals, food and drink, jobs, sports, movies and fairy tales, holidays, famous places around the world, everyday life – plus plenty of curveballs that will have the whole table laughing.
• Teams with their own names, colors and mascots.
• Adjustable rules: points to win, round length and the penalty for skipping.
• A big, clear timer and a word you can read from across the table.
• Sound cues for the last five seconds and the end of the round (you can turn them off).
• Round review, so you can correct the score before it's added up.
• A scoreboard and a winner at the end – and a rematch with the same teams in one tap.
• Invite friends with a QR code: they scan it with their phone and can start playing right away.
• Share the final results with your group chat.
• Autosave: if something interrupts you, pick up exactly where you left off.

NO ADS, NO INTERNET, NO ACCOUNT
Alias shows no ads, needs no sign-up and sends no data anywhere. It works completely offline, so it's ideal for trips, cabins and campsites. Everything you enter stays on your device.

WHO IS IT FOR?
Friends at a party, families around the holiday table, coworkers at a team-building event and anyone who loves games like charades, Taboo or Pictionary – in a version that fits in your pocket.

Have an idea for a word or a rule? Let us know – the game grows with your suggestions.

Get the gang together, pick your teams and explain the word before the time runs out!
```
[2,410]

Keyword coverage (used naturally in the text, not stuffed): *alias*, *party game*, *word game*,
*party word game*, *guessing game*, *team game*, *family game*, *game night*, *road trip game*,
*offline*, *no ads*, *charades*, *taboo*, *pictionary*. Play indexes the whole description, but the
first two paragraphs are what people read, so they stay plain copy. Taboo and Pictionary are
other companies' trademarks; naming them as comparisons is the same thing the Croatian listing
does ("Tabu", "Pictionary") and is common on Play, but drop them if you'd rather not.

## Release notes for the English launch (max 500) — for `store/release-notes/en-US.txt`

```
Alias now speaks English!

• More than 1,900 English words in 20 categories: animals, food, jobs, movies and fairy tales, holidays, famous places around the world and plenty of everyday curveballs
• Sound cues: the last five seconds tick down and the whole table hears when the round ends (you can turn them off in settings)
• Invite friends: a QR code they scan to get the game and start playing right away
• Share your game's results in the group chat

Have fun!
```
[464]

## Notes

- The counts above say "more than 1,900"; the shipped list has 1,928 words in
  `app/src/main/res/raw/words_en_a.json` … `words_en_c.json`. If the list drops below 1,900 after
  review, change both places to "more than 1,800".
- The release notes repeat the 2.1 features (sound cues, QR invite, sharing) because English
  speakers are seeing them for the first time. If English ships in the same release as other
  changes, add those and trim one of these bullets.
- Screenshots and the feature graphic are Croatian. The English listing can reuse them, but an
  English set (same `store/compose.py` pipeline, English captions) would convert better.
