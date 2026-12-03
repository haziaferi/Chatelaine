package com.hazia.chatelaine.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The colours of one theme. Roles are described in docs/design/look.md. */
data class Palette(
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val sub: Color,
    val edge: Color,
    val selected: Color,
    val rule: Color,
    val accent: Color,
    val onAccent: Color,
    /** The primary's pressed fill. */
    val accentPressed: Color,
    /** The layer that dims what a phone sheet covers. */
    val scrim: Color,
    /** A failure: the edge and warning icon of a failure bar or message, beside words in [ink]. */
    val error: Color,
    /** Information that waits on the user: the recovery note's edge and its "i" icon. */
    val info: Color,
)

data class TypeStyle(val size: TextUnit, val line: TextUnit, val weight: FontWeight)

/**
 * The look's tokens, v1 (owner, 2026-11-30): the same values as design/stage2/tokens.css, which TokensTest compares
 * key by key. Sizes are dp; text sizes are sp, equal to dp at the default text scale.
 */
object Tokens {
    val light = Palette(
        bg = Color(0xFFFAFAFA), surface = Color(0xFFFAFAFA), ink = Color(0xFF1A1A1A), sub = Color(0xFF4D4D4D),
        edge = Color(0xFF878787), selected = Color(0xFFEBEBEB), rule = Color(0xFFD4D4D4),
        accent = Color(0xFF3A5845), onAccent = Color(0xFFFAFAFA), accentPressed = Color(0xFF2F4A39),
        scrim = Color(0x521A1A1A), error = Color(0xFFB00014), info = Color(0xFF0056A2),
    )
    val dark = Palette(
        bg = Color(0xFF121212), surface = Color(0xFF121212), ink = Color(0xFFDEDEDE), sub = Color(0xFFB1B1B1),
        edge = Color(0xFF7A7A7A), selected = Color(0xFF262626), rule = Color(0xFF333333),
        accent = Color(0xFF8AAC95), onAccent = Color(0xFF121212), accentPressed = Color(0xFFA0C2AB),
        scrim = Color(0x99000000), error = Color(0xFFFF7268), info = Color(0xFF4CA1FF),
    )

    val type: Map<String, TypeStyle> = linkedMapOf(
        "title" to TypeStyle(20.sp, 26.sp, FontWeight.Bold),
        "body" to TypeStyle(16.sp, 24.sp, FontWeight.Normal),
        "name" to TypeStyle(16.sp, 24.sp, FontWeight.SemiBold),
        "action" to TypeStyle(16.sp, 24.sp, FontWeight.SemiBold),
        "meta" to TypeStyle(14.sp, 20.sp, FontWeight.Normal),
        "meta-strong" to TypeStyle(14.sp, 20.sp, FontWeight.SemiBold),
    )
    val radius: Map<String, Dp> = linkedMapOf("none" to 0.dp, "control" to 6.dp, "chip" to 6.dp, "box" to 4.dp)
    val space: Map<String, Dp> = linkedMapOf("xs" to 4.dp, "s" to 8.dp, "m" to 12.dp, "l" to 16.dp, "gutter" to 16.dp)
    val size: Map<String, Dp> = linkedMapOf(
        "target" to 48.dp, "target-min" to 40.dp, "check" to 24.dp, "rule" to 1.dp, "rule-strong" to 2.dp,
        "icon" to 20.dp, "icon-small" to 16.dp, "primary-min" to 180.dp,
        "panel" to 360.dp, "pane" to 400.dp, "panel-wide" to 560.dp, "content" to 720.dp,
    )

    /** Every token as tokens.css writes it, with the dark colours when [dark]. */
    fun asCss(dark: Boolean): Map<String, String> {
        val p = if (dark) this.dark else light
        val css = linkedMapOf<String, String>()
        listOf(
            "bg" to p.bg, "surface" to p.surface, "ink" to p.ink, "sub" to p.sub, "edge" to p.edge,
            "selected" to p.selected, "rule" to p.rule, "accent" to p.accent, "on-accent" to p.onAccent,
            "accent-pressed" to p.accentPressed, "scrim" to p.scrim, "error" to p.error, "info" to p.info,
        ).forEach { (name, colour) -> css["--colour-$name"] = hex(colour) }
        type.forEach { (name, t) ->
            css["--type-$name-size"] = px(t.size.value)
            css["--type-$name-line"] = px(t.line.value)
            css["--type-$name-weight"] = t.weight.weight.toString()
        }
        radius.forEach { (name, v) -> css["--radius-$name"] = px(v.value) }
        space.forEach { (name, v) -> css["--space-$name"] = px(v.value) }
        size.forEach { (name, v) -> css["--size-$name"] = px(v.value) }
        return css
    }

    /** `#rrggbb`, or `#rrggbbaa` when the colour is not opaque. */
    private fun hex(c: Color): String {
        val argb = c.toArgb()
        val rgb = (argb and 0xFFFFFF).toString(16).padStart(6, '0')
        val alpha = (argb ushr 24) and 0xFF
        return "#" + rgb + if (alpha == 0xFF) "" else alpha.toString(16).padStart(2, '0')
    }

    private fun px(v: Float) = (if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()) + "px"
}
