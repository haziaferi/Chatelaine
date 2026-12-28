package com.hazia.chatelaine.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TokensTest {
    private val css = File("../design/stage2/tokens.css").readText()

    private fun block(selector: String): Map<String, String> {
        val start = css.indexOf("$selector {")
        check(start >= 0) { "no $selector block in tokens.css" }
        val body = css.substring(css.indexOf('{', start) + 1, css.indexOf('}', start))
        return Regex("""(--[a-z0-9-]+)\s*:\s*([^;]+);""").findAll(body)
            .associate { it.groupValues[1] to it.groupValues[2].trim() }
    }

    @Test
    fun kotlinTokensEqualTheApprovedCss() {
        val light = block(":root")
        val dark = light + block("[data-theme=\"dark\"]")
        assertEquals(light, Tokens.asCss(dark = false))
        assertEquals(dark, Tokens.asCss(dark = true))
    }

    /** R154: words 4.5:1 at least; edges, icons, states and the focus ring 3:1, on what they are drawn on. */
    @Test
    fun coloursStandOut() {
        fun contrast(a: Color, b: Color): Double {
            val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
            return (light + 0.05) / (dark + 0.05)
        }
        for (p in listOf(Tokens.light, Tokens.dark)) {
            val pages = listOf(p.bg, p.surface)
            for (behind in pages + p.selected) {
                for (words in listOf(p.ink, p.sub)) assertTrue(contrast(words, behind) >= 4.5, "$words on $behind")
                assertTrue(contrast(p.edge, behind) >= 3.0, "$p's edge on $behind")
            }
            for (behind in listOf(p.accent, p.accentPressed)) assertTrue(contrast(p.onAccent, behind) >= 4.5, "$p's label on $behind")
            for (mark in listOf(p.accent, p.error, p.info)) for (behind in pages) assertTrue(contrast(mark, behind) >= 3.0, "$mark on $behind")
        }
    }

    @Test
    fun targetsAreAtLeast40dp() {
        assertTrue(Tokens.size.getValue("target") >= 40.dp)
        assertTrue(Tokens.size.getValue("target-min") >= 40.dp)
    }
}
