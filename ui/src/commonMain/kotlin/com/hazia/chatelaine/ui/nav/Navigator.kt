package com.hazia.chatelaine.ui.nav

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The places the app can show. */
sealed interface Route {
    data object Search : Route
    data object QuickAdd : Route
    data class Item(val id: String) : Route
    data object Tags : Route
    /** A tag's "Add items…": pick items to tag with [tagId] (tags.md, "Adding items from a tag"). */
    data class TagItems(val tagId: String) : Route
    data object Settings : Route
    /** Sites and top-level places (docs/design/places.md); on Windows with the open place in its pane. */
    data object Places : Route
    /** One place's page, on the phone (docs/design/place.md); Windows shows it in Places' pane. */
    data class Place(val id: String) : Route
    /** The trash, from Settings (docs/design/trash.md). */
    data object Trash : Route
    /** The fields, from Settings (docs/design/fields.md); on Windows with the open field in its pane. */
    data object Fields : Route

    /**
     * The phone's camera (docs/design/camera.md), for a photo of the item [ownerItemId] or the place [ownerPlaceId]
     * (one of them); the new photo replaces [replacing] when given (a place's one photo). Windows never opens it (R21).
     */
    data class Camera(val ownerItemId: String?, val ownerPlaceId: String?, val replacing: String? = null) : Route

    /** Marking items on [placeId]'s photo (docs/design/camera.md decisions 8–10): a screen on the phone, the window's main area on Windows. */
    data class Regions(val placeId: String) : Route
}

/** A back stack of [Route]s; the last one is on screen. R84: until the homepage exists, it starts on Search. */
class Navigator(start: Route = Route.Search) {
    private val _stack = MutableStateFlow(listOf(start))
    val stack: StateFlow<List<Route>> = _stack.asStateFlow()

    // Each change goes through update {}, so two changes at once cannot lose one of them.

    /** Shows [route] on top; opening the route already on top does nothing. */
    fun open(route: Route) {
        _stack.update { if (it.last() == route) it else it + route }
    }

    /** Shows [camera] over its owner's page, only while that is on top: a read before it may end once the page was left. */
    fun openCamera(camera: Route.Camera) {
        val page = camera.ownerItemId?.let(Route::Item) ?: camera.ownerPlaceId?.let(Route::Place)
        _stack.update { if (it.last() == page) it + camera else it }
    }

    /** Takes the pages of [placeId], and its marking screen, out of the stack (the place was deleted); the root stays. */
    fun closePlace(placeId: String) = close { it == Route.Place(placeId) || it == Route.Regions(placeId) }

    private fun close(gone: (Route) -> Boolean) {
        _stack.update { stack ->
            val kept = stack.filterIndexed { i, r -> i == 0 || !gone(r) }
            // Two equal pages that end up side by side read as one.
            kept.filterIndexed { i, r -> i == 0 || r != kept[i - 1] }
        }
    }

    /** Takes the pages of [itemId] out of the stack (the item was deleted); the root stays. Links can put an item there twice. */
    fun closeItem(itemId: String) = close { it == Route.Item(itemId) }

    /** Goes back one step; false at the root, where the stack stays as it is. */
    fun back(): Boolean {
        var popped = false
        _stack.update {
            // update {} may run this more than once; the last run decides.
            popped = it.size > 1
            if (popped) it.dropLast(1) else it
        }
        return popped
    }

    /** Goes back one step from [route], if it is on top: two that ask at once go back once. */
    fun leave(route: Route) = _stack.update { if (it.size > 1 && it.last() == route) it.dropLast(1) else it }
}
