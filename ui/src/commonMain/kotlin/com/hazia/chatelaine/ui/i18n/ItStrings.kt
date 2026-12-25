package com.hazia.chatelaine.ui.i18n

import com.hazia.chatelaine.ui.settings.ResumedBy

object ItStrings : Strings {
    override fun languageName(l: AppLanguage): String = when (l) {
        AppLanguage.EN -> "English"
        AppLanguage.IT -> "Italiano"
    }

    private fun items(n: Int) = if (n == 1) "1 oggetto" else "$n oggetti"

    override val searchTitle = "Cerca"
    override val navTags = "Etichette"
    override val navSettings = "Impostazioni"
    override val searchPlaceholder = "Trova oggetti, etichette o posti"
    override val newItem = "Nuovo oggetto"
    override fun filterNotPlaced(n: Int) = "Senza posto · $n"
    override val notPlaced = "senza posto"
    override fun countSpoken(n: Long, approx: Boolean) = if (approx) "circa $n" else "$n"
    override val notPlacedLabel = "Senza posto"
    override fun removeFilter(tag: String) = "Togli il filtro $tag"
    override fun itemCount(n: Int) = items(n)
    override fun selectedCount(n: Int) = if (n == 1) "1 selezionato" else "$n selezionati"
    override fun selectAll(n: Int) = "Seleziona tutti ($n)"
    override val clearSelection = "Annulla la selezione"
    override fun selectItem(name: String) = "Seleziona $name"
    override val tagAdd = "Aggiungi etichetta"
    override val tagRemove = "Togli etichetta"
    override fun addTagTitle(n: Int) = "Aggiungi un’etichetta a ${items(n)}"
    override fun removeTagTitle(n: Int) = "Togli un’etichetta da ${items(n)}"
    override val tagsOnSelected = "Etichette degli oggetti selezionati"
    override val tagName = "Nome dell’etichetta"
    override fun onCount(n: Int, of: Int) = "su $n di $of"
    override fun addAsNewTag(text: String) = "Aggiungi «$text» come nuova etichetta"
    override val tagsHeading = "Etichette"
    override val itemsHeading = "Oggetti"
    override fun removedTag(tag: String, n: Int) = "Tolta «$tag» da ${items(n)}"
    override val undo = "Annulla"
    override val close = "Chiudi"
    override val emptyItemsTitle = "Ancora nessun oggetto"
    override val emptyItemsBody = "Aggiungi il primo per nome con Nuovo oggetto."
    override fun emptyResultsTitle(text: String) = "Nessun risultato per «$text»"
    override val emptyResultsBody = "La ricerca guarda nei nomi degli oggetti, nelle etichette e nei posti."
    override val clearSearch = "Cancella la ricerca"
    override val emptyUnplacedTitle = "Ogni cosa ha il suo posto"
    override val emptyUnplacedBody = "Qui compaiono i nuovi oggetti senza posto."
    override val recoveryPointer =
        "Il file dei dati è stato sostituito dopo un danno. I dettagli sono nelle Impostazioni."
    override val colName = "Nome"
    override val colTags = "Etichette"
    override val keyFind = "Ctrl+F"
    override val keySelectAll = "Ctrl+A"
    override val keyEscape = "Esc"
    override val quickAddTitle = "Nuovo oggetto"
    override val itemName = "Nome dell’oggetto"
    override val add = "Aggiungi"
    override val quickEmptyTitle = "Aggiungi oggetti per nome"
    override val quickEmptyBody =
        "Tocca Aggiungi dopo ogni nome. I nuovi oggetti finiscono in Senza posto finché non hanno un posto."
    override val quickEmptyBodyWindows =
        "Premi Invio dopo ogni nome. I nuovi oggetti finiscono in Senza posto finché non hanno un posto."
    override fun addedCount(n: Int) = "Aggiunti ora · $n"
    override val sameName = "un altro oggetto ha questo nome"
    override fun addedItem(name: String) = "Aggiunto «$name»"
    override fun saveFailed(name: String) = "Non è stato possibile salvare «$name». Tocca Aggiungi per riprovare."
    override fun saveFailedWindows(name: String) = "Non è stato possibile salvare «$name». Premi Invio per riprovare."
    override val keyNew = "Ctrl+N"
    override val keyUndo = "Ctrl+Z"
    override val itemTitle = "Oggetto"
    override val back = "Indietro"
    override val nameLabel = "Nome"
    override val quantityLabel = "Quanti"
    override val tagsLabel = "Etichette"
    override val notesLabel = "Note"
    override val earlierValues = "Valori precedenti"
    override fun nameNeeded(name: String) = "Un oggetto ha bisogno di un nome. Resta «$name»."
    override val oneLess = "Uno in meno"
    override val oneMore = "Uno in più"
    override val about = "Circa"
    override fun removeTagNamed(tag: String) = "Togli $tag"
    override fun tagRemovedOne(tag: String) = "Tolta l’etichetta «$tag»"
    override val splitItem = "Dividi in oggetti separati"
    override val splitItemWindows = "Dividi in oggetti…"
    override fun splitTitle(name: String) = "Dividi «$name»"
    override fun splitWhy(name: String) =
        "«$name» si divide in oggetti separati da 1, ognuno con il suo nome, le sue note e le sue etichette. " +
            "Dopo si può annullare."
    override fun splitMakesCounted(n: Int) = "Ne risultano $n oggetti da 1 (Quanti: $n)."
    override fun splitMakes(n: Int) = "$n oggetti da 1"
    override val splitFewer = "Un oggetto in meno"
    override val splitMore = "Un oggetto in più"
    override val splitCountLabel = "Quanti oggetti"
    override fun splitConfirm(n: Int) = "Crea $n oggetti"
    override fun splitDone(name: String, n: Int) = "Diviso «$name» in $n oggetti"
    override val earlierNames = "Nomi precedenti"
    override val earlierNotes = "Note precedenti"
    override val earlierCounts = "Quantità precedenti"
    override fun earlierNow(value: String) = "Ora: «$value»"
    override val itemSaveFailed = "Non è stato possibile salvare questa modifica. Non è andata perduta. Riprova."
    override val itemActionFailed = "Non è stato possibile salvare questa modifica. Riprova."
    override fun itemSaveFailedNamed(name: String) = "Non è stato possibile salvare le modifiche a «$name»."
    override fun itemSaveFailedMore(name: String, more: Int) =
        "Non è stato possibile salvare le modifiche a «$name» " + (if (more == 1) "e a un altro." else "e ad altri $more.")
    override val openItem = "Apri"
    private val months = listOf("gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic")
    override fun shortDate(day: Int, month: Int, hour: Int, minute: Int) =
        "$day ${months[month - 1]}, ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
    override val restore = "Ripristina"
    override fun restoreNamed(name: String) = "Ripristina $name"
    override val deleteItem = "Elimina oggetto"
    override val deleteItemWindows = "Elimina…"
    override fun deleteTitle(name: String) = "Eliminare «$name»?"
    override val keepIt = "Tienilo"
    override val keepTag = "Tienila"
    override val delete = "Elimina"
    override val deletedElsewhere = "Questo oggetto è stato eliminato su un altro dispositivo."
    override fun deletedItem(name: String) = "Eliminato «$name»"
    override val keySplit = "Ctrl+Maiusc+S"
    override val keyDelete = "Canc"
    override val tagsTitle = "Etichette"
    override val kindNone = "Nessun tipo"
    override fun kindName(kindId: String) = when (kindId) {
        "kind-function" -> "Funzione"
        "kind-project" -> "Progetto"
        "kind-season" -> "Stagione"
        "kind-place-like" -> "Tipo luogo"
        "kind-other" -> "Altro"
        else -> kindId
    }
    override fun tagMeta(n: Int, subTags: Int) = when (subTags) {
        0 -> items(n)
        1 -> "${items(n)} · 1 sottoetichetta"
        else -> "${items(n)} · $subTags sottoetichette"
    }
    override val newTag = "Nuova etichetta"
    override val editKinds = "Modifica i tipi"
    override val addKind = "Aggiungi un tipo"
    override fun renameKindNamed(kind: String) = "Rinomina $kind"
    override fun removeKindNamed(kind: String) = "Rimuovi $kind"
    override val tagTopLevel = "Primo livello"
    override fun tagUnder(path: String) = "Sotto $path"
    override fun showItems(n: Int) = if (n == 1) "Mostra il suo oggetto" else "Mostra i suoi $n oggetti"
    override fun tagCount(n: Int, tag: String, more: Int): String {
        val own = if (n == 1) "1 ha «$tag»" else "$n hanno «$tag»"
        return when (more) {
            0 -> own
            1 -> "$own, un altro tramite le sue sottoetichette"
            else -> "$own, altri $more tramite le sue sottoetichette"
        }
    }
    override val noItemsYet = "Nessun oggetto ha ancora questa etichetta."
    override val addItems = "Aggiungi oggetti…"
    override fun addItemsTitle(tag: String) = "Aggiungi oggetti a «$tag»"
    override fun pickedCount(add: Int, remove: Int, hidden: Int): String {
        if (add == 0 && remove == 0) return "Spunta gli oggetti da etichettare"
        val parts = listOfNotNull(
            (if (add == 1) "1 scelto" else "$add scelti").takeIf { add > 0 },
            (if (remove == 1) "1 tolto" else "$remove tolti").takeIf { remove > 0 },
        ).joinToString(", ")
        return if (hidden > 0) "$parts · ${if (hidden == 1) "1 non mostrato" else "$hidden non mostrati"}" else parts
    }
    override fun saveTagging(add: Int, remove: Int) = when {
        remove == 0 && add == 0 -> "Aggiungi oggetti"
        remove == 0 -> "Aggiungi a ${items(add)}"
        add == 0 -> "Togli da ${items(remove)}"
        else -> "Aggiungi $add · togli $remove"
    }
    override fun throughSubTag(path: String) = "tramite «$path»"
    override val leaveTitle = "Uscire senza salvare?"
    override fun leaveBody(add: Int, remove: Int, tag: String) =
        if (remove == 0) (if (add == 1) "L’oggetto scelto non avrà «$tag»." else "I $add oggetti scelti non avranno «$tag».")
        else "Le modifiche su ${items(add + remove)} non verranno salvate: «$tag» resta com’era."
    override val keepPicking = "Resta qui"
    override val leave = "Esci"
    override val selectionCleared = "Selezione azzerata"
    override val subTags = "Sottoetichette"
    override val noneYet = "Ancora nessuna."
    override val newSubTag = "Nuova sottoetichetta"
    override val rename = "Rinomina"
    override val moveUnder = "Sposta sotto…"
    override fun kindIs(kind: String) = "Tipo: $kind"
    override val deleteTag = "Elimina etichetta"
    override val deleteTagWindows = "Elimina…"
    override fun moveTitle(tag: String) = "Sposta «$tag» sotto…"
    override fun moveWhy(tag: String) =
        "«$tag» e le sue sottoetichette vanno sotto l’etichetta che scegli. Le sue sottoetichette non sono tra le scelte."
    override val findTag = "Trova un’etichetta"
    override val now = "ora"
    override fun hasChildNamed(tag: String) = "ha già «$tag»"
    override fun kindTitle(tag: String) = "Tipo di «$tag»"
    override val name = "Nome"
    override val newTagWhere =
        "Un’etichetta di primo livello, senza tipo. Dalla sua pagina puoi spostarla o darle un tipo."
    override fun newSubTagWhere(parent: String) = "Sotto «$parent», con il suo tipo."
    override fun tagTakenTop(tag: String) = "Esiste già un’etichetta di primo livello «$tag»."
    override fun tagTakenUnder(parent: String, tag: String) = "«$parent» ha già una sottoetichetta «$tag»."
    override fun renameTagTitle(tag: String) = "Rinomina «$tag»"
    override val newKindTitle = "Nuovo tipo"
    override fun renameKindTitle(kind: String) = "Rinomina il tipo «$kind»"
    override val save = "Salva"
    override fun kindTaken(kind: String) = "Esiste già un tipo «$kind»."
    override fun deleteTagTitle(tag: String) = "Eliminare «$tag»?"
    override fun deleteTagSubsTop(n: Int, first: String) =
        if (n == 1) "La sua sottoetichetta «$first» sale al primo livello." else "Le sue $n sottoetichette salgono al primo livello."
    override fun deleteTagSubsUnder(n: Int, first: String, parent: String) =
        if (n == 1) "La sua sottoetichetta «$first» sale sotto «$parent»." else "Le sue $n sottoetichette salgono sotto «$parent»."
    private fun because(r: SubTagRenamed, parent: String?) = when {
        r.alongside -> "perché sale anche «${r.clash}»"
        parent == null -> "perché al primo livello c’è già «${r.clash}»"
        else -> "perché «$parent» ha già «${r.clash}»"
    }
    override fun deleteTagRenamed(rename: SubTagRenamed, parent: String?) =
        "La sua sottoetichetta «${rename.name}» sale " + (if (parent == null) "al primo livello" else "sotto «$parent»") +
            " e diventa «${rename.newName}», ${because(rename, parent)}."
    override fun deleteTagSubsRenamed(n: Int, renames: List<SubTagRenamed>, parent: String?) =
        "Le sue $n sottoetichette salgono " + (if (parent == null) "al primo livello" else "sotto «$parent»") + "; " +
            renames.joinToString("; ") { "«${it.name}» diventa «${it.newName}», ${because(it, parent)}" } + "."
    override fun deleteTagLoses(items: Int, places: Int, renamedFrom: String?, nothingElse: Boolean): String {
        val who = listOfNotNull(
            if (items == 0) null else if (items == 1) "1 oggetto" else "$items oggetti",
            if (places == 0) null else if (places == 1) "1 posto" else "$places posti",
        ).joinToString(" e ")
        val lose = if (items + places == 1) "perde" else "perdono"
        val end = if (nothingElse && renamedFrom == null) "; nient’altro cambia." else "."
        return "$who $lose ${renamedFrom?.let { "«$it»" } ?: "questa etichetta"}$end"
    }
    override fun deleteTagFields(names: List<String>) = when (names.size) {
        1 -> "Il campo «${names[0]}» non compare più dove lo metteva solo questa etichetta."
        2, 3 -> "I campi ${names.dropLast(1).joinToString(", ") { "«$it»" }} e «${names.last()}» non compaiono più dove li metteva solo questa etichetta."
        else -> "${names.size} campi non compaiono più dove li metteva solo questa etichetta."
    }
    override val cantUndo = "Non si può annullare."
    override fun removeKindTitle(kind: String) = "Rimuovere il tipo «$kind»?"
    override fun removeKindBody(n: Int) = when (n) {
        0 -> "Nessuna etichetta ha questo tipo. Non si può annullare."
        1 -> "La sua etichetta passa a Nessun tipo. L’etichetta e i suoi oggetti restano. Non si può annullare."
        else -> "Le sue $n etichette passano a Nessun tipo. Le etichette e i loro oggetti restano. Non si può annullare."
    }
    override fun tagKindSet(tag: String, kind: String) = "«$tag» ora ha il tipo $kind"
    override fun tagKindCleared(tag: String) = "«$tag» ora non ha tipo"
    override fun tagMovedUnder(tag: String, path: String) = "Etichetta «$tag» spostata sotto «$path»"
    override fun tagMovedTop(tag: String) = "Etichetta «$tag» spostata al primo livello"
    override fun tagRenamed(before: String, after: String) = "Etichetta «$before» rinominata in «$after»"
    override fun kindRenamed(before: String, after: String) = "Tipo «$before» rinominato in «$after»"
    override val remove = "Rimuovi"
    override val keyNewTag = "Ctrl+N"
    override val keyRename = "F2"
    override val keyMove = "Ctrl+M"
    override val keyUp = "Alt+Freccia sinistra"
    override val settingsTitle = "Impostazioni"
    override val backToSearch = "Torna a Cerca"
    override val syncFolder = "Cartella di sincronizzazione"
    override val syncNone =
        "Ancora nessuna cartella. Scegli la cartella che uno strumento di sincronizzazione come Syncthing tiene " +
            "allineata, e i tuoi dispositivi condividono gli oggetti tramite quella cartella."
    private fun relative(m: Moment) = when (m.day) {
        Day.Today -> "oggi alle ${m.clock()}"
        Day.Yesterday -> "ieri alle ${m.clock()}"
        Day.Earlier -> "${il(m.date)}${shortDate(m.date, m.month, m.hour, m.minute)}"
    }

