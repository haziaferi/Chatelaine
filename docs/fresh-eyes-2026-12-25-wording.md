# Fresh-eyes pass, 2026-12-25: the exact new wording

For each entry of `docs/fresh-eyes-2026-12-25.md`, under the same number: what its default changes, and the text before and after. The owner answered on 2026-12-27, the day `DATE` stands for; the answers that differ from the text here are in that file, under "The owner's answers". In a table, a changed row is given whole. After a change to `SPEC.md`, the rule's Since line becomes `DATE · owner · approved default`, its history gets a row, and the rule index and the acceptance list are written again. After a change to a text of the app (entries 4 to 8 among them), `docs/design/sentences.md` is written again, since `SentencesTest` compares it with the app.

## 1. Link fields that no screen can fill in

**R44 Values, link row**

Now:

````text
| link to an item or place | one or several, set per field |
````

Becomes:

````text
| link to an item or place | one or several, set per field; each shows by name and opens when tapped |
````

**docs/design/fields.md Functions, "Not drawn"**

Now:

````text
, the link field's picker (R44, read as text until it exists)
````

Becomes: nothing, it goes.

**docs/design/fields.md, new decision 10**

New:

````text
| 10 | Filling in a link field | on an item's or a place's page the field shows each thing it points to by name, a tap opening it and ✕ taking it off, then "Add link…" (a field with one pick: "Change…"). It opens the place picker (`docs/design/place.md` decision 7) for places and the marking screen's item finder (`docs/design/camera.md` decision 9) for items; a link field takes both. Drawn and approved before it is built (R93) |
````

**docs/design/fields.md decision 3**

Now:

````text
items or places, and "Several picks", for a link, R44
````

Becomes:

````text
"Several picks" for a link, which takes items and places alike, R44
````

**docs/evidence/stage3-walk.md, walk on the phone, the Fields row**

Now:

````text
The link cannot yet: no screen fills one in (`docs/fresh-eyes-2026-12-25.md`)
````

Becomes:

````text
The link shows the names of what it points to, and a tap opens one
````

## 2. When the app asks if a photo is outdated

**R31 Rule**

Now:

````text
Only the user raises it: after a saved change to an item, or to a place's contents, that has a photo, the app asks whether the photo still shows it, and an answer that it is outdated raises the flag.
````

Becomes:

````text
Only the user raises it: after a saved change that can make a photo wrong, the app asks whether the photo still shows it, and an answer that it is outdated raises the flag. For an item's photo that change is a new count or a split; for a place's photo it is an item or a place added to it, or moved into or out of it, on any screen. No other change asks, and neither does taking an item out for a while (R30). The app asks at most once per photo in a visit to a page, and never about a photo added in that visit, a photo already marked outdated, or the photo an item was just marked on (R41).
````

**R31 Acceptance**

Now:

````text
After a saved change to an item, or a move into or out of a place, that has a photo, the app asks whether the photo still shows it; answering that it is outdated raises the flag; a new photo, or “Still right” on the flag's line, clears it.
````

Becomes:

````text
On an item with a photo, changing its count asks once; changing its name, notes, tags, fields or place does not. Adding an item to a place with a photo, or moving one into or out of it, from the item's page or in bulk from Search, asks about that place's photo. A second change in the same visit, a photo added in that visit and a photo already marked outdated bring no question. Answering that it is outdated raises the flag; a new photo, or “Still right” on the flag's line, clears it.
````

**docs/design/place.md decision 10**

Now:

````text
after a saved change to a place with a photo: a card right under the photo
````

Becomes:

````text
after something is added to a place with a photo, or moved into or out of it (R31): a card right under the photo
````

**docs/design/item.md decision P14**

Now:

````text
after a saved change to an item with photos: a card right under the thumbnails
````

Becomes:

````text
after a new count, or a split, of an item with photos (R31): a card right under the thumbnails
````

**docs/design/search.md decision S3**

Now:

````text
one question for the whole move, shown once Undo's time is over: "Do the photos of Scale remover and Sponges still show them?" (names up to 3, else "of 4 moved items") / Still right · Retake them. "Retake them" raises the outdated flag on each (R31). Build: asked only about moved items that have a photo, and not at all when none has
````

Becomes:

````text
one question for the whole move, shown once Undo's time is over, about the photos of the places the items left and entered: "Do the photos of Chest of drawers and Closet still show what’s in them?" (names up to 3, else "of 4 places") / Still right · Retake them. "Retake them" raises the outdated flag on each (R31). Not asked about the moved items' own photos, and not at all when none of the places has a photo. A single Move… on the Item page asks the same, where that page's photo question sits
````

**docs/design/search.md Stage 3 strings, `photosStillRight`**

Now:

````text
Do the photos of %s still show them? (2: "A and B"; 3: "A, B and C"; more: "of %d moved items")
````

Becomes:

````text
Do the photos of %s still show what’s in them? (1: "Does the photo of A still show what’s in it?"; 2: "A and B"; 3: "A, B and C"; more: "of %d places"). Italian: Le foto di %s sono ancora giuste? (1: "La foto di A è ancora giusta?"; more: "di %d posti"); for one place the answer is singular too: "È ancora giusta"
````

## 3. Closing Search's photo question

**docs/design/search.md decision S3, added at the end**

New:

````text
A ✕ closes the question without an answer: no flag changes, and it is not asked again for that move
````

## 4. Search's hint is cut off

**ItStrings.kt `searchPlaceholder` (docs/design/search.md Strings); the old text becomes the spoken label**

Now:

````text
Cerca oggetti, etichette o posti
````

Becomes:

````text
Cerca oggetti, posti…
````

**EnStrings.kt `searchPlaceholder` (docs/design/search.md Strings); the old text becomes the spoken label**

Now:

````text
Find items, tags or places
````

Becomes:

````text
Find items, places…
````

**docs/design-register.md, Refinement pass, entry removed once decided**

Now:

````text
- **Italian placeholder too long.** Search's placeholder is "Cerca oggetti, etichette o posti" since stage 3, and the
  phone's field cuts it at the normal text size, not only at large ones (Task 9's device walk; 2026-12-25). A copy
  decision, with a proposed wording in `docs/fresh-eyes-2026-12-25.md`.
````

Becomes: nothing, it goes.

## 5. Italian words for a thing in use

**docs/design/item.md Strings, `takeOut` (ItStrings.kt `takeOut`)**

Now:

````text
| `takeOut` | Take out | Porta via |
````

Becomes:

````text
| `takeOut` | Take out | Prendi |
````

**docs/design/item.md Strings, `takenOutLine` (ItStrings.kt `takenOutLine`)**

Now:

````text
| `takenOutLine` | Taken out · its place: %s | Portato via · il suo posto: %s |
````

Becomes:

````text
| `takenOutLine` | Taken out · its place: %s | In uso · il suo posto: %s |
````

**docs/design/item.md Strings, `takenOut`, `inItsPlace` (ItStrings.kt `takenOut`)**

Now:

````text
Taken out / In its place | Portato via / Al suo posto |
````

Becomes:

````text
Taken out / In its place | In uso / Al suo posto |
````

## 6. "Tipo luogo", and "Luoghi" beside "Posti"

**(a) docs/design/tags.md Strings, `kindName` (ItStrings.kt `kindName`, "kind-place-like")**

Now:

````text
Funzione / Progetto / Stagione / Tipo luogo / Altro
````

Becomes:

````text
Funzione / Progetto / Stagione / Ambiente / Altro
````

**(b) docs/design/places.md Strings, `sitesHeading` (ItStrings.kt `sitesHeading`)**

Now:

````text
| `sitesHeading` | Sites | Luoghi |
````

Becomes:

````text
| `sitesHeading` | Sites | Case e altri luoghi |
````

**(b) docs/design/place.md Strings, `aSite` (ItStrings.kt `aSite`)**

Now:

````text
| `aSite` | A site | Un luogo |
````

Becomes:

````text
| `aSite` | A site | Un luogo a sé |
````

## 7. Italian texts that sound translated

**Line 1 · ItStrings.kt `clearSelection` (docs/design/search.md Strings)**

Now:

````text
Annulla la selezione
````

Becomes:

````text
Deseleziona tutto
````

**Line 2 · ItStrings.kt `emptyItemsBody` (docs/design/search.md Strings)**

Now:

````text
Aggiungi il primo per nome con Nuovo oggetto.
````

Becomes:

````text
Aggiungi il primo con Nuovo oggetto: basta il nome.
````

**Line 3 · ItStrings.kt `emptyResultsBody` (docs/design/search.md Strings)**

Now:

````text
La ricerca guarda nei nomi degli oggetti, nelle etichette e nei posti.
````

Becomes:

````text
La ricerca comprende i nomi degli oggetti, le etichette e i posti.
````

**Line 4 · ItStrings.kt `recoveryPointer` (docs/design/search.md Strings)**

Now:

````text
Il file dei dati è stato sostituito dopo un danno.
````

Becomes:

````text
Il file dei dati si è danneggiato ed è stato sostituito.
````

**Line 5 · ItStrings.kt `quickEmptyTitle` (docs/design/quick-add.md Strings)**

Now:

````text
Aggiungi oggetti per nome
````

Becomes:

````text
Aggiungi oggetti: basta il nome
````

**Line 6 · ItStrings.kt `quickEmptyBody`, `quickEmptyBodyWindows` (docs/design/quick-add.md Strings)**

Now:

````text
I nuovi oggetti finiscono in Senza posto finché non hanno un posto.
````

Becomes:

````text
I nuovi oggetti restano in Senza posto finché non hanno un posto.
````

**Line 7 · ItStrings.kt `quantityLabel` (docs/design/item.md Strings)**

Now:

````text
Quanti
````

Becomes:

````text
Quantità
````

**Line 8 · ItStrings.kt `splitMakesCounted` (docs/design/item.md Strings)**

Now:

````text
Ne risultano $n oggetti da 1 (Quanti: $n).
````

Becomes:

````text
La quantità è $n, quindi ne risultano $n oggetti.
````

**Line 9 · ItStrings.kt `splitMakes` (docs/design/item.md Strings)**

Now:

````text
$n oggetti da 1
````

Becomes:

````text
$n oggetti
````

**Line 10 · ItStrings.kt `nameNeeded` (docs/design/item.md Strings)**

Now:

````text
Un oggetto ha bisogno di un nome.
````

Becomes:

````text
L’oggetto deve avere un nome.
````

**Line 11 · ItStrings.kt `deleteToTrashBody` (docs/design/item.md Strings)**

Now:

````text
Va nel cestino per 30 giorni su questo dispositivo e sugli altri con cui si sincronizza, e torna intero se lo ripristini. Dopo viene eliminato per sempre.
````

Becomes:

````text
Resta nel cestino per 30 giorni, su questo dispositivo e sugli altri con cui si sincronizza, poi viene eliminato per sempre. Se lo ripristini prima, torna com’era.
````

**Line 12 · ItStrings.kt `trashWhy`**

Now:

````text
poi se ne vanno per sempre.
````

Becomes:

````text
poi spariscono per sempre.
````

**Line 13 · ItStrings.kt `placeNameNeeded` (docs/design/place.md Strings)**

Now:

````text
Un posto ha bisogno di un nome.
````

Becomes:

````text
Il posto deve avere un nome.
````

**Line 14 · ItStrings.kt `deletePlaceBody`, `deleteTopPlaceBody` (docs/design/place.md Strings)**

Now:

````text
La foto, le etichette, le note e i campi spariscono.
````

Becomes:

````text
Del posto eliminato spariscono foto, etichette, note e campi.
````

**Line 15 · ItStrings.kt `placesInside`, `itemsInside` (docs/design/place.md Strings)**

Now:

````text
Posti dentro
````

Becomes:

````text
Posti qui dentro
````

**Line 15 · ItStrings.kt `placesInside`, `itemsInside` (docs/design/place.md Strings)**

Now:

````text
Oggetti dentro
````

Becomes:

````text
Oggetti qui dentro
````

**Line 16 · ItStrings.kt `placeHere`, `itemHere` (docs/design/place.md Strings)**

Now:

````text
Posto qui
````

Becomes:

````text
Nuovo posto qui
````

**Line 16 · ItStrings.kt `placeHere`, `itemHere` (docs/design/place.md Strings)**

Now:

````text
Oggetto qui
````

Becomes:

````text
Nuovo oggetto qui
````

**Line 17 · ItStrings.kt `now` (docs/design/place.md, docs/design/tags.md Strings)**

Now:

````text
ora
````

Becomes:

````text
attuale
````

**Line 18 · ItStrings.kt `outdatedHint` (docs/design/place.md Strings)**

Now:

````text
"«${itsOutdated(many)}» " + if (many) "le segna da aggiornare." else "la segna da aggiornare."
````

Becomes:

````text
"Con «${itsOutdated(many)}» " + if (many) "le foto vengono segnate come da aggiornare." else "la foto viene segnata come da aggiornare."
````

**Line 19 · ItStrings.kt `photoOutdatedLineDesk`**

Now:

````text
Sostituiscila con un file quando puoi.
````

Becomes:

````text
Sostituiscila con una nuova da un file quando puoi.
````

**Line 20 · ItStrings.kt `replacePhotoBody`**

Now:

````text
Il suo segno se ne va con lei; segna di nuovo l’oggetto su quella nuova.
````

Becomes:

````text
Il suo segno viene tolto; rifallo sulla foto nuova.
````

**Line 20 · ItStrings.kt `replacePhotoBody`**

Now:

````text
I suoi $marks segni se ne vanno con lei; segna di nuovo gli oggetti su quella nuova.
````

Becomes:

````text
I suoi $marks segni vengono tolti; rifalli sulla foto nuova.
````

**Line 21 · ItStrings.kt `markHint`, `markHintDesk`**

Now:

````text
Traccia un riquadro attorno a una cosa, poi scegli il suo oggetto.
````

Becomes:

````text
Traccia un riquadro attorno a un oggetto, poi scegli qual è.
````

**Line 22 · ItStrings.kt `markHintDesk`**

Now:

````text
doppio clic per aprire il suo oggetto
````

Becomes:

````text
doppio clic per aprire l’oggetto
````

**Line 23 · ItStrings.kt `otherItemsHint`**

Now:

````text
Se lo segni qui, si sposta qui, con Annulla.
````

Becomes:

````text
Se lo segni, si sposta qui; puoi annullare.
````

**Line 24 · ItStrings.kt `markRemoved`**

Now:

````text
Segno su $name tolto
````

Becomes:

````text
Tolto il segno su «$name»
````

**Line 25 · ItStrings.kt `backToPlace`**

Now:

````text
Torna al posto
````

Becomes:

````text
Torna alla pagina del posto
````

**Line 26 · ItStrings.kt `kindIs` (docs/design/tags.md Strings)**

Now:

````text
"Tipo: $kind"
````

Becomes:

````text
if (kind == kindNone) "Tipo: nessuno" else "Tipo: $kind"
````

**Line 27 · ItStrings.kt `showItems` (docs/design/tags.md Strings)**

Now:

````text
if (n == 1) "Mostra il suo oggetto" else "Mostra i suoi $n oggetti"
````

Becomes:

````text
if (n == 1) "Mostra l’oggetto" else "Mostra $n oggetti"
````

**Line 28 · ItStrings.kt `deleteTagSubsUnder` (docs/design/tags.md Strings)**

Now:

````text
«$first» sale sotto «$parent».
````

Becomes:

````text
«$first» passa sotto «$parent».
````

**Line 28 · ItStrings.kt `deleteTagSubsUnder` (docs/design/tags.md Strings)**

Now:

````text
sottoetichette salgono sotto «$parent».
````

Becomes:

````text
sottoetichette passano sotto «$parent».
````

**Line 29 · ItStrings.kt `deleteTagRenamed` (docs/design/tags.md Strings)**

Now:

````text
"La sua sottoetichetta «${rename.name}» sale " + (if (parent == null) "al primo livello" else "sotto «$parent»")
````

Becomes:

````text
"La sua sottoetichetta «${rename.name}» " + (if (parent == null) "sale al primo livello" else "passa sotto «$parent»")
````

**Line 30 · ItStrings.kt `deleteTagSubsRenamed` (docs/design/tags.md Strings)**

Now:

````text
"Le sue $n sottoetichette salgono " + (if (parent == null) "al primo livello" else "sotto «$parent»")
````

Becomes:

````text
"Le sue $n sottoetichette " + (if (parent == null) "salgono al primo livello" else "passano sotto «$parent»")
````

**Line 31 · ItStrings.kt `because` (docs/design/tags.md Strings)**

Now:

````text
perché sale anche «${r.clash}»
````

Becomes:

````text
perché si sposta anche un’altra sottoetichetta «${r.clash}»
````

**Line 32 · ItStrings.kt `deleteTagLoses` (docs/design/tags.md Strings)**

Now:

````text
; nient’altro cambia.
````

Becomes:

````text
; non cambia nient’altro.
````

**Line 33 · ItStrings.kt `tagKindSet` (docs/design/tags.md Strings)**

Now:

````text
«$tag» ora ha il tipo $kind
````

Becomes:

````text
«$tag» ora è di tipo $kind
````

**Line 34 · ItStrings.kt `tagKindCleared` (docs/design/tags.md Strings)**

Now:

````text
«$tag» ora non ha tipo
````

Becomes:

````text
«$tag» ora è senza tipo
````

**Line 35 · ItStrings.kt `backToSearch` (docs/design/settings.md Strings)**

Now:

````text
Torna a Cerca
````

Becomes:

````text
Torna alla ricerca
````

**Line 36 · ItStrings.kt `relative` (docs/design/settings.md Strings)**

Now:

````text
"${il(m.date)}${shortDate(m.date, m.month, m.hour, m.minute)}"
````

Becomes:

````text
"${il(m.date)}${m.date} ${months[m.month - 1]} alle ${m.clock()}"
````

**Line 37 · ItStrings.kt `lastBackupHeld` (docs/design/settings.md Strings)**

Now:

````text
Ultimo backup $at · i nuovi aspettano
````

