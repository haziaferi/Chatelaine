package com.hazia.chatelaine.ui.components

import com.hazia.chatelaine.ui.withApp
import kotlin.test.Test
import kotlin.test.assertEquals

/** What Enter in Add tag does with a name (search.md decision 10). */
class TagEnteredTest {
    @Test
    fun theTagOfTheNameOrANewOne() = withApp { app, _ ->
        val inv = app.inventory
        val red = inv.addTag("red")
        val paint = inv.addTag("paint")
        inv.addTag("red", paint)
        val wool = inv.addTag("wool", paint)
        val fabric = inv.addTag("fabric")
        for (parent in listOf(paint, fabric)) inv.addTag("blue", parent)
        val all = inv.tags()
        fun entered(text: String, on: Set<String> = emptySet()) = when (val e = tagEntered(all, on, text)) {
            is TagEntered.Known -> e.tag.id
            is TagEntered.New -> "new ${e.name}"
            null -> null
        }
        assertEquals(red, entered(" Red "), "the top-level one, though a sub-tag has the name too")
        assertEquals(wool, entered("wool"), "the only one of the name, a sub-tag")
        assertEquals(null, entered("blue"), "two sub-tags: the list tells them apart")
        assertEquals("new re", entered(" re "), "part of a name is not the name")
        assertEquals(null, entered("red", on = setOf(red)), "on already")
        assertEquals(null, entered("  "))
        assertEquals(null, tagEntered(null, emptySet(), "red"), "not read yet")
        assertEquals(TagEntered.New("red"), tagEntered(emptyList(), emptySet(), "red"))
    }
}
