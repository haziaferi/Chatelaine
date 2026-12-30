# Fresh-eyes pass, 2026-12-25

Scope: the whole project after stage 3's gate work: `SPEC.md` with every rule, the owner's rules included, the design records, both apps, the Italian, the tests and the CI. The owner's priorities for it were daily effort, accessibility and Italian, and code health and speed; data safety and sync come after those. All data so far is test data.

Method: fourteen readers, each with one subject, went through the rules and the code and reported 295 findings, many of them seen by two or three. Nine more agents then tried to refute them: 250 were confirmed, 45 narrowed, none fully refuted. No refutation at all means the check was lenient, so each fix started with a test that had to fail first. Every proposed wording below was compared with the text it replaces.

**Answered.** The owner answered all 139 entries on 2026-12-27. The texts of the yeses are in `SPEC.md`, the design records and the purpose map; what they change in the app is built one piece at a time (see "The owner's answers"). The exact new text of each entry, under the same number, is in `docs/fresh-eyes-2026-12-25-wording.md`.

**The five that change the most:**

- 19: the widget, photo browsing and the labels come right after stage 3, since they do the app's first job, to remind without a search.
- 1: link fields can't be filled in on any screen, so stage 3 can't close as it stands.
- 59: stage 4 is tested on the phone for single things and on the PC for crowded photos. No offline recogniser measured so far meets today's test.
- 10: a rule for accessibility, checked on every walk from now on.
- 23: a Windows installer and a signed phone release; asked for before real data goes in, and put at the release (stage 10b) by the owner's answer.

## Fixed

Branch `stage3/fresh-eyes-2026-12-25`, on top of stage 3's gate branch. Each fix has a test that failed before it, unless it is a text or a record.

| Group | Commit | What |
|---|---|---|
| A. Things that went wrong | `ed5a0b5` | a place that directly held a trashed item could not be deleted; an item taken out vanished when its place was deleted; quick taps on + and − lost steps; "Empty trash" did nothing while an expired item waited; closing the app could miss a save; the daily backup could skip a day |
| B. Daily effort | `9832649` | "Move here" stays in view; Back finds the list where it was; accents are ignored in every picker, and places are found by their path; Windows uses the system's own file window; Ctrl+Z works on every undo bar |
| C. Fields and Italian | `63bd46f` | dates and numbers are shown and typed as the language writes them; web links open; ready-made field names and units are translated, and brand, model and purchase date are offered; wrong articles, genders and numbers; every text of the app in both languages in `docs/design/sentences.md` |
| D. Accessibility and layout | `f5ce5d5` | one question frame instead of ten, which holds Tab and TalkBack inside; Italian buttons wrap instead of being cut; the keyboard goes back to where it was; states, headings and names are read aloud; the camera's labels, light and shutter |
| E. Speed | `66a85fa` | one listing of the photo folder per sync instead of one per photo; the phone syncs when its app comes back; closed screens stop reading; thumbnails are decoded at their own size |
| Review of A to D | `6e7ddf4` | what a second review of those four groups found |
| E. Code health | `157f9ee` | saving is written once for every page that saves; code nothing called is gone |
| F. Checks | `098029e` | CI also runs on Windows, and fails when the database changes without a new version, when Android lint finds something new, when the phone app asks for internet access, or when `THIRD_PARTY.md` names a file that is not there. The sizes of stage 3's screens are tested; that found the path links under a place's name narrower than 40 dp |
| G. Records | `cb48f9b` | Evidence lines, citations, design records and the purpose map brought up to date |
| Last review | `a0ab650` | what a review of the whole branch found: a name or a field saved while you were still typing came back over a newer one from the other device; a photo that arrived after its record stayed "On its way" until the page was opened again; a pull request could rewrite the file of a database version already in use. Using the real Windows app then showed four more: on an item's page, Add field opened a panel with room for one row and a half; after a pick there, Tab started again from the top of the window; an item opened from a place did not put the cursor in its name; and with items selected in Search, it did not show at all |
| Italian | `3ef2573` | the Italian of the app and of this page was read again with a proofreading skill for Italian, by four readers and four checkers. 21 texts were wrong or said something else: "0 hanno «vestiti», altri 2 tramite le sue sottoetichette" for a tag that only sub-tags carry, "e a un altro" without saying what, "con il suo tipo" for a sub-tag that takes the kind of its parent, two names for what happens to a deleted house's places. The Italian proposed in entries 2, 43, 48, 49, 51, 79, 81 and 117 was corrected too. Correct texts that sound translated wait in entry 7 |
| A failure in CI | `dfc03f6` | a field's page left with a name another field has: on a busy computer the list could say nothing about it. One of the tests failed once in CI for this |
| Your answers, and the same messages | `3905d48` | "Obsoleta" and "Da aggiornare" (entry 7); the line "“Size” keeps its name" goes once the field has another name, and lasts its whole time when the same name is refused twice; "There’s already a field called…" no longer stays under a name that was saved |
| What fails as its screen is left (six older faults found late) | `09ef399` | Quick add and an item's page come back with what was typed. The rest is said at the foot of the screen you have come back to, until you close it: a photo not added, a place's, a field's or a mark's change not saved, a field's name that is taken. A new field's form closed while its field is added goes back once, and the field is made and put where it goes in one write |
| Two messages on a name | `bcfbbb3` | found on 2026-12-27 by running the Windows tests with the database read late, as on a busy PC. A name emptied right after a rename: "“…” is kept" could name the one before it for an instant. A field's page closed with a name another field has: the line that says so could come again on the next screen |
| Delete on the Fields screen (Windows) | `e334e1a` | after a click on a chip or a checkbox, Delete did nothing until the page was opened again |
| Before the merge | the commit after it | a last review of the whole branch. Code: an item taken out on one device after its place was deleted on the other was missing from "Not placed"; two items of one name added quickly, one of them not saved, could hide that, and Quick add then opened again each time it was left; an open question about deleting a tag did not follow places and fields that came by sync; a number with more digits than the app can hold (about 16) was saved as another number, and is now not taken; the shutter worked while a gallery photo was being stored, and that shot was lost; a field or a choice that came or went by sync above the one being typed in took the cursor; Tab left a photo shown full size on Windows; Quick add's Ctrl+Z did nothing from the list. Records: a test that no longer exists, two names of texts, and the order of the ready-made fields |

## The owner's answers

Every entry got its default, 2026-12-27, except these:

| Entry | Answer |
|---|---|
| 5 | the default, with "Riponi" in place of "Rimetti a posto": "Prendi", "In uso", "Riponi" |
| 6 | other words: the kind "Tipo luogo" becomes "Luogo d'uso"; on the Places screen "Luoghi" becomes "Luoghi indipendenti" and the second heading "Altri posti" ("Posti" when there are no sites); a site's page says "Luogo indipendente", and New place's check box and the line under it use the same words. The screen stays as it is |
| 7 | the default, with the owner's own wording for 25 lines; lines 7.43, 7.44 and 7.60 stay as they were. "Sub-etichetta" replaces "sottoetichetta", and no text uses "segna", "segno" or "segnata" |
| 18 | other: ✕ never adds. With something typed and not saved, ✕ asks whether to delete it, with a button to confirm and one to cancel |
| 23 | the other choice: the installer and the signed phone release come with the release (stage 10b), since the app holds only test data. R155 says so, and stage 3b holds no packaging |
| 33 | the default, reworded: one of the two test phones runs Android 11, so the reason names it and says it is no longer a target |

What each answer left to build, and what stage 3's gate still needs, is in R100 and in the design records. An app text changes in the same piece of work as what it speaks of: Search's "names, tags, places, notes and fields" with entry 51, the backup texts with entry 79.

## The entries as they were asked

Each entry gives the rules it touches, the size of the work after a yes and, where there is a date, by when it is needed, there or in the section's title. "Owner rule" marks an entry that changes the text of one of your own rules (headed O in `SPEC.md`). R154 to R158 are the new rules of 10, 13, 23 and 27. "Instead" is the best other answer.

### Before stage 3 closes

The gate of stage 3 needs these. Four need real work: link fields (1), the photo question (2), accessibility (10) and the language of the app (11). The rest are texts and small changes.

**1. Link fields that no screen can fill in** (R44, R100; medium)
- Now: The Fields screen offers "Link to an item or place", and you can put such a field on an item. There it shows an empty line that does nothing, because no screen can fill it in. Stage 3's gate says R44 passes for items and places, so it cannot close like this.
- **Default:** Build the missing picker now, from two lists that exist already (the place picker and the item finder of the marking screen), drawn for your approval first. The page then shows the linked names, and a tap opens one.
- Instead: Do not offer this type until a later stage and change the gate line to "R44 passes for items and places, link fields aside": nothing to build now, but R44 stays half done.

**2. When the app asks if a photo is outdated** (R31; medium)
- Now: The question comes after almost every save: adding a tag or a note to an item with a photo asks whether the photo still shows it. But when you move eight things out of a photographed drawer, nothing asks about the drawer's photo, although R31's own check says it should.
- **Default:** Ask only after a change the photo can show: for an item, a new count or a split; for a place, something added to it or moved in or out, from any screen. Taking an item out for a while, or deleting it, does not ask. Ask at most once per photo in a visit, and never about a new photo or one already marked outdated.
- Instead: Ask after the same few changes, but only on the page where you make them, never after a move from Search or from an item's page: fewer questions, but a drawer's photo goes wrong without a word.

**3. Closing Search's photo question** (R31; small)
- Now: After you move several items, a question about their photos stays at the foot of Search with two answers, "Still right" and "Retake them". There is no ✕. If you cannot check the photos now, one answer is a guess, and the box stays until you give one.
- **Default:** Add a ✕ that closes the question and leaves the photos as they were.
- Instead: Let it go by itself after 10 seconds, as Undo does: nothing to tap, but the question can go before you have read it.
- Goes with 2.

**4. Search's hint is cut off** (R18; small)
- Now: The hint in Search's field, "Cerca oggetti, etichette o posti", is wider than the field on most phones at the normal text size, so its end is cut on the first screen you see. On a narrow phone (about 360 dp wide) the Italian hint fits, because the long button "Nuovo oggetto" now goes under the field there. The English button is shorter and stays beside the field, so the English hint is cut only on those narrow phones.
- **Default:** A shorter hint, "Cerca oggetti, posti…" / "Find items, places…". A screen reader keeps the full sentence.
- Instead: Only "Cerca" / "Find": it fits at any text size, but no longer says that Search finds tags and places too.

**5. Italian words for a thing in use** (R30, R18; small)
- Now: The button that takes an item out of its place reads "Porta via", and the item then reads "Portato via". In Italian this sounds like carried off for good, while R30 means in use and coming back. It is also masculine beside "Forbici".
- **Default:** Use "Prendi" for the button and "In uso" for the state; "Rimetti a posto" stays. The English words stay.
- Instead: "Tira fuori" and "Fuori": closer to the English words, but "Fuori" can also be read as outdoors. "Tira fuori" with "In uso" is a third way, if "Prendi" makes you think of shopping.

**6. "Tipo luogo", and "Luoghi" beside "Posti"** (R37, R38, R32; small)
- Now: A tag of the kind "Tipo luogo" reads "Tipo: Tipo luogo". On the Places screen the two headings are "Luoghi" and "Posti", which mean the same in Italian, so nothing says that the first one is for whole houses.
- **Default:** (a) Call the kind "Ambiente". (b) Call the first heading "Case e altri luoghi", and let a site's page say "Un luogo a sé".
- Instead: For (b), "Case e terreni": shorter, but it sounds like a property listing and leaves out a garden.

