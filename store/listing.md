# Google Play listing — Alias 2.0

Everything below is ready to paste into Play Console → *Grow* → *Store presence* → *Main store
listing*. Character limits are Play's; counts are in brackets.

## Naziv aplikacije (max 30)

```
Alias – Igra riječima
```
[21] The live title is just "Alias". Adding the generic term puts the two words people actually
search for ("igra riječima") in the highest-weighted field. Keep the en dash; a colon reads as a
subtitle and Play sometimes flags it.

## Kratki opis (max 80)

```
Društvena igra riječima: objasni pojam, tim pogađa, sat otkucava. Bez oglasa.
```
[77] Leads with the category phrase, states the loop in one breath, ends with the differentiator.

## Puni opis (max 4000)

```
Alias je društvena igra riječima za dvoje ili više timova. Jedan igrač objašnjava riječ, a njegov tim je pokušava pogoditi prije nego što istekne vrijeme. Što više pogodaka u jednoj rundi, to više bodova – a prvi tim koji skupi dovoljno bodova pobjeđuje.

Savršena je za tulume, obiteljska druženja, rođendane, putovanja i sve situacije u kojima želite igru koja ne treba ploču, karte ni pripremu. Dovoljan je jedan mobitel koji kruži od ruke do ruke.

KAKO SE IGRA
• Podijelite se u timove od po dva igrača – koliko god timova želite.
• Kad je tim na redu, jedan igrač objašnjava, drugi pogađa.
• Riječ smijete opisati bilo kako, ali je ne smijete izgovoriti, prevesti ni koristiti izvedenice.
• Za svaki pogodak dodirnite „Točno”, a ako je pretežak, „Preskoči”.
• Nakon svake runde pregledajte odigrane riječi i ispravite bodove ako je nešto krivo označeno.
• Prvi tim koji dosegne zadani broj bodova pobjeđuje.

ŠTO NUDI ALIAS
• Više od 2200 hrvatskih riječi u 20 kategorija: životinje, hrana, zanimanja, blagdani, filmovi i bajke, Hrvatska, svakodnevica i poneki zaokret koji će nasmijati cijelu ekipu.
• Timovi s vlastitim imenima, bojama i maskotama.
• Podesiva pravila: bodovi za pobjedu, trajanje runde i kazna za preskakanje.
• Veliki, jasan timer i riječ koju se vidi i s druge strane stola.
• Pregled runde s mogućnošću ispravka prije zbrajanja bodova.
• Ljestvica i pobjednik na kraju igre, a revanš s istim timovima jednim dodirom.
• Igra se sprema automatski – ako vas nešto prekine, nastavite točno gdje ste stali.

BEZ OGLASA, BEZ INTERNETA, BEZ RAČUNA
Alias ne prikazuje oglase, ne traži prijavu i ne šalje nikakve podatke. Radi potpuno bez interneta, pa je idealna igra za put, vikendicu ili kamp. Sve što unesete ostaje na vašem uređaju.

ZA KOGA JE ALIAS
Za prijatelje na tulumu, za obitelj za blagdanskim stolom, za kolege na teambuildingu i za sve koji vole igre poput Tabua, Pantomime i Pictionaryja – ali u obliku koji stane u džep.

Nova verzija 2.0 donosi potpuno novi izgled, animacije, maskote timova, pregled runde i automatsko spremanje igre. Ako imate prijedlog riječi ili pravila, javite se – igra raste s vašim idejama.

Skupite ekipu, podijelite se u timove i objasnite riječ prije nego što istekne vrijeme!
```

Keyword coverage (in order of expected search volume, all used naturally in the text): *alias*,
*igra riječima*, *društvena igra*, *igra za tulum*, *igra za druženje*, *pogađanje riječi*,
*objašnjavanje pojmova*, *timska igra*, *igra za obitelj*, *igra za put*, *bez interneta*,
*bez oglasa*, *tabu*, *pantomima*. Play indexes the full description, but only what people would
actually type matters; the text avoids stuffing so the first two paragraphs still read as copy.

## Bilješke o izdanju (max 500) — kept in `store/release-notes/hr-HR.txt`, which `scripts/release.sh` uploads

```
Alias 2.0 – potpuno nova igra u istom džepu.

• Novi izgled: tamna tema, animacije i maskote timova
• Pregled runde: ispravi bodove prije nego se zbroje
• Automatsko spremanje: nastavi igru točno gdje si stao
• Podesiva kazna za preskakanje
• Napisana iznova kao nativna Android aplikacija

Napomena: igra iz starije verzije se ne prenosi – započnite novu.
```
[~330]

## Kategorija i oznake

- **Kategorija**: promijeniti s *Zabava* (aplikacija) na **Igre → Riječi**. The listing is currently
  filed as an *app* in *Entertainment*, which keeps it out of the Games tab and the "Word" charts
  where people browse for exactly this. This is a one-time change in *App details* → *App
  category*; it does not touch the package or the signing key.
- **Oznake** (max 5): Riječi, Društvene igre, Igre za zabave, Obitelj, Zagonetke.

## Grafika

| Asset | File | Notes |
| --- | --- | --- |
| Ikona (512×512) | `store/icon-512.png` | Cut from the adaptive-icon vectors, full-bleed square; Play applies its own corner mask. |
| Istaknuta grafika (1024×500) | `store/feature-graphic.png` | Wordmark + tagline; no text inside the outer 10 %, so the video-thumbnail crop is safe. |
| Snimke zaslona (7 × 1080×1920) | `store/metadata/hr-HR/images/phoneScreenshots/01.png` … `07.png` | Upload in filename order. Play shows the first three on the listing card, so they are the play screen, turn intro and winner. |

Raw, unframed captures (1440×3120, from the release build) are in `store/raw/<locale>/` and everything in
`store/` is regenerated by `python3 store/compose.py` from those.

## Redoslijed i naslovi snimki

1. **Objasni riječ prije nego istekne vrijeme** — play screen mid-round
2. **Jasno tko je na redu** — turn intro with scores
3. **Pobjednik na kraju igre** — game over
4. **Timovi u par sekundi** — team setup
5. **Pregled runde** — round review
6. **Pravila po vašoj mjeri** — settings sheet
7. **Društvena igra riječima** — home

## Redoslijed u Play Consoleu

Status 2026-09-14:

1. *Store presence → Main store listing*: title, short and full description, icon, feature graphic
   and all seven phone screenshots are replaced and saved. **Done**, pending review submission.
2. *Store settings → App category*: switched to Game → Word with tags *Casual* and *Word*. Play's
   tag list is English-only and has no Party/Family/Board tags, so the five Croatian tags above
   collapse to those two. **Done**, pending review submission. Switching to Game auto-opted the app
   into Google Play Games on PC; that was opted out again in *Advanced settings → Form factors*.
3. *Policy → App content → Data safety*: not re-checked; the 2.0.0 release went through review, so
   the form is current.
4. *Release → Production*: 2.0.0 (100) is live at 100 % since 2026-09-14.
5. **Still to do**: *Publishing overview → Submit 7 changes for review*. The listing text and
   graphics go live once Google approves them.