    /** The article before a day of the month: "il 7", "l’8", "l’11"; [del] with "di": "del 7", "dell’8". */
    private fun il(day: Int) = if (day == 8 || day == 11) "l’" else "il "
    private fun del(day: Int) = if (day == 8 || day == 11) "dell’" else "del "
    override fun syncedAt(m: Moment) = "Sincronizzato ${relative(m)}"
    override fun lastSyncedAt(m: Moment?) = if (m == null) "Non ancora sincronizzato" else "Ultima sincronizzazione ${relative(m)}"
    override val syncing = "Sincronizzazione in corso…"
    override val syncFailed =
        "L’ultima sincronizzazione non si è conclusa. Controlla che la cartella ci sia ancora, o sceglila di nuovo " +
            "con Cambia cartella."
    override val backupFailed =
        "L’ultimo backup non è stato scritto nella cartella. Controlla che ci sia ancora, o sceglila di nuovo con " +
            "Cambia cartella."
    override val pickFolderFailed = "Quella cartella non si può aprire. Scegline un’altra, o controlla che l’app possa usarla."
    override val sameAsSyncFolder = "Questa è la cartella di sincronizzazione. Scegli un’altra cartella per i backup."
    override val sameAsBackupFolder = "Questa è la cartella dei backup. Scegli un’altra cartella per la sincronizzazione."
    override val insideSyncFolder =
        "Questa cartella è dentro la cartella di sincronizzazione. Scegline una fuori per i backup."
    override val holdsSyncFolder =
        "La cartella di sincronizzazione e quella dei backup devono essere separate. La cartella di sincronizzazione si trova in questo percorso. Scegline un’altra per i backup."
    override val insideBackupFolder =
        "Questa cartella è dentro la cartella dei backup. Scegline una fuori per la sincronizzazione."
    override val holdsBackupFolder =
        "La cartella di sincronizzazione e quella dei backup devono essere separate. La cartella dei backup si trova in questo percorso. Scegline un’altra per la sincronizzazione."
    override val pickFolder = "Scegli una cartella"
    override val changeFolder = "Cambia cartella"
    override val stopSyncing = "Interrompi la sincronizzazione"
    override val backupFolder = "Cartella dei backup"
    override val backupNone = "Ancora nessuna cartella. Scegline una: ogni giorno vi si fa un backup e si tengono gli ultimi 7."
    override fun lastBackup(m: Moment?) = if (m == null) "Ancora nessun backup" else "Ultimo backup ${relative(m)}"
    override fun lastBackupHeld(m: Moment?) = if (m == null) {
        "Ancora nessun backup · i backup aspettano"
    } else {
        val at = when (m.day) {
            Day.Today -> "oggi alle ${m.clock()}"
            Day.Yesterday -> "ieri alle ${m.clock()}"
            Day.Earlier -> shortDate(m.date, m.month, m.hour, m.minute)
        }
        "Ultimo backup $at · i nuovi aspettano"
    }
    override val backupWhy = "Un backup al giorno; si tengono gli ultimi 7."
    override val stopBackups = "Interrompi i backup"
    override val language = "Lingua"
    override fun languageDevice(l: AppLanguage) = "Come il dispositivo (${languageName(l)})"
    override fun noticeKept(newest: String, older: Int) =
        "Il file dei dati dell’app si è danneggiato, quindi ne è stato creato uno nuovo; quello vecchio è conservato " +
            "come «$newest»" + when (older) {
                0 -> "."
                1 -> " (e un altro più vecchio)."
                else -> " (e altri $older più vecchi)."
            }
    override val noticeSyncTitle = "Gli oggetti vengono riletti"
    override val noticeSyncBody =
        "Gli oggetti tornano man mano che vengono letti dalla cartella di sincronizzazione. Fino ad allora i backup " +
            "aspettano, per non sostituire quelli buoni."
    override val noticeNoSyncTitle = "Un backup riporta i tuoi oggetti"
    override val noticeNoSyncBody =
        "Ripristina un backup, o scegli la cartella di sincronizzazione degli altri dispositivi. Fino ad allora i " +
            "backup aspettano, per non sostituire quelli buoni."
    override val noticeDoneTitle = "I backup riprendono"
    override fun noticeDoneBody(by: ResumedBy, kept: String) = when (by) {
        ResumedBy.Restore -> "È stato ripristinato un backup, quindi gli oggetti di prima sono tornati."
        ResumedBy.OwnLog -> "Gli oggetti di prima sono tornati dalla cartella di sincronizzazione."
        ResumedBy.StartBackups ->
            "I backup ripartono da ciò che questo dispositivo ha ora; le modifiche di prima che arrivano più tardi " +
                "vengono comunque rilette."
    } + " Il file danneggiato è ancora conservato come «$kept»."
    override val restoreBackup = "Ripristina un backup…"
    override val startBackupsNow = "Avvia subito i backup…"
    override val hideNote = "Nascondi questa nota"
    override val restoring = "Ripristino in corso…"
    override val restoreFailed = "Non è stato possibile leggere il backup. Riprova con lo stesso file o con un altro."
    override fun restoreNotBackup(name: String) =
        "«$name» non è un backup di Chatelaine. Scegli un file con un nome come «chatelaine-backup-2026-11-30.zip»."
    override val restoreClockBehind =
        "Questo backup è più recente dell’orologio del dispositivo. Controlla data e ora, poi riprova."
    override val startBackupsTitle = "Avviare subito i backup?"
    override fun startBackupsBody(day: Int?, month: Int?) =
        (if (day != null && month != null) "Il tuo ultimo backup è ${del(day)}$day ${months[month - 1]}. " else "") +
        "I backup ripartono da ciò che questo dispositivo ha ora. Con uno al giorno e gli ultimi 7 conservati, entro " +
        "una settimana i backup di prima del danno vengono sostituiti. Se le modifiche di prima arrivano più tardi, " +
        "vengono comunque rilette."
    override val keepWaiting = "Aspetta"
    override val startBackups = "Avvia i backup"
    override val alreadyOpen = "Chatelaine è già aperta."
    override fun dataFolderUnusable(folder: String) = "Chatelaine non può usare la sua cartella dei dati: $folder"
    override fun databaseUnopenable(folder: String) =
        "Chatelaine non è riuscita ad aprire il suo file dei dati in $folder. Non è stato eliminato nulla. " +
            "Chiudi gli altri programmi che potrebbero usarlo, poi riavvia Chatelaine."
    override val databaseUnopenablePhone =
        "Chatelaine non è riuscita ad aprire i suoi dati. Non è stato eliminato nulla. " +
            "Libera un po’ di spazio, poi riapri Chatelaine."
    override val navPlaces = "Posti"
    override val placesTitle = "Posti"
    override val sitesHeading = "Luoghi"
    override val placesHeading = "Posti"
    override fun placeCount(items: Int, places: Int): String {
        val parts = listOfNotNull(
            items.takeIf { it > 0 }?.let { if (it == 1) "1 oggetto" else "$it oggetti" },
            places.takeIf { it > 0 }?.let { if (it == 1) "1 posto" else "$it posti" },
        )
        return if (parts.isEmpty()) "Vuoto" else parts.joinToString(" · ")
    }
    override val newPlace = "Nuovo posto"
    override val newPlaceName = "Nome"
    override val newPlaceSite = "Un luogo a sé (un’altra casa, un giardino, un orto)"
    override fun newPlaceWhere(site: Boolean) =
        if (site) "Un luogo a sé: non sta dentro nessun altro."
        else "Un posto di primo livello. Puoi spostarlo in un altro dalla sua pagina."
    override val addPlace = "Aggiungi posto"
    override val noPlacesTitle = "Ancora nessun posto"
    override val noPlacesBody = "Per iniziare aggiungi una stanza, un armadio o la tua casa."
    override val pickPlace = "Scegli un posto per vedere cosa contiene."
    override val placeTitle = "Posto"
    override val whereItIs = "Dove si trova"
    override val placeInPrefix = "In"
    override val topLevel = "Primo livello"
    override val aSite = "Un luogo"
    override val movePlace = "Sposta posto…"
    override val addPhoto = "Aggiungi foto"
    override val addPhotoTitle = "Aggiungi una foto"
    override val openCamera = "Apri la fotocamera"
    override val addFromGallery = "Aggiungi dalla galleria"
    override val markItems = "Segna oggetti"
    override val placesInside = "Posti dentro"
    override val itemsInside = "Oggetti dentro"
    override val noneInside = "Ancora nessuno."
    override val placeHere = "Posto qui"
    override val itemHere = "Oggetto qui"
    override fun movePlaceTitle(name: String) = "Sposta «$name» in…"
    override val findPlace = "Cerca un posto"
    override val thisPlace = "Questo posto"
    override val insideThisPlace = "È dentro questo posto"
    override val moveHere = "Sposta qui"
    override val deletePlace = "Elimina posto…"
    override val deletePlaceWindows = "Elimina…"
    override fun deletePlaceTitle(name: String) = "Eliminare «$name»?"
    override fun deletePlaceBody(items: Int, places: Int, parent: String): String {
        val what = listOfNotNull(
            items.takeIf { it > 0 }?.let { if (it == 1) "1 oggetto" else "$it oggetti" },
            places.takeIf { it > 0 }?.let { if (it == 1) "1 posto" else "$it posti" },
        )
        val first = if (what.isEmpty()) "" else "Il suo contenuto (${what.joinToString(" e ")}) passa in $parent. "
        return first + "La foto, le etichette, le note e i campi spariscono. Non si può annullare."
    }
    override fun deleteTopPlaceBody(items: Int, places: Int): String {
        val parts = listOfNotNull(
            items.takeIf { it > 0 }?.let { if (it == 1) "Il suo oggetto resta senza posto" else "I suoi $it oggetti restano senza posto" },
            places.takeIf { it > 0 }?.let {
                val first = items == 0
                when {
                    it == 1 && first -> "Il suo posto passa al primo livello"
                    it == 1 -> "il suo posto passa al primo livello"
                    first -> "I suoi $it posti passano al primo livello"
                    else -> "i suoi $it posti passano al primo livello"
                }
            },
        )
        val first = if (parts.isEmpty()) "" else parts.joinToString("; ") + ". "
        return first + "La foto, le etichette, le note e i campi spariscono. Non si può annullare."
    }
    override fun placeNameNeeded(name: String) = "Un posto ha bisogno di un nome. Resta «$name»."
    override fun deleteSiteBody(items: Int, places: Int): String {
        val parts = listOfNotNull(
            items.takeIf { it > 0 }?.let { if (it == 1) "Il suo oggetto resta senza posto" else "I suoi $it oggetti restano senza posto" },
            places.takeIf { it > 0 }?.let {
                val first = items == 0
                when {
                    it == 1 && first -> "Il suo posto resta, senza un luogo sopra"
                    it == 1 -> "il suo posto resta, senza un luogo sopra"
                    first -> "I suoi $it posti restano, senza un luogo sopra"
                    else -> "i suoi $it posti restano, senza un luogo sopra"
                }
            },
        )
        val first = if (parts.isEmpty()) "" else parts.joinToString("; ") + ". "
        return first + "La foto, le etichette, le note e i campi spariscono. Non si può annullare."
    }
    override fun typeWord(word: String) = "Scrivi $word per procedere."
    override val deleteWord = "ELIMINA"
    override val deletePlaceConfirm = "Elimina posto"
    override val deleteTagConfirm = "Elimina etichetta"
    override fun photoAsk(name: String, many: Boolean) =
        if (many) "Le foto di $name sono ancora giuste?" else "La foto di $name è ancora giusta?"
    override fun stillRight(many: Boolean) = if (many) "Sono ancora giuste" else "È ancora giusta"
    override fun itsOutdated(many: Boolean) = if (many) "Sono superate" else "È superata"
    override fun outdatedHint(many: Boolean) = "«${itsOutdated(many)}» " + if (many) "le segna da rifare." else "la segna da rifare."
    override val placeDeletedElsewhere = "Questo posto è stato eliminato su un altro dispositivo."
    override val fieldsLabel = "Campi"
    override val addField = "Aggiungi campo"
    override val fieldGroupDates = "Date"
    override val fieldGroupReady = "Già pronti"
    override val photoOnItsWay = "In arrivo"
    override fun photoOf(name: String) = "Foto di $name"
    override fun openPlace(name: String) = "Apri $name"
    override val placeLabel = "Posto"
    override val move = "Sposta…"
    override val takeOut = "Porta via"
    override val putBack = "Rimetti a posto"
    override fun takenOutLine(path: String) = "Portato via · il suo posto: $path"
    override val placeIt = "Mettilo in un posto…"
    override val takenOut = "Portato via"
    override val inItsPlace = "Al suo posto"
    override val earlierPlaces = "Posti precedenti"
    override val allPlaces = "Tutti i posti"
    override val earlierWhyOwn = "I tuoi valori precedenti e quelli sostituiti da una modifica successiva su un altro dispositivo. Ripristinandone uno torna attuale ovunque."
    override val earlierTags = "Etichette precedenti"
    override val deviceThisPhone = "Questo telefono"
    override val deviceThisPc = "Questo PC"
    override val devicePhone = "Telefono"
    override val devicePc = "PC Windows"
    override val deviceOther = "Un altro dispositivo"
    override fun valueFromDevice(who: String, date: String) = "$who, $date"
    override fun shortDateYear(day: Int, month: Int, year: Int, hour: Int, minute: Int) =
        "$day ${months[month - 1]} $year, ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
    override val deleteToTrashBody = "Va nel cestino per 30 giorni su questo dispositivo e sugli altri con cui si sincronizza, e torna intero se lo ripristini. Dopo viene eliminato per sempre."

