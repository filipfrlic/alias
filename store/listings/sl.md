# Google Play listing — Alias, slovenščina (sl)

Ready to paste into Play Console → *Grow* → *Store presence* → *Main store listing* → *Manage
translations* → Slovenian. Adapted from the Croatian listing in `store/listing.md`, not translated
line by line. Counts are Python `len()` of the text inside each code block (the en dash counts as
one character). The same texts live as plain files in `store/metadata/sl/` and
`store/release-notes/sl.txt`.

## Naslov aplikacije (max 30)

```
Alias – Družabna besedna igra
```
[29] "Družabna igra" and "besedna igra" are the two phrases Slovenian players search for; the
title carries both. Shorter fallback: "Alias – Igra besed" [18].

## Kratek opis (max 80)

```
Družabna besedna igra: razloži besedo, ekipa ugiba, ura teče. Brez oglasov.
```
[75] Same shape as the Croatian one: category, the loop in one breath, the differentiator.

## Polni opis (max 4000)

```
Alias je družabna besedna igra za dve ali več ekip. En igralec razlaga besedo, ne da bi jo izgovoril, soigralci pa jo poskušajo uganiti, preden se izteče čas. Vsaka uganjena beseda je točka – zmaga ekipa, ki prva zbere dovolj točk.

Odlična je za zabave, družinska srečanja, rojstne dneve, potovanja in vse priložnosti, ko si želite igro brez igralne plošče, kart in priprav. Dovolj je en telefon, ki gre iz rok v roke.

KAKO SE IGRA
• Razdelite se v ekipe po dva igralca – ekip je lahko poljubno veliko.
• Ko je ekipa na vrsti, en igralec razlaga, drugi ugiba.
• Besedo lahko opišete kakor koli, ne smete pa je izreči, prevesti ali uporabiti njenih izpeljank.
• Za vsako uganjeno besedo tapnite »Pravilno«, za pretežko pa »Preskoči«.
• Po vsakem krogu preglejte odigrane besede in popravite točke, če je bilo kaj narobe označeno.
• Zmaga ekipa, ki prva doseže dogovorjeno število točk.

KAJ PONUJA ALIAS
• Več kot 2100 slovenskih besed v 20 kategorijah: živali, hrana in pijača, poklici, prazniki in običaji, filmi in pravljice, Slovenija od Triglava do Pirana, vsakdanjik in še marsikaj, kar bo nasmejalo vso druščino.
• Ekipe z lastnimi imeni, barvami in maskotami.
• Nastavljiva pravila: število točk za zmago, dolžina kroga in kazen za preskok.
• Velik, pregleden časovnik in beseda, ki jo vidite tudi z drugega konca mize.
• Zvočni signali za zadnjih pet sekund in konec kroga (lahko jih izklopite).
• Pregled kroga, da lahko točke popravite, preden se seštejejo.
• Lestvica in zmagovalec na koncu igre, revanša z istimi ekipami pa z enim dotikom.
• Povabite prijatelje s QR-kodo: skenirajo jo s kamero telefona in lahko takoj začnejo igrati.
• Rezultat igre delite v skupinskem klepetu.
• Samodejno shranjevanje: če vas kaj prekine, nadaljujete natanko tam, kjer ste ostali.

BREZ OGLASOV, BREZ INTERNETA, BREZ RAČUNA
Alias ne prikazuje oglasov, ne zahteva prijave in nikamor ne pošilja podatkov. Deluje popolnoma brez internetne povezave, zato je kot nalašč za na pot, na vikend ali v kamp. Vse, kar vnesete, ostane na vaši napravi.

ZA KOGA JE ALIAS
Za prijatelje na zabavi, za družino ob prazničnem omizju, za sodelavce na teambuildingu in za vse, ki imate radi igre, kot so Tabu, pantomima in Pictionary – le v obliki, ki gre v žep.

Imate predlog za besedo ali pravilo? Sporočite nam – igra raste z vašimi idejami.

Zberite druščino, razdelite se v ekipe in razložite besedo, preden se izteče čas!
```
[2409]

Keyword coverage (used naturally): *alias*, *družabna igra*, *besedna igra*, *igra za zabavo*,
*ugibanje besed*, *ekipna igra*, *igra za družino*, *igra za na pot*, *brez interneta*,
*brez oglasov*, *tabu*, *pantomima*, *pictionary*. Taboo and Pictionary are other companies'
trademarks, named as comparisons exactly as in the Croatian and English listings; drop them if
you'd rather not.

## Opombe ob izdaji (max 500) — `store/release-notes/sl.txt`

```
Alias zdaj govori slovensko!

• Več kot 2100 slovenskih besed v 20 kategorijah: živali, hrana, poklici, prazniki in običaji, filmi in pravljice, Slovenija od Triglava do Pirana in še marsikaj
• Celoten vmesnik v slovenščini
• Zvočni signali: zadnjih pet sekund odšteva, konec kroga sliši vsa miza (izklopite jih lahko v nastavitvah)
• Povabite prijatelje s QR-kodo, ki jo skenirajo s telefonom
• Rezultat igre delite v skupinskem klepetu

Dobro zabavo!
```
[452]

## Notes

- The word list ships 2,207 Slovenian words in `app/src/main/res/raw/words_sl_a.json` …
  `words_sl_c.json`. The copy deliberately says "več kot 2100" so a native-speaker review can trim
  up to ~100 entries without touching the listing; if it drops below 2,100, change both places to
  "več kot 2000".
- "Celoten vmesnik v slovenščini" in the release notes relies on `values-sl/strings.xml`
  shipping in the same release.
- The UI button names quoted in the description (»Pravilno«, »Preskoči«) match
  `values-sl/strings.xml`; change both together.
- Screenshots and the feature graphic are Croatian; a Slovenian set from `store/compose.py`
  would convert better.