**7. Italian texts that sound translated** (R18; small)
- Now: All the Italian was read again on 2026-12-26 with a proofreading skill for Italian: four readers, then four checkers. What was wrong is corrected already (see Fixed). The 61 lines below are correct, but an Italian would not say them like that: "Un oggetto ha bisogno di un nome" is "An item needs a name" word for word. 43 of them are on design pages you approved, so they wait for you; for the other 18 (7.12, 7.19 to 7.25 and 7.52 to 7.61) those pages have only the English.
- **Default:** Change the lines in this table in one pass. Strike any line you do not like, by its number; only 7.49, 7.50 and 7.51 go together, since they use the same word.
- Instead: Name only the lines you want: less to get used to, but the other odd ones stay.
- Three questions of taste were yours to answer, and you did on 2026-12-26: a photo is "obsoleta", no longer "superata"; dates and times stay as "1 dic" and "alle 01:05"; the pages answer "Obsoleta", and Search, after a move, "Da aggiornare" instead of "Da rifare". The app has them already.

| Line | Now | Becomes |
|---|---|---|
| | **Search and New item** | |
| 7.1 | Annulla la selezione | Deseleziona tutto |
| 7.2 | Aggiungi il primo per nome con Nuovo oggetto. | Aggiungi il primo con Nuovo oggetto: basta il nome. |
| 7.3 | La ricerca guarda nei nomi degli oggetti, nelle etichette e nei posti. | La ricerca comprende i nomi degli oggetti, le etichette e i posti. |
| 7.4 | Il file dei dati è stato sostituito dopo un danno. | Il file dei dati si è danneggiato ed è stato sostituito. |
| 7.5 | Aggiungi oggetti per nome | Aggiungi oggetti: basta il nome |
| 7.6 | I nuovi oggetti finiscono in Senza posto finché non hanno un posto. | I nuovi oggetti restano in Senza posto finché non hanno un posto. |
| | **Item and Trash** | |
| 7.7 | Quanti | Quantità |
| 7.8 | Ne risultano 2 oggetti da 1 (Quanti: 2). | La quantità è 2, quindi ne risultano 2 oggetti. |
| 7.9 | 2 oggetti da 1 | 2 oggetti |
| 7.10 | Un oggetto ha bisogno di un nome. | L’oggetto deve avere un nome. |
| 7.11 | Va nel cestino per 30 giorni su questo dispositivo e sugli altri con cui si sincronizza, e torna intero se lo ripristini. Dopo viene eliminato per sempre. | Resta nel cestino per 30 giorni, su questo dispositivo e sugli altri con cui si sincronizza, poi viene eliminato per sempre. Se lo ripristini prima, torna com’era. |
| 7.12 | poi se ne vanno per sempre. | poi spariscono per sempre. |
| | **Places and photos** | |
| 7.13 | Un posto ha bisogno di un nome. | Il posto deve avere un nome. |
| 7.14 | La foto, le etichette, le note e i campi spariscono. | Del posto eliminato spariscono foto, etichette, note e campi. |
| 7.15 | Posti dentro / Oggetti dentro | Posti qui dentro / Oggetti qui dentro |
| 7.16 | Posto qui / Oggetto qui | Nuovo posto qui / Nuovo oggetto qui |
| 7.17 | ora | attuale |
| 7.18 | «Obsoleta» la segna da aggiornare. | Con «Obsoleta» la foto viene segnata come da aggiornare. |
| 7.19 | Sostituiscila con un file quando puoi. | Sostituiscila con una nuova da un file quando puoi. |
| 7.20 | Il suo segno se ne va con lei; segna di nuovo l’oggetto su quella nuova. / I suoi 2 segni se ne vanno con lei; segna di nuovo gli oggetti su quella nuova. | Il suo segno viene tolto; rifallo sulla foto nuova. / I suoi 2 segni vengono tolti; rifalli sulla foto nuova. |
| 7.21 | Traccia un riquadro attorno a una cosa, poi scegli il suo oggetto. | Traccia un riquadro attorno a un oggetto, poi scegli qual è. |
| 7.22 | doppio clic per aprire il suo oggetto | doppio clic per aprire l’oggetto |
| 7.23 | Se lo segni qui, si sposta qui, con Annulla. | Se lo segni, si sposta qui; puoi annullare. |
| 7.24 | Segno su Forbici tolto | Tolto il segno su «Forbici» |
| 7.25 | Torna al posto | Torna alla pagina del posto |
| | **Tags** | |
| 7.26 | Tipo: Nessun tipo | Tipo: nessuno |
| 7.27 | Mostra il suo oggetto / Mostra i suoi 2 oggetti | Mostra l’oggetto / Mostra 2 oggetti |
| 7.28 | La sua sottoetichetta «gonna» sale sotto «vestiti». | La sua sottoetichetta «gonna» passa sotto «vestiti». |
| 7.29 | La sua sottoetichetta «rosso» sale sotto «vestiti» e diventa «rosso (pittura)»… | La sua sottoetichetta «rosso» passa sotto «vestiti» e diventa «rosso (pittura)»… |
| 7.30 | Le sue 3 sottoetichette salgono sotto «vestiti»; … | Le sue 3 sottoetichette passano sotto «vestiti»; … |
| 7.31 | …, perché sale anche «rosso». | …, perché si sposta anche un’altra sottoetichetta «rosso». |
| 7.32 | ; nient’altro cambia. | ; non cambia nient’altro. |
| 7.33 | «vestiti» ora ha il tipo Funzione | «vestiti» ora è di tipo Funzione |
| 7.34 | «vestiti» ora non ha tipo | «vestiti» ora è senza tipo |
| | **Settings** | |
| 7.35 | Torna a Cerca | Torna alla ricerca |
| 7.36 | Sincronizzato il 7 dic, 18:05 | Sincronizzato il 7 dic alle 18:05 |
| 7.37 | Ultimo backup 8 dic, 18:05 · i nuovi aspettano | Ultimo backup l’8 dic alle 18:05 · i nuovi aspettano |
| 7.38 | Scegli la cartella che uno strumento di sincronizzazione come Syncthing tiene allineata, e i tuoi dispositivi condividono gli oggetti tramite quella cartella. | Scegli quella che un programma come Syncthing tiene sincronizzata tra i tuoi dispositivi: servirà a condividere gli oggetti. |
| 7.39 | Scegline una: ogni giorno vi si fa un backup e si tengono gli ultimi 7. | Scegli dove salvare i backup: l’app ne fa uno al giorno e tiene gli ultimi 7. |
| 7.40 | Quella cartella non si può aprire. Scegline un’altra, o controlla che l’app possa usarla. | La cartella che hai scelto non si può aprire. Controlla che l’app possa usarla, o scegline un’altra. |
| 7.41 | Questa cartella è dentro la cartella di sincronizzazione. Scegline una fuori per i backup. | Questa cartella è dentro quella di sincronizzazione. Per i backup scegline una che non sia lì dentro. |
| 7.42 | Questa cartella è dentro la cartella dei backup. Scegline una fuori per la sincronizzazione. | Questa cartella è dentro quella dei backup. Per la sincronizzazione scegline una che non sia lì dentro. |
| 7.43 | La cartella di sincronizzazione si trova in questo percorso. | Questa cartella contiene quella di sincronizzazione. |
| 7.44 | La cartella dei backup si trova in questo percorso. | Questa cartella contiene quella dei backup. |
| 7.45 | Questo backup è più recente dell’orologio del dispositivo. | Questo backup ha una data successiva a quella del dispositivo. |
| 7.46 | Nascondi questa nota | Nascondi questo avviso |
| 7.47 | Un backup riporta i tuoi oggetti | Recupera i tuoi oggetti da un backup |
| 7.48 | Fino ad allora i backup aspettano | Nel frattempo i backup aspettano |
| 7.49 | Gli oggetti vengono riletti | I tuoi oggetti stanno tornando |
| 7.50 | I backup ripartono da ciò che questo dispositivo ha ora; le modifiche di prima che arrivano più tardi vengono comunque rilette. | I backup ripartono da ciò che questo dispositivo ha ora. Se le modifiche di prima arrivano più tardi, vengono comunque recuperate. |
| 7.51 | Con uno al giorno e gli ultimi 7 conservati, entro una settimana i backup di prima del danno vengono sostituiti. Se le modifiche di prima arrivano più tardi, vengono comunque rilette. | L’app fa un backup al giorno e tiene gli ultimi 7, quindi entro una settimana quelli di prima del danno vengono sostituiti. Se le modifiche di prima arrivano più tardi, vengono comunque recuperate. |
| | **Fields** | |
| 7.52 | Più scelte | Selezione multipla |
| 7.53 | Casella | Casella di spunta |
| 7.54 | Testo · sulle etichette vestiti, pittura | Testo · sulle etichette vestiti e pittura |
| 7.55 | Non ancora su niente | Non ancora usato |
| 7.56 | usata 0 volte | non usata |
| 7.57 | Mostrata come | Formato |
| 7.58 | Mostrato | Visibilità |
| 7.59 | I campi nascosti tengono i loro valori ma non si vedono | I campi nascosti conservano i valori, ma non si vedono |
| 7.60 | aperto il | data di apertura |
| 7.61 | È usata 1 volta e viene tolta da lì. | È usata in un solo oggetto o posto e viene tolta anche da lì. |

**8. Texts that promise things not built yet** (R45, R152; small)
- Now: Emptying the trash says "What you paid for them stays in your prices", but the app records no prices before stage 10. The page of "Expiry date" says the expiring-soon view needs it, and that view does not exist yet either. You approved both texts, but nobody noted that they would show stages too early.
- **Default:** Leave both promises out until the features exist, in both languages. The longer texts come back at stage 10.
- Instead: Keep the texts, which become true at stage 10: nothing to change, but until then they send you to look for things that are not there.

**9. Units you type yourself** (R44; text only)
- Now: R44 says a number's unit can be picked from eight or typed by you. The app offers only the eight, so a field for a heel height in "mm" gets no unit. The Fields design record left typed units for later, because no field of v1 needs one, but the rule was never changed.
- **Default:** Write in R44 that a typed unit comes after v1, as the design record says.
- Instead: Add "Other…" now: a small change on the Fields screen, for a unit that no built-in field needs.

**10. A new accessibility rule, holding from now** (R154; large)
- Now: No rule asks that the app works with large text, with the keyboard alone or with TalkBack, so no stage had to check it, and faults of that kind reached the built screens: cut Italian buttons, questions Tab could walk out of, picks TalkBack did not say. This pass fixed the ones it found and put a short TalkBack and large-text check on stage 3's phone walk. One is left open: on Windows, Tab still walks out of a side panel (Add tag, Move…) to the page behind it.
- **Default:** Add this rule as R154 (its text is in the wording file), and check it on every walk from stage 3 on. A side panel then holds Tab as a question does. The rule covers TalkBack on the phone; a screen reader on Windows is not asked for.
- Instead: Check at 130% text size instead of 200%: less work per screen, but newer Android goes up to 200% and the drawings were already checked there.
- If yes, 55 is part of the same work.

