package com.hazia.chatelaine.ui

import com.hazia.chatelaine.ui.nav.Navigator
import com.hazia.chatelaine.ui.nav.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigatorTest {

    /** R84: until the homepage exists, the app opens on Search and its results. */
    @Test
    fun startsOnSearch() {
        assertEquals(listOf<Route>(Route.Search), Navigator().stack.value)
    }

    @Test
    fun openPushesAndBackPops() {
        val nav = Navigator()
        nav.open(Route.Item("a"))
        assertEquals(listOf(Route.Search, Route.Item("a")), nav.stack.value)
        assertTrue(nav.back())
        assertEquals(listOf<Route>(Route.Search), nav.stack.value)
    }

    @Test
    fun backAtTheRootReturnsFalse() {
        val nav = Navigator()
        assertFalse(nav.back())
        assertEquals(listOf<Route>(Route.Search), nav.stack.value)
    }

    /** Links lead from an item to another and back: once it is deleted, none of its pages stays. */
    @Test
    fun aDeletedItemsPagesAllGo() {
        val nav = Navigator()
        for (id in listOf("a", "b", "a", "b")) nav.open(Route.Item(id))
        nav.closeItem("a")
        assertEquals(listOf(Route.Search, Route.Item("b")), nav.stack.value)
    }

    @Test
    fun openingTheTopRouteAgainDoesNotStack() {
        val nav = Navigator()
        nav.open(Route.Tags)
        nav.open(Route.Tags)
        assertEquals(listOf(Route.Search, Route.Tags), nav.stack.value)
    }

    /** The camera opens over its item's or place's page, once for two taps, and not over another page. */
    @Test
    fun theCameraOpensOverItsOwnersPage() {
        val nav = Navigator()
        val ofItem = Route.Camera("a", null)
        nav.openCamera(ofItem)
        assertEquals(listOf<Route>(Route.Search), nav.stack.value)
        nav.open(Route.Item("a"))
        nav.openCamera(ofItem)
        nav.openCamera(ofItem)
        assertEquals(listOf(Route.Search, Route.Item("a"), ofItem), nav.stack.value)
        val ofPlace = Route.Camera(null, "p", replacing = "photo")
        nav.openCamera(ofPlace)
        assertEquals(ofItem, nav.stack.value.last())
        nav.open(Route.Place("p"))
        nav.openCamera(ofPlace)
        assertEquals(ofPlace, nav.stack.value.last())
    }
}