    override val moveMany = "Sposta…"
    override fun moveManyTitle(n: Int) = if (n == 1) "Sposta 1 oggetto in…" else "Sposta $n oggetti in…"
    override fun movedMany(n: Int, place: String) = if (n == 1) "Spostato 1 oggetto in $place" else "Spostati $n oggetti in $place"
    override fun photosStillRight(names: List<String>, count: Int): String = when {
        names.size == 1 -> "Le foto di ${names[0]} sono ancora giuste?"
        names.size in 2..3 -> "Le foto di ${names.dropLast(1).joinToString(", ")} e ${names.last()} sono ancora giuste?"
        else -> "Le foto dei $count oggetti spostati sono ancora giuste?"
    }
    override val retakeThem = "Da rifare"
    override val colPlace = "Posto"
    override val navTrash = "Cestino"
    override fun trashSummary(n: Int) = when (n) {
        0 -> "Vuoto"
        1 -> "1 oggetto · eliminato per sempre dopo 30 giorni"
        else -> "$n oggetti · eliminati per sempre dopo 30 giorni"
    }
    override val trashWhy = "Gli oggetti eliminati restano qui 30 giorni, poi se ne vanno per sempre."
    override fun daysLeft(n: Int) = if (n == 1) "Manca 1 giorno" else "Mancano $n giorni"
    override fun restoredIn(name: String, place: String) = "Ripristinato «$name» in $place"
    override fun restoredUnplaced(name: String) = "Ripristinato «$name», senza posto (il suo posto è stato eliminato)"
    override fun restoredNoPlace(name: String) = "Ripristinato «$name», senza posto"
    override val emptyTrashAction = "Svuota il cestino…"
    override val emptyTrashTitle = "Svuotare il cestino?"
    override fun emptyTrashBody(n: Int) = (if (n == 1) "1 oggetto e le sue foto vengono eliminati" else "$n oggetti e le loro foto vengono eliminati") +
        " per sempre. " + (if (n == 1) "Quanto l’hai pagato" else "Quanto li hai pagati") +
        " resta nei tuoi prezzi. Non si può annullare."
    override val keepThem = "Tienili"
    override val emptyTrash = "Svuota il cestino"
    override val trashEmptyTitle = "Il cestino è vuoto"