**11. The language rule checks only dictation** (R18; medium)
- Now: R18 promises Italian and English from the start, but its only check is dictation, in stage 8. Cut-off or missing Italian would break no written check. The app also never tells the phone its language, so Android treats the Italian app as an English one when the phone is in English: TalkBack may read it with an English voice, and "Copy" and "Paste" stay in English. This pass did not change that, because it adds a setting you would see in Android and needs a check on a real phone.
- **Default:** Write down the checks we already do, and build the missing part: the app tells the system its language. On the phone, you can then change the app's language in Android's settings too. One Italian pass per walk is enough.
- Instead: Keep the language only in Chatelaine's own Settings: one place to change it, but TalkBack may read the Italian app with an English voice, and system windows stay in the phone's language.

**12. What a stage must pass before it closes** (R100, R93 · owner rule; text only)
- Now: Stage 3 holds about fifteen things, but its check names three: R09, part of R11, and R44. As written, stage 3 could close with a camera that does not work. Your approval of each screen is also asked by name only at stage 2.
- **Default:** One general sentence for every stage, so the check covers all it holds and every screen it built. Stage 3's row also names the rules for "taken out" and the outdated photo question.
- Instead: Only add R30, R31, R41, R52 and R152 to stage 3's check: shorter, but the next stages can have the same gap.

**13. Two missing scenarios: find by name, be reminded** (R02, R04, R100, R156, R157; text only)
- Now: Section 2 says the app works when its scenarios succeed. None of them checks the first goal, being reminded without a search. None checks the simplest use either, which you do several times a week: typing a name and reading where the thing is. So every scenario could pass while the app never reminds you of anything.
- **Default:** Add two short scenarios. Finding by name is checked now, at stage 3. Being reminded is checked in the week of stage 3b, or of stage 7 if you keep the old stage order. The first big tidy is checked by you doing it.
- Instead: Add no scenario and let R02 say that being reminded is not checked: no work, but the main goal stays without a test.

**14. The shared-code rule forbids code we already need** (R14; text only)
- Now: R14 lists the only things that may be written apart for phone and Windows. The app already has more, such as the database drivers and the phone's backup worker, and R14's own Evidence names them. Also, on 2026-11-26 you dropped the idea of one layout for phone and PC, but the Trash you approved is built as one shared screen.
- **Default:** Extend the list to what is really needed, and allow one shared layout only when the two approved ones differ in nothing but width. Every other screen keeps its two layouts.
- Instead: Extend the list only, and keep two layouts for every screen: the rule stays simple, but the Trash must be split into two files that do the same.

**15. Two anti-goals have no check** (R03; small)
- Now: R03 calls a busy screen and a stock Material look failures, but its check covers neither. A crowded new screen would pass.
- **Default:** On each walk you say whether a new screen feels busy, and a yes keeps the stage open. CI checks that no Material component is used, which is true today.
- Instead: Check only the Material half: nothing more to do on a walk, but a busy screen could still not be called a failure.

**16. The privacy check passes without its word list** (R22 · owner rule; small)
- Now: The check that keeps private words out of the public repository needs a private word list. On this PC the list is missing. The check still passes and says "0 findings", with only a small note under it that names were not really checked.
- **Default:** Make the check fail when the list is missing, except in CI, which can never have it. Put the list and the automatic check in place on every PC that commits. Until you put the list on a PC, no commit can be made there. This script is a copy of one your other repositories use too. The shared one needs the same change, or the next copy undoes it; once it is changed, a PC without the list cannot commit in those repositories either.
- Instead: Let the check pass with its small note, and rely on reading the text: no work, but a private name can reach the public repository unseen.

**17. Places and Trash in the purpose map** (R90; text only)
- Now: R90 says the purpose map decides what each screen is for before it is built. Places and the Trash were built without it: the map did not name the Trash, and had Places only as a note. This pass added both rows, marked "to be confirmed by the owner".
- **Default:** Confirm them: Places under "Arrange" until the map of stage 6, Trash under "Look after the app". This changes no score: a note beside the scores says that they are older than these two screens. If you accept 138, the map is scored again, but these two stay out of the score, as the note says.
- Instead: Put Places under "Find", since you also open it to see what a cabinet holds before you buy: closer to that use, but apart from the Place page, where places are kept in order.

**18. What ✕ does with a name you typed in New item** (R52; already built)
- Now: The approved page says a typed name is not lost by one press, and gives Back and Esc a first step for it. ✕ was not covered, and it dropped the name. Since this pass, ✕ adds the name, with its Undo, and the next ✕ closes.
- **Default:** Keep it as built.
- Instead: ✕ drops the name and offers Undo: it does what a ✕ usually does, but a name goes when you only wanted to leave.

### The order of the stages, the installed apps and the release

**19. Widget, photo browsing and labels right after stage 3** (R100, R101, R87, R88, R89; text only; before stage 3 closes)
- Now: The app's first goal is to remind you of your things without a search (R02). The widget, the photo screen and the labels do that and need only the places and photos of stage 3, but they wait in stage 7, behind recognition, suggestions and the map. No offline recogniser has met stage 4's bar yet, so nobody can say how long that wait is.
- **Default:** Add a stage 3b with photo browsing, the widget and the labels. Stages 4, 5 and 6 stay as they are, and stage 7 keeps its number but holds only the small homepage with the object of the day. The new rows of R100 also carry parts of four other entries: installed apps (23), the scenario about being reminded (13), the homepage (20) and how a label's code is read (28). If you refuse one of those, its part is left out.
- Instead: Move all of stage 7 up, homepage included: no new stage, but the homepage is then drawn before the map it opens, and recognition waits longer.
- Answer this one first: 13 and 21 to 30 speak of "stage 3b". If you refuse it, read "before your real data goes in" in 23 to 27, 29 and 30, and "stage 7" in 13, 21, 22 and 28.

**20. A small homepage in stage 7 instead of last** (R84, R100; medium; before stage 3 closes)
- Now: On 2026-11-25 you chose to design the homepage last, in stage 10. But the object of the day is planned for stage 7, and its only home is the homepage. So stage 7 cannot be finished as written. The reason for "last" is also weak: the modules are off by default, so a new install would have no module shortcuts to show.
- **Default:** Change that answer: make a small homepage for the Inventory module in stage 7, right after the map, with the search bar, the Places card, the Tags card and the object of the day. Each module adds its shortcut in stage 10. The new rows for stages 7 and 10 are under 19 in the wording file. If you refuse 19, only "the homepage" moves from the stage 10 row to the stage 7 row.
- Instead: Keep the homepage last and move the object of the day to stage 10 with it: the homepage is drawn only once, but the app opens on Search until the end.
- Goes with 19.

**21. How the object of the day is picked** (R87; small; before stage 3b)
- Now: Only the glossary says how the object is picked: at random, "from the least searched-for first". The app does not record what you search for or open, so it cannot do that. The introduction says "daily" and speaks of "items and containers", but no rule says so, or says when the same one may come back.
- **Default:** Pick with what the app already knows: when each item was last changed. One item a day, at random among those left alone the longest, not shown again on that device for 30 days. The phone and the PC each pick their own. Items only: places are kept in view by the photo screen and the widget.
- Instead: Pick among the items opened longest ago, which is closer to your first idea: each device must then record, from stage 3b on, the day an item was last opened.
- Goes with 20.

**22. What v1 is, and a stage for the release** (R100; text only)
- Now: Several rules say something is "not in v1", and the design register puts work off until "after v1", but nothing says what v1 is. That work and the release are in no stage. For example, R57 asks for a test with a second sync tool "before release", and stage 11 could start without it.
- **Default:** v1 is the app as stages 0 to 10 build it. After stage 10 comes a stage 10b that empties the register's lists and makes the release.
- Instead: Call stage 3b or 4 "v1" and release earlier: you get a finished small app sooner, but every rule that says "not in v1" must then be read again.
- If 80 gives the backup screen an earlier stage, it leaves stage 10b.

**23. Real installed apps before your real data goes in** (R155; medium; before stage 3b)
- Now: The Windows app starts only with a developer command. The phone runs a test build signed with one PC's own key. If you build the app on another PC, the phone refuses the update until you uninstall, and uninstalling deletes your data.
- **Default:** Make a Windows installer and a signed phone release first thing in stage 3b, while the phone holds only test data. The test build must be uninstalled once for this, and the test data on the phone goes with it. You choose where the second copy of the signing key is kept. Windows may show an "unknown publisher" warning each time you install a new version, because a paid certificate is not worth it for your own PC.
- Instead: Make them only at the release (stage 10b): no packaging work now, but your real data would have to be moved by backup and restore when the key changes.

**24. An icon for both apps** (R155; small; before stage 3b)
- Now: Neither app has its own icon. The phone's app list shows Android's default picture, and the design register plans an icon only for the Windows window, before release.
- **Default:** Make one drawing for both, picked by you from a few drafts, together with the installed apps in stage 3b.
- Instead: Leave it for the release: less to decide now, but until then Chatelaine shows Android's default picture among your apps.
- Goes with 23.

**25. Starting the app twice should bring it forward** (R155; medium; before stage 3b)
- Now: If you start Chatelaine on Windows while it is already open, a small window says "Chatelaine is already open." You must close it and look for the real one. Just after closing the app, the same message can show for a few seconds with no Chatelaine on screen.
- **Default:** The open window comes to the front, and no message shows. If the app is just closing, the new start waits a few seconds and then opens.
- Instead: Keep the message: no work, but it will show often once the app has a shortcut in the Start menu.
- Goes with 23.

**26. The Windows window remembers its size and place** (R21; small; before stage 3b)
- Now: The Windows window opens at 1280 x 800 every time. If you maximise it or move it to a second screen, you must do it again at every start. It can also be made so narrow that the results have no room.
- **Default:** Remember the size, the place and whether it was maximised, on this PC only, and set a smallest size. No rule changes; the choice goes in Search's design record.
- Instead: Remember only whether it was maximised: a little less work, but its size and place are lost.

**27. A small error log on the PC** (R158; medium; before stage 3b)
- Now: When something fails on Windows, the reason is lost. If a backup fails because the disk is full, Settings says to check the folder, the folder is fine, and there is nothing else to look at.
- **Default:** Keep a small file on the PC that says what failed and why. It never holds the names of your things and never leaves the PC.
- Instead: Keep no log: nothing more to protect, but a fault can then be found only by making it happen again with developer tools.

**28. How a label's code opens its place** (R88; medium; before stage 3b)
- Now: R88 says the code on a label opens the place, but not what the code holds or what reads it. The app has no code reader today. The only check is that you use the labels for a week, so a code that opens nothing would pass.
- **Default:** The code holds only the place's id, and Chatelaine's own camera reads it, with no network and no Google library. The label also shows the place's name and the print date.
- Instead: Let the phone's own camera app open Chatelaine from the code: no reader to build, but not every camera app opens such codes, so it may fail on some phones.

**29. Say on Search that sync or backup stopped** (R60, R51 · owner rule; small; before stage 3b)
- Now: When sync or backup stops working, only Settings says so. If the sync folder is renamed, every sync fails and Search looks normal for weeks.
- **Default:** Show one quiet line on Search that opens Settings: after one day of failing sync, or two days of failing backups. It is a line on the page, not a notification, so R86 still holds.
- Instead: Keep it in Settings only: Search stays clean, but you may learn that backups stopped only when you need one.

**30. Draw a screen first only when it is new** (R93, R96 · owner rule; text only; before stage 3b)
- Now: Every screen is drawn and approved, then built, then approved again on the walk. For Fields, Trash and the camera you approved the drawings with "use the defaults for v1". Stage 2's walk found faults that no drawing had shown, such as Back closing the app.
- **Default:** Draw first only when the layout or a control is new. A screen made of parts you already approved is built from a short written brief and approved on the walk. Such a screen has no drawing for the look-alike check, so look-alikes are looked for on the walk.
- Instead: Keep drawing every screen first: fewer surprises in the look, but more rounds before anything can be tried on the phone.