Becomes:

````text
Ultimo backup ${relative(m)} · i nuovi aspettano
````

**Line 38 · ItStrings.kt `syncNone` (docs/design/settings.md Strings)**

Now:

````text
Scegli la cartella che uno strumento di sincronizzazione come Syncthing tiene allineata, e i tuoi dispositivi condividono gli oggetti tramite quella cartella.
````

Becomes:

````text
Scegli quella che un programma come Syncthing tiene sincronizzata tra i tuoi dispositivi: servirà a condividere gli oggetti.
````

**Line 39 · ItStrings.kt `backupNone` (docs/design/settings.md Strings)**

Now:

````text
Scegline una: ogni giorno vi si fa un backup e si tengono gli ultimi 7.
````

Becomes:

````text
Scegli dove salvare i backup: l’app ne fa uno al giorno e tiene gli ultimi 7.
````

**Line 40 · ItStrings.kt `pickFolderFailed` (docs/design/settings.md Strings)**

Now:

````text
Quella cartella non si può aprire. Scegline un’altra, o controlla che l’app possa usarla.
````

Becomes:

````text
La cartella che hai scelto non si può aprire. Controlla che l’app possa usarla, o scegline un’altra.
````

**Line 41 · ItStrings.kt `insideSyncFolder` (docs/design/settings.md Strings)**

Now:

````text
Questa cartella è dentro la cartella di sincronizzazione. Scegline una fuori per i backup.
````

Becomes:

````text
Questa cartella è dentro quella di sincronizzazione. Per i backup scegline una che non sia lì dentro.
````

**Line 42 · ItStrings.kt `insideBackupFolder` (docs/design/settings.md Strings)**

Now:

````text
Questa cartella è dentro la cartella dei backup. Scegline una fuori per la sincronizzazione.
````

Becomes:

````text
Questa cartella è dentro quella dei backup. Per la sincronizzazione scegline una che non sia lì dentro.
````

**Line 43 · ItStrings.kt `holdsSyncFolder` (docs/design/settings.md Strings)**

Now:

````text
La cartella di sincronizzazione si trova in questo percorso.
````

Becomes:

````text
Questa cartella contiene quella di sincronizzazione.
````

**Line 44 · ItStrings.kt `holdsBackupFolder` (docs/design/settings.md Strings)**

Now:

````text
La cartella dei backup si trova in questo percorso.
````

Becomes:

````text
Questa cartella contiene quella dei backup.
````

**Line 45 · ItStrings.kt `restoreClockBehind` (docs/design/settings.md Strings)**

Now:

````text
Questo backup è più recente dell’orologio del dispositivo.
````

Becomes:

````text
Questo backup ha una data successiva a quella del dispositivo.
````

**Line 46 · ItStrings.kt `hideNote` (docs/design/settings.md Strings)**

Now:

````text
Nascondi questa nota
````

Becomes:

````text
Nascondi questo avviso
````

**Line 47 · ItStrings.kt `noticeNoSyncTitle` (docs/design/settings.md Strings)**

Now:

````text
Un backup riporta i tuoi oggetti
````

Becomes:

````text
Recupera i tuoi oggetti da un backup
````

**Line 48 · ItStrings.kt `noticeSyncBody` (docs/design/settings.md Strings)**

Now:

````text
Fino ad allora i backup aspettano
````

Becomes:

````text
Nel frattempo i backup aspettano
````

**Line 49 · ItStrings.kt `noticeSyncTitle` (docs/design/settings.md Strings)**

Now:

````text
Gli oggetti vengono riletti
````

Becomes:

````text
I tuoi oggetti stanno tornando
````

**Line 50 · ItStrings.kt `noticeDoneBody` (docs/design/settings.md Strings)**

Now:

````text
ha ora; le modifiche di prima che arrivano più tardi vengono comunque rilette.
````

Becomes:

````text
ha ora. Se le modifiche di prima arrivano più tardi, vengono comunque recuperate.
````

**Line 51 · ItStrings.kt `startBackupsBody` (docs/design/settings.md Strings)**

Now:

````text
Con uno al giorno e gli ultimi 7 conservati, entro una settimana i backup di prima del danno vengono sostituiti. Se le modifiche di prima arrivano più tardi, vengono comunque rilette.
````

Becomes:

````text
L’app fa un backup al giorno e tiene gli ultimi 7, quindi entro una settimana quelli di prima del danno vengono sostituiti. Se le modifiche di prima arrivano più tardi, vengono comunque recuperate.
````

**Line 52 · ItStrings.kt `severalPicks`**

Now:

````text
Più scelte
````

Becomes:

````text
Selezione multipla
````

**Line 53 · ItStrings.kt `fieldTypes`**

Now:

````text
Casella
````

Becomes:

````text
Casella di spunta
````

**Line 54 · ItStrings.kt `fieldWhere`**

Now:

````text
sulle etichette ${tags.joinToString(", ")}
````

Becomes:

````text
sulle etichette ${tags.dropLast(1).joinToString(", ")} ${and(tags.last())} ${tags.last()}
````

**Line 55 · ItStrings.kt `fieldWhere`**

Now:

````text
Non ancora su niente
````

Becomes:

````text
Non ancora usato
````

**Line 56 · ItStrings.kt `choiceCount`**

Now:

````text
if (n == 1) "usata 1 volta" else "usata $n volte"
````

Becomes:

````text
if (n == 0) "non usata" else if (n == 1) "usata 1 volta" else "usata $n volte"
````

**Line 57 · ItStrings.kt `shownAs`**

Now:

````text
Mostrata come
````

Becomes:

````text
Formato
````

**Line 58 · ItStrings.kt `shownHeading`**

Now:

````text
Mostrato
````

Becomes:

````text
Visibilità
````

**Line 59 · ItStrings.kt `hideFieldWhy`**

Now:

````text
I campi nascosti tengono i loro valori ma non si vedono
````

Becomes:

````text
I campi nascosti conservano i valori, ma non si vedono
````

**Line 60 · ItStrings.kt `presetName`**

Now:

````text
aperto il
````

Becomes:

````text
data di apertura
````

**Line 61 · ItStrings.kt `removeChoiceBody`**

Now:

````text
È usata 1 volta e viene tolta da lì.
````

Becomes:

````text
È usata in un solo oggetto o posto e viene tolta anche da lì.
````

## 8. Texts that promise things not built yet

**docs/design/trash.md decision 4**

Now:

````text
4 items and their photos are deleted for good. What you paid for them stays in your prices. This can't be undone." Keep them (focused)
````

Becomes:

````text
4 items and their photos are deleted for good. This can't be undone." (once prices are recorded, stage 10, it adds "What you paid for them stays in your prices.") Keep them (focused)
````

**docs/design/trash.md Strings, `emptyTrashBody`**

Now:

````text
%d items and their photos are deleted for good. What you paid for them stays in your prices. This can't be undone. (1: "What you paid for it")
````

Becomes:

````text
%d items and their photos are deleted for good. This can't be undone. (1: "1 item and its photos are deleted for good.")
````

**EnStrings.kt `emptyTrashBody`, sentence as shown**

Now:

````text
What you paid for it/them stays in your prices.
````

Becomes: nothing, it goes.

**ItStrings.kt `emptyTrashBody`, sentence as shown**

Now:

````text
Quanto l’hai pagato / Quanto li hai pagati resta nei tuoi prezzi.
````

Becomes: nothing, it goes.

**docs/design/fields.md decision 6**

Now:

````text
where Delete would be: "Inventory's expiring-soon view needs it, so it can't be deleted while Inventory is on." (R45)
````

Becomes:

````text
where Delete would be: "It comes with Inventory: you can hide it, not delete it." (R45; the text names the expiring-soon view once that view exists, stage 10)
````

**docs/design/fields.md Strings, `presetKept`**

Now:

````text
| `presetKept` | Inventory's expiring-soon view needs it, so it can't be deleted while Inventory is on. |
````

Becomes:

````text
| `presetKept` | It comes with Inventory: you can hide it, not delete it. |
````

**EnStrings.kt `presetKept`**

Now:

````text
Inventory’s expiring-soon view needs it, so it can’t be deleted while Inventory is on.
````

Becomes:

````text
It comes with Inventory: you can hide it, not delete it.
````

**ItStrings.kt `presetKept`**

Now:

````text
Questo campo serve alla vista In scadenza di Inventario: non si può eliminare finché Inventario è attivo.
````

Becomes:

````text
Fa parte di Inventario: puoi nasconderlo, non eliminarlo.
````

## 9. Units you type yourself

**R44 Values, number row**

Now:

````text
a number with an optional unit, picked from g, kg, ml, l, pieces, packs, cm and months or typed by the user
````

Becomes:

````text
a number with an optional unit, picked from g, kg, ml, l, pieces, packs, cm and months; a unit typed by the user comes after v1
````

## 10. A new accessibility rule, holding from now

**new rule in section 9, after R96**

New:

````text
### D-R154 · Accessibility

**Rule:** Every screen can be used in Italian and in English, at twice the normal text size, with the keyboard alone on Windows and with TalkBack on the phone, as the rows below say. This holds from stage 3 on for every screen a stage builds or changes; it does not wait for the refinement pass.

**Why:** Accessibility and Italian are among the app's first priorities (owner, 2026-12-25), and these faults do not show in a normal walk: the drawings were checked for them, the built screens mostly were not.

**Values:**

| Subject | On every screen |
|---|---|
| Languages | in Italian and in English nothing is cut off, and no text is left in the other language |
| Text size | at twice the normal size nothing is cut off, covered or out of reach, though a page may scroll; checked 320 dp and 412 dp wide on the phone and 1280 dp wide on Windows. Names drawn on a photo keep their size (`docs/design/camera.md`) |
| Contrast | in both themes, text at least 4.5:1 against what is behind it; control edges, icons, states and the focus mark at least 3:1. The faint outline of a quiet button (Select all, Clear search) and the fill of a button while it is pressed are decoration and are left out: the label says what the button is |
| Keyboard, on Windows | every action can be reached and done, and the focus always shows; drawing a new frame on a photo is the one exception (`docs/design/camera.md`) |
| TalkBack, on the phone | it names every control and says its state, such as ticked or not |
| Questions and sheets | while one is open, the keyboard and TalkBack reach only what is in it |
| Touch targets, on the phone | at least 40 dp (the owner's floor) |

**Evidence:** The approved drawings were checked for contrast, 40 dp targets and twice the text size (`docs/design/`). Tests hold the focus inside a question, keep what is behind a question or a sheet out of TalkBack's reach, and check the 40 dp targets (`SizesPhoneTest`, `SizesWindowsTest`). Not met on 2026-12-26: a side panel on Windows lets Tab out to the page behind it. Not checked yet on the built screens: contrast (`TokensTest` compares the colours with the drawings only), TalkBack itself, the keyboard alone, and most screens at twice the text size.

**Acceptance:** Tests check the contrast of the colours the screens use together, that the focus stays inside an open question or sheet, that the phone's targets are at least 40 dp, and each screen in Italian at twice the text size. From stage 3 on, each stage's walk goes through its new and changed screens in Italian at twice the text size and with TalkBack on the phone, and with the keyboard alone on Windows. A fault found is fixed before the stage closes, or the owner accepts it in the screen's design record.

**Not:** 48 dp as the floor for touch targets: approved screens use 40 dp for filter chips (`docs/design/look.md`) and path links (`docs/design/place.md`).

**Since:** DATE · owner · approved default
````

**docs/design-register.md, Refinement pass, entry "Sheets and side panels for the keyboard on Windows"**

Now:

````text
Whether it should hold Tab as a question does,
  or be left by Tab as a side panel, is open.
````

Becomes:

````text
It will hold Tab, as a question does (R154), before stage 3 closes.
````

**docs/evidence/stage3-walk.md, walk on the phone, one row in place of the two that start "TalkBack on:" and "The phone's largest text size"**

New:

````text
| Every new stage 3 screen with TalkBack on, then in Italian at the largest text size (R154) | TalkBack names each control and its state, and stays inside an open question; **the text already in a field is read out, not only its label** (if it is not, say so: the fix is known and waits for this); nothing is cut off or out of reach | |
````

**docs/evidence/stage3-walk.md, walk on the Windows PC, new row**

New:

````text
| Every new stage 3 screen with the keyboard alone (R154) | every action works without the mouse; the focus always shows and stays inside an open question | |
````

## 11. The language rule checks only dictation

**R18 Rule, last sentence (the Windows half only once its fix is in)**

Now:

````text
The user can switch the app's language independently of the phone's.
````

Becomes:

````text
The user can switch the app's language independently of the phone's, and the app tells the system which one it uses: on the phone through Android's own language setting for the app, where it can be changed too, and on Windows for the folder window it opens. The windows for picking a photo or a backup are Windows' own and stay in Windows' language.
````

**R18, new Evidence before Acceptance**

New:

````text
**Evidence:** The switch: `AppLanguageTest`, `SearchPhoneTest.languageSwitchesWithoutRestart`, `SearchWindowsTest.languageSwitchesWithoutRestart`, `ItemWindowsTest.languageSwitchesTheItemPageAtOnce`, and the phone's walk of 2026-12-06 (`docs/evidence/stage2-walk.md`). Not checked yet: the Italian of stage 3's screens (`docs/evidence/stage3-walk.md`), and which voice TalkBack uses.
````

**R18 Acceptance**

Now:

````text
A dictated list of ten things becomes ten items, in Italian and in English, as stage 8's gate requires (R100).
````

Becomes:

````text
Switching the language in Settings changes every open screen at once, whatever the phone's language, and a change made in Android's own language setting for the app does the same. Each stage's walk goes through its new and changed screens once in Italian, with nothing cut off and no English left. A dictated list of ten things becomes ten items, in Italian and in English, as stage 8's gate requires (R100).
````

## 12. What a stage must pass before it closes

**R100 Acceptance**

Now:

````text
Each stage closes only when its done-when holds and, from stage 2 on, after a walk on a real device: the phone, and the Windows PC when the stage changes a Windows screen.
````

Becomes:

````text
Each stage closes only when all of these hold. Its done-when holds. Every rule its Holds cell names passes its Acceptance for the part built, or the owner accepts, one by one, what its Evidence says is not met or not checked. Every screen the stage built or changed is approved by the owner in its phone layout and its Windows layout (R93). From stage 2 on, a walk on a real device is done: the phone, and the Windows PC when the stage changes a Windows screen.
````

**R100 stage 3 row, Holds**

Now:

````text
in use / away; move and bulk move
````

Becomes:

````text
in use / away (R30); the question whether a photo still shows its things (R31); move and bulk move
````

**R93 Acceptance**

Now:

````text
Every screen built is owner-approved, as stage 2's gate requires (R100).
````

Becomes:

````text
Every screen built is approved by the owner, in its phone layout and its Windows layout, before the stage that built it closes (R100).
````

## 13. Two missing scenarios: find by name, be reminded

**new rule in section 2, after R11 (next free number)**

New:

````text
### D-R156 · Find by name

**Rule:** Type "scale" in Search and read on the result's row that the scale remover is in "Bathroom › Cabinet under the sink", without opening it.

**Acceptance:** The steps succeed end to end, as stage 3's gate requires (R100).

**Since:** DATE · owner · approved default
````

**new rule in section 2, after R156 (next free number)**

New:

````text
### D-R157 · Reminded without searching

**Rule:** In a normal week, the widget, the photos or a label bring to mind a stored thing the user was not looking for, and show where it is, without a search.

**Acceptance:** At the end of the week that stage 3b's gate asks for (R100), the owner names at least one such thing.

**Since:** DATE · owner · approved default
````

**R02 Acceptance**

Now:

````text
none: a statement of aims; the scenarios R05 to R11 carry the checks.
````

Becomes:

````text
none: a statement of aims; the scenarios R05 to R11, R156 and R157 carry the checks, and the first big tidy is checked by the owner doing it.
````

**R04 Values, first row**

Now:

````text
| Find where a thing is | R10 | several times a week |
````

Becomes:

````text
| Find where a thing is | R156, R10 | several times a week |
````

**R100 stage 3 row, Done when and Unlocks**

Now:

````text
R09 passes; the move part of R11 passes; R44 passes for items and places | R09 |
````

Becomes:

````text
R09 and R156 pass; the move part of R11 passes; R44 passes for items and places | R09, R156 |
````

**docs/evidence/stage3-walk.md, walk on the phone, new row**

New:

````text
| Search "scale" and read the row, without opening it (R156) | the row says Bathroom › Cabinet under the sink | |
````

## 14. The shared-code rule forbids code we already need

**R14 Rule**

Now:

````text
Platform code is written only for the camera, file access, widgets, speech, model runtimes, printing and screen layouts: each screen has a phone layout and a Windows layout, each designed and approved on its own (R93).
````

Becomes:

````text
Platform code is written only for the camera, file access, database drivers and their errors, reading and shrinking pictures, widgets, speech, model runtimes, printing, the two apps' entry points and background work, small pieces where the platforms differ (system back, tooltips, the colour of the phone's clock and battery, whether an item opens beside the list, which device this is), and screen layouts: each screen has a phone layout and a Windows layout, each designed and approved on its own (R93). A screen whose two approved layouts differ only in width may be one shared layout, as the trash is.
````

**R14 Acceptance**

Now:

````text
Platform source sets (for example `androidMain`, `desktopMain`) hold code only for the camera, file access, widgets, speech, model runtimes, printing and screen layouts.
````

Becomes:

````text
Platform source sets (for example `androidMain` and `desktopMain`, but not `jvmCommon`, which both platforms share) hold code only for the kinds the Rule names.
````

**R14 Not**

Now:

````text
One layout shared by phone and PC: the first plan, dropped by the owner on 2026-11-26.
````

Becomes:

````text
One layout shared by phone and PC for every screen: the first plan, dropped by the owner on 2026-11-26. Two approved layouts that differ only in width are the one exception.
````

## 15. Two anti-goals have no check

**R03 Acceptance, end**

Now:

````text
A later model run never overwrites a correction. Stage 1's round-trip tests pass.
````

