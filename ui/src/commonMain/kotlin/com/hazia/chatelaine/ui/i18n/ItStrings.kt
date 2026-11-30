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
    override fun removeFilter(tag: String) = "Togli il filtro $tag"
    override fun itemCount(n: Int) = items(n)
    override fun selectedCount(n: Int) = if (n == 1) "1 selezionato" else "$n selezionati"
    override fun selectAll(n: Int) = "Seleziona tutti ($n)"
    override val clearSelection = "Annulla la selezione"
    override fun selectItem(name: String) = "Seleziona $name"
    override val tagAdd = "Aggiungi etichetta"
    override val tagRemove = "Togli etichetta"
    override fun addTagTitle(n: Int) = "Aggiungi un'etichetta a ${items(n)}"
    override fun removeTagTitle(n: Int) = "Togli un'etichetta da ${items(n)}"
    override val tagsOnSelected = "Etichette degli oggetti selezionati"
    override val tagName = "Nome dell'etichetta"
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
    override val openItemPage = "Apri la pagina dell'oggetto"
}