**31. A text size setting on Windows** (R154; medium; before stage 4)
- Now: On the phone the app follows Android's text size. On Windows it ignores Windows' own text size, and it has no setting for it. Someone who finds the small lines hard to read, such as the place under a name, can only enlarge all of Windows.
- **Default:** Add "Text size" in Settings on Windows: 100, 125, 150 or 200%, also with Ctrl and + or -. High-contrast themes wait until you say you use them.
- Instead: Follow Windows' own text size setting: no new row in Settings, but the toolkit does not read it, so it needs special Windows code.
- Carries out R154 (10).

**32. The purpose map must be able to fail** (R91; text only; before stage 10)
- Now: The purpose map is the plan of which screen does what, and other apps are scored beside it. If another app scores better, R91 says to change the measures, not the plan. That happened: five of the seven apps won, the measures were changed, and then Chatelaine won. A test like that can never say no.
- **Default:** Fix the measures before scoring. If another app then wins, the plan changes, or you approve it with that result written beside it. Later, also compare the taps on the real screens with the taps the map promised. The approved map stays as it is.
- Instead: Leave the rule and say openly that the score only helps you choose and is not a test: no work, but the screens of stage 10 would then be judged by taste alone.

**33. The reason for Android 13 was never tested** (R13 · owner rule; text only)
- Now: R13 says the app "cannot run successfully" on Android 11, and that reason is recorded as yours. No test of it is written down: the number was changed on 2026-11-22, and the app's first test build ran the day after. The app has run on Android 14 and 16 only.
- **Default:** Keep Android 13 and write this reason instead: no phone you use runs anything older. The version of the Snapdragon 695 test phone is not written down, so say so if it is older than Android 13. The old Snapdragon 845 phone does not count, since R65 dropped it. A run on a real Android 13 phone is already on the list for before release.
- Instead: Keep your reason, and add in one line what failed on Android 11 and when: nothing else changes, but the rule then rests on something that was seen.

**34. "One tap away" is not true of approved screens** (R95; text only)
- Now: R95, in a wording you agreed to, says that what is not on screen is one tap away. Fields and Trash are two taps from Search, through Settings, as you approved.
- **Default:** Say one or two taps, for every screen, and leave two things out of the count: walking down the places, and opening one entry of a list, such as a field.
- Instead: Keep "one tap away" and name Fields and Trash as the exceptions: stricter for new screens, but each later exception must be added to the rule.

**35. Updates of the libraries the app uses** (R23; small)
- Now: Nobody is told when a library or a CI action the app uses gets a security fix. GitHub can open a draft update by itself (Dependabot), but that makes pull requests you did not ask for.
- **Default:** Turn it on: one grouped pull request a month, plus one at once for a security fix. For the app's libraries, the second part also needs a small CI step that sends GitHub the list of what the app is built from; a fault in a library that comes in through another one may still get no pull request. You still decide each merge.
- Instead: Leave it off and look by hand before the release: no extra pull requests, but a known fault can stay for months.

### Daily use

None of these blocks a stage. Those marked "before stage 4" save the most taps in the first big tidy.

**36. Sheets that stay open for the next one** (R04, R96; medium; before stage 4)
- Now: Logging ten things into a drawer with Item here means ten times: tap, wait, type, Add, and the sheet closes. New item keeps its field open, but its items end up with no place. Add tag also closes after each tag, so three tags on one item are three rounds.
- **Default:** Keep them open, each yes or no: (a) Item here and Place here empty the field after Add and wait for the next name, with Undo for the last one; (b) Add tag stays open after a pick, until you close it.
- Instead: Keep the sheets as they are and log with New item, then select and move all: no change to build, but two rounds of work for each drawer.

**37. A quicker place picker** (R29, R32; medium; before stage 4)
- Now: Ten new things placed one by one, each from its own page, mean finding the same drawer ten times (selecting them in Search and moving them together finds it once). An item's picker already starts with up to three places that item was in before, but a new thing has none. If the place does not exist yet, the picker is empty, and you must leave it to make one. (Two drawers with one name can be told apart since this pass: while you type, each row shows its full path, and "bedroom drawer" finds the right one.)
- **Default:** Two changes, each yes or no: (a) up to three places come first: those this item was in before, then the last ones you used on this device; (b) a last row, "New place", makes the place you typed and picks it.
- Instead: Take only (a), the cheaper: you no longer look for the same drawer ten times, but a missing place still means leaving the picker.

**38. Marking a new item with fewer taps** (R29, R41; small; before stage 4)
- Now: Marking a photographed drawer is the quickest way to log what is in it. But for each new thing you type the name, tap "New item", then tap "Make and mark it". The keyboard's Done key does nothing.
- **Default:** When no item matches the typed name, pick "New item" by itself, and let Done (Enter on Windows) confirm. After each name one tap is left instead of two: ten fewer for a drawer of ten.
- Instead: Keep both taps: a mistyped name is less likely to become a new item, but every new thing takes one tap more.

**39. Add photo opens the camera at once** (R41, R04; small; before stage 4)
- Now: On the phone, Add photo first asks "Open camera" or "Add from gallery". The camera has its own Gallery button beside the shutter, so this sheet only adds one tap to every photo you take; a photo from the gallery takes as many taps either way. You asked for the sheet on 12 December, before the camera page was drawn.
- **Default:** Open the camera straight from Add photo and New photo, and keep Gallery beside the shutter.
- Instead: Keep the sheet: one more tap per photo you take, but someone who only uses the gallery never meets the camera's permission question.

**40. A search field on the Places screen** (R32, R04; medium; before stage 4)
- Now: Places lists only sites and top-level places. A drawer in house › floor › bedroom › chest of drawers takes five more taps to reach. Search does not help: it finds items, so an empty drawer gives "Nothing matches".
- **Default:** Add the pickers' "Find a place" field to Places. While you type, the list shows the matching places with their path, and a tap opens one.
- Instead: Leave it: the path on an item's page already opens its places, but an empty or new drawer stays five taps away.

**41. After New place on the phone** (R32, R96; small; before stage 4)
- Now: On Windows a new place opens beside the list. On the phone you stay on the list, and you must find the new place and tap it before you can add rooms inside it. No record says which one is meant.
- **Default:** Open the new place on the phone too, so "Place here" is ready at once.
- Instead: Stay on the list on the phone: better when you add several top-level places in a row, slower when you build a house downwards.

**42. Taking a wrong field or value off** (R46, R44; medium; before stage 4)
- Now: Tap "Opened on" by mistake in Add field, and that item keeps the empty field for good. A wrong expiry date can be changed but not emptied, and later it would put the item under "expiring soon".
- **Default:** Give each field added to one item or place a ✕ that takes it off, with Undo. Emptying a number, date or web link clears its value.
- Instead: Put the ✕ only on the field's own page in Settings, beside each item in its list: a calmer item page, but a long way round for a slip.

**43. Do split items keep their custom fields?** (R28; small; before stage 4)
- Now: Split "Face cream ×3", which has an expiry date: the first item keeps the date, the two others have none, and nothing says so. R28 does not say what a copy keeps.
- **Default:** Every item of the split keeps the fields and their values. If a value is wrong for one of them, you change it there. Taking a field such as "Opened on" off one of them needs a yes to "Taking a wrong field or value off".
- Instead: Keep the fields on the first item only and say so in the split's text: nothing false is copied, but you type every date again.
- Answer 42 first.

**44. When "photo first, then name" is built** (R29, R100; text only; before stage 4)
- Now: R29 promises three ways to log a thing, and one of them is photo first, then name. The camera opens only from an item or a place already saved, so this way does not exist. No stage says when it comes.
- **Default:** Put it in stage 4, where logging starts from a photo anyway, and say so in R29 and in the stage plan.
- Instead: Build it now, with a camera button beside New item: useful before recognition works, but a new screen to draw and approve before stage 3 can close.
- Uses the same way to keep a photo without an item as 61.

**45. "About" on counts the app counted exactly** (R26, R79 · owner rule; text only; before stage 4)
- Now: Your rule R26 says every suggested count is "about N". But the recogniser is asked to count one by one, so three headphones would show as "about 3", and you would remove "about" each time. The two Accuracy switches cannot make it count better, because R73 forbids changing its instructions.
- **Default:** Show the count as the recogniser gives it: "3" when it could count, "about 40" when things overlap. Drop the two switches.
- Instead: Keep the two switches, and let them make you type the exact number on each "about" line: closer to your first idea, but one more setting and one more step per line.
- If 68 is a yes, one sentence of the new text differs; the wording file has both.

**46. Typing DELETE for an empty place or tag** (R152; small)
- Now: A place you added twice by mistake, with nothing in it, still needs DELETE (or ELIMINA) typed before it goes. You chose the word because putting back what a place or a tag held is long work, and here there is nothing to put back. Asking every time also teaches you to type it without reading.
- **Default:** Ask for the word only when the place, site or tag holds something or is used by something. An empty one gets the plain question with Keep it and Delete.
- Instead: Keep the word for every place, site and tag: one simple rule, but you type it for each small slip too.

**47. Deleting an item without a question** (R152; small)
- Now: Deleting an item asks first, although the trash keeps it whole for 30 days. In the first big tidy every duplicate costs an extra tap, and the line "Deleted “Pins”" then offers no Undo. Your own rule for tags is a question before what cannot be undone, and Undo after what can.
- **Default:** Send the item to the trash at once, and put Undo on the line that says so. Places and tags keep their question.
- Instead: Keep the question and only add Undo to the line: safer against a slip on the Windows Delete key, but one more tap each time.
- If yes, 100 must not add a question.

**48. Undo after tagging many items at once** (R05, R96; small)
- Now: With 40 items selected, a slip puts "red" on them instead of "red skirt". Nothing offers Undo, and Remove tag would also take "red" off the items that had it before. Removing a tag and moving items both have Undo.
- **Default:** Show "Added “red” to 34 items" with Undo, which takes the tag off exactly those 34.
- Instead: Leave it: one bar less on the screen, but such a slip cannot be put right exactly.

**49. Seeing and putting back what is out** (R30, R05; medium; before stage 5)
- Now: You take out twelve things from several drawers. No filter shows what is still out, and each thing is put back from its own page. A shared tag helps you find them, but nothing puts them all back in their own places at once.
- **Default:** Add a filter "Taken out · 12" beside "Not placed", shown only while something is out. With it on, a selection offers "Put back".
- Instead: Wait for stage 5, which builds home and away views for tags kept together: nothing to build now, but those views leave out everything without such a tag.
- Its Italian label follows 5.

**50. Changing "A separate site" later** (R32; small)
- Now: The box "A separate site" exists only when you make a place. If you forget it for an allotment, or tick it for a room by mistake, you must delete the place, lose its photo, tags and notes, and make it again.
- **Default:** Show the same box on the page of every top-level place, so you can tick or untick it at any time.
- Instead: Leave it and make the place again when it is wrong: rare, but it costs the photo, tags and notes.

**51. Search in notes, fields and place tags** (R81; medium; before stage 5)
- Now: Search looks only at names, tags and place names. A brand typed in the Brand field, or "spare key for the cellar" in a note, is not found. A tag on a place finds nothing either: "christmas" on a box does not find what is in the box.
- **Default:** Each yes or no: (a) search notes and text and choice fields too, listed after the other results, with a word that says where it was found; (b) a tag on a place finds the items inside it.
- Instead: Leave search as it is: shorter lists, but you must put every word you may look for in the name or in a tag.
- Builds on the text of 115.