Becomes:

````text
A later model run never overwrites a correction. Stage 1's round-trip tests pass. No source file uses a Material component, and CI checks it. On each stage's walk the owner says of every new or changed screen whether it feels busy; a yes keeps the stage open until the screen is changed.
````

## 16. The privacy check passes without its word list

**R22 Acceptance**

Now:

````text
The publish check reports no finding before each commit and push, and in CI, and a read of the new text finds none of the kinds above.
````

Becomes:

````text
On every PC that commits, the check's hooks are installed and the private word list is in place; without the list the check fails there instead of passing. It reports no finding before each commit and push, and in CI, which has no list and checks patterns only. A read of the new text finds none of the kinds above.
````

## 17. Places and Trash in the purpose map

**docs/purpose-map.json, the status of `places` and of `trash` (then render)**

Now:

````text
to be confirmed by the owner
````

Becomes:

````text
confirmed by the owner, DATE
````

## 18. What ✕ does with a name you typed in New item

No rule or record changes.

## 19. Widget, photo browsing and labels right after stage 3

**R100 Rule**

Now:

````text
The work runs in the stages below, in order of dependency.
````

Becomes:

````text
The work runs in the stages below, in the order of the table; for stages 3b to 7, R101 says why.
````

**R100 table, new row after stage 3**

New:

````text
| 3b Clear-box surfaces | both apps as installed builds, before the owner's real data goes in (R155); photo browsing; the home-screen widget on the phone (R87); label PDF with a QR code, read by the app's own camera (R88) | R155, R88 and R157 pass; for a week the owner uses the widget, the labels and photo browsing, and says for each whether it stays, changes or goes | R157 |
````

**R100 stage 7 row**

Now:

````text
| 7 Clear-box surfaces | photo browsing; home-screen widget; label PDF with QR; object of the day | owner uses the widget and labels for a week | — |
````

Becomes:

````text
| 7 Homepage | a small homepage for the Inventory module: the search bar, the Places and Tags cards and the object of the day (R84, R85, R87), with cards the user can change (R47) | the homepage is approved in its phone layout and its Windows layout, and the app opens on it; for a week the owner sees the object of the day and says whether it stays, changes or goes | — |
````

**R100 stage 10 row**

Now:

````text
| 10 Modules | the modules of R97, each designed with the owner first, and their screens confirmed in the purpose map (R90); the expiry views, expiring soon and the expiration timeline (R153); notifications by module, expiry included (R99); the price-comparison library (R119) and the savings export (R98); the homepage, last (R84) | each module passes its own scenarios, to be written with the owner; R114 and R115 pass | R114, R115 |
````

Becomes:

````text
| 10 Modules | the modules of R97, each designed with the owner first, and their screens confirmed in the purpose map (R90); each module's shortcut on the homepage (R84); the expiry views, expiring soon and the expiration timeline (R153); notifications by module, expiry included (R99); the price-comparison library (R119) and the savings export (R98) | each module passes its own scenarios, to be written with the owner; R114 and R115 pass | R114, R115 |
````

**R101 name**

Now:

````text
### D-R101 · Order of stages 4 to 6
````

Becomes:

````text
### D-R101 · Order of stages 3b to 7
````

**R101 Rule**

Now:

````text
The visual map (stage 6) comes after recognition (stage 4) and suggestions (stage 5). The owner may reorder stages 4 to 6: none of them depends on the others.
````

Becomes:

````text
After stage 3 come the clear-box surfaces (stage 3b), recognition (stage 4), suggestions (stage 5), the visual map (stage 6) and the homepage (stage 7). The owner may reorder stages 3b to 6: none of them depends on the others. The homepage stays after the map (R84).
````

**R101 Why**

Now:

````text
R06, R07 and R08 are daily during the first big tidy (R04), the app's first heavy use, while the map is reached through places that already exist from stage 3.
````

Becomes:

````text
Reminding without a search is the first goal (R02), and the widget, the photos and the labels need only the places and photos of stage 3. Recognition comes next: R06, R07 and R08 are daily during the first big tidy (R04), the app's first heavy use, while the map is reached through places that already exist from stage 3. The homepage comes after the map, which its Places card opens (R84).
````

**R87 Acceptance**

Now:

````text
The owner uses the widget and the labels for a week, as stage 7's gate requires (R100).
````

Becomes:

````text
For a week the owner uses the widget, the labels and photo browsing, and says for each whether it stays, changes or goes, as stage 3b's gate requires; the object of the day is judged the same way at stage 7 (R100).
````

**R88 Acceptance, end of the sentence**

Now:

````text
as stage 7's gate requires (R100).
````

Becomes:

````text
as stage 3b's gate requires (R100).
````

**R89 Rule (not needed if 75 is accepted)**

Now:

````text
It is needed by stage 7.
````

Becomes:

````text
It is needed by stage 3b.
````

**docs/purpose-map.json, overlap "place contents, photo browsing" (then render)**

Now:

````text
stays on Photos (stage 7)
````

Becomes:

````text
stays on Photos (stage 3b)
````

**docs/design-register.md, heading**

Now:

````text
## Stage 7 (clear-box surfaces)
````

Becomes:

````text
## Stage 3b (clear-box surfaces)
````

**docs/design-register.md, stage 3, round A**

Now:

````text
"A container's code opens it" moves to stage 7,
````

Becomes:

````text
"A container's code opens it" moves to stage 3b,
````

## 20. A small homepage in stage 7 instead of last

**R84 Rule**

Now:

````text
It is designed last, after every module is designed (R97, stage 10), and until then the app opens on Search and results; the owner's sketch below is an input, not a decided layout.
````

Becomes:

````text
A small one, for the Inventory module, is designed and built in stage 7, after the map (stage 6), and each module adds its shortcut when it is designed (R97, stage 10). Until stage 7 the app opens on Search and results; the owner's sketch below is an input, not a decided layout.
````

**R84 Default**

Now:

````text
plus a shortcut to each module's main screen.
````

Becomes:

````text
with room for a shortcut to each module's main screen, added when that module is designed.
````

**R84 Why**

Now:

````text
The homepage gathers shortcuts to the other screens (R92), so it can be laid out only once every module's screens are known.
````

Becomes:

````text
The homepage gathers shortcuts to the other screens (R92). After the map the Inventory module's screens are known, and the other modules are off by default (R97), so the first homepage needs only Inventory's.
````

**docs/purpose-map.json, about (then render)**

Now:

````text
and the homepage is designed last (R84)
````

Becomes:

````text
and the homepage is designed in stage 7, for the Inventory module first (R84)
````

**docs/purpose-map.json, Homepage status**

Now:

````text
designed last, after every module (R84)
````

Becomes:

````text
designed in stage 7, for the Inventory module first (R84)
````

**docs/purpose-map.json, owner_answers, new last line**

New:

````text
DATE: a small homepage for the Inventory module comes in stage 7, after the map; each module adds its shortcut when it is designed (R84). Replaces the answer of 2026-11-25.
````

## 21. How the object of the day is picked

**R87 Values, Object of the day row**

Now:

````text
| Object of the day | not ranked | on the homepage (R84) |
````

Becomes:

````text
| Object of the day | not ranked | on the homepage (R84): one item a day that is in its place (R30), picked at random from the quarter of such items changed longest ago; an item shown is left out for 30 days while others remain. Each device picks its own, and what it showed is not synced |
````

**Glossary, Object of the day**

Now:

````text
| Object of the day | A random stored thing shown on the homepage, chosen from the least searched-for first. |
````

Becomes:

````text
| Object of the day | A stored thing shown on the homepage each day, picked as R87 says. |
````

**Glossary, Landscape effect**

Now:

````text
the daily random items (R87) work against it.
````

Becomes:

````text
the widget's rotating contents and the object of the day (R87) work against it.
````

**Section 1, introduction**

Now:

````text
it offers to show daily randomized items and containers to help the user remember something exists
````

Becomes:

````text
it offers to show an item picked at random each day, and photos of places, to help the user remember something exists
````

## 22. What v1 is, and a stage for the release

**Glossary, new row after Done-when**

New:

````text
| v1 | The app as stages 0 to 10 build it (R100). A screen "approved for v1" changes before the refinement pass of stage 10b only where the owner agrees to the change. |
````

**R100 table, new row after stage 10 (if 80 is refused, add "Backup and restore screen (later)" to the lists)**

New:

````text
| 10b Refinement and release | everything still open in `docs/design-register.md`: the lists "After v1", "Sync (design pass)", "Refinement pass (after v1)" and "Before release", and what earlier stages left there; a second folder-sync tool (R57); a run on an Android 13 device (R13, R102); the full palettes (R94) | every entry in the register is done, or dropped by the owner; the release builds of both apps are walked on the phone and on the Windows PC | — |
````

## 23. Real installed apps before your real data goes in

**new rule in section 3, after R21 (R155 is the next free number)**

New:

````text
### D-R155 · Installed apps

**Rule:** Before the owner's real data goes in, both apps are installed like any other app: on Windows from an installer, with an entry in the Start menu, and on the phone from a signed release build. A new version installs over the old one and keeps its data. Every phone release is signed with the same key, kept outside the repository with a second copy in a safe place, and every release has a higher version number than the one before.

**Why:** Android updates an app only with a build signed by the same key. A debug build is signed with one PC's own key, so a build from anywhere else would force an uninstall, which deletes the app's data. On Windows an app started from a developer command is seldom left open, and the daily backup (R60) runs there only while it is.

**Acceptance:** The installer puts Chatelaine in the Windows Start menu, and it opens from there with its own copy of Java and no developer command. On both devices, a build with a higher version number installs over the first, and every item, photo and setting is still there. CI builds the phone's release app without the key.

**Not:** A paid signing certificate for Windows: the installer is for the owner's own PC, so the warning Windows may show at each install is accepted.

**Since:** DATE · owner · approved default
````

**docs/design-register.md, Before release (delete here, moved up)**

Now:

````text
- **The installer and screen readers.** A packaged Windows app needs the `jdk.accessibility` module in its Java runtime,
  or no screen reader can read it (README, Java Access Bridge).
````

Becomes: nothing, it goes.

**docs/design-register.md, list of stage 3b (if 19 is refused, a new list "Before the owner's real data goes in", before Stage 4), new entry**

New:

````text
- **The installer and screen readers.** A packaged Windows app needs the `jdk.accessibility` module in its Java runtime,
  or no screen reader can read it (README, Java Access Bridge).
````

## 24. An icon for both apps

**docs/design-register.md, Before release (delete here, moved up)**

Now:

