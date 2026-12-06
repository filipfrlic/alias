# Google Play listing — Alias, srpski (sr, latinica)

Ready to paste into Play Console → *Grow* → *Store presence* → *Main store listing* → *Manage
translations* → Serbian. Adapted from the Croatian listing in `store/listing.md`, not translated
line by line: Serbian Latin script, ekavian, Serbian vocabulary (reklame, nalog, poeni, žurka,
podešavanja, čuvanje). Counts are Python `len()` of the text inside each code block (the en dash
counts as one character). The same texts live as plain files in `store/metadata/sr/` and
`store/release-notes/sr.txt`.

## Naziv aplikacije (max 30)

```
Alias – Igra rečima
```
[19] "Igra rečima" is the phrase Serbian players search for. Longer alternative that also
carries "društvena igra": "Alias – Društvena igra rečima" [29].

## Kratak opis (max 80)

```
Društvena igra rečima: objasni pojam, tim pogađa, sat otkucava. Bez reklama.
```
[76] Same shape as the Croatian one: category, the loop in one breath, the differentiator.

## Pun opis (max 4000)

```
Alias je društvena igra rečima za dva ili više timova. Jedan igrač objašnjava reč, a njegov tim pokušava da je pogodi pre nego što istekne vreme. Što više pogodaka u rundi, to više poena – a pobeđuje tim koji prvi sakupi dovoljno poena.

Savršena je za žurke, porodična okupljanja, rođendane, putovanja i sve prilike kada vam treba igra bez table, karata i pripreme. Dovoljan je jedan telefon koji ide iz ruke u ruku.

KAKO SE IGRA
• Podelite se u timove od po dva igrača – timova može biti koliko god želite.
• Kada je tim na redu, jedan igrač objašnjava, a drugi pogađa.
• Reč smete da opišete kako god hoćete, ali ne smete da je izgovorite, prevedete niti da koristite reči izvedene iz nje.
• Za svaki pogodak dodirnite „Tačno“, a ako je reč preteška – „Preskoči“.
• Posle svake runde pregledajte odigrane reči i ispravite poene ako je nešto pogrešno označeno.
• Pobeđuje tim koji prvi stigne do zadatog broja poena.

ŠTA NUDI ALIAS
• Više od 2200 srpskih reči u 20 kategorija: životinje, hrana i piće, zanimanja, praznici i običaji, filmovi i bajke, Srbija od Kalemegdana do Zlatibora, svakodnevica i poneko iznenađenje koje će nasmejati celo društvo.
• Timovi sa sopstvenim imenima, bojama i maskotama.
• Podesiva pravila: broj poena za pobedu, trajanje runde i kazna za preskakanje.
• Veliki, pregledan tajmer i reč koja se vidi i sa drugog kraja stola.
• Zvučni signali za poslednjih pet sekundi i kraj runde (mogu da se isključe).
• Pregled runde, da ispravite poene pre nego što se saberu.
• Tabela i pobednik na kraju igre, a revanš sa istim timovima jednim dodirom.
• Pozovite prijatelje QR kodom: skeniraju ga kamerom telefona i mogu odmah da igraju.
• Podelite rezultat partije u grupnom četu.
• Dodajte svoje reči: imena, interne fore iz društva ili gradivo za kontrolni.
• Automatsko čuvanje: ako vas nešto prekine, nastavljate tačno tamo gde ste stali.

BEZ REKLAMA, BEZ INTERNETA, BEZ NALOGA
Alias ne prikazuje reklame, ne traži prijavu i nikome ne šalje vaše podatke. Radi potpuno bez interneta, pa je idealan za put, vikendicu ili kampovanje. Sve što unesete ostaje na vašem uređaju.

ZA KOGA JE ALIAS
Za prijatelje na žurci, za porodicu za prazničnom trpezom, za kolege na timbildingu i za sve koji vole igre poput Tabua, pantomime i Pictionaryja – samo u obliku koji staje u džep.

Imate predlog za reč ili pravilo? Javite nam se – igra raste sa vašim idejama.

Okupite društvo, podelite se u timove i objasnite reč pre nego što istekne vreme!
```
[2464]

Keyword coverage (used naturally): *alias*, *igra rečima*, *društvena igra*, *igra za žurke*,
*pogađanje reči*, *objašnjavanje pojmova*, *timska igra*, *igra za porodicu*, *igra za put*,
*bez interneta*, *bez reklama*, *tabu*, *pantomima*, *pictionary*. Taboo and Pictionary are other
companies' trademarks, named as comparisons exactly as in the Croatian listing; drop them if you'd
rather not.

## Napomene o izdanju (max 500) — `store/release-notes/sr.txt`

```
Alias sada govori srpski!

• Više od 2200 srpskih reči u 20 kategorija: životinje, hrana i piće, zanimanja, praznici i običaji, filmovi i bajke, Srbija od Kalemegdana do Zlatibora i još mnogo toga
• Ceo interfejs na srpskom
• Zvučni signali: poslednjih pet sekundi otkucava, a kraj runde čuje ceo sto (isključuju se u podešavanjima)
• Pozovite prijatelje QR kodom koji skeniraju telefonom
• Podelite rezultat partije u grupnom četu

Dobra zabava!
```
[446]

## Notes

- The word list ships 2,339 Serbian words in `app/src/main/res/raw/words_sr_a.json` …
  `words_sr_c.json`. The copy says "više od 2200" so a native-speaker review can trim up to ~130
  entries without touching the listing; below 2,200, change both places to "više od 2000".
- "Ceo interfejs na srpskom" relies on `values-sr/strings.xml` shipping in the same release, and
  the Serbian word list being wired into the word-language setting.
- The button names quoted in the description („Tačno“, „Preskoči“) match `values-sr/strings.xml`;
  change both together. Serbian quotation marks are „…“.
- The "Dodajte svoje reči" bullet describes the custom-words feature (commit ffcc5bf); the
  Croatian and English listings don't mention it yet.
- Screenshots and the feature graphic are Croatian; a Serbian set from `store/compose.py` would
  convert better.