**52. Italian singular and plural in Search** (R81; small)
- Now: In English "shoe" finds "shoes", because the word is inside the other one. In Italian "scarpa" does not find "Scarpe", and "bottone" does not find "Bottoni", because the last vowel changes.
- **Default:** When a search finds nothing as typed, try once more without the last vowel of each word. Now and then this lists a thing you did not mean: "cavo" would also find "Cavatappi".
- Instead: Wait for stage 5's search by meaning, which may cover it: nothing to build now, but until then you must type the form you saved.
- Builds on the text of 115.

**53. Next and previous photo with the mouse** (R21, R41; small)
- Now: On Windows the photo view says "Bleach · 1 of 2", but only the arrow keys go to the next photo, and nothing on the screen says so. With the mouse you must close the photo and click the next small one.
- **Default:** Add two arrow buttons beside the title when there is more than one photo.
- Instead: Only name the keys in a tooltip on the title: smaller, but the mouse still cannot change the photo.

**54. Handles on a mark that do nothing** (R41; small)
- Now: A selected mark on a place's photo shows four round handles, as if you could resize it. If you drag one, the app starts a second frame and asks which item it is. Your design record approved the handles, and the same record says resizing is not in v1.
- **Default:** Draw no handles until a mark can be resized. The thick edge and the lit row still show which mark is selected.
- Instead: Build resizing now, so the handles do what they show: better marking, but new work on the phone and on Windows that you had put after v1.

**55. More time to tap Undo** (R96; small)
- Now: Undo goes away after 10 seconds, always. Android has an accessibility setting, "Time to take action", for people who need longer, for example with a screen reader. The app does not read it.
- **Default:** Keep 10 seconds, and stay longer when that Android setting asks for it. Nothing changes for anyone who has not turned it on.
- Instead: Make it longer for everyone, for example 20 seconds: simpler, but the bar covers the foot of the screen for longer.

**56. Years written with two digits** (R44; small)
- Now: "31/3/27" typed in a date field is refused, although the hint shows how to write it (gg/mm/aaaa). The field puts the old value back without saying why.
- **Default:** Read two digits as 20xx when the day and the month are there too: 31/3/27 is 31 March 2027. An old date still needs its four digits: 12/5/98 would become 2098. "3/27" stays refused, since it could be a day and a month.
- Instead: Keep asking for four digits: no year is ever guessed, but a quick entry fails.

**57. Windows syncs when you come back to it** (R51; small)
- Now: The phone now syncs when you return to the app (this pass). On Windows it reads the folder every 5 minutes, so a change made on the phone can still be missing for a few minutes after you switch to the window.
- **Default:** Sync also when the window becomes the active one, at most once a minute.
- Instead: Leave it: fewer reads of the folder, but the first look after a while can be out of date.

**58. Typing on after you pick a field or name a tag** (R04, R44; small; before stage 4)
- Now: Two places stop your typing. (a) After you pick a field in Add field, the page shows it empty and you must click into it, or tap it, before you can fill it in. (b) In Add tag you type a new tag's name, and Enter (Done on the phone) does nothing: on Windows it takes Tab and then Enter, on the phone a tap on the line under the field.
- **Default:** (a) The cursor goes into the field you just added. (b) Enter, or Done, puts on the tag with exactly that name, or adds it as a new one when no tag has it.
- Instead: Take only (b): on the phone, (a) opens the keyboard each time, also when you only wanted to put the field there for later.

### Recognition, before stage 4

No offline recogniser measured so far passes the test that stage 4 must meet (R65: how fast, and how many things named right), so stage 4 cannot close as it is written.

**59. Split stage 4's test between phone and PC** (R62, R63, R65, R66, R100 · owner rule; large)
- Now: Stage 4 can close only when both phones read a full drawer well. In stage 0 the best pair that fits a phone named 6 of 10 single things (the bar is 8) and got 60% of a drawer's lines wrong. A larger model on the PC got about 5% wrong on the lines that were compared, but the PC has no test at all. The test also sets no limit on wrong lines, and with only one model to score, two right lines for a box of thirty things count as 100%.
- **Default:** The phone names single things within about 10 s; the PC reads crowded photos with no time limit, and must find at least a third of the things with at most 1 line in 10 wrong; an online AI key does not count. The larger model has not been scored this way yet: it also wrote about 2 extra lines a drawer that nobody scored, and it failed on 1 drawer of 10 by repeating itself, so it may still miss this test. For you: a full drawer is photographed now and corrected once the PC has read it, or typed on the spot, and you check the list of what is in each test drawer.
- Instead: Keep the test as it is and wait for better phone models, so the first big tidy is typed by hand; or count the online AI key, so reading a drawer needs the internet and sends your photos out, against R15.

**60. Correcting an answer must beat typing it** (R79, R69 · owner rule; small)
- Now: The form for fixing a recogniser's answer is tested against a limit worked out from the form itself, so a slow form gets a slow limit: if the plan predicts 40 taps, 40 taps pass. Nothing compares it with simply typing the list. R69 also says accuracy does not matter for R08, while R65 sets an accuracy bar for it.
- **Default:** The test becomes: correcting the answer takes less time and fewer taps than typing every line by hand, on the typical drawer and on a real one. I would also add one action that clears a bad answer and leaves the empty form.
- Instead: Keep a limit in taps and seconds, but fix it before the layout is drawn: a clear number to design for, but it still does not show that correcting beats typing.
- Needs 61.

**61. Proposals made on the PC reach the phone** (R42, R41, R100; medium)
- Now: Stage 4 lets the PC read photos taken on the phone, but no rule says where its answer goes. Example: the PC reads a drawer you photographed upstairs, and nothing says you can correct the lines on the phone, or that a line you drop there does not come back from the PC. A photo must also belong to an item or a place today, so a photo of a pile with no place yet could not wait for the PC.
- **Default:** Keep open proposals with their photo and sync them like any other record. A proposal settled on one device is settled on both. Only a photo you take to log things is read, and only once unless you ask again; until its lines are settled it may belong to no item or place.
- Instead: Correct each photo only on the device that read it: less to build, but a drawer read by the PC can then be corrected only at the PC.

**62. If no phone model passes, how stage 4 closes** (R65, R19, R62, R100 · owner rule; text only)
- Now: Even with the split test, no model that fits the phone has passed yet: the best pair named 6 of 10 single things by your marks and needs 8. If the next round also fails, stage 4 stays open with no end, although the PC part may work.
- **Default:** This applies only if you accept the split test. Try the phone models once, in one timed round. If none passes, stage 4 closes on the PC's part, and the phone suggests no names of its own until a model passes.
- Instead: Keep stage 4 open until a phone model passes: the goal stays whole, but the stage may stay open for a year or more.
- Only if 59 is a yes. Its text for R19 changes if 72 is refused.

**63. The AI key: when it comes and what it sends** (R78, R100; medium)
- Now: Read word for word, R78 sends every photo once the key is on, also a photo of a whole room that you only wanted to keep. No rule says where the key is kept or what you see when a call fails, and no stage builds it. R78 also counts on a free Gemini key, and Google's terms may ask for a paid one for an app offered in Europe.
- **Default:** Build it in stage 4, as the way to read a drawer on the spot. It sends only the photos you ask about, the key stays on the device where you typed it, a failed call opens the form for typing, and the key's screen says whose terms apply.
- Instead: Build it in stage 9 with the other optional models: stage 4 gets smaller, but until then a crowded drawer cannot be read on the spot.
- Goes with 73.

**64. Which models to try before stage 4** (R62, R63, R65; medium)
- Now: The 8B model that read drawers well is a 5.75 GB download, larger than the PC's 4 GB graphics card, and took about 48 s a photo. A 4B model is about half the size, and by its maker's figures it counts as well. No plan says which models to try next.
- **Default:** Try two 4B models on your PC with the 20 old photos; you mark the answers blind, as in stage 0. For the phone, try a stronger naming model on the PC first, and on the phones only if it names 8 of 10 single things.
- Instead: Keep the 8B model for the PC without a trial: no marking for this trial (you still mark its answers in the deciding round), but a larger download and a slower reading.
- If 67 and 68 are a yes, the PC models run once more for Italian names, so you mark two sets.

**65. No small version of the PC's model on the phone for now** (R76; text only)
- Now: R76 asks whether a smaller version of the model that read drawers well on the PC would fit the phone. It has no default answer, it still says "open for stage 0", which is over, and it names only the Snapdragon 888 phone, while the slower phone sets the bar (R65).
- **Default:** The answer is no, until a model of that kind is measured on both phones. The half-size version (4B) is tried on the PC first.
- Instead: Time the smallest version (2B) on both phones now: a real answer instead of a likely one, but a model of about that size already took 15 s or more per photo on the phone it was tried on.

**66. Test the chosen models on new photos** (R65 · owner rule; small)
- Now: R65 is measured on the same 20 photos that were used to adjust the settings and the instructions. A pass on them says little about a drawer the model has never seen. All 20 were also well lit, so a dark cupboard is untested.
- **Default:** Before the deciding round you take 10 new photos of single things and 5 of crowded boxes, some in dim light, and only those count. The 20 old ones stay for choosing and adjusting.
- Instead: Keep the 20 old photos: no work for you, but the result may look better than what you get on a new drawer.

**67. Recognised names in Italian, tested in Italian** (R65, R68, R100 · owner rule; medium)
- Now: Suggestions must come in the app's language (R82), but every stage 0 score is for English names, and the phone pair picks from a fixed list of 1,356 English ones. With the app in Italian you would get "clothes peg" and retype it as "molletta".
- **Default:** The list of names exists in both languages, and a model that follows instructions is told which one to use. You mark the test photos with the app in Italian, the harder case; the English side of a fixed list is only read through.
- Instead: Judge the names in English only: less work in stage 4, but Italian names stay untested and may break R82.
- Needs 68. The trial in 64 should ask for Italian names too.

**68. When the recognition instructions may change** (R73 · owner rule; small)
- Now: R73 freezes the instructions sent with each photo. But they tell the model to split things by colour, such as "2 x blue rubber band", which you ruled out in R80. A small phone model also did worse with them: about 3 of 10 single things instead of 7. The text itself is in no file of the project.
- **Default:** Keep them closed to tuning, but allow a change that another rule needs, and let a small phone model have its own, chosen once. The text used in stage 0 goes into the public repository, after the publish check, and stays there beside any later one.
- Instead: Leave them frozen as they are: no new scoring, but you would merge lines split by colour by hand, against R80.

**69. Only models with a free licence** (R72, R100; text only)
- Now: R72 accepts any model whose licence lets the app pass it on from a download screen. That lets in models that forbid some uses, for example one that large companies may not use. It also says nothing about models that ship inside the app, and R100 puts the licence check in stage 9, after stages 4 and 5 have chosen theirs.
- **Default:** Accept only free licences, which let anyone use the model for anything. Check each one in the stage that adopts the model, and record it in THIRD_PARTY.md.
- Instead: Allow any licence that permits passing the model on: a few strong small models become possible, but some people would not be allowed to use them.