    override val navFields = "Campi"
    override fun fieldsCount(own: Int, presets: Int) = listOfNotNull(
        if (own > 0) (if (own == 1) "1 tuo" else "$own tuoi") else null,
        if (presets > 0) "$presets di Inventario" else null,
    ).joinToString(" · ").ifEmpty { "Ancora nessuno" }
    override val fieldsYours = "I tuoi campi"
    override val fieldsInventory = "Inventario"
    override fun fieldWhere(type: String, tags: List<String>, items: Int, places: Int): String {
        val parts = buildList {
            if (tags.size == 1) add("sull’etichetta ${tags[0]}") else if (tags.isNotEmpty()) add("sulle etichette ${tags.joinToString(", ")}")
            if (items > 0) add(if (items == 1) "su 1 oggetto" else "su $items oggetti")
            if (places > 0) add(if (places == 1) "su 1 posto" else "su $places posti")
        }
        if (parts.isEmpty()) return "$type · Non ancora su niente"
        val joined = if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " e " + parts.last()
        return "$type · $joined"
    }
    override fun fieldNameTaken(name: String) = "C’è già un campo chiamato «$name»."
    override fun fieldNameKept(name: String, taken: String) = "«$name» mantiene il suo nome. ${fieldNameTaken(taken)}"
    override fun fieldHidden(type: String) = "$type · Nascosto"
    override val newField = "Nuovo campo"
    override val newFieldMore = "Nuovo campo…"
    override val fieldNameLabel = "Nome"
    override val fieldTypeLabel = "Tipo"
    override val fieldTypes = listOf("Testo", "Numero", "Data", "Elenco di scelte", "Casella", "Collegamento a un oggetto o posto", "Link web")
    override fun fieldTypeFolded(type: String) = "Tipo · $type"
    override val change = "Cambia"
    override fun fieldTypeFixed(type: String) = "$type · il tipo non si può cambiare"
    override val choicesLabel = "Scelte"
    override val addChoice = "Aggiungi scelta"
    override val severalPicks = "Più scelte"
    override fun choiceCount(n: Int) = if (n == 1) "usata 1 volta" else "usata $n volte"
    override fun choiceName(n: Int) = "Scelta $n"
    override val unitLabel = "Unità"
    override val unitNone = "nessuna"
    override val shownAs = "Mostrata come"
    override val fullDate = "Data completa"
    override val monthYear = "Mese e anno"
    override val whereItGoes = "Dove va"
    override val notOnTagYet = "Non è ancora su nessuna etichetta."
    override val addedFromItemPage = "Aggiunto a singoli oggetti o posti, dalla loro pagina."
    override fun takeOffTag(name: String) = "Toglilo da $name"
    override fun onItem(name: String) = "Su $name"
    override val shownHeading = "Mostrato"
    override val hideField = "Nascondi questo campo"
    override val hideFieldWhy = "I campi nascosti tengono i loro valori ma non si vedono nelle pagine degli oggetti."
    override fun presetOnSingleItems(items: Int, places: Int): String {
        val on = listOfNotNull(
            items.takeIf { it > 0 }?.let { items(it) },
            places.takeIf { it > 0 }?.let { if (it == 1) "1 posto" else "$it posti" },
        )
        return "$addedFromItemPage Ora su " + if (on.isEmpty()) "nessuno." else "${on.joinToString(" e ")}."
    }
    override fun presetName(key: String): String? = when (key) {
        "expiry_date" -> "data di scadenza"
        "opened_on" -> "aperto il"
        "months_after_opening" -> "mesi dopo l’apertura"
        "brand" -> "marca"
        "model" -> "modello"
        "purchase_date" -> "data di acquisto"
        else -> null
    }
    override fun unitName(unit: String, one: Boolean) = when (unit) {
        "pieces" -> if (one) "pezzo" else "pezzi"
        "packs" -> if (one) "confezione" else "confezioni"
        "months" -> if (one) "mese" else "mesi"
        else -> unit
    }
    override val decimalMark = ','
    override fun fieldDate(day: Int?, month: Int, year: Int) =
        listOfNotNull(day, month).joinToString("/") { it.toString().padStart(2, '0') } + "/" + year.toString().padStart(4, '0')
    override fun dateHint(monthYear: Boolean) = if (monthYear) "mm/aaaa" else "gg/mm/aaaa"
    override val openLink = "Apri"
    override fun openLinkOf(field: String) = "Apri $field"
    override val presetKept = "La vista In scadenza di Inventario ne ha bisogno: non si può eliminare finché Inventario è attivo."
    override fun removeChoiceTitle(name: String) = "Rimuovere «$name»?"
    override fun removeChoiceBody(n: Int) =
        when (n) {
            0 -> "La usano solo oggetti nel cestino. Se li ripristini, tornano senza."
            1 -> "È usata 1 volta e viene tolta da lì."
            else -> "È usata $n volte e viene tolta ovunque."
        }
    override val deleteFieldAction = "Elimina campo…"
    override fun deleteFieldTitle(name: String) = "Eliminare il campo «$name»?"
    override fun deleteFieldBody(n: Int) =
        when (n) {
            0 -> "Non contiene valori."
            1 -> "Il suo unico valore viene eliminato."
            else -> "I suoi $n valori vengono eliminati."
        } + " Non si può annullare."
    override val deleteField = "Elimina campo"
    override val pickField = "Scegli un campo per vederlo qui."

