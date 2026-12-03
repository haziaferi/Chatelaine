package com.hazia.chatelaine.ui.i18n

object ItStrings : Strings {
    override fun languageName(l: AppLanguage): String = when (l) {
        AppLanguage.EN -> "Inglese"
        AppLanguage.IT -> "Italiano"
    }

    private fun items(n: Int) = if (n == 1) "1 oggetto" else "$n oggetti"

    override val searchTitle = "Cerca"
    override val navTags = "Etichette"
    override val navSettings = "Impostazioni"
    override val searchPlaceholder = "Trova oggetti o etichette"
    override val newItem = "Nuovo oggetto"
    override fun filterNotPlaced(n: Int) = "Senza posto · $n"
    override val notPlaced = "senza posto"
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
    override val emptyResultsBody = "La ricerca guarda nei nomi degli oggetti e delle etichette."
    override val clearSearch = "Cancella la ricerca"
    override val emptyUnplacedTitle = "Ogni cosa ha il suo posto"
    override val emptyUnplacedBody = "Qui compaiono i nuovi oggetti senza posto."
    override val recoveryPointer =
        "I dati danneggiati sono stati messi da parte e vengono riletti. I dettagli sono nelle Impostazioni."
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
    override fun splitDone(name: String, n: Int) = "«$name» diviso in $n oggetti"
    override val earlierNames = "Nomi precedenti"
    override val earlierNotes = "Note precedenti"
    override val earlierCounts = "Quantità precedenti"
    override fun earlierNow(value: String) = "Ora: «$value»"
    override val earlierWhy =
        "Valori sostituiti da una modifica successiva su un altro dispositivo. Ripristinandone uno torna attuale ovunque."
    override fun valueFrom(date: String) = "del $date"
    override val itemSaveFailed = "Non è stato possibile salvare questa modifica. Non è andata perduta. Riprova."
    override val itemActionFailed = "Non è stato possibile salvare questa modifica. Riprova."
    override fun itemSaveFailedNamed(name: String) = "Non è stato possibile salvare le modifiche a «$name»."
    override fun itemSaveFailedMore(name: String, more: Int) =
        "Non è stato possibile salvare le modifiche a «$name» e ad altri $more."
    override val openItem = "Apri"
    private val months = listOf("gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic")
    override fun shortDate(day: Int, month: Int, hour: Int, minute: Int) =
        "$day ${months[month - 1]}, ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
    override val restore = "Ripristina"
    override val deleteItem = "Elimina oggetto"
    override val deleteItemWindows = "Elimina…"
    override fun deleteTitle(name: String) = "Eliminare «$name»?"
    override val deleteBody =
        "Sparisce da questo dispositivo e dagli altri con cui si sincronizza, con le sue etichette e le sue note. " +
            "Non si può annullare."
    override val keepIt = "Tienilo"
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
    override fun deleteTagRenamedAlongside(rename: SubTagRenamed, parent: String?) =
        "La sua sottoetichetta «${rename.name}» sale " + (if (parent == null) "al primo livello" else "sotto «$parent»") +
            " e diventa «${rename.newName}», " +
            (if (parent == null) "perché sale anche «${rename.clash}»." else "perché sale lì anche «${rename.clash}».")
    override fun deleteTagSubsRenamed(n: Int, renames: List<SubTagRenamed>, parent: String?) =
        "Le sue $n sottoetichette salgono " + (if (parent == null) "al primo livello" else "sotto «$parent»") + "; " +
            renames.joinToString("; ") { "«${it.name}» diventa «${it.newName}», ${because(it, parent)}" } + "."
    override fun deleteTagItems(n: Int, renamedFrom: String?) = when {
        renamedFrom != null -> if (n == 1) "1 oggetto perde «$renamedFrom»." else "$n oggetti perdono «$renamedFrom»."
        n == 1 -> "1 oggetto perde questa etichetta; nient’altro cambia."
        else -> "$n oggetti perdono questa etichetta; nient’altro cambia."
    }
    override val cantUndo = "Non si può annullare."
    override fun removeKindTitle(kind: String) = "Rimuovere il tipo «$kind»?"
    override fun removeKindBody(n: Int) =
        if (n == 1) "La sua etichetta passa a Nessun tipo. L’etichetta e i suoi oggetti restano. Non si può annullare."
        else "Le sue $n etichette passano a Nessun tipo. Le etichette e i loro oggetti restano. Non si può annullare."
    override val remove = "Rimuovi"
    override val keyNewTag = "Ctrl+N"
    override val keyRename = "F2"
    override val keyMove = "Ctrl+M"
    override val keyUp = "Alt+Freccia sinistra"
    override val comesLater = "Questa pagina arriva in una versione successiva."
    override val alreadyOpen = "Chatelaine è già aperta."
    override fun dataFolderUnusable(folder: String) = "Chatelaine non può usare la sua cartella dei dati: $folder"
}