**70. Who reads expiry dates, and is it checked** (R63, R109, R19, R100; medium)
- Now: Stage 4 is to read expiry dates from labels, but its final check does not ask for it, so the stage could close with no date read. The pair of models that fits the phone cannot read text at all, and no text reader has been chosen.
- **Default:** Choose a small free text reader (OCR) that runs on the device in stage 4. Add R109 to the stage's final check.
- Instead: Let the PC's larger model read the labels: nothing new to choose, but a date appears only after the photo has reached the PC, and nobody has measured how well it reads them.

**71. Where suggested tags come from in stage 4** (R39; medium)
- Now: At stage 4 the app must recognise headphones and suggest tags such as "music" (R06). The model that suggests tags comes only in stage 5, and nothing says how the name "headphones" turns into "music".
- **Default:** In stage 4, offer the tags you already gave to things of the same name, plus a few general ones from a short built-in list. Stage 5 then adds the tags of similar things.
- Instead: Stage 4 suggests names and counts only, and the tags of R06 and R07 move to stage 5: less to build now, but those two scenarios pass only then.

**72. The small recogniser comes inside the app** (R77, R19; text only)
- Now: R77 asks whether the recogniser may be downloaded on first use, and leaves the answer to you. Other rules already say it: the small one ships with the app, which has no size limit (R19), and the larger one is an optional download (R62, R64).
- **Default:** Drop R77: the small recogniser stays inside the phone app, as R19 says. Add the larger one to the downloads R19 lists.
- Instead: Download the small recogniser on first use: the app's download gets about 138 MB smaller, but the first recognition needs the internet.

**73. Name the AI key as the one exception** (R64, R16; text only)
- Now: R64 says every model runs on the device, and R16 says the app's data stays off Google's servers. Both are untrue once you turn on an online AI service with your own key, for example Gemini (R78).
- **Default:** Name the key as the one exception in both rules: only a photo you have recognised by that service leaves your devices. Nothing changes in the app.
- Instead: Leave both rules without an exception and drop the AI key: no photo ever leaves your devices, but the phone cannot read a crowded drawer on the spot.

**74. The recogniser's list of names must be able to grow** (R68; text only)
- Now: R68 wants a recogniser that is not tied to a fixed set of names. Its reason only shows that one old set of 80 names is too short, and its test passes any model that happens to know the word "headphones".
- **Default:** Say that the list of names can grow without training the model again, and test it with one new name. New names come with an app update, not from you.
- Instead: Leave the test at "headphones" only: less to check, but a model that can never take a new name would pass.

**75. No Windows widget in v1** (R89, R87; text only; before stage 3b, or stage 7 if you refuse 19)
- Now: R89 asks what the PC should have in place of the phone's home-screen widget: a tray icon, a startup window or nothing. It has no default answer, so the stage that builds the widget would have to stop and ask.
- **Default:** Nothing in v1. You open the PC app for a task, and the app's photo browsing, built in the same stage as the phone's widget, will show your things there.
- Instead: A tray icon that shows one stored thing a day: a reminder on the PC too, but one more thing to build and keep working.
- Settles R89 also for 19.

**76. The small language model waits for stage 9** (R63, R67, R100; text only; before stage 9)
- Now: Stage 0 was to time a small language model on the two phones that set the bar, and that was never done. One was tried, on the old phone only: it broke the answer's format, or took 6 to 27 s and picked the first tags in the list. Stage 9's test for such a model, "measurably improves a scenario", names no measure, so any small gain passes.
- **Default:** Choose and try the model in stage 9, with a measure we agree on first; tag suggestions come from your own tagged things, as R63 already plans. The record will say that stage 0 closed on 2026-11-25 without this timing: tell me if the date is wrong.
- Instead: Drop the language model altogether: less to build, but a new parent tag gets no suggested name.

**77. Splitting a dictated list without a language model** (R63, R100; small; before stage 8)
- Now: Stage 8 must turn a dictated list of ten things into ten items. R63 gives that job to the small language model, which is optional and comes only in stage 9.
- **Default:** Split the list with plain code at pauses, commas and the words "and" and "e". "Salt and pepper" would then become two lines, which you can fix by hand.
- Instead: Bring the small language model into stage 8: it may split unusual sentences better, but it is one more download, and the one tried in stage 0 was slow and unreliable.

### Backups and sync

You asked for these to come after the rest. 78, 79, 81, 82, 84 and 86 are due just before your real data goes in, which is in stage 3b if you accept 19 and 23. 80 and 83 are for stage 5; 85 and 87 can wait.

**78. Restore a backup at any time, from Settings** (R61, R100; medium; before your real data goes in)
- Now: Settings offers "Restore a backup…" only after the app's data file was damaged. Example: the phone is lost, you install the app on a new one with no sync folder, and no button loads your backups. The backup files are good, but the app gives no way to read them.
- **Default:** Show "Restore a backup…" in Settings at all times, under the backup folder, and say when it is done or why it failed. This can wait until just before real data goes in, but not longer.
- Instead: Leave it until the Backup and restore screen is built: no work now, but until then a lost phone cannot be brought back from a backup.

**79. Make a backup only when something changed** (R60; medium; before your real data goes in)
- Now: The app makes a backup every day, also when nothing changed, and keeps the last 7. Example: you move fifty items to the wrong place and notice it 8 days later. All 7 backups are from after the mistake, even if you changed nothing else. Each one also holds every photo again.
- **Default:** Make a backup only when something changed since the last one, and let Settings say that nothing changed since. The 7 kept then reach further back when there are days without changes; in weeks when you change something every day they still cover only 7 days. This can wait until just before real data goes in.
- Instead: Keep one every day as now: no work, but a mistake noticed after a week is in every backup.

**80. A stage for manual export and roll back** (R60, R61, R100; medium; before stage 5)
- Now: R60 promises an export by hand and R61 a roll back to a backup. No screen offers either one. Stage 1 lists "backup and export", but it closed with only the inner part built, and no later stage lists the screen. Example: you move fifty items to the wrong place by mistake, and you cannot go back to yesterday's backup.
- **Default:** Put both on the approved Backup and restore screen and build it in stage 5, drawn and approved by you first. It can wait until after real data goes in: a daily backup is the same file as an export, and you can copy one by hand to keep it.
- Instead: Drop the export by hand and build only the roll back: less work, but R60 loses a promise and keeping an older copy stays a job for the file manager.
- Goes with 78.

**81. Say when changes wait because of a wrong clock** (R54; medium; before your real data goes in)
- Now: A change dated more than a day ahead of this device's clock is put aside until the clock catches up. That protects your data, but nothing tells you. Example: the PC's clock is 3 days behind. The phone's changes stop arriving on the PC, and Settings still says "Synced today".
- **Default:** Keep the protection, write it in R54, and show a line under the sync folder in Settings while changes wait. This can wait until just before real data goes in.
- Instead: Say nothing, as now: no work, but a wrong clock looks like a sync that stopped working, with no hint why.

**82. A restore near day 30 can be lost** (R152; small; before your real data goes in)
- Now: The trash promises that an item can be restored for 30 days. Example: on day 29 you restore an item on the phone, and the PC syncs on day 30, before that change reaches it. The PC deletes the item for good, and then the phone loses it too, with its photos and without a word.
- **Default:** With a sync folder, delete for good 7 days later than now, while the trash still stops offering the item after 30 days. This can wait until just before real data goes in.
- Instead: Leave it as it is: the case is rare and there is no work, but the item is lost although it was restored in time.
- Changes the same row of R152 as 100; this one is applied first.

**83. A backup does not bring back what was deleted for good** (R61; text only; before stage 5)
- Now: R61 does not say what a backup cannot bring back. Example: you delete a place, or empty the trash, and regret it the next day. Yesterday's backup still holds it, but neither a restore nor a roll back brings it back. The same is true for a photo or a field you deleted, and for a tag you took off an item: if you take a tag off fifty items by mistake, a roll back does not put it back.
- **Default:** Keep it so, write it in R61, and let the roll back screen say it before it starts. This can wait until that screen is designed.
- Instead: Let the roll back, the deliberate action, bring these things back as new changes: places and tags, which have no trash, get a way back, but the sync needs more work and more tests.
- Goes with 80.

**84. Earlier values are not in the backups** (R52, R60; text only; before your real data goes in)
- Now: R52 says an item's earlier values are kept for as long as the item exists. A backup does not hold them. Example: the phone's data file is damaged and you restore a backup. The items are back, but their earlier values are gone.
- **Default:** Leave earlier values out of the backups, say so in R52 and R60, and remove the open point from the register. This can wait until just before real data goes in.
- Instead: Put the earlier values in the backup too: they survive a restore, but the backup format changes and the work is medium.

**85. Earlier values of places and tags cannot be seen** (R54, R61; text only)
- Now: R54 says that a value replaced by a sync can be restored. Only the Item page shows earlier values. Example: both devices rename the same drawer. One name wins, the other is kept, but no page shows it. The same is true for a tag's name and for a place's fields.
- **Default:** Say this plainly in R54, and note the button for the Place page as an idea for after v1. It can wait: the app keeps these values meanwhile, so nothing is lost.
- Instead: Give the Place page the same Earlier values button in v1: places keep the promise too, for a drawing to approve and a medium build on phone and Windows.

**86. A later edit brings a deleted thing back** (R59; text only; before your real data goes in)
- Now: R59 says that something deleted for good never comes back. In the app, an edit made after the deletion brings it back. Example: you delete a place on the PC, then change its notes on the phone before the two sync. The place comes back with its name and notes only: the things the deletion moved out stay where they went, and its photos, tags and field values are gone for good on both devices.
- **Default:** Keep what the app does, because the later edit wins everywhere else too (R54), and correct R59. It can wait until just before real data goes in.
- Instead: Let a deletion always win: deleted things stay deleted, but the edit made after it is lost and the sync code changes a little.

**87. Sync code: own copy or shared library** (R58; text only)
- Now: R58 says that after stage 1 you decide whether the sync code becomes a library shared with the earlier app. Stage 1 closed on 2026-11-26, and the question was never answered. No list keeps track of it.
- **Default:** Keep Chatelaine's own copy, which already differs from the earlier app's (for example, it repairs places that end up inside each other). It can wait, because nothing depends on it.
- Instead: Make a shared library: a fix is written once for both apps, but the two copies must first be brought together and every change tested in both.

### Shopping and the other modules, before stage 10

Contradictions only, as you asked; nothing is redesigned. None of these is needed before stage 10.

**88. Usage rate needs a record both devices share** (R110; medium)
- Now: R110 says the usage rate comes from what is already recorded. The only record of use is R52's history: each device keeps its own, with the last 50 changes per field, and backups leave it out. If you lower the rice on the phone for a month, the PC shows no rate, and a restored phone starts from nothing.
- **Default:** The app keeps a small dated record of each use by itself, and that record syncs and is in backups. You still log nothing extra.
- Instead: Let each device work out its own rate from its own history: no new record to build, but the two devices disagree, a restore loses the rate, and rice bought again may start with no rate, although R143 says that it keeps it.

**89. Do both devices share the module switches?** (R118, R128; medium)
- Now: No rule says whether turning a module on counts for one device or for both. Today every setting belongs to one device. If Shopping is on for the phone and off for the PC, finished rice would be a wish on one and an item at zero on the other, although it is one record.
- **Default:** Share the module switches, the savings export, the bag prices, and which items warn you before they run out and how many days before. Both devices then show the same things. Turning Shopping off on the PC then also closes the phone's open receipt, as R142 says. Only the receipt folder stays separate on each device.
- Instead: Keep the switches per device, as settings are today: nothing to build for the sync, but the same item can show in two different ways, and the savings offer appears once on each device.