    override val flashOff = "Flash spento"
    override val flashOn = "Flash acceso"
    override val gallery = "Galleria"
    override val retake = "Rifai"
    override val usePhoto = "Usa la foto"
    override val closeCamera = "Chiudi la fotocamera"
    override val takePhoto = "Scatta la foto"
    override val takingPhoto = "Scatto in corso…"
    override val savingPhoto = "Salvataggio della foto…"
    override val cameraOffTitle = "La fotocamera è disattivata per Chatelaine"
    override val cameraOffBody =
        "Per scattare foto qui, consenti l’uso della fotocamera nelle impostazioni del telefono. Puoi comunque aggiungere una foto dalla galleria."
    override val openSettings = "Apri le impostazioni"
    override fun photoCount(name: String, n: Int, of: Int) = "$name · $n di $of"
    override val deletePhotoAction = "Elimina foto…"
    override val deletePhotoTitle = "Eliminare questa foto?"
    override fun deletePhotoBody(owner: String, marks: Int) = when (marks) {
        0 -> "Sparisce da $owner per sempre. Non si può annullare."
        1 -> "Sparisce da $owner per sempre, con il suo segno. L’oggetto resta. Non si può annullare."
        else -> "Sparisce da $owner per sempre, con i suoi $marks segni. Gli oggetti restano. Non si può annullare."
    }
    override val deletePhoto = "Elimina foto"
    override fun photoOutdatedLine(many: Boolean) =
        if (many) "Foto segnate come superate. Scattane una nuova quando puoi."
        else "Foto segnata come superata. Scattane una nuova quando puoi."
    override val photoOutdatedLineDesk = "Foto segnata come superata. Sostituiscila con un file quando puoi."
    override fun photoOutdatedAddDesk(many: Boolean) =
        (if (many) "Foto segnate come superate." else "Foto segnata come superata.") + " Aggiungine una nuova da un file quando puoi."
    override val newPhoto = "Nuova foto"
    override val replacePhoto = "Sostituisci…"
    override val addPhotoFile = "Aggiungi una foto…"
    override val photoNotAPicture = "Quel file non è un’immagine: non è stato aggiunto niente."
    override val photoAddFailed = "Non è stato possibile aggiungere la foto. Riprova."