````text
- **Window icon.** The Windows app shows the default window icon (Task 9's walk); it needs the app's own.
````

Becomes: nothing, it goes.

**docs/design-register.md, list of stage 3b (if 19 is refused, a new list "Before the owner's real data goes in", before Stage 4), new entry**

New:

````text
- **App icon.** Neither app has its own icon: Android's launcher and the Windows window show the default ones. One
  drawing for both, picked by the owner, with Android's adaptive and single-colour forms; made with the installed apps
  (R155).
````

## 25. Starting the app twice should bring it forward

**docs/design/search.md, Decisions, new row after 16 (numbered 16, after 15, if 26 is refused)**

New:

````text
| 17 | Windows: starting the app while it is open (owner, DATE) | the open window comes to the front, also when it was minimised, and the second start ends without a word. If the first is closing, the second waits for it, up to about 8 seconds, then opens. `alreadyOpen` ("Chatelaine is already open.") shows only when neither works |
````

## 26. The Windows window remembers its size and place

**docs/design/search.md, Decisions, new row after 15**

New:

````text
| 16 | Windows: the window (owner, DATE) | opens with the size and place it had, maximised if it was; kept on this PC only. If that screen is no longer there, it opens in the middle, no larger than the screen. Never smaller than 900 × 600, or than the screen's free area when that is smaller |
````

## 27. A small error log on the PC

**new rule in section 5, after R61 (next free number)**

New:

````text
### D-R158 · Error log

**Rule:** On Windows the app keeps a small log of what failed and why, `local/chatelaine.log` in its data folder: a start that did not finish, a crash, a failed sync, a failed backup. It holds times, kinds of error and their messages, never an item's name, notes or photo. Its size is limited, with one older file kept, and it stays on the PC: it is never synced, backed up or sent.

**Why:** An installed app has nowhere to show an error, so without a log a failed backup or a crash leaves no reason behind.

**Acceptance:** A sync folder that is gone, a backup that cannot be written and a crash each leave a line that names the cause. A search of the log for the names of the items on the device finds none. Neither the sync folder nor a backup holds the log.

**Since:** DATE · owner · approved default
````

**R100 stage 3b row (entry 19), Holds**

Now:

````text
before the owner's real data goes in (R155);
````

Becomes:

````text
before the owner's real data goes in (R155); the PC's error log (R158);
````

**R100 stage 3b row (entry 19), Done when**

Now:

````text
R155, R88 and R157 pass;
````

Becomes:

````text
R155, R158, R88 and R157 pass;
````

## 28. How a label's code opens its place

**R88 Rule, first sentence**

Now:

````text
Labels are printable A4 sticker sheets (PDF) with a photo collage of the contents and a QR code that opens the place.
````

Becomes:

````text
Labels are printable A4 sticker sheets (PDF) with the place's name, a photo collage of the contents when they have photos, the date of printing and a QR code that opens the place. The code holds only the place's id, so it still works after the place is renamed or moved. The app reads it with its own camera (R41), offline and with no Google library (R16).
````

**R88 Acceptance, start of the sentence**

Now:

````text
The owner uses the labels for a week
````

Becomes:

````text
A printed label scanned on the phone in flight mode opens its place, also after the place was renamed or moved; a place with no photos prints its name, the date and its code. The owner uses the labels for a week
````

## 29. Say on Search that sync or backup stopped

**R60 Values, Failed backup row**

Now:

````text
| Failed backup | said in Settings at once; tried again after 15, 30 and 60 minutes;
````

Becomes:

````text
| Failed backup | said in Settings at once, and on Search too, in one line that opens Settings, once backups have failed for more than two days; tried again after 15, 30 and 60 minutes;
````

**R51 Rule, end**

Now:

````text
and reads and merges the other device's.
````

Becomes:

````text
and reads and merges the other device's. A sync that has failed for more than a day is said on Search too, in the same line as a failed backup (R60).
````

**docs/design/search.md Strings, new rows**

New:

````text
| `searchSyncStopped` | Sync has stopped working. See Settings. | La sincronizzazione non funziona più. Vedi Impostazioni. |
| `searchBackupStopped` | Backups have stopped working. See Settings. | I backup non funzionano più. Vedi Impostazioni. |
````

## 30. Draw a screen first only when it is new

**R93 Rule**

Now:

````text
No screens are built at stage 0. Screens start at stage 2 or later, each discussed with the owner before it is built.
````

Becomes:

````text
No screens are built at stage 0. Screens start at stage 2 or later, each discussed with the owner before it is built. A screen with a new layout or a new kind of control is drawn, and the drawing approved, before it is built. A screen made only of layouts and controls already approved is built from a short written brief with numbered decisions that the owner agrees to, and is approved on the stage's walk.
````

**R93 Why**

Now:

````text
Layout and navigation are decided once instead of corrected later (R90).
````

Becomes:

````text
Layout and navigation are decided once instead of corrected later (R90). A new layout is cheaper to change as a drawing; for the rest, the device shows faults a drawing hides (`docs/evidence/stage2-walk.md`).
````

**R96 Acceptance, end**

Now:

````text
except outliers a design record accepts.
````

Becomes:

````text
except outliers a design record accepts. A screen built from a brief (R93) has no render: its sizes are held by the size tests, and look-alikes are looked for on the stage's walk.
````

## 31. A text size setting on Windows

**docs/design/settings.md, Decisions, new row after 16**

New:

````text
| 17 | Windows: text size (owner, DATE) | "Text size" after Language: 100, 125, 150 or 200 %, used at once in the whole app and kept on this PC. Ctrl and + or − go one step up or down, Ctrl+0 goes back to 100 %. The phone follows Android's own text size and has no such row. Drawn or briefed before it is built, as R93 says |
````

**R154 Values, Text size row, end (if R154 is accepted)**

New:

````text
. The phone follows Android's text size, and the Windows app has its own "Text size" setting (`docs/design/settings.md`)
````

## 32. The purpose map must be able to fail

**R91 Acceptance**

Now:

````text
Scored as controls, every reference app's total is below the chosen map's; while one is not, the axes are revised with the owner before the map is approved.
````

Becomes:

````text
Scored as controls, every reference app's total is below the chosen map's. The axes and their constants are fixed before a map is scored: when a control reaches the chosen map's total, the map is changed, or the owner approves it with that result written beside it, and the axes change only before the next scoring. Once every screen a scenario's run uses is built, the scenario takes no more taps on the stage's walk than its run has steps, a repeated action counted once (`docs/purpose-map/maps/cand-purpose.json`), or the screen or the map is changed; until then the walk only notes the count.
````

**Glossary, Reference app**

Now:

````text
as a baseline to improve upon or as a control that must lose.
````

Becomes:

````text
as a baseline to improve upon or as a control, expected to score lower (R91).
````

**docs/purpose-map.json, score_notes, the line on reference apps (then render)**

Now:

````text
Reference apps are scored as controls on the screens-and-homes axes; every one must score below the chosen map.
````

Becomes:

````text
Reference apps are scored as controls on the screens-and-homes axes; every one scored below the chosen map on 2026-11-25 (R91 says what happens when one does not).
````

**docs/fresh-eyes-2026-11-22.md, Needs a decision, item 2**

Now:

````text
so no outcome can fail the purpose map (found by the fresh-eyes run on R91's text, not the code).
````

Becomes:

````text
so no outcome can fail the purpose map (found by the fresh-eyes run on R91's text, not the code). **Decided DATE:** the axes are fixed before a scoring, and a control that wins changes the map or is written beside the owner's approval (R91).
````

## 33. The reason for Android 13 was never tested

**R13 Why**

Now:

````text
The app cannot run successfully on minSdk 30 (Android 11).
````

Becomes:

````text
No phone in use runs a version below Android 13, so supporting older ones would add code and tests that help nobody. Whether the app would run on Android 11 was never tried.
````

**R13 Not**

Now:

````text
minSdk 30 (Android 11), the first choice: the app cannot run successfully on it.
````

Becomes:

````text
minSdk 30 (Android 11), the first choice: no phone in use needs it.
````

## 34. "One tap away" is not true of approved screens

**R95 Rule**

Now:

````text
Only the controls for the task at hand are on screen; the rest are one tap away.
````

Becomes:

````text
Only the controls for the task at hand are on screen; the rest are one or two taps away, not counting steps down the place tree or opening one entry of a list.
````

## 35. Updates of the libraries the app uses

No rule or record changes.

## 36. Sheets that stay open for the next one

**(a) docs/design/place.md decision 6, added at the end**

New:

````text
Both sheets stay open after Add, as Quick add does: the field empties and keeps the cursor, the sheet shows what was just added with Undo (10 s), and ✕, back or a tap on the scrim closes it. The photo question (decision 10) waits until the sheet is closed
````

**(b) docs/design/item.md decision 5, added at the end (the Place page's Add tag follows it)**

New:

````text
After a pick or a new tag the sheet stays open, its field emptied, for the next one; ✕, back or a tap on the scrim closes it. The picker for several selected items in Search still closes after one pick
````

## 37. A quicker place picker

**(a) docs/design/item.md decision P15**

Now:

````text
with up to 3 earlier places, newest first, under "Earlier places", above "All places"
````

Becomes:

````text
with up to 3 places under "Recent places", above "All places": this item's own earlier places first, then the places where items were last put on this device, newest first, each once (build: read from the items' own place stamps, so nothing new is stored)
````

**(a) docs/design/search.md decision S2**

Now:

````text
(the Item page's, with "All places", without earlier places)
````

Becomes:

````text
(the Item page's, with the last places used on this device under "Recent places", then "All places")
````

**(a) docs/design/item.md Strings, new row**

New:

````text
| `recentPlaces` | Recent places | Posti recenti |
````

**(b) docs/design/place.md decision 7, added at the end**

New:

````text
The last row, "New place “…”", shows while text is typed: it makes a top-level place of that name and picks it. With no place at all, the picker says "No places yet"
````

**(b) docs/design/place.md Strings, new row**

New:

````text
| `newPlaceNamed` | New place “%s” | Nuovo posto «%s» |
````

## 38. Marking a new item with fewer taps

**docs/design/camera.md decision 9, added at the end**

New:

````text
When no item matches the typed name, "New item “…”" is picked by itself, and dropped again as soon as an item matches. The keyboard's Done (Enter on Windows) does what the button at the foot says
````

## 39. Add photo opens the camera at once

**docs/design/place.md decision 12**

Now:

````text
phone: a sheet "Add a photo" with "Open camera" and "Add from gallery"; Windows: the system's file picker
````

Becomes:

````text
phone: the camera opens at once, with "Gallery" beside the shutter (`docs/design/camera.md` decision 1); Windows: the system's file picker
````

**docs/design/item.md decision P11**

Now:

````text
Phone: a sheet "Add a photo" with "Open camera" and "Add from gallery"; Windows: the system's file picker
````

Becomes:

````text
Phone: the camera opens at once, with "Gallery" beside the shutter (`docs/design/camera.md` decision 1); Windows: the system's file picker
````

**docs/design/camera.md, As built (Task 18)**

Now:

````text
The replace question is asked before the Add a photo sheet or picker opens, not at Use photo.
````

Becomes:

````text
The replace question is asked before the camera or the file picker opens, not at Use photo.
````

**docs/design/place.md Elements, a row**

Now:

````text
| `photo-add-camera`, `photo-add-gallery` | photo/camera, photo/gallery (phone) | rows in Search's sheet, height `size-target`, camera and image icons | — |
````

Becomes: nothing, it goes.

**docs/design/item.md Elements, a row**

Now:

````text
| `photo-add-camera`, `photo-add-gallery` | photo/camera, photo/gallery | rows in Search's sheet | — |
````

Becomes: nothing, it goes.

**docs/design/place.md Strings, one row (`addFromGallery` stays, for the refused camera, and `addPhotoTitle`, the title of Windows' file window)**

Now:

````text
| `openCamera` | Open camera | Apri la fotocamera |
````

Becomes: nothing, it goes.

**docs/design/item.md, the strings shared with the Place page**

Now:

````text
`addPhoto`, `addPhotoTitle`, `openCamera`, `addFromGallery`
````

Becomes:

````text
`addPhoto`, `addPhotoTitle`, `addFromGallery`
````

## 40. A search field on the Places screen

**docs/design/places.md, new decision 7**

New:

````text
| 7 | Finding a place | a field "Find a place", where Search has its own (phone: at the bottom; Windows: at the top). While text is typed, the list shows the matching places, each with its path: every word is somewhere in the path, case and accents ignored, and at least one in the place's own name, as in the pickers (`docs/design/place.md` decision 7). A tap opens the place; clearing the field, or back, brings the whole list back |
````

## 41. After New place on the phone

**docs/design/places.md decision 4, added at the end**

New:

````text
Once added, the new place opens: its page on the phone, its pane on Windows
````

## 42. Taking a wrong field or value off

**R46 Rule, added at the end**

New:

````text
A field added to a single item, place or wish can be taken off it again; its value is kept out of sight and shows again if the field is added back.
````

**R46 Acceptance, added at the end**

New:

````text
A field taken off the one item or place it was added to no longer shows there, and Undo puts it back with its value.
````

**R44 Acceptance, added at the end**

New:

````text
A value of any type can be cleared.
````

**docs/design/item.md decision P10, added at the end (the Place page's Fields follow it)**

New:

````text
A field added to this item alone has ✕ in its row, which takes it off with Undo (10 s); a field that comes from a tag has none. Emptying a number, a date or a web link clears its value
````

**docs/design-register.md, Stage 3, entry removed once decided**

Now:

````text
- **Clearing a number, date or web link** (stage 3 gate review). Emptying such a field puts the old value back, so a
  value typed by mistake can be changed but not taken out. Text can be emptied.
````

Becomes: nothing, it goes.

## 43. Do split items keep their custom fields?

**R28 Rule**

Now:

````text
and it can be split into separate items later.
````

Becomes:

````text
and it can be split into separate items later, each with the same name, place, notes, tags and custom fields with their values; its photos stay with the first.
````

**R28 Acceptance, added at the end**

New:

````text
Each item of a split keeps the custom fields and their values.
````

**docs/design/item.md Strings, `splitWhy`, English**

Now:

````text
“%s” becomes separate items of 1, each with its name, notes and tags. Undo is offered afterwards.
````

Becomes:

````text
“%s” becomes separate items of 1, each with its name, place, notes, tags and fields. Undo is offered afterwards.
````

**docs/design/item.md Strings, `splitWhy`, Italian**

Now:

````text
«%s» si divide in oggetti separati, uno per pezzo, tutti con lo stesso nome, le stesse note e le stesse etichette. Dopo si può annullare.
````

Becomes:

````text
«%s» si divide in oggetti separati, uno per pezzo, tutti con nome, posto, note, etichette e campi uguali. Dopo si può annullare.
````

## 44. When "photo first, then name" is built

**R29 Values, photo first row**

Now:

````text
| Photo first | photographed first, then named |
````

Becomes:

````text
| Photo first | photographed first, then named; it comes with stage 4's logging from a photo (R79) |
````

**R29 Acceptance (and its copy in the Acceptance list)**

Now:

````text
Each of the three paths (name only; photo first, then name; placed in a settled area) ends in a saved item.
````

Becomes:

````text
Each of the three paths (name only; photo first, then name; placed in a settled area) ends in a saved item: name only from stage 2, a settled area from stage 3, photo first from stage 4 (R100).
````

**R100 stage 4 row, Holds**

Now:

````text
suggestions from photos; count; split a photo into items;
````

Becomes:

````text
logging that starts from a photo, named afterwards (R29); suggestions from photos; count; split a photo into items;
````

## 45. "About" on counts the app counted exactly

**R26 Rule**

Now:

````text
An item can carry an optional quantity. Suggested counts are approximate by default ("about 5") and always editable. Under "Estimated quantities", an "Accuracy" setting has the switches below, which ask for exact counts instead; the labels are the owner's drafts, settled with the Settings screen.
````

Becomes:

````text
An item can carry an optional quantity, exact or approximate ("about 5"). A suggested count is taken as the recogniser gives it: exact when it counted the things one by one, approximate when they overlap or are partly hidden. Every count can be edited.
````

**R26 Why**

Now:

````text
Exact counts matter mainly where items link to shopping; an estimate first keeps logging quick.
````

Becomes:

````text
Exact counts matter mainly where items link to shopping; elsewhere an estimate keeps logging quick. A count made one by one has no "about" to remove (R80).
````

**R26 Values, removed**

Now:

````text
**Values:**

| Switch | Exact counts for | Default |
|---|---|---|
| "Personal inventory (all modules)" | every item | off |
| "Pantry module" | Pantry items (R97) | off |
````

Becomes: nothing, it goes.

**R26 Acceptance (and its copy in the Acceptance list)**

Now:

````text
A suggested count shows as "about N" and can be edited. With a switch on, suggestions in its scope ask for an exact count; with both off, every suggestion is approximate.
````

Becomes:

````text
A line the recogniser gives with a plain number is suggested with that number, and a line it gives as "about N" is suggested as "about N"; both can be edited.
````

**R26, new Not after the Acceptance, if 68 is refused**

New:

````text
**Not:** An "Accuracy" setting that asks for exact counts: the recognition instructions are not changed (R73), so a switch could only stop the user at each line.
````

**R26, the new Not, if 68 is accepted**

New:

````text
**Not:** An "Accuracy" setting that asks for exact counts: the recognition instructions already ask for things to be counted one by one (R73), so a switch could only stop the user at each line.
````

**Glossary, Line**

Now:

````text
| Line | One entry in a recogniser's answer, in the form "about N x name". |
````

Becomes:

````text
| Line | One entry in a recogniser's answer, in the form "N x name" or "about N x name". |
````

**docs/purpose-map.json, Settings "holds" (purpose-map.md is generated from it; function ch-42 goes too, in docs/purpose-map/chatelaine.json and in docs/purpose-map/maps/cand-hybrid.json, cand-module.json and cand-purpose.json; then score the map again, copy the new tables and the new count of functions, 106, into docs/purpose-map.json, and render)**

Now:

````text
 choose approximate or exact counts;
````

Becomes: nothing, it goes.

**R79 Rule**

Now:

````text
a list of "about N x name" lines
````

Becomes:

````text
a list of "N x name" or "about N x name" lines
````

## 46. Typing DELETE for an empty place or tag

**R152 Rule**

Now:

````text
a place, a site or a tag is deleted for good, so its question asks the user to type the word for delete (DELETE, or ELIMINA in Italian; capitals and spaces around it not checked) before the delete can be confirmed.
````

Becomes:

````text
a place, a site or a tag is deleted for good. If it holds or is used by anything (a place or a site: an item or a place inside it, a photo, notes, a tag or a field value; a tag: an item, a place, a field or a sub-tag), its question asks the user to type the word for delete (DELETE, or ELIMINA in Italian; capitals and spaces around it not checked) before the delete can be confirmed; an empty or unused one gets the plain question.
````

**R152 Acceptance (and its copy in the Acceptance list)**

Now:

````text
and a place's, a site's or a tag's cannot be confirmed until the word is typed.
````

Becomes:

````text
and that of a place, a site or a tag that holds or is used by anything cannot be confirmed until the word is typed; that of an empty or unused one asks for no word.
````

**docs/design/place.md decision 9, added at the end**

New:

````text
An empty place or site (no items, places, photo, notes, tags or field values) gets the question without the word, saying only "This can’t be undone.", Keep it focused
````

**docs/design/tags.md decision 5, added at the end**

New:

````text
A tag on nothing (no item, place, field or sub-tag) gets the question without the word, Keep it focused
````

## 47. Deleting an item without a question

**R152 Rule**

Now:

````text
Items, places and tags can be deleted, every delete asks first, and what
````

Becomes:

````text
Items, places and tags can be deleted, every delete except an item's asks first, and what
````

**R152 Rule**

Now:

````text
An item goes to the trash;
````

Becomes:

````text
An item goes to the trash at once, and the line that says so offers Undo;
````

**R152 Why, added at the end**

New:

````text
An item's delete needs no question, since the trash brings it back whole.
````

**R152 Acceptance**

Now:

````text
Each delete asks before it acts,
````

Becomes:

````text
An item's delete acts at once and offers Undo; every other delete asks before it acts,
````

**docs/design/item.md decision P12**

Now:

````text
the question: "Delete “Bleach”?" / "It goes to the trash for 30 days on this device and the others it syncs with, and comes back whole if you restore it. After that it is deleted for good." Keep it / Delete. Replaces decision 7's body; items get no typed word (places and tags do, `docs/design/place.md` decision 9)
````

Becomes:

````text
no question: the item goes to the trash, the page closes as in decision 7, and "Deleted “Bleach”" shows for 10 s, now with Undo, which brings it back whole. The Delete key on Windows does the same (W2). Replaces decision 7's question and W4; places and tags keep theirs (`docs/design/place.md` decision 9)
````

## 48. Undo after tagging many items at once

**docs/design/search.md Stage 3 additions, new decision S7**

New:

````text
| S7 | Adding a tag to several items | the undo bar "Added “red” to 34 items · Undo" (10 s, as a tag removal). It counts the items that did not have the tag, and Undo takes it off exactly those |
````

**docs/design/search.md Strings, new row**

New:

````text
| `addedTag` | Added “%1$s” to %2$d items (1: "to 1 item") | Aggiunta l’etichetta «%1$s» a %2$d oggetti (1: "a 1 oggetto") |
````

## 49. Seeing and putting back what is out

**docs/design/search.md Stage 3 additions, new decision S8**

New:

````text
| S8 | What is still out | a filter "Taken out · 12" beside "Not placed", shown only while something is taken out (R30). With it on, the toolbar's first button is "Put back" in place of Move…: it puts every selected item back in its own place in one action, with the undo bar "Put back 12 items · Undo" (10 s) |
````

**docs/design/search.md Strings, new rows (Italian: the word chosen for `takenOut`)**

New:

````text
| `filterTakenOut` | Taken out · %d | In uso · %d |
| `putBackMany` | Put back %d items (1: "Put back 1 item") | Rimessi a posto %d oggetti (1: "Rimesso a posto 1 oggetto") |
````

## 50. Changing "A separate site" later

**docs/design/place.md decision 3**

Now:

````text
A top-level place: "Top level" with Move place…. A site: "A site" and no Move (sites stay at the top)
````

Becomes:

````text
A top-level place: "Top level" with Move place…. A site: "A site" and no Move (sites stay at the top). Both show New place's check box "A separate site", which can be ticked and unticked at any time; what is inside stays as it is
````

## 51. Search in notes, fields and place tags

**(a) R81 Rule, added at the end**

New:

````text
Words also match an item's notes and its text and choice fields. Items found by name, tag or place come first; one found only through a note or a field says which.
````

**(a) R81 Acceptance, added at the end (and its copy in the Acceptance list)**

New:

````text
An item with "Acme" only in its Brand field is found by "acme", below the items with "Acme" in their name, and its row says Brand.
````

**(b) R81 Rule, added at the end**

New:

````text
A tag on a place matches for every item inside it.
````

**(b) R81 Acceptance, added at the end (and its copy in the Acceptance list)**

New:

````text
With "christmas" on a box, a search for "christmas" finds the items in the box.
````

**(a) docs/design/search.md decision S4, added at the end**

New:

````text
Words also match an item's notes and its text and choice fields (R81); a row found only there says which
````

**(b) docs/design/search.md decision S4, added at the end**

New:

````text
A tag on a place matches for every item inside it (R81)
````

**(a) docs/design/search.md decision S5**

Now:

````text
One flat list in stage 2's order, no headings by place
````

Becomes:

````text
One flat list in stage 2's order, with the items found only through a note or a field after the others, no headings by place
````

**(a) docs/design/search.md decision S6 and its Strings row `emptyResultsBody` (EnStrings.kt too)**

Now:

````text
"Search looks in item names, tags and places."
````

Becomes:

````text
"Search looks in names, tags, places, notes and fields."
````

**(a) ItStrings.kt, `emptyResultsBody`; the text as line 7.3 leaves it, or today's if you strike that line**

Now:

````text
La ricerca comprende i nomi degli oggetti, le etichette e i posti.
````

Becomes:

````text
La ricerca comprende nomi, etichette, posti, note e campi.
````

## 52. Italian singular and plural in Search

**R81 Rule, added at the end**

New:

````text
When nothing matches as typed, search tries once more with the last vowel off every word of four letters or more, matched at the start of a word.
````

**R81 Acceptance, added at the end**

New:

````text
With nothing named "scarpa", a search for "scarpa" finds "Scarpe invernali", and "cavo" finds "Cavi".
````

## 53. Next and previous photo with the mouse

**docs/design/camera.md decision 4**

Now:

````text
An item's photos swipe (phone) or go with ← → (Windows), titled "Bleach · 1 of 2".
````

Becomes:

````text
An item's photos swipe (phone) or go with ← → (Windows), titled "Bleach · 1 of 2". On Windows two arrow buttons beside the title do the same, shown when there is more than one photo, each disabled at its end, with its key as the tooltip.
````

## 54. Handles on a mark that do nothing

**docs/design/camera.md decision 8**

Now:

````text
A tap on a frame selects it (4 dp edge, a light fill, handles; its row lit)
````

Becomes:

````text
A tap on a frame selects it (4 dp edge, a light fill, no handles until a frame can be resized; its row lit)
````

**docs/design/camera.md Elements, `region-N`**

Now:

````text
selected 4 dp edge with handles; a new frame dashed with handles
````

Becomes:

````text
selected 4 dp edge; a new frame dashed; no handles until a frame can be resized
````

## 55. More time to tap Undo

**docs/design/search.md decision 6**

Now:

````text
then an Undo bar for 10 s or until the next action
````

Becomes:

````text
then an Undo bar for 10 s (longer when Android's "Time to take action" setting asks for it; the same holds for every undo bar and notice) or until the next action
````

## 56. Years written with two digits

**docs/design/fields.md, Decisions, new row (11, or 10 if 1 is refused)**

New:

````text
| 11 | Years of two digits | a year typed with two digits, after a day and a month, is of this century: 31/3/27 is 31/03/2027 |
````

**docs/design/fields.md, Names and values, Dates**

Now:

````text
A year of two digits is not read; digits alone take a year from 1900.
````

Becomes:

````text
A year of two digits is read as this century's after a day and a month (31/3/27), not after a month alone nor in digits alone, which take a year from 1900.
````

## 57. Windows syncs when you come back to it

No rule or record changes.

## 58. Typing on after you pick a field or name a tag

**docs/design/item.md decision P10, added at the end (docs/design/place.md follows it: the same button does the same on both pages)**

New:

````text
; the field just added has the cursor
````

**docs/design/search.md, Windows, after the sentence on the tag panels**

New:

````text
In Add tag, Enter (Done on the phone) puts on the tag with exactly the name typed, or adds it as a new tag when no tag has it.
````

## 59. Split stage 4's test between phone and PC

**R62 Rule**

Now:

````text
Image recognition is core: a small model ships with the app, and a larger, more accurate one is an optional download. Recognition runs on both devices.
````

Becomes:

````text
Image recognition is core: a small model ships with the app and names single things, and a larger, more accurate one, which reads crowded photos, is an optional download, on the PC first. Recognition runs on both devices: the phone names a single thing on the spot, and the PC reads the crowded photos, its own and those synced from the phone. Logging never waits for it: the user can type the lines by hand in the same form at any time (R79).
````

**R62 Why**

Now:

````text
The PC can run larger recognisers than the phone: in stage 0, Qwen3-VL-8B ran on a desktop PC at about 48 s a photo (`docs/evidence/stage0-recognition.md`).
````

Becomes:

````text
The PC can run larger recognisers than the phone: in stage 0 the best pair that fits the phone got 60% of a crowded drawer's lines wrong, while Qwen3-VL-8B on a desktop PC, at about 48 s a photo, got 5% wrong on the lines that were compared (`docs/evidence/stage0-recognition.md`).
````

**R62 Acceptance**

Now:

````text
As stage 4's gate requires (R100), R65's bar is met on both target phones, and R06, R07 and R08 pass.
````

Becomes:

````text
As stage 4's gate requires (R100), R65's phone rows are met on both target phones and its PC rows on the owner's PC, and R06, R07 and R08 pass. With no answer from a recogniser, the same photo is logged by typing its lines.
````

**R63 Values, Eyes (small) row, Used for**

Now:

````text
| R06 to R08: objects, counts, rough tags |
````

Becomes:

````text
| single things (R06): name, count, rough tags |
````

**R63 Values, Eyes (large) row**

Now:

````text
| Eyes (large) | larger recogniser or multimodal model, Qwen3-VL class (R76) | optional download | better recognition in crowded photos |
````

Becomes:

````text
| Eyes (large) | larger recogniser or multimodal model, Qwen3-VL class | optional download, on the PC from stage 4; on the phone only if one meets R65's phone rows and, within the same time, its crowded-boxes row (R76) | crowded photos (R07, R08) |
````

**R63 Acceptance**

Now:

````text
Each optional model measurably improves a scenario, as stage 9's gate requires (R100).
````

Becomes:

````text
The recognisers meet R65, as stage 4's gate requires, and each other optional model measurably improves a scenario, as stage 9's gate requires (R100).
````

**R65 Rule, first sentence**

Now:

````text
Recognition passes when every row below holds on both target phones, a Snapdragon 888 flagship and a Snapdragon 695 budget phone; the slower one sets the bar.
````

Becomes:

````text
Recognition passes when, with no online AI service (R78), the phone rows below hold on both target phones, a Snapdragon 888 flagship and a Snapdragon 695 budget phone, and the PC rows hold on the owner's PC (R20). Of the two phones, the slower one sets the bar.
````

**R65 Why**

Now:

````text
About 10 s is the longest wait the owner accepts standing at a drawer, and a third of the items found is where correcting starts to beat typing. The owner may revise the numbers.
````

Becomes:

````text
About 10 s is the longest wait the owner accepts standing at a drawer; a PC working through synced photos keeps nobody waiting. A third of the things found is where correcting starts to beat typing, as long as few lines are wrong: in stage 0 a pair on the phone found 26% with 60% of its lines wrong, and correcting that would cost more than it saves. The owner may revise the numbers.
````

**R65 Values**

Now:

````text
| Measure | Bar |
|---|---|
| Time | at most about 10 s per photo |
| Stability | no crash or overheating across the set |
| Single objects (R06) | the right name among the first three suggestions in at least 4 of 5 photos |
| Crowded boxes (R08) | at least a third of the items found, and correction quick enough for the rest |
````

Becomes:

````text
| Measure | Device | Bar |
|---|---|---|
| Time | phone | at most about 10 s per photo |
| Stability | phone and PC | no crash or overheating across the set |
| Single objects (R06) | phone | the right name among the first three suggestions in at least 4 of 5 photos |
| Crowded boxes (R08) | PC | over the crowded photos taken together, at least a third of the things found and at most 1 line in 10 wrong, scored as R66 says; no time limit, since the photos wait in a queue (R70) |
````

**R65 Evidence**

Now:

````text
by the owner's blind marks no offline recogniser met the bar
````

Becomes:

````text
by the owner's blind marks no offline recogniser met the bar as it was then, asked of the phones alone. The best pair that fits them named 6 of 10 single things and got 60% of a drawer's lines wrong. Qwen3-VL-8B on a PC named 9 of 10 and got 5% wrong on the lines that were compared; it failed on 1 drawer of 10 (a repeat loop, which R74 now cuts), and its extra lines, about 2 a drawer, and the share of the things it found were not scored, so whether it passes the PC row is not known yet
````

**R65 Acceptance**

Now:

````text
The bar is met on both target phones, as stage 4's gate requires (R100).
````

Becomes:

````text
The phone rows are met on both target phones and the PC rows on the owner's PC, as stage 4's gate requires (R100).
````

**R65 Not**

Now:

````text
The Snapdragon 845 phone, the first target: too old for this project.
````

Becomes:

````text
The Snapdragon 845 phone, the first target: too old for this project. Crowded boxes asked of the phones, the first bar: in stage 0 the best pair that fits them found 26% of the things, with 60% of its lines wrong. An online AI service counted towards the bar: every job works with no network (R15).
````

**R66 Rule**

Now:

````text
For a crowded photo, each recogniser's answer is scored on as many lines as the shortest answer for that photo.
````

Becomes:

````text
Against R65's bar, every line of an answer counts, once R74 has cut its repeated lines and capped it: the share of the photo's things it names right, and the share of its lines that are wrong. The photo's things are those on its answer sheet, which the owner has checked. Only when recognisers are compared with each other is each answer scored on as many lines as the shortest answer for that photo, and that score is never used for the bar.
````

**R66 Why**

Now:

````text
Extra lines are extra reading.
````

Becomes:

````text
The bar must give a recogniser the same score whatever it is compared with. In a comparison, extra lines are extra reading.
````

**R66 Evidence**

Now:

````text
Used for the crowded scores in `docs/evidence/stage0-recognition.md`.
````

Becomes:

````text
The comparison was used for the shares of right lines in `docs/evidence/stage0-recognition.md`. Not checked: no recogniser has been scored against the bar as it now reads.
````

**R100 stage 4 row, Holds**

Now:

````text
small open-vocabulary recognition model on phone and PC (PC works on synced phone photos);
````

Becomes:

````text
small open-vocabulary recognition model on phone and PC, for single things; a larger recogniser on the PC for crowded photos, its own and those synced from the phone, and its download screen; typing the same lines by hand (R79);
````

**R100 stage 4 row, Done when**

Now:

````text
the bar of R65 is met on both target phones; R06, R07 and R08 pass
````

Becomes:

````text
the phone rows of R65 are met on both target phones and its PC rows on the owner's PC; R06 passes on the phone, and R07 and R08 with the PC's answers
````

**R100 stage 9 row, Holds**

Now:

````text
large recogniser; labeller LLM; download screen
````

Becomes:

````text
a larger recogniser for the phone, if one meets R65's phone rows and, within the same time, its crowded-boxes row (R76); labeller LLM, on the download screen of stage 4
````

**docs/evidence/stage0-recognition.md, Results, first paragraph**

Now:

````text
The bars are those of SPEC R65: singles 8 of 10 (the right name among the first three suggestions in at least 4 of 5 photos), crowded at least a third of the items found.
````

Becomes:

````text
The bars are those SPEC R65 had in stage 0, for the phones alone: singles 8 of 10 (the right name among the first three suggestions in at least 4 of 5 photos), crowded at least a third of the items found. Since then R65 asks single things of the phones and crowded boxes of the PC, with a limit on wrong lines and no time limit on the PC, and the size limit of SPEC R19 was dropped (2026-11-22).
````

## 60. Correcting an answer must beat typing it

**R79 Rule**

Now:

````text
Turning a close line into the right one, fixing a count and dropping a wrong line are each quick.
````

Becomes:

````text
Turning a close line into the right one, fixing a count, dropping a wrong line and typing a missing one are each quick, and one action clears a bad answer, leaving the empty form for typing.
````

**R79 Why**

Now:

````text
The stage 0 scores show most misses are close names rather than wrong ones (`docs/evidence/stage0-recognition.md`).
````

Becomes:

````text
In stage 0 the large recognisers' misses were mostly close names rather than wrong ones, while the best pair on the phone got most lines wrong (`docs/evidence/stage0-recognition.md`), so a bad answer has to be quick to clear as well.
````

**R79 Acceptance**

Now:

````text
On the built form, a typical drawer (10 lines: 8 right, 1.5 close, 0.5 wrong) is corrected within the time and the taps that the typical-drawer task model predicts for the chosen layout, and the owner's tap check on the phone confirms it. The limits are set when the form's layout is chosen.
````

Becomes:

````text
On the built form, on the owner's phone, logging a drawer by correcting the recogniser's answer, missing lines included, takes less time and fewer taps than typing every line by hand. It is checked on a typical drawer (10 lines: 8 right, 1.5 close, 0.5 wrong) and on one of R65's crowded photos as the adopted recogniser answers it, and the owner's tap check confirms both.
````

**R69 Rule**

Now:

````text
Recognition is a hint, never the record. Crowded or overlapping photos are expected to be partly wrong: R08 depends on easy correction, not on accuracy.
````

Becomes:

````text
Recognition is a hint, never the record: nothing it proposes becomes an item until the user saves it. Crowded or overlapping photos are expected to be partly wrong, so R08 needs easy correction (R79) as well as the accuracy of R65.
````

**R69 Acceptance**

Now:

````text
**Acceptance:** R08 passes.
````

Becomes:

````text
**Acceptance:** R08 passes. A proposal not yet accepted shows in no search and no count, and as an item nowhere. A later run on the same photo changes nothing the user saved or corrected.
````

## 61. Proposals made on the PC reach the phone

**R42 Rule, added at its end**

New:

````text
 Open proposals are kept with their photo and sync like any other record (R51). One that is accepted, corrected or discarded on one device is settled on both; accepted on both before a sync, it makes one item. Only a photo taken or chosen to log things from is read, never one that is just kept, such as a settled area; it is read once, unless the user asks again.
````

**R42 Acceptance, added at its end**

New:

````text
 A drawer photographed on the phone and read on the PC shows its proposals on the phone after a sync, and one discarded on either device does not come back on the other. A photo added to a place only to keep it gets no proposals.
````

**R41 Rule, first sentence**

Now:

````text
A photo belongs to an item or to a place.
````

Becomes:

````text
A photo belongs to an item or to a place; one whose proposals are still open may belong to neither yet (R42).
````

**R100 stage 4 row, Holds, added at its end**

New:

````text
; proposals that sync between the devices (R42)
````

## 62. If no phone model passes, how stage 4 closes

**R65 Rule, added at its end**

New:

````text
 If no recogniser meets the phone rows in stage 4's timed round, the stage closes on the PC rows, with R06 passing on the PC's answers. Until one meets them, the phone app ships without a small recogniser (R19, R62) and suggests no names of its own.
````

**R62 Rule, added at its end**

New:

````text
 Until a small model meets R65's phone rows, none ships with the phone app.
````

**R19 Rule**

Now:

````text
The small recogniser and the text-similarity model ship with the app
````

Becomes:

````text
The small recogniser, once one meets R65's phone rows, and the text-similarity model ship with the app
````

**R100 stage 4 row, Done when, added at its end**

New:

````text
; if no recogniser meets the phone rows, the stage closes as R65 says
````

## 63. The AI key: when it comes and what it sends

**R78 Rule**

Now:

````text
It is off by default; only when it is on are photos sent, each with the tightened instructions (R73), not a bare question.
````

Becomes:

````text
It is off by default. With it on, only a photo the user asks to have recognised is sent, never one that is just added, with the tightened instructions (R73), not a bare question. The key stays on the device it was typed on: never in the sync folder, a backup or an export. When a call fails, the form opens for typing and says why in one line. The screen that takes the key says that photos go to that provider under its own terms, and that the provider may ask for a paid key.
````

**R78 Acceptance**

Now:

````text
With the key off, no photo leaves the device. With it on, each photo is sent with the tightened instructions, and the answer comes back as proposals.
````

Becomes:

````text
With the key off, no photo is sent to any service. With it on, adding a photo sends nothing; asking for recognition sends that photo once, with the tightened instructions, and the answer comes back as proposals. The key is in no sync file, backup or export. With no network, the same photo is logged by typing, and one line says why.
````

**R78 Not**

Now:

````text
Offline recognition only: no offline recogniser met R65 in stage 0.
````

Becomes:

````text
Offline recognition only: no recogniser that fits the phone reads a crowded drawer well enough yet (R65).
````

**R100 stage 4 row, Holds, added at its end**

New:

````text
; the optional AI-service key (R78)
````

**R100 stage 4 row, Done when, added at its end**

New:

````text
; R78 passes
````

## 64. Which models to try before stage 4

**docs/design-register.md, Stage 4 (recognition and the logging form), new first entry**

New:

````text
- **Models to try before stage 4 is planned.** On the PC: Qwen3-VL-4B and Qwen3.5-4B (Apache-2.0, about 3 to 3.5 GB each), each run over the stage 0 photos once with the unchanged instructions (R73) and, if the entries on Italian names (66 and 67 of the pass of 2026-12-25) were accepted, once more with the names asked for in Italian, noting the time, the memory and whether the graphics card did the work. If one stays near Qwen3-VL-8B's marks, R63's Eyes (large) row names it. For the phone: SigLIP 2 Large (Apache-2.0) in place of Base as the naming half, first on the PC over the 10 photos of single things, with stage 0's detector. Only if it names 8 of 10 is it converted with stage 0's 8-bit method and timed on both phones.
````

## 65. No small version of the PC's model on the phone for now

**R76 Rule**

Now:

````text
Does a smaller model of the Qwen3-VL family, 2B or 4B, keep enough of the 8B model's naming on the Snapdragon 888 phone within R65? It is open for stage 0.
````

Becomes:

````text
Does a small multimodal model, 2B or 4B, such as those of the Qwen3-VL family, meet R65's phone rows and, within the same time, its crowded-boxes row on both target phones? It is needed by stage 4.
````

**R76 Default**

Now:

````text
none proposed: it waits on a measurement the source has not made.
````

Becomes:

````text
No, until one is measured to meet it on both phones. A 4B model is tried on the PC first (R62).
````

**R76 Why**

Now:

````text
Offline on a PC, Qwen3-VL-8B names nearly as well as the cloud models, but fails R65 on time (about 48 s per photo on a desktop PC) and is a 5.75 GB download. A smaller model may fit the phone; whether it keeps the naming is unmeasured.
````

Becomes:

````text
Offline on a PC, Qwen3-VL-8B names nearly as well as the cloud models, but it takes about 48 s per photo there and is a 5.75 GB download. Gemma 4 E2B, the closest in size tried on a phone, took 15 s or more per photo (`docs/evidence/stage0-recognition.md`), and in an example Arm published a 2B model took about 25 s on a newer phone. No Qwen3-VL model below 8B has been measured on the target phones.
````

## 66. Test the chosen models on new photos

**R65 Rule, the sentence on the photos**

Now:

````text
It is measured on a fixed set of about 20 photos taken for the purpose and kept out of the repository.
````

Becomes:

````text
It is measured on photos taken for the purpose and kept out of the repository, on which no setting or instruction was adjusted: at least 10 of single things and 5 of crowded boxes, some in dim light. The 20 photos of stage 0 serve for choosing and adjusting.
````

## 67. Recognised names in Italian, tested in Italian

**R68 Rule, added at its end**

New:

````text
 Names come in the interface language (R82): a recogniser with a fixed list carries every name in Italian and English, and one that follows instructions is told the language.
````

**R65 Rule, added at its end**

New:

````text
 The owner marks the answers with the interface in Italian; for a recogniser with a fixed list of names, the English side is checked as a list.
````

**R100 stage 4 row, Holds, added at its end**

New:

````text
; recognised names in Italian and English
````

## 68. When the recognition instructions may change

**R73 Rule**

Now:

````text
The recognition instructions are not tuned further.
````

Becomes:

````text
The recognition instructions, kept in `docs/recognition-instructions.md`, are not tuned further. They change only where another rule needs it, such as no split by colour (R80) or names in the interface language (R82), and a small recogniser on the phone may have instructions of its own, chosen once before stage 4 is built. Each change is scored first, on photos not used for R65's bar.
````

**R73 Why**

Now:

````text
Every change to the instructions lost accuracy somewhere, and the owner judged that more rules confuse the model and lengthen the user's work.
````

Becomes:

````text
Both changes tried on Qwen3-VL-8B lost accuracy somewhere, and the owner judged that more rules confuse the model and lengthen the user's work. A small model is another case: with these instructions Gemma 4 E2B copied their examples and named fewer things.
````

**R73 Acceptance**

Now:

````text
none: a working practice.
````

Becomes:

````text
The instructions the app sends to each recogniser are its current text in `docs/recognition-instructions.md`, which also keeps the text used in stage 0.
````

**R73 Not**

Now:

````text
Instructions tuned to a model's faults, or anti-repeat rules added to them: each lost accuracy on the stage 0 photos.
````

Becomes:

````text
Instructions tuned to a large recogniser's faults, or anti-repeat rules added to them: each lost accuracy on the stage 0 photos.
````

**docs/recognition-instructions.md, new file, in the same change (after the publish check)**

New:

````text
The instructions used in stage 0, word for word, from the owner's private stage 0 folder.
````

## 69. Only models with a free licence

**R72 Rule**

Now:

````text
Each model's licence is checked before it is adopted. The weights' licence must allow redistribution from a GPL app's download screen.
````

Becomes:

````text
Each model's licence is checked before it is adopted, in the stage that adopts it. The weights' licence is a free one, such as Apache-2.0, MIT, GPL-3.0 or AGPL-3.0: it allows redistribution with a GPL app, inside its package or from its download screen, and sets no limit on who may use the model or for what.
````

**R72 Acceptance**

Now:

````text
Every adopted model has its licence recorded, and each licence allows redistribution from a GPL app's download screen.
````

Becomes:

````text
Every adopted model is listed in `THIRD_PARTY.md` with its source, version and licence, and each licence is a free one that allows redistribution with a GPL app.
````

**R100 stage 9 row, Holds**

Now:

````text
; licence checks
````

Becomes: nothing, it goes.

## 70. Who reads expiry dates, and is it checked

**R63 Values, Reader row**

Now:

````text
| Reader | the multimodal recogniser; a small open-source text reader (OCR) only if it cannot | with the recogniser | label text, such as expiry dates (R109) |
````

Becomes:

````text
| Reader | a small open-source text reader (OCR), chosen in stage 4; the multimodal recogniser where it reads better | base | label text, such as expiry dates (R109) |
````

**R109 Evidence**

Now:

````text
Not checked: whether the multimodal recogniser reads label text well enough (R63).
````

Becomes:

````text
Not checked: no text reader has been chosen or measured yet (R63).
````

**R19 Rule, added at its end**

New:

````text
 The text reader (R63) ships with the app too.
````

**R100 stage 4 row, Done when, added at its end**

New:

````text
; R109 passes
````

## 71. Where suggested tags come from in stage 4

**R39 Rule, added at its end**

New:

````text
 In stage 4 they are rough: the tags the user already gave to items of the same name, and a few general ones from a built-in list of common things, in Italian and English. Stage 5 adds those of similar items (R71).
````

## 72. The small recogniser comes inside the app

**R77, the whole rule, removed**

Now:

````text
### Q-R77 · Recogniser as a first-use download

**Rule:** May the recogniser be downloaded on first use, like the speech model (R19)? It is open for stage 0.

**Default:** none proposed: the source leaves it to the owner, with no leaning.

**Why:** R19 ships the small recogniser inside the phone download, and only the speech model waits for first use; the best offline namer in stage 0 is far larger (R76).

**Since:** 2026-11-22 · unrecorded · migrated
````

Becomes: nothing, it goes.

**Rule index, R77 line, removed**

Now:

````text
| Q-R77 | Recogniser as a first-use download | 6. Models and recognition |
````

Becomes: nothing, it goes.

**R19 Rule, last part**

Now:

````text
the speech model is downloaded on first use of dictation.
````

Becomes:

````text
the speech model is downloaded on first use of dictation, and a larger recogniser only when the user asks for it (R64).
````

**docs/evidence/stage0-recognition.md, Results, last paragraph**

Now:

````text
Two questions follow for stage 0: whether a smaller model of the same family (Qwen3-VL 2B or 4B) keeps enough of this on the Snapdragon 888 phone within SPEC R65 (SPEC R76), and whether the recogniser may be downloaded on first use like the speech model (SPEC R77, an owner decision).
````

Becomes:

````text
One question follows: whether a smaller model of the same family (Qwen3-VL 2B or 4B) keeps enough of this on the target phones within SPEC R65 (SPEC R76).
````

**docs/evidence/stage0-recognition.md, header, list of rules**

Now:

````text
R76, R77, R78
````

Becomes:

````text
R76, R78
````

## 73. Name the AI key as the one exception

**R64 Rule, first sentence**

Now:

````text
Every model runs on the device.
````

Becomes:

````text
Every model the app ships or downloads runs on the device; only an AI service the user turns on with their own key runs elsewhere (R78).
````

**R16 Rule, added at its end**

New:

````text
 The one exception is a photo the user has recognised by a Google AI service with their own key (R78).
````

## 74. The recogniser's list of names must be able to grow

**R68 Rule**

Now:

````text
The recogniser is open-vocabulary: image–text matching or a small multimodal model. The stage 0 spike measures this kind of model, not a fixed-class detector.
````

Becomes:

````text
The recogniser is open-vocabulary: its list of names can grow, with an app update, without training it again. It is image–text matching or a small multimodal model, not a fixed-class detector.
````

**R68 Why**

Now:

````text
R06 needs names outside the usual fixed detector classes: "headphones" is not among the 80 COCO classes.
````

Becomes:

````text
Homes hold far more kinds of things than a detector's fixed classes, and the names have to grow with the app and come in both languages (R18).
````

**R68 Acceptance**

Now:

````text
R06 passes: the recogniser names the headphones.
````

Becomes:

````text
R06 passes: the recogniser names the headphones. A name it did not have, such as "seam ripper", is proposed for a photo of that thing once an update adds it, with no new training.
````

## 75. No Windows widget in v1

**R89 heading**

Now:

````text
### Q-R89 · Windows widget
````

Becomes:

````text
### D-R89 · Windows widget
````

**Rule index, R89 line**

Now:

````text
| Q-R89 | Windows widget | 8. Place map, homepage and clear-box surfaces |
````

Becomes:

````text
| D-R89 | Windows widget | 8. Place map, homepage and clear-box surfaces |
````

**R89 Rule**

Now:

````text
What is the Windows equivalent of the home-screen widget: a tray, a startup window, or none? It is needed by stage 7.
````

Becomes:

````text
The home-screen widget has no Windows equivalent in v1.
````

**R89 Default, removed**

Now:

````text
**Default:** none proposed: the source lists the three options with no leaning.
````

Becomes: nothing, it goes.

**R89 Why**

Now:

````text
R87 brings the widget to Android first and leaves the Windows side open.
````

Becomes:

````text
The PC is a desk companion (R21), opened for a task, and the app's photo browsing keeps things in view there (R87).
````

**R89, new line after Why**

New:

````text
**Acceptance:** The Windows build has no widget, tray icon or startup window.
````

**R87 Values, Home-screen widget row**

Now:

````text
Android first; the Windows equivalent is R89
````

Becomes:

````text
Android only in v1 (R89)
````

## 76. The small language model waits for stage 9

**R67 Rule, first sentence**

Now:

````text
An optional on-device language model makes tag suggestions.
````

Becomes:

````text
An optional on-device language model names a new parent tag, and suggests function tags only if it does so better than the Similarity model (R63). It is chosen in stage 9.
````

**R63 Values, Labeller row, Model kind**

Now:

````text
small LLM, Qwen3 0.6B or Gemma class
````

Becomes:

````text
small LLM, chosen in stage 9 (R67)
````

**R63 Values, Labeller row, Used for**

Now:

````text
function tags for an item,
````

Becomes:

````text
function tags for an item (only if better than the Similarity model's),
````

**R100 stage 0 row, Holds**

Now:

````text
throwaway spike: small LLM and open-vocabulary recognition timed against R65 on the target phones
````

Becomes:

````text
throwaway spike: open-vocabulary recognition timed against R65 on the target phones
````

**R100 stage 9 row, Done when**

Now:

````text
each optional model measurably improves a scenario
````

Becomes:

````text
each optional model measurably improves a scenario, by a measure and a comparison agreed with the owner before it is tried
````

**R100 Evidence, at its start**

Now:

````text
**Evidence:** Stage 1 closed 2026-11-26:
````

Becomes:

````text
**Evidence:** Stage 0 closed 2026-11-25, when the owner approved the purpose map's Inventory screens; the small language model was not timed on the target phones, which moves to stage 9. Stage 1 closed 2026-11-26:
````

## 77. Splitting a dictated list without a language model

**R63 Values, Labeller row, Used for**

Now:

````text
, splitting a dictated list
````

Becomes: nothing, it goes.

**R100 stage 8 row, Holds**

Now:

````text
splitting a list into items
````

Becomes:

````text
splitting a list into items at pauses, commas and the words "and" and "e", with no language model
````

## 78. Restore a backup at any time, from Settings

**R61 Values, Restore row**

Now:

````text
| Restore | merges by stamps: edits newer than the backup survive on both devices |
````

Becomes:

````text
| Restore | offered from Settings at any time, on a new install too; merges by stamps: edits newer than the backup survive on both devices |
````

**R61 Acceptance, added at the end**

New:

````text
On a new install with no sync folder, a backup picked in Settings brings back its items, places, tags, fields and photos.
````

**R100 stage 3b row (entry 19), Holds; if 19 is refused, it is built before the owner's real data goes in, whatever the stage**

Now:

````text
both apps as installed builds, before the owner's real data goes in (R155);
````

Becomes:

````text
both apps as installed builds, and "Restore a backup…" always shown in Settings (R61), before the owner's real data goes in (R155);
````

**docs/design/settings.md, Decisions, new row after 17 (numbered 17, after 16, if 31 is refused)**

New:

````text
| 18 | Restore at any time | "Restore a backup…" shows under the backup folder's buttons at all times, also with no folder picked (outlined). While the recovery note offers it, only the note's button shows. When it ends, `restoreDone` shows under the button; a restore that fails says why in the same place, with the note's failure lines |
````

**docs/design/settings.md, Strings, new row after `restoring`**

New:

````text
| `restoreDone` | Backup restored. Changes newer than the backup were kept. | Backup ripristinato. Le modifiche fatte dopo il backup sono state conservate. |
````

## 79. Make a backup only when something changed

**R60 Values, Automatic backup row**

Now:

````text
| Automatic backup | once a day; the last 7 are kept |
````

Becomes:

````text
| Automatic backup | once a day, when something changed since the last one; the last 7 are kept |
````

**R60 Acceptance**

Now:

````text
an eighth daily backup leaves seven.
````

Becomes:

````text
an eighth daily backup leaves seven; a day on which nothing changed makes no backup.
````

**docs/design/settings.md, Strings, `backupNone`, English**

Now:

````text
Pick one, and a backup is made there each day; the last 7 are kept.
````

Becomes:

````text
Pick one, and a backup is made there each day something changed; the last 7 are kept.
````

**ItStrings.kt `backupNone`; the text as line 7.39 leaves it, or today's if you strike that line**

Now:

````text
l’app ne fa uno al giorno e tiene gli ultimi 7.
````

Becomes:

````text
l’app ne fa uno al giorno, se qualcosa è cambiato, e tiene gli ultimi 7.
````

**docs/design/settings.md, Strings**

Now:

````text
| `backupWhy` | One backup a day; the last 7 are kept. | Un backup al giorno; si tengono gli ultimi 7. |
````

Becomes:

````text
| `backupWhy` | One backup a day when something changed; the last 7 are kept. | Un backup al giorno, se qualcosa è cambiato; si tengono gli ultimi 7. |
````

**docs/design/settings.md, Elements**

Now:

````text
| `backup-why` | "One backup a day; the last 7 are kept." |
````

Becomes:

````text
| `backup-why` | "One backup a day when something changed; the last 7 are kept." |
````

**docs/design/settings.md, Decisions, row 4**

Now:

````text
and that the 7 kept backups are replaced within a week
````

Becomes:

````text
and that the 7 kept backups are replaced after 7 new ones
````

**docs/design/settings.md, Strings, new row after `lastBackup`**

New:

````text
| `lastBackupUnchanged` | %s · nothing changed since (`lastBackup`, then this, when a later check found nothing new) | %s · da allora nessuna modifica |
````

**docs/design/settings.md, Strings, `startBackupsBody`, English**

Now:

````text
With one a day and the last 7 kept, the backups from before the damage are replaced within a week.
````

Becomes:

````text
With one a day at most and the last 7 kept, the backups from before the damage are replaced after 7 new ones.
````

**ItStrings.kt `startBackupsBody`; the text as line 7.51 leaves it, or today's if you strike that line**

Now:

````text
L’app fa un backup al giorno e tiene gli ultimi 7, quindi entro una settimana quelli di prima del danno vengono sostituiti.
````

Becomes:

````text
L’app fa al massimo un backup al giorno e tiene gli ultimi 7: dopo 7 nuovi, quelli di prima del danno non ci sono più.
````

## 80. A stage for manual export and roll back

**R100 stage 5 row, Holds**

Now:

````text
search across languages (R82)
````

Becomes:

````text
search across languages (R82); the Backup and restore screen, opened from Settings: export to a folder the user picks, roll back to a backup, and the restore that Settings already offers (R60, R61)
````

**R60 Acceptance, added at the end**

New:

````text
On the phone and on Windows, the user can export to a folder they pick at any time.
````

**docs/design-register.md, heading**

Now:

````text
## Backup and restore screen (later)
````

Becomes:

````text
## Backup and restore screen (stage 5)
````

## 81. Say when changes wait because of a wrong clock

**R54 Rule, added at the end**

New:

````text
A change stamped more than a day ahead of this device's clock is not applied until that is no longer so, and Settings says that changes are waiting.
````

**R54 Acceptance, added at the end**

New:

````text
A change stamped two days ahead of this device's clock is not applied and Settings says so; once the clock is right, the next sync applies it.
````

**docs/design/settings.md, Strings, new row after `syncFailed`**

New:

````text
| `syncClockBehind` (under the sync folder's row, while changes wait) | Some changes are dated ahead of this device’s clock, so they wait. Check the date and time on your devices. | Alcune modifiche hanno una data successiva a quella di questo dispositivo, quindi aspettano. Controlla data e ora sui tuoi dispositivi. |
````

## 82. A restore near day 30 can be lost

**R152 Values, an item row**

Now:

````text
After 30 days, or when the user empties the trash (which asks first), it is deleted for good: its photos with it, and its shopping-list and store-list entries go; its prices and past receipts stay
````

Becomes:

````text
Emptying the trash in that time, which asks first, deletes it for good at once. After 30 days it can no longer be restored and is deleted for good by itself (with a sync folder 7 days later, so that a restore made in time on the other device arrives first). Its photos go with it, and so do its shopping-list and store-list entries; its prices and past receipts stay
````

**R152 Acceptance, added at the end**

New:

````text
With a sync folder, an item restored on one device on day 29 is still there on both when the other device first syncs on day 31; one that nobody restored shows nowhere after day 30, and goes with its photos and list entries from day 37.
````

**docs/design/trash.md, Functions**

Now:

````text
30 days are stamped so every device purges on the same day, and a restore past day 30 is refused.
````

Becomes:

````text
30 days are stamped so every device counts the same days, and a restore past day 30 is refused. With a sync folder the purge comes 7 days later (R152); until then the item is neither shown nor counted, and emptying the trash leaves it to that purge.
````

**docs/design/trash.md, Strings, the paragraph under the table**

Now:

````text
With a sync folder, an item past its 30 days leaves the list at once, and is deleted for good after the next sync: by
then an undo or a restore made on the other device has arrived (build).
````

Becomes:

````text
With a sync folder, an item past its 30 days leaves the list at once, and is deleted for good by the first sync 7 days
later (R152): by then an undo or a restore made in time on the other device has arrived.
````

## 83. A backup does not bring back what was deleted for good

**R61 Values, two new rows after Roll back to a backup**

New:

````text
| Added since the backup | stays, after a restore and after a roll back |
| Deleted for good since the backup | an item emptied from the trash, a place, a site or a tag (R152), a photo with its marks, a field with its values, and a tag taken off an item or a place stay gone, after a restore and after a roll back (R59); the roll back screen says so before it starts. Only a device that starts from an empty database with no sync folder (a new install, or a data file made anew after damage, R50) gets it back, since it does not know of the deletion |
````

**R61 Acceptance, added at the end**

New:

````text
A place deleted after the backup stays deleted after a restore and after a roll back on the same device.
````

## 84. Earlier values are not in the backups

**R52 Values, kept row**

Now:

````text
the last 50 entries per field, with no time limit, for as long as the record exists (an item emptied from the trash takes its history with it, R152)
````

Becomes:

````text
the last 50 entries per field, with no time limit, for as long as the record exists (an item emptied from the trash takes its history with it, R152) and this device's database lasts: a backup does not carry history (R60)
````

**R60 Values, Contents row**

Now:

````text
the purge registry, and the photos named by their hash (R56)
````

Becomes:

````text
the purge registry, and the photos named by their hash (R56); not the history, which stays in each device's own database (R52)
````

**docs/design-register.md, Sync (design pass), entry removed**

Now:

````text
- **History and backups.** History is not in backups.
````

Becomes: nothing, it goes.

## 85. Earlier values of places and tags cannot be seen

**R54 Rule**

Now:

````text
The overwritten value stays in history, so it can be restored.
````

Becomes:

````text
The overwritten value stays in history. An item's, and those of its fields, can be restored from the Item page; in v1 no page offers those of a place, a tag or a field's definition.
````

**R61 Acceptance**

Now:

````text
and the replaced state can be restored.
````

Becomes:

````text
and the values it replaced stay in history, from where an item's can be restored (R54).
````

**docs/design-register.md, Refinement pass (after v1), new entry**

New:

````text
- **Earlier values of a place (R52, R54).** The app keeps the earlier values of a place's fields, and the name,
  parent and notes a sync replaced, but no page shows them. The Place page could get the Item page's "Earlier
  values".
````

## 86. A later edit brings a deleted thing back

**R59 Values, Purge registry row**

Now:

````text
permanent: purged rows are recorded for good, since time-limited tombstones let deleted rows come back
````

Becomes:

````text
permanent: purged rows are recorded for good, since time-limited tombstones let deleted rows come back. An older copy never brings a purged row back; only an edit made after the purge, on a device that did not know of it yet, does (R54), and without what was purged with it, such as its photos, tags and field values
````

**R59 Acceptance**

Now:

````text
a purged row never comes back
````

Becomes:

````text
an older copy of a purged row never brings it back, while an edit made after the purge does
````

## 87. Sync code: own copy or shared library

**R58 Rule**

Now:

````text
The code is copied once for v1; whether it becomes a library shared with the earlier app is decided after stage 1.
````

Becomes:

````text
The code is copied once and stays Chatelaine's own; a fix that matters to both apps is copied by hand.
````

**R58, new Not line after Acceptance**

New:

````text
**Not:** A library shared with the earlier app: it would tie the releases of two apps together, with no difference the user can see.
````

## 88. Usage rate needs a record both devices share

**R110 Rule**

Now:

````text
Usage rate is worked out from what is already recorded, with nothing extra to log: in Pantry from quantity changes over time, in Wardrobe from "last worn" and laundry (R97).
````

Becomes:

````text
Usage rate is worked out from what the app records by itself, with nothing extra to log: in Pantry from quantity changes over time, in Wardrobe from "last worn" and laundry (R97). Each of these changes is kept as a small dated record, apart from the device's own-edit history (R52), and these records sync (R51) and back up (R60). A rise in stock, or an untick that takes it back (R138), does not count as use.
````

**R110 Acceptance**

Now:

````text
An item's usage rate appears once its quantity (Pantry) or its last-worn date (Wardrobe) has changed, with no extra entry asked of the user.
````

Becomes:

````text
An item's usage rate appears once its quantity (Pantry) has gone down or its last-worn date (Wardrobe) has changed, with no extra entry asked of the user. After a sync both devices show the same rate, and a restored backup brings it back.
````

## 89. Do both devices share the module switches?

**R118 Rule, after its sentence (addition)**

New:

````text
So do the module switches (R97), the savings export switch (R125), the answer to its one-time offer (R128), the items switched on for the run-out notification and its lead time (R149, R150), and each store's last bag price (R146), so both devices run the same modules. The receipt folder (R139) is each device's own.
````

**R118 Acceptance, at the end (addition)**

New:

````text
Turning Pantry on on one device turns it on on the other after a sync.
````

**R128 Rule, at the end (addition)**

New:

````text
It is not shown when the export is already on.
````

## 90. How a pinned store list opens

**R131 Rule**

Now:

````text
Opening it shows its entries pre-selected in the same multi-select edit mode (R127); the user adds and removes entries to fit the run, then confirms.
````

Becomes:

````text
From the day after its last receipt until it is confirmed again, it opens with its entries pre-selected in the same multi-select edit mode (R127); the rest of the time it opens ready for ticking, like any list (R137). In edit mode the user adds and removes entries to fit the run, then confirms.
````

**R131 Acceptance**

Now:

````text
Reopening it shows its entries pre-selected;
````

Becomes:

````text
Opened on a later day, it shows its entries pre-selected in edit mode until they are confirmed; opened again after that, or later on the day of the receipt, it is ready to tick;
````

**R137 Rule**

Now:

````text
A list opens ready for ticking; editing it is a mode of its own.
````

Becomes:

````text
A list opens ready for ticking; editing it is a mode of its own. Only a pinned list starting a new run opens in edit mode (R131).
````

**R137 Acceptance**

Now:

````text
opening a store list shows its entries ready to tick, and editing starts only from the edit action.
````

Becomes:

````text
opening a store list shows its entries ready to tick, and editing starts only from the edit action or when a pinned list starts a new run (R131).
````

**R127 Acceptance**

Now:

````text
A store list for store A opens in multi-select edit mode with the shopping-list entries it carries pre-selected;
````

Becomes:

````text
Making a store list for store A opens the multi-select edit mode with the shopping-list entries that store carries pre-selected;
````

## 91. Skipping an entry on a pinned list for one run

**R131 Rule, after the sentence that ends "then confirms." (addition)**

New:

````text
An entry the user unselects is left out of this run only and is pre-selected again at the next; removing it takes it off the list for good.
````

**R131 Acceptance**

Now:

````text
and a removed one is gone.
````

Becomes:

````text
one unselected for a run is back, pre-selected, at the next, and a removed one is gone.
````

**R137 Values, first row**

Now:

````text
it leaves that store list only
````

Becomes:

````text
it leaves that store list only; on a pinned list it stays, left out of this run (R131)
````

## 92. Ticking on the shopping list when a store list exists

**R130 Rule, at the end (addition)**

New:

````text
A tick on the shopping list itself (R127) works the same way: the same warning comes first, the product leaves the lists for other stores except pinned ones, and any list for this store that holds it shows it ticked, as if ticked there. The entry stays on the shopping list, shown as ticked, until the receipt closes, so it can be unticked (R138). A store list has produced a receipt (R127) once an entry ticked on it, or shown there as ticked, is in that receipt.
````

**R130 Acceptance, at the end (addition)**

New:

````text
Cookies ticked on the shopping list at store A show as ticked on A's list too, and unticking them before the receipt closes puts everything back.
````

## 93. Where a wish goes when you take it off the list

**R137 Values, second row**

Now:

````text
it leaves every store list except pinned ones (R131)
````

Becomes:

````text
it leaves every store list except pinned ones (R131); a wish goes to the wish list (R117)
````

**R152 Rule, if 47 is accepted**

Now:

````text
An item goes to the trash at once, and the line that says so offers Undo;
````

Becomes:

````text
An item or a wish (R117) goes to the trash at once, and the line that says so offers Undo;
````

**R152 Rule, if 47 is accepted**

Now:

````text
every delete except an item's asks first
````

Becomes:

````text
every delete except an item's or a wish's asks first
````

**R152 Acceptance, if 47 is accepted**

Now:

````text
An item's delete acts at once and offers Undo;
````

Becomes:

````text
An item's or a wish's delete acts at once and offers Undo;
````

**R152 Rule, if 47 is refused**

Now:

````text
An item goes to the trash;
````

Becomes:

````text
An item or a wish (R117) goes to the trash;
````

**R152 Values, new row after "an item" (addition)**

New:

````text
| a wish (R117) | as an item: to the trash for 30 days, then deleted for good with its list entries; restored, it goes to the wish list |
````

**R152 Acceptance**

Now:

````text
and after that it is gone with its photos and list entries while its prices and receipts stay;
````

Becomes:

````text
and after that it is gone with its photos and list entries while its prices and receipts stay; a wish deleted from the wish list goes to the trash and comes back to the wish list;
````

## 94. Finished consumables while Shopping is off

**R142 Rule**

Now:

````text
turning it on again shows them as they were.
````

Becomes:

````text
turning it on again shows them as they were. While it is off, the wishes made from finished consumables show in Inventory as items at zero (R143).
````

**R142 Acceptance, at the end (addition)**

New:

````text
Rice that had run out and was on the shopping list shows in Inventory at zero while Shopping is off, and is a wish on that list again once it is on.
````

**R143 Values, row "Shopping module off"**

Now:

````text
the item stays in Inventory at zero; it becomes a wish when the Shopping module is turned on
````

Becomes:

````text
the item stays in Inventory at zero; it becomes a wish when the Shopping module is turned on. One that was already a wish shows in Inventory at zero again (R142) and, if it is still at zero when the module is turned on, goes back to the list it was on
````

## 95. Old expiry date on a product bought again

**R143 Rule**

Now:

````text
and ticking it as bought brings the same item back (R117).
````

Becomes:

````text
and ticking it as bought brings the same item back (R117), without the dates of the finished pack.
````

**R143 Values, new row after "kept by the wish" (addition)**

New:

````text
| cleared when bought again | expiry date and opened on, which belong to the finished pack; months after opening stays (R97) |
````

**R143 Acceptance**

Now:

````text
its minimum stock and its usage-rate history.
````

Becomes:

````text
its minimum stock and its usage-rate history, and with no expiry date or opened-on date from the finished pack.
````

**R44 Rule**

Now:

````text
A wish's fields carry over to the item it becomes.
````

Becomes:

````text
A wish's fields carry over to the item it becomes, except the dates R143 clears.
````

## 96. Bought again, but its place was deleted

**R117 Values, second row**

Now:

````text
becomes the same item again, placed in its last place with the amount bought (R147); unplaced if that place was deleted meanwhile
````

Becomes:

````text
becomes the same item again, with the amount bought (R147), placed in its last place or, if that place was deleted meanwhile, where that place's items went (R152); unplaced if they became unplaced
````

**R117 Acceptance**

Now:

````text
R143's acceptance covers a finished consumable.
````

Becomes:

````text
R143's acceptance covers a finished consumable; one whose shelf was deleted meanwhile comes back in the place that held the shelf.
````

## 97. Receipts that close by themselves with no category

**R126 Rule**

Now:

````text
Closing a receipt with lines ticked before the export was turned on asks for their categories first.
````

Becomes:

````text
Closing a receipt with lines ticked before the export was turned on asks for their categories first. A receipt that closes by itself, such as at the end of the day (R124) or when Shopping is turned off (R142), asks nothing: if a line has no category, also when its category was deleted after the tick, Shopping shows the receipt flagged (while the module is off, only once it is on again), and its file is written only once every line has one.
````

**R126 Acceptance**

Now:

````text
every exported line carries a category.
````

Becomes:

````text
a receipt that closes at the end of the day with an uncategorised line shows flagged, and is written once that line is given a category; every exported line carries a category.
````

**R124 Rule**

Now:

````text
a closed receipt never changes.
````

Becomes:

````text
a closed receipt never changes, except that a line with no category can be given one (R126).
````

**R139 Rule**

Now:

````text
each closed receipt is written as a receipt file (R123) to a folder the user chooses.
````

Becomes:

````text
each closed receipt is written as a receipt file (R123) to a folder the user chooses; one with a line that has no category waits for it (R126).
````

## 98. Savings export with no folder, or a failed write

**R139 Rule, at the end (addition)**

New:

````text
On the phone, turning the export on asks for that folder, and without one the export stays off. A receipt that cannot be written, also because no folder is chosen yet, is kept, said in Shopping at once, and tried again at the next close and the next time the app opens.
````

**R139 Acceptance**

Now:

````text
is written at the next start, dated the day of its ticks.
````

Becomes:

````text
is written at the next start, dated the day of its ticks; with the folder missing, the closed receipt is kept, Shopping says so, and it is written at the next start once the folder is back.
````

**R128 Acceptance**

Now:

````text
accepting it turns the savings export on and opens the category list;
````

Becomes:

````text
accepting it turns the savings export on and opens the category list; on the phone it asks for the receipt folder first (R139), and with no folder chosen the export stays off; on the PC, which writes no receipts (R140), it asks for no folder;
````

## 99. Deleting a store that has an open receipt

**R141 Rule**

Now:

````text
while past receipts keep its name.
````

Becomes:

````text
while past receipts keep its name. An open receipt at that store closes too, on the device it belongs to (R140), as when Shopping is turned off (R142).
````

**R141 Acceptance**

Now:

````text
its earlier receipts still show its name.
````

Becomes:

````text
its earlier receipts, and one that was open there and is now closed, still show its name.
````

## 100. Deleting an item that is on an open receipt

**R152 Values, row "an item"**

Now:

````text
its prices and past receipts stay
````

Becomes:

````text
its prices and its lines on receipts, open or past, stay
````

**docs/design-register.md, Stage 10 (delete this entry)**

Now:

````text
- **A trashed item's lists (R118, R152).** What its shopping-list and store-list entries show while it waits in the
  trash (`docs/design/trash.md`).
````

Becomes: nothing, it goes.

**docs/design/trash.md, For the refinement pass (delete this line)**

Now:

````text
- What a trashed item's shopping-list and store-list entries show while it waits (R118, stage 10).
````

Becomes: nothing, it goes.

## 101. Getting a deleted module tag back

**R151 Rule**

Now:

````text
Turning Pantry or Wardrobe on for the first time creates its tag, "consumable" or "wearable", named in the interface language (R18);
````

Becomes:

````text
Turning Pantry or Wardrobe on creates its tag, "consumable" or "wearable", when there is none, named in the interface language (R18);
````

**R151 Acceptance, at the end (addition)**

New:

````text
After the tag is deleted (R152), turning its module off and on makes it again, with no item on it; an item given the tag shows its earlier values.
````

**docs/design-register.md, Stage 10 (addition)**

New:

````text
- **A tag that already has the module's name (R151).** The user has a top-level tag "consumable" before Pantry is
  turned on: whether Pantry uses it, which makes all its items Pantry items, or makes a second one.
````

**docs/design-register.md, Stage 10, "A module's tag after an older delete"**

Now:

````text
Nothing calls it before this stage; settle
  it with "Getting a deleted module tag back" (`docs/fresh-eyes-2026-12-25.md`).
````

Becomes:

````text
Nothing calls it before this stage. R151 makes the tag again after a delete, so
  the module's design has to make the new tag count as later than that delete (R54, R59).
````

## 102. Which unit a mixed comparison uses

**R144 Rule**

Now:

````text
Every row under one tag uses the same unit, from the table below.
````

Becomes:

````text
Every row under one tag uses the same unit, from the table below: the one most of the tag's rows have an amount in and, on a tie, weight before volume before pieces.
````

**R144 Acceptance**

Now:

````text
once the box's weight is added as 250 g, it ranks third at 7,20 €/kg.
````

Becomes:

````text
once the box's weight is added as 250 g, it ranks third at 7,20 €/kg. The unit is €/kg because most of the rows have a weight; with one row by weight and one by pieces, it is €/kg too.
````

## 103. How a discount is worked out and rounded

**R135 Rule**

Now:

````text
The price is entered per pack and the line total is worked out; for a product sold by weight or volume, the price on the label is the line's price (R145).
````

Becomes:

````text
The price is entered per pack and the line total is worked out: "3 x 2" charges two packs for every full three, "2 x 1" one for every full two, and the packs left over cost the full price; a percentage is taken off the line's total, which is then rounded once, to the nearest cent. For a product sold by weight or volume, the price on the label is the line's price (R145).
````

**R135 Acceptance**

Now:

````text
typing 1,29 € unmarked makes 1,29 € the current price.
````

Becomes:

````text
four packs under "3 x 2" give a line of 4,77 €; three packs at 1,99 € with 25% off give a line of 4,48 €; typing 1,29 € unmarked makes 1,29 € the current price.
````

## 104. Opened cosmetics on the expiration timeline

**R153 Rule**

Now:

````text
The expiration timeline lists every item with an expiry date, closest first
````

Becomes:

````text
The expiration timeline lists every item with a date to be used by, closest first
````

**R153 Rule**

Now:

````text
, whichever comes first;
````

Becomes:

````text
, whichever comes first, or the only one of the two it has;
````

**R153 Acceptance**

Now:

````text
an item with no expiry date is not listed.
````

Becomes:

````text
an item opened on 1 March with "12M" and no expiry date lists at 1 March of the next year; an item with no expiry date that is not opened, or has no months after opening, is not listed.
````

## 105. Is there no importer in all of v1?

**R106 Rule**

Now:

````text
Stage 1 has no importer for existing inventory data.
````

Becomes:

````text
v1 has no importer for inventory data kept elsewhere, such as in another app or a spreadsheet.
````

## 106. The PC does not tick items as bought

**R21 Rule**

Now:

````text
it does everything except taking photos and dictation.
````

Becomes:

````text
it does everything except taking photos, dictation and ticking items as bought (R140).
````

**R21 Why**

Now:

````text
The PC has no camera at hand and no reason to dictate;
````

Becomes:

````text
The PC has no camera at hand, no reason to dictate, and stays at home while the shopping is done;
````

**R21 Acceptance**

Now:

````text
The Windows build has no camera capture and no dictation entry, and adds a photo from a file to an item or a place.
````

Becomes:

````text
The Windows build has no camera capture, no dictation entry and no tick on a shopping list or a store list, and adds a photo from a file to an item or a place.
````

## 107. What "pantry stock is used first" means

**R98 Rule**

Now:

````text
pantry stock is used first when Pantry is on,
````

Becomes:

````text
with Pantry on the list also shows Pantry stock (R112), so that what is at home is used first,
````

## 108. Nothing records when a promotion ends

**Glossary, Price book**

Now:

````text
with promotions and their end dates (R134).
````

Becomes:

````text
with the promotions marked at a tick (R134, R135).
````

**R120 Why**

Now:

````text
Following shop prices would need crawling or scraping shop sites, and the anti-goals (R03) keep notifications few.
````

Becomes:

````text
Following shop prices would need crawling or scraping shop sites, and nothing records when a promotion ends (R135).
````

## 109. R44's check: web links, dates and numbers

**R44 Acceptance, added at the end**

New:

````text
A web link opens in the browser, on the phone and on Windows. A date and a number show as the app's language writes them (31/03/2027 and 1,5 in Italian) and can be typed the same way.
````

## 110. R86's check names a prompt that cannot appear

**R86 Acceptance**

Now:

````text
A fresh install with default settings sends no notification during a week of use, and shows no prompt other than R128's offer, once.
````

Becomes:

````text
A fresh install with default settings sends no notification during a week of use, shows no offer, and asks only about something the user has just done.
````

## 111. R46 and R33 leave out fields on places

**R46 Rule**

Now:

````text
A field can be attached to a tag, so every item or wish carrying that tag or one of its sub-tags gets the field ("wearable" → size), or added to a single item or wish. A module preset can also go on every item and wish while its module is on (R45).
````

Becomes:

````text
A field can be attached to a tag, so every item, place or wish carrying that tag or one of its sub-tags gets the field ("wearable" → size), or added to a single item, place or wish. A module preset can also go on every item and wish, but not on every place, while its module is on (R45).
````

**R46 Acceptance**

Now:

````text
A field attached to a tag appears on every item that carries the tag or one of its sub-tags, including items tagged later. A field added to one item appears only on that item.
````

Becomes:

````text
A field attached to a tag appears on every item and place that carries the tag or one of its sub-tags, including those tagged later. A field added to one item or place appears only there.
````

**R33 Rule**

Now:

````text
A place can carry tags, notes, a photo and a position in the visual map (R83).
````

Becomes:

````text
A place can carry tags, notes, custom fields (R44), a photo and a position in the visual map (R83).
````

## 112. What deleting a top-level place does

**R152 Values, new row after "a place"**

New:

````text
| a top-level place that is not a site | the items directly inside become unplaced (R30); its places move to the top level |
````

**R152 Acceptance**

Now:

````text
deleting a site leaves its items unplaced;
````

Becomes:

````text
deleting a site leaves the items directly in it unplaced, and its places at the top level with what they hold;
````

## 113. Checks that never test their own rule

**R28 Acceptance**

Now:

````text
R06 passes with the three headphones saved as one item with a count of three.
````

Becomes:

````text
"Headphones ×3" is one item with a count of 3; splitting it makes three items of 1 with the same name, place, notes and tags, and Undo makes it one item of 3 again. At stage 4, R06 passes with the three headphones saved as one item with a count of three.
````

**R32 Acceptance**

Now:

````text
R10 passes, with its map running from drawer partitions up to several houses.
````

Becomes:

````text
The tree house › floor › bedroom › chest of drawers › drawer › partition can be made, a drawer can sit directly in a room, two sites can exist, and a place cannot be moved inside itself or inside a place it holds. At stage 6, R10 passes with its map running from drawer partitions up to several houses.
````

**R34 Acceptance**

Now:

````text
R05 passes.
````

Becomes:

````text
An item and a place can each carry two tags, and "red skirt" can sit inside "sewing". R05 passes.
````

**R42 Acceptance**

Now:

````text
R06, R07 and R08 pass, as stage 4's gate requires (R100).
````

Becomes:

````text
From one photo, one proposal is accepted, one is corrected and one is discarded, and only the first two become items. R06, R07 and R08 pass, as stage 4's gate requires (R100).
````

## 114. Items, places and sites said exactly

**R111 Acceptance**

Now:

````text
A drawer cannot be saved as an item, an item cannot hold other items, and an item saved inside a box is listed under that box as a place.
````

Becomes:

````text
No screen lets an item hold another item or a place, an item is never offered as a place to move things to, and an item saved inside a box is listed under that box, which is a place.
````

**R33 Rule**

Now:

````text
places differ only in size, which sets how they are drawn.
````

Becomes:

````text
places differ only in size, which sets how they are drawn, and in whether they are a site (R32).
````

**Glossary, Site**

Now:

````text
| Site | A house, at the top of a place tree. |
````

Becomes:

````text
| Site | A separate property at the top of a place tree, such as a house, a garden or an allotment. |
````

## 115. Put what Search matches into a rule

**R81 heading**

Now:

````text
### D-R81 · Search through sub-tags
````

Becomes:

````text
### D-R81 · What search matches
````

**Rule index, R81**

Now:

````text
| D-R81 | Search through sub-tags |
````

Becomes:

````text
| D-R81 | What search matches |
````

**Acceptance list, R81 (its name)**

Now:

````text
- R81 · Search through sub-tags:
````

Becomes:

````text
- R81 · What search matches:
````

**R81 Rule**

Now:

````text
Searching a parent tag also finds the items that carry any of its sub-tags.
````

Becomes:

````text
Every word typed must match somewhere in an item's name, in its tags or their parent tags, or in its place path, so searching a parent tag also finds the items that carry any of its sub-tags. Case and accents are ignored, here and in every picker searched by typing.
````

**R81 Acceptance (and its copy in the Acceptance list)**

Now:

````text
With "red skirt" inside "sewing", a search for "sewing" finds the items tagged only "red skirt".
````

Becomes:

````text
With "red skirt" inside "sewing", a search for "sewing" finds the items tagged only "red skirt". "Café cups" in the kitchen is found by "cafe kitchen" and not by "cafe bathroom". Typing "cafe" in a tag or place picker lists a name written "Café".
````

## 116. Built-in names that change with the language

**R82 Rule**

Now:

````text
built-in names such as tag kinds and starter place names switch with the language.
````

Becomes:

````text
built-in names such as tag kinds, starter place names, units, and preset and ready-made fields (R45) switch with the language, until the user renames one.
````

## 117. "It holds no values" when only the trash does

**docs/design/fields.md Strings, new row (the delete question, when only trashed items hold values)**

New:

````text
| `deleteFieldBodyTrash` | Only items in the trash have a value. This can't be undone. | Contiene valori solo per oggetti nel cestino. Non si può annullare. |
````

## 118. Four reference apps were walked, not seven

**R91 Rule**

Now:

````text
The walked reference apps' functions, each tagged with facets,
````

Becomes:

````text
The functions of the seven reference apps (four walked, three read from source), each tagged with facets,
````

**R91 Values, Recall load row**

Now:

````text
1 − the share of scenario steps that need a rule or gesture the screen does not draw, or a value carried from an earlier screen
````

Becomes:

````text
1 − the share of scenario steps that need a rule or gesture the screen does not draw, or a value carried from an earlier screen; a scenario the map cannot do counts as one more such step
````

**R100 stage 0 row, Holds**

Now:

````text
reference apps walked on the Snapdragon 845 phone
````

Becomes:

````text
seven reference apps, four walked on the Snapdragon 845 phone and three read from source
````

## 119. The check on borrowed code cannot exist as written

**R23 Acceptance**

Now:

````text
A script, run like the publish check, finds every file taken from the earlier app listed in `THIRD_PARTY.md`, and no other project's licence notice in the source.
````

Becomes:

````text
A script, run in CI beside the publish check, finds that every file `THIRD_PARTY.md` lists exists and that no source file holds another project's copyright or licence notice, except Gradle's own start scripts (`gradlew`, `gradlew.bat`). Code taken from the earlier app gets its row in the same pull request, and the owner confirms before release that the list is complete.
````

**R23, new Evidence before Acceptance**

New:

````text
**Evidence:** Every listed file exists: `tools/third_party_check.py`, in CI beside the publish check, 2026-12-26. Not built: the check for another project's licence notice. Not checked: that the list is complete; it was written from the pull requests' descriptions on 2026-12-05 (`THIRD_PARTY.md`).
````

## 120. The offline rule can be checked today

**R15 Acceptance**

Now:

````text
With the optional network uses off, a network capture over a full run of R05 to R11 shows no request at all.
````

Becomes:

````text
Until the first optional use above ships, the phone app asks Android for no internet permission, and CI checks its release manifest on every build. From then on, with the optional network uses off, a network capture over a full run of the scenarios built so far, on the phone and on Windows, shows no request at all.
````

## 121. The online AI services passed on names only

**R78 Why, first sentence**

Now:

````text
Stage 0 found that with the tightened instructions both Gemini (free key) and Claude clear R65 with a wide margin, which no offline recogniser did (`docs/evidence/stage0-recognition.md`).
````

Becomes:

````text
In stage 0, with the tightened instructions, both Gemini and Claude named things far better than any recogniser that fits the phone, on 16 of the 20 photos (`docs/evidence/stage0-recognition.md`). Their time per photo was not recorded.
````

## 122. Two statements that do not match the record

**R74 Acceptance**

Now:

````text
An answer longer than the instructions' own limit of 15 lines (R73) shows 15.
````

Becomes:

````text
An answer longer than 15 lines shows 15.
````

**R75 Why, last sentence**

Now:

````text
Light, such as a torch button on Capture, fits the cause better.
````

Becomes:

````text
Whether more light helps is not tested; the camera's flash lets the user try.
````

**docs/evidence/stage0-recognition.md, Errors by cause**

Now:

````text
light (a torch button on Capture) fits the cause better
````

Becomes:

````text
whether more light helps is not tested, since all 20 photos were well lit
````

## 123. Three rules get a check of their own

**R70 Acceptance, added at its end**

New:

````text
 When two sources disagree, both candidates show.
````

**R71 Acceptance, added at its end**

New:

````text
 After three kinds of thread are tagged "sewing", a fourth is offered "sewing".
````

**R83 Acceptance, added at its end**

New:

````text
 A new place appears on the map with no drawing step, and a moved block stays where it was put after a restart.
````

## 124. The device's id and a new phone

**R59 Values, Device-id file row**

Now:

````text
| Device-id file | keep it out of Android Auto Backup |
````

Becomes:

````text
| Device-id file | keep it out of Android's device-to-device transfer, so that a new phone makes an id of its own; the cloud backup is off (R16) |
````

**R59 Acceptance**

Now:

````text
the device-id file is excluded from Android Auto Backup
````

Becomes:

````text
the device-id file is excluded from Android's device-to-device transfer
````

## 125. Prices and receipts outlive their item in sync

**R118 Rule, added at the end**

New:

````text
A price and a receipt's line outlive the item they name (R152), on both devices and in a restored backup.
````

**R118 Acceptance, added at the end**

New:

````text
After an item with a price and a past receipt is deleted for good, both are still on both devices and in a restored backup.
````

## 126. The reason for no app lock covers only the phone

**R104 Why**

Now:

````text
One user, offline first, on a personal phone: the phone's own lock protects it.
````

Becomes:

````text
One user, offline first, on a personal phone and PC: each device's own lock protects what is on it. The files in the sync folder (R58) and in the backup folder (R60) are not encrypted in v1, so they are only as safe as the devices that hold them and the tool that carries them.
````

## 127. Run-out day: bananas match two rows

**R148 Rule**

Now:

````text
Every Pantry item shows an estimated run-out day beside its usage rate (R110), worked out as the table below says.
````

Becomes:

````text
A Pantry item shows an estimated run-out day beside its usage rate (R110) once enough is recorded, worked out as the table below says.
````

**R148 Values, first row**

Now:

````text
counted in grams, millilitres, pieces or packs (R147)
````

Becomes:

````text
counted in grams, millilitres, pieces or packs (R147), except as the next row says
````

**R148 Values, second row**

Now:

````text
bought by weight and counted in pieces (R147), such as a piece of cheese
````

Becomes:

````text
with Shopping on, whose tick records the day and the weight: bought by weight, each purchase counted as one piece (R147), such as a piece of cheese
````

**R148 Acceptance**

Now:

````text
or a first piece with none finished before it, shows no estimate.
````

Becomes:

````text
or a first piece with none finished before it, shows no estimate. With Shopping off, a piece of cheese follows the first row. Bananas bought by weight and counted in pieces follow the first row: 6 left, eaten at 2 a day, show 3 days.
````

## 128. What unticking cannot undo

**R138 Rule**

Now:

````text
A closed receipt is corrected in the savings app's import review, not in Chatelaine (R124).
````

Becomes:

````text
It does not open again a receipt that the tick ended at another store (R124). What was bought and paid on a closed receipt is not changed in Chatelaine; with the savings export on, what was spent is corrected in the savings app's import review.
````

**R138 Acceptance**

Now:

````text
a closed receipt offers no untick.
````

Becomes:

````text
a closed receipt offers no untick; unticking the first item at store B leaves the receipt it ended at store A closed.
````

## 129. Only a receipt's own device writes its file

**R140 Rule**

Now:

````text
A receipt belongs to the device it was opened on, and ticks on the other device start a receipt of their own.
````

Becomes:

````text
A receipt belongs to the device it was opened on: only that device closes it and writes its file (R139), and ticks on the other device start a receipt of their own.
````

**R140 Acceptance**

Now:

````text
Ticks on the phone never join a receipt opened on another device, and the Windows companion offers no tick.
````

Becomes:

````text
Ticks on the phone never join a receipt opened on another device, the Windows companion offers no tick, and a receipt left open on the phone overnight is closed and written by the phone, not by the PC.
````

## 130. Shopping at A, then B, then A again

**R124 Acceptance**

Now:

````text
with no close, the items ticked at one store on one day make one receipt;
````

Becomes:

````text
with no close and no tick at another store in between, the items ticked at one store on one day make one receipt;
````

## 131. Two checks test a re-export that does not exist

**R123 Acceptance**

Now:

````text
and exporting the same receipt twice gives the same `receiptId`.
````

Becomes:

````text
and the receipt's `receiptId` is the one in the file's name.
````

**R124 Acceptance**

Now:

````text
re-exporting a closed receipt gives the same file;
````

Becomes:

````text
a closed receipt takes no further tick and offers no untick (R138);
````

## 132. A finished consumable that has no category

**R126 Rule**

Now:

````text
A low-stock item with no category (R112), or a list entry left without one
````

Becomes:

````text
A low-stock item with no category (R112), a finished consumable with none, which still goes straight onto the shopping list (R143), or a list entry left without one
````

**R126 Acceptance**

Now:

````text
a low-stock item with no category shows flagged and joins the list only after it is given one from the flag;
````

Becomes:

````text
a low-stock item with no category shows flagged and joins the list only after it is given one from the flag; a finished consumable with no category is on the list, flagged, and cannot be ticked as bought until it has one;
````

## 133. Things sold singly, with no pack

**R134 Rule**

Now:

````text
or for a product sold by weight or volume its price per kg or l (bananas at 2,09 €/kg, R145).
````

Becomes:

````text
for a product sold by weight or volume its price per kg or l (bananas at 2,09 €/kg, R145), or for a thing sold singly, with no pack, its price each (batteries at 2,99 €), which a comparison reads as the price of one piece (R144).
````

**R134 Acceptance**

Now:

````text
are held as that price per kg, with no pack.
````

Becomes:

````text
are held as that price per kg, with no pack; batteries sold singly at 2,99 € are held as that price each, with no pack.
````

**R123 Values, row `quantity`**

Now:

````text
the number of packs bought, a whole number; a purchase by weight or volume is one pack (R145)
````

Becomes:

````text
the number of packs bought, or of single things when the line has no pack, a whole number; a purchase by weight or volume is one pack (R145)
````

**Glossary, Product**

Now:

````text
its packs, or its price per kg or l when it is sold by weight or volume, are in the price book (R134).
````

Becomes:

````text
its packs, its price per kg or l when it is sold by weight or volume, or its price each when it is sold singly, are in the price book (R134).
````

**Glossary, Price book**

Now:

````text
by pack or per kg or l, by store and date
````

Becomes:

````text
by pack, per kg or l, or each, by store and date
````

## 134. Weight from a label with a discount

**R145 Values, row "price on the label"**

Now:

````text
and the amount bought is worked out from it, to the gram or millilitre
````

Becomes:

````text
and the amount bought is worked out from it and the price per kg or l, less any discount marked (R135), to the gram or millilitre
````

**R145 Values, row "price per kg or l"**

Now:

````text
a changed value becomes the current price (R115);
````

Becomes:

````text
a changed value becomes the current price (R115), unless it is marked as discounted (R135);
````

**R145 Values, row "weight or volume"**

Now:

````text
the price worked out from it, to the nearest cent, is shown
````

Becomes:

````text
the price worked out from it, less any discount marked (R135) and to the nearest cent, is shown
````

**R145 Acceptance**

Now:

````text
Typing 2,19 €/kg over the pre-filled price makes it the current price.
````

Becomes:

````text
With 30% off marked, typing 1,27 € from the label gives 868 g, not 608 g. Typing 2,19 €/kg over the pre-filled price makes it the current price.
````

## 135. Wishes carry tags, and some keep photos

**R34 Rule**

Now:

````text
Items and places can carry any number of tags,
````

Becomes:

````text
Items, wishes (R117) and places can carry any number of tags,
````

**R41 Rule, after its first sentence (addition)**

New:

````text
The wish of a finished consumable keeps its item's photos (R143).
````

**R143 Values, row "kept by the wish"**

Now:

````text
name, tags, photo, last place, category (R125)
````

Becomes:

````text
its id (R52), name, tags, photo, last place, category (R125)
````

**Glossary, Tag**

Now:

````text
Items and places carry tags.
````

Becomes:

````text
Items, wishes and places carry tags.
````

## 136. What takes an entry off a pinned list

**R131 Rule**

Now:

````text
its entries leave it only when the user removes them.
````

Becomes:

````text
its entries leave it only when the user removes them or what they stand for is deleted for good (R152).
````

## 137. Three references in the shopping rules are wrong

**R121 Rule**

Now:

````text
between the price paid and the saved price (R115).
````

Becomes:

````text
between the price paid and the saved price (R115), nor how much two stores' prices differ (R130).
````

**R149 Not**

Now:

````text
an item carries several tags (R37)
````

Becomes:

````text
an item carries several tags (R34)
````

**R123 Evidence**

Now:

````text
Not checked: that R52's ids hold only characters a file name allows; R52 does not fix their form, and the example's ids are for illustration.
````

Becomes:

````text
The ids are random UUIDs (R58), safe in a file name; the example's ids are for illustration.
````

## 138. The savings category belongs on the Item page

**docs/purpose-map.json and docs/purpose-map.md, Settings**

Now:

````text
turn modules on or off; give items and wishes a savings category; turn on the savings export
````

Becomes:

````text
turn modules on or off; turn on the savings export
````

**docs/purpose-map.json and docs/purpose-map.md, Item page**

Now:

````text
record last worn and laundry state; restore an overwritten value from history
````

Becomes:

````text
record last worn and laundry state; give items and wishes a savings category; restore an overwritten value from history
````

**docs/purpose-map/maps/cand-purpose.json, Settings features (remove, before the next edit)**

Now:

````text
"ch-89",
````

Becomes: nothing, it goes.

**docs/purpose-map/maps/cand-purpose.json, Item page features, after "ch-62" (addition)**

New:

````text
"ch-89",
````