**90. How a pinned store list opens** (R131, R137, R127; text only)
- Now: R131, in your own words, opens a pinned list in edit mode every time. R137 says every list opens ready to tick, and that editing starts only from the edit action. If you close the weekly list between two shelves and open it again, one rule shows the edit mode and the other shows the list to tick.
- **Default:** A pinned list opens in edit mode only when a new run starts: from the day after its last receipt until you confirm it. The rest of the time it opens ready to tick.
- Instead: Open every list ready to tick, pinned ones too: one simple rule, but each week you must press Edit before you adjust the run.

**91. Skipping an entry on a pinned list for one run** (R131, R137; small)
- Now: The rules do not say if unselecting an entry on a pinned list is for one run or for good. Read word by word, it is for good. If you skip milk this week, it leaves the weekly list and you must find it again next week.
- **Default:** Unselecting skips the entry for this run only, and it is selected again at the next one. Only removing it takes it off the pinned list.
- Instead: Unselecting takes the entry off for good: one action less, but something you skip once must be added again by hand.
- Goes with 90.

**92. Ticking on the shopping list when a store list exists** (R130, R127, R138; small)
- Now: R130 says what a tick does only when it is made on a store list. R127 also lets you tick on the shopping list and choose the store. If you tick cookies there at store A, no rule says whether A's own list still shows them to buy, or where you can untick them.
- **Default:** A tick on the shopping list counts as a tick on that store's own list too. That list then counts as used: unless it is pinned, it is put away at the end of the day, and what is not ticked stays on the shopping list. The ticked entry stays visible until the receipt closes, so you can untick it.
- Instead: Keep the two lists apart: simpler to build, but A's list still shows the cookies to buy, so they can be bought twice.

**93. Where a wish goes when you take it off the list** (R137, R152; small)
- Now: No rule says where a wish goes when you remove it from the shopping list, or how a wish is deleted. Finished rice is a wish that keeps its photo, place, minimum stock and prices. If you take it off the list because you do not need it this week, nothing says that those facts are kept.
- **Default:** A wish removed from the shopping list goes to the wish list. A wish deleted from there goes to the trash for 30 days, like an item.
- Instead: Removing a wish deletes it after a question: the wish list stays short, but the rice loses its photo, place and minimum stock.
- Follows 47: a wish is deleted with or without a question, as an item is.

**94. Finished consumables while Shopping is off** (R142, R143; small)
- Now: Rice that reaches zero while Shopping is off stays in Inventory at zero. Rice that finished while Shopping was on is already a wish, so turning Shopping off hides it. It is then in no place, and if you log the next pack you make a second rice.
- **Default:** While Shopping is off, those wishes show again as items at zero. They become wishes again when Shopping is turned on.
- Instead: Hide them with the other Shopping records: less to build, but the rice and its facts cannot be reached until Shopping is on again.
- Goes with 93.

**95. Old expiry date on a product bought again** (R143, R44; small)
- Now: A finished consumable comes back with everything it had, and that includes its expiry date and its opened-on date. Milk that finished after its date comes back marked as expired, although the new carton is fresh.
- **Default:** Clear the expiry date and the opened-on date when it is bought again. The months after opening stay, since they belong to the product.
- Instead: Keep the old dates and let the user correct them: nothing is lost, but fresh food shows as expired until you do.

**96. Bought again, but its place was deleted** (R117; small)
- Now: When you delete a shelf, R152 moves its items to the place that held the shelf. R117 says that finished rice bought again becomes unplaced if its shelf was deleted. So rice with 1 g left moves with the shelf's items, and rice at 0 loses its place.
- **Default:** Finished rice goes where the shelf's other items went. It is unplaced only when there is no such place.
- Instead: Leave it unplaced, as R117 says now: nothing to build, but you must place the rice again by hand.

**97. Receipts that close by themselves with no category** (R126, R124, R139; small)
- Now: With the savings export on, closing a receipt asks for missing categories. A receipt also closes by itself at the end of the day, or when Shopping is turned off, and then nobody can answer. You tick three things, turn the export on and go home: at midnight the receipt closes with three lines that have no category, although R126 says every exported line has one.
- **Default:** The receipt closes, but its file is not written yet. Shopping shows it flagged, and the file is written once each line has a category. If it closed because Shopping was turned off, it waits unseen until Shopping is on again.
- Instead: Write the file at once with the category missing: nothing waits, but the savings app gets a line it cannot file, which R126 exists to prevent.
- Goes with 98.

**98. Savings export with no folder, or a failed write** (R139, R128; small)
- Now: Saying yes to the savings offer turns the export on, but nothing asks for the folder that receives the receipts. No rule says what happens when that folder is missing or refuses the file. Your first receipt could close and never reach the savings app, without a word.
- **Default:** On the phone, turning the export on asks for the folder, and without one it stays off. The PC writes no receipts, so it asks for no folder. A receipt that cannot be written, for example because no folder is chosen yet, is kept. Shopping says so at once, and the app tries again later.
- Instead: Let the export be on with no folder and keep the receipts until one is chosen: one question less at the start, but you may think that receipts are being sent.
- Goes with 89.

**99. Deleting a store that has an open receipt** (R141; small)
- Now: R141 says that past receipts keep a deleted store's name. It says nothing about a receipt that is still open there. You could delete a store on the PC while the phone has a receipt open at it.
- **Default:** The open receipt closes, as it does when Shopping is turned off, and keeps the store's name.
- Instead: Refuse to delete a store while a receipt there is open: safer against a slip, but the PC cannot always know that one is open on the phone.

**100. Deleting an item that is on an open receipt** (R152, R124; text only)
- Now: The design register still asks what a trashed item's list entries show, but R152 already answers it: they are hidden and come back with the item. One case is still open. If you tick batteries and then delete the item before the receipt closes, no rule says whether the line stays, because R152 speaks only of past receipts.
- **Default:** The line stays, because you paid for it. The old question leaves the register and the trash record.
- Instead: Take the line off the receipt with the item: the receipt matches what you own, but its total no longer matches what you paid.

**101. Getting a deleted module tag back** (R151; small)
- Now: Pantry makes the tag "consumable" only the first time it is turned on, and R152 lets you delete that tag. After that, turning Pantry off and on does not bring it back, so no item can be a Pantry item again.
- **Default:** Turning the module on makes its tag whenever there is none. The tag comes back empty: you put it on your things again, and each then shows its earlier values. Two cases are left for the module's design: you already have your own tag with that name, or the other device has not yet heard that the tag was deleted.
- Instead: Do not let a module's tag be deleted, only renamed: nothing to bring back, but R152 now says that it can be deleted after a warning.

**102. Which unit a mixed comparison uses** (R144; small)
- Now: R144 says that all rows under one tag use the same unit, but not which one. Under "cookies", two packs have a weight and one box is known only as 20 pieces. The example uses €/kg and never says why.
- **Default:** Use the unit that most rows have an amount in. If two are equal, weight comes first, then volume, then pieces.
- Instead: Let the user choose the unit above the comparison: always the right one, but it is a new control on that screen.

**103. How a discount is worked out and rounded** (R135; small)
- Now: R135 gives one example: three packs under "3 x 2". It does not say what four packs cost, or when a percentage is rounded. Three packs at 1,99 € with 25% off cost 4,47 € if each pack is rounded and 4,48 € if the line is rounded, and one cent is enough to miss the bank's row.
- **Default:** "3 x 2" charges two packs for every full three, and the packs left over cost the full price. A percentage comes off the line's total, rounded once to the cent.
- Instead: Also let the user correct the line's total to match the till: it always fits the bank, but it is one more field at the tick.

**104. Opened cosmetics on the expiration timeline** (R153; text only)
- Now: The timeline lists only items with an expiry date. A face cream that says only "12M" gets a last day once it is opened, and R99 can send a reminder for it, but the timeline does not show it.
- **Default:** List every item that has a last day, also when that day comes only from the opening date and the months after opening.
- Instead: Keep the timeline to printed expiry dates only: the rule stays short, but the app reminds you of a cream that its own timeline does not show.

**105. Is there no importer in all of v1?** (R106 · owner rule; text only)
- Now: R106 says that stage 1 has no importer for existing inventory data. Stage 1 is closed, so the rule no longer limits anything. Read today, it does not say whether a later stage may add one.
- **Default:** Say that all of v1 has no importer. The reason is still true: there is no data to import.
- Instead: Add an importer to stage 11's list: useful if you ever move data from another app, but it is work with no data to use it on today.

**106. The PC does not tick items as bought** (R21 · owner rule; text only)
- Now: R21, in your own words, says that the PC does everything except taking photos and dictation. R140 says that the PC edits lists but does not tick items as bought. It names R21 as the source, but R21 does not say it. You decided "the PC does not tick" on 2026-11-24, and R21's text is newer (2026-12-12).
- **Default:** Add ticking to the exceptions in R21. What R140 says about ticking stays.
- Instead: Let the PC tick too, as R21 reads now: you could tick at the desk something you forgot in the shop, but one payment could then be split into two receipts, one on each device, and R140 must change.
- 129 adds something else to R140; the two do not clash.

**107. What "pantry stock is used first" means** (R98 · owner rule; text only)
- Now: R98 says that pantry stock is used first when Pantry is on, but no rule says what the app does about it. The nearest rule is R112: with Pantry on, the shopping list shows the Pantry stock.
- **Default:** The list only shows the stock, so you can use what is at home before you buy more. The app does nothing else.
- Instead: Make it a question: when you add something that Pantry still has, the app asks if you want to use that first. It can save a purchase, but it is one more question each time.

**108. Nothing records when a promotion ends** (R120, R135 · owner rule; text only)
- Now: The glossary says that the price book keeps promotions "and their end dates", but no rule records an end date. R120 names "a promotion ending" as a notification that is not in v1, and its reason speaks only of shop websites and of R03. R03 bans reminders you did not ask for, not every notification.
- **Default:** Take the end dates out of the glossary, and give R120 the true reason: no promotion's end is recorded, so the app cannot warn about it.
- Instead: Record an end date, which you can leave empty, when you mark a discount: the price book can then show until when an offer holds, but it is one more field at the tick.

### Wording only: one yes covers them all

The rules here contradict the app, each other or the record. Nothing you use today changes, except one sentence in a question (117). Five settle details of modules that are not built yet: 111, 127, 133, 134 and 138.

**109. R44's check: web links, dates and numbers** (R44). R44 says a web link opens in the browser, but its check never tests that, so nobody saw that it did nothing. The check also says nothing about dates and numbers in the app's language: in Italian a date showed as 2027-03-31. Both are fixed in this pass. → Add the missing sentences to R44's check, so these faults cannot come back unseen.

**110. R86's check names a prompt that cannot appear** (R86 · owner rule). R86's check allows one prompt in a week of default use: the offer of R128. That offer can never show there, because Shopping is off by default. The photo question of R31, which you approved, would fail the same check. → Change only the check. Your rule stays as you worded it.

**111. R46 and R33 leave out fields on places** (R46, R33). R46 says a field goes on items and wishes. R44 also puts fields on places, and the app does that: a field on the tag "wearable" also shows on a place with that tag. R33's list of what a place carries leaves fields out too. → Add places to both rules. Nothing changes in the app today. Once Wardrobe and Pantry are built, a place tagged "wearable" or "consumable" shows their fields too, such as laundry or minimum stock.