    override fun markItemsOf(name: String) = "Segna oggetti · $name"
    override val markHint = "Traccia un riquadro attorno a una cosa, poi scegli il suo oggetto. Tocca un riquadro per selezionarlo."
    override val markHintDesk = "Traccia un riquadro attorno a una cosa, poi scegli il suo oggetto. Fai clic su un riquadro per " +
        "selezionarlo, doppio clic per aprire il suo oggetto; Canc toglie il segno selezionato."
    override fun markedCount(n: Int) = "Segnati ($n)"
    override fun notMarkedYet(names: String) = "Non ancora segnati: $names."
    override val whichItem = "Quale oggetto è?"
    override val findAnItem = "Trova un oggetto"
    override val inThisPlace = "In questo posto"
    override val otherItems = "Altri oggetti"
    override val otherItemsHint = "Scrivi per trovarne uno in un altro posto. Se lo segni qui, si sposta qui, con Annulla."
    override fun markedTimes(n: Int) = if (n == 1) "segnato una volta" else "segnato $n volte"
    override fun noItemCalled(name: String) = "Nessun oggetto chiamato «$name»"
    override fun newItemNamed(name: String) = "Nuovo oggetto «$name»"
    override fun madeHere(place: String) = "Creato qui, in $place"
    override val markIt = "Segna"
    override val makeAndMarkIt = "Crea e segna"
    override val removeMark = "Togli il segno"
    override fun removeMarkOn(name: String) = "Togli il segno su $name"
    override fun markRemoved(name: String) = "Segno su $name tolto"
    override fun movedHere(name: String) = "Spostato qui: «$name»"
    override val newFrame = "Nuovo riquadro"
    override val backToPlace = "Torna al posto"
    override val replacePhotoTitle = "Sostituire questa foto?"
    override fun replacePhotoBody(marks: Int) =
        if (marks == 1) "Il suo segno se ne va con lei; segna di nuovo l’oggetto su quella nuova."
        else "I suoi $marks segni se ne vanno con lei; segna di nuovo gli oggetti su quella nuova."
    override val replacePhotoConfirm = "Sostituisci la foto"
}
