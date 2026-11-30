package com.hazia.chatelaine.ui.theme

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

    @Test
    fun targetsAreAtLeast40dp() {
        assertTrue(Tokens.size.getValue("target") >= 40.dp)
        assertTrue(Tokens.size.getValue("target-min") >= 40.dp)
    }
}