**112. What deleting a top-level place does** (R152). R152's table does not say what happens to a top-level place that is not a site, such as a garage outside any house, although the app handles it. The check says deleting a site "leaves its items unplaced". That sounds like every item in the house, but only the items directly in the site lose their place. → Add the missing row and make the check exact. Nothing changes in the app.

**113. Checks that never test their own rule** (R28, R32, R34, R42). Some checks only name a later scenario. R28's check waits for stage 4 and never tests the split, which is already built. R32's waits for the map of stage 6, R34's never tests a tag on a place, and R42's never tests a discarded proposal. → Let each check test its own rule and keep the later scenario beside it. Nothing changes in the app.

**114. Items, places and sites said exactly** (R111, R33). R111's check says "a drawer cannot be saved as an item". The app cannot know what a name means, and an unused drawer may well be an item. R33 says places differ only in size, but a site is also treated differently, and the glossary calls a site "a house" while New place offers a garden or an allotment too. → Correct the three texts. Nothing changes in the app.

**115. Put what Search matches into a rule** (R81). R81 only says that searching a parent tag also finds its sub-tags. That every word counts and that accents are ignored stands only in the plan's stage 3 row and in a design record. Once stage 3 closes, no rule protects the job you do most often. → Copy today's behaviour into R81, with the pickers, which ignore accents too since this pass.

**116. Built-in names that change with the language** (R82). R82 names tag kinds and starter place names as the built-in names that follow the language. The preset fields (such as expiry date), the ready-made ones (such as brand) and the built-in units do so too since this pass. → Name them in R82.

**117. "It holds no values" when only the trash does** (R152). Deleting a field says "It holds no values" when the only items that have one are in the trash. If you then restore such an item, its value is gone. → In that case say: "Only items in the trash have a value." / "Contiene valori solo per oggetti nel cestino." This one is a small change in the app, not only in a rule.

**118. Four reference apps were walked, not seven** (R91, R100). R91 speaks of the walked reference apps as if all seven had been walked, and so does R100's stage 0 row. The purpose map did too, until this pass. Four were walked; the other three were only read as source code. R91 also leaves out one step of the recall score: a scenario an app cannot do counts against it. Without that step two of the other apps change places, but Chatelaine's three plans keep their order and stay above all of them. → Say it as it was done. This needs no new scoring; 45 and 138 do.

**119. The check on borrowed code cannot exist as written** (R23). R23 asks for a script that finds every file taken from your earlier app. That app is private, so nothing in this repository can show where a file came from. The hand-made list gave a wrong path for one file; this pass corrected it and added a script to CI that checks that every listed file exists. Nothing checks the licence notices yet. → Ask for what a script can check: the listed files exist, which it does now, and no file carries another project's licence notice. You confirm once, before release, that the list is complete.

**120. The offline rule can be checked today** (R15). R15's check needs every scenario from R05 to R11, and R10 comes only in stage 6. Until then nothing held the promise. Since this pass, CI looks at every build that the phone app asks for no internet access (`noInternetPermission`), because a new library could add that without anyone noticing. → Make that check R15's, until the first optional use of the network. The network test comes later, with that use.

**121. The online AI services passed on names only** (R78). R78 says the online AI services pass the bar of R65 widely. The figures behind that are only about naming, and only for 16 of the 20 photos; their time per photo was not recorded. R65's own Evidence line says so since this pass. → Say only what was measured. Nothing changes in the app.

**122. Two statements that do not match the record** (R74, R75). R74 takes its limit of 15 lines from R73, which names no such number. R75 says more light would help the recogniser, but all 20 test photos were well lit, so nobody tested that. → R74 states the 15 lines itself, and R75 says that light is untested. Nothing changes in the app.

**123. Three rules get a check of their own** (R70, R71, R83). R70, R71 and R83 are checked only through a stage's final check or another scenario, so a part of them could be missing and nobody would notice. Example: R83 promises a map that draws itself, with blocks you can move, but its check, R10, asks only for a map and a search filtered by place. → Add one line to each check. What the app does stays the same.

**124. The device's id and a new phone** (R59). R59 says to keep the device's id file out of Android's cloud backup, but R16 has already turned that backup off. The real case is a direct transfer to a new phone. The app already leaves the id out there, but no rule asks for it. → Name the direct transfer in R59, as the app already does. It can wait.

**125. Prices and receipts outlive their item in sync** (R118). R152 says that prices and past receipts stay when an item is deleted for good. R118 says they sync "like every other record", but today the sync drops records that belong to a deleted item. Example: built that way, the price of a deleted item would be missing on the other device and after a restore. → Add one sentence to R118, so that stage 10 builds it right. Nothing to build now, and it can wait until stage 10.

**126. The reason for no app lock covers only the phone** (R104 · owner rule). R104 says that the phone's own lock protects the app. The same data is also on the PC, in the sync folder and in the backup folder, and the files in both folders are not encrypted. The decision does not change, only its reason. → Name the PC, the sync folder and the backup folder in the reason too.

**127. Run-out day: bananas match two rows** (R148). Bananas are bought by weight and counted in pieces, so both rows of R148's table match them, and the two rows give different days. The second row is meant for things like a piece of cheese. It also needs the tick and the weight, which exist only with Shopping on, and "every Pantry item" is not true for an item with no use yet. → Keep the second row for things counted as one piece, such as cheese. Bananas follow the first row, and so does the cheese while Shopping is off.

**128. What unticking cannot undo** (R138). R138 says that unticking reverses everything the tick did. A tick at store B also ends the open receipt at store A, and R124 says a closed receipt never changes, so unticking cannot open it again. R138 also sends every correction to the savings app, but you can use Shopping without one. → Name the one thing that unticking does not undo, and speak of the savings app only when the export is on.

**129. Only a receipt's own device writes its file** (R140). R139 says that each closed receipt is written to the folder, and receipts sync, so the PC could write the phone's receipts too. R140 says that a receipt belongs to the device it was opened on, but not that only this device closes it and writes its file. → Say it in R140. A phone that is replaced while a receipt is open is a rare case; it is noted in the design register for stage 10.

**130. Shopping at A, then B, then A again** (R124). R124's check says that items ticked at one store on one day make one receipt if nobody closes it. Its Rule says that a tick at another store ends the receipt. If you tick at A, then at B, then at A again, you get two receipts at A, so the check fails. → Add the missing condition to the check. The rule itself does not change.

**131. Two checks test a re-export that does not exist** (R123, R124). The checks of R123 and R124 test what happens when a closed receipt is exported a second time. No rule offers that: R139 writes each receipt once, when it closes. Nobody could run these checks. → Replace them with checks that can be run on what the rules promise.

**132. A finished consumable that has no category** (R126). R143 puts finished rice with no category on the shopping list, flagged, "as R126 says". R126 does not say it: there, a wish with no category cannot be added to the list. The two rules cannot both hold. → Name finished consumables in R126 among the entries that show flagged. They still cannot be ticked until they have a category.

**133. Things sold singly, with no pack** (R134, R123). R123's own example sells two batteries with no pack, but its table defines the quantity as "the number of packs bought". R134 allows only a pack's price or a price per kg or l, so the price book has no way to hold batteries at 2,99 € each. → Let the price book hold a price for each single thing, and let the quantity count single things too. The receipt file does not change, since its example already works this way.

**134. Weight from a label with a discount** (R145). R145 works out the weight from the price on the label, but it forgets a discount you marked. Bananas at 2,09 €/kg with 30% off and a label of 1,27 € give 608 g, while you bought about 865 g. The wrong weight then goes into the receipt and the Pantry stock. → Take the marked discount into account in both directions, from label to weight and from weight to price.

**135. Wishes carry tags, and some keep photos** (R34, R41, R143). R143 says that the wish of a finished consumable keeps its tags and its photo. R34 gives tags only to items and places, and R41 says that a photo belongs to an item or a place. By those two rules, the wish for the rice could keep neither. → Add wishes to both rules, and say that the wish keeps the item's id. How this is stored is left to stage 10's design.

**136. What takes an entry off a pinned list** (R131). R131 says that an entry leaves a pinned list only when you remove it. R152 also takes it off when its item is deleted for good. If you empty the trash with an old shampoo in it, the shampoo leaves the weekly list too. → Name the second case in R131.

**137. Three references in the shopping rules are wrong** (R121, R149, R123). Three small texts do not match what they point at. R130 cites R121 for price differences between two stores, but R121 speaks only of the price paid against the saved price. R149 cites R37 for "several tags", which R34 says, and R123 lists the form of the ids as not checked, while R58 fixes it. → Correct the three texts. Nothing changes in the app.

**138. The savings category belongs on the Item page** (R125, R126). The purpose map puts "give items and wishes a savings category" on Settings. R125 makes the category a field of each item and wish, and the map's own data says "item editor, shopping list". Stage 10 would look for it on the wrong screen. → Move it to the Item page, then score the map again and write its page again with the tool. You approved both rows on 2026-11-25, so this needs your yes.

## Found late, and what is left

Six older faults found on 2026-12-26, while the failure in CI was looked into, are fixed (in "Fixed": "What fails as its screen is left"). What stays as it was:

- **Tags, the Places list and the trash.** A change that fails there just as you leave shows only when you open that screen again, and in the Places list and the trash only within ten seconds.
- **A place's page** does not come back as an item's does: the line at the foot names the place, but what was typed is lost.
- **An open sheet or photo.** When Move here or Delete photo fails, the sheet or the photo stays open and says nothing: the line is behind it, and shows once it is closed. The marking screen's picker, the new field's form and, since 2026-12-30, Add in a place's sheet do say it.
- **Not tried on a real phone:** the line at the foot, and its place above the phone's own bar.

- **Default:** leave the first three until after stage 3's walks: each needs a save that fails.
- Instead: cover them in the same way now.

## `tools/publish_check.py` (shared copy: reported, not changed)

- It passes with "0 findings" when the private word list is missing, with a note that is easy to miss. The list is missing on the PC this pass ran on. See 16.
- `--install-hook` was run in this clone, which had no hooks, so commits here were made with the check on, without the word list.

## Withdrawn

- "On Windows the keys go dead after the question that deletes a place's photo": its test passed before any fix. The same fault was real on Search, Fields, Tags, Settings, Trash and an item's photo, and is fixed there.
- Findings whose test passed before the fix were dropped as the work went on; their tests stayed where they guard something.
- Two drafted entries were merged into others that say the same: the stage after stage 3 (now 19) and fields on places (now 111). A third, where stores are managed, waits for the design of Shopping and is in the design register, Stage 10.

## Not reviewed

- Anything that needs a real phone or a person: the camera, TalkBack's voice, the time a sync takes on the phone, the system's file window on Windows, and how the recognition models behave. The walks in `docs/evidence/stage3-walk.md` cover the first four.
- The Windows app was used on made-up data on 2026-12-26, in Italian and in English, with mouse and keyboard: adding, renaming, moving and deleting an item, its count, tag, date and web link, Places, Fields, Settings, the trash, and closing with a note half typed. Not tried there: photos, marking them, the two folders, and the web link's Open, which starts the browser (tests cover it).
- No person has read the Italian yet: `docs/design/sentences.md` was proofread by the readers named under Fixed, and still waits for the owner.
- Section 10 of `SPEC.md` (Shopping) was read for contradictions only.
- The usual second sweep, which goes through the repository in small pieces, was not run: the readers covered the same ground with whole files.
- The scorers and the working mockups, which stay outside the repository; the approved pages are in `design/`.
- Data safety and sync were read, and what was broken was fixed, but new tests there are few: stage 1's round trips do not yet run in full on Android (`docs/design-register.md`, Sync).
