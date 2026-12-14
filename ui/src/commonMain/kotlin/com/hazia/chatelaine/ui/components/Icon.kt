package com.hazia.chatelaine.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import com.hazia.chatelaine.ui.theme.LocalPalette

/**
 * A line icon as the approved pages draw it: SVG path data on a 20 × 20 grid, stroked 1.8 wide with round ends and
 * joins. [fills] are filled in the icon's colour, [knockouts] stroked in the page colour over them (the check in a
 * ticked box).
 */
class LineIcon internal constructor(
    private val strokes: List<String>,
    private val fills: List<String> = emptyList(),
    private val knockouts: List<String> = emptyList(),
) {
    internal val strokePaths: List<Path> by lazy { strokes.map(::parse) }
    internal val fillPaths: List<Path> by lazy { fills.map(::parse) }
    internal val knockoutPaths: List<Path> by lazy { knockouts.map(::parse) }

    private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()
}

/** The record's icons (docs/design/search.md), drawn from the approved pages' SVG. */
object LineIcons {
    val tag = LineIcon(listOf("M3 10V4a1 1 0 0 1 1-1h6l7 7-7 7-7-7z", circle(7f, 7f, 1.2f)))
    val gear = LineIcon(
        listOf(
            circle(10f, 10f, 2.6f),
            "M10 2.5v2.2M10 15.3v2.2M2.5 10h2.2M15.3 10h2.2M4.7 4.7l1.6 1.6M13.7 13.7l1.6 1.6M4.7 15.3l1.6-1.6" +
                "M13.7 6.3l1.6-1.6",
        ),
    )
    val plus = LineIcon(listOf("M10 4v12M4 10h12"))
    val x = LineIcon(listOf("M5 5l10 10M15 5L5 15"))
    val chevron = LineIcon(listOf("M8 4l6 6-6 6"))
    val selectAll = LineIcon(listOf(rect(3f, 3f, 14f, 14f, 2f), "M6.5 10l2.5 2.5 4.5-5"))
    val box = LineIcon(listOf(rect(4f, 4f, 12f, 12f, 2f)))
    val boxChecked = LineIcon(
        strokes = listOf(rect(4f, 4f, 12f, 12f, 2f)),
        fills = listOf(rect(4f, 4f, 12f, 12f, 2f)),
        knockouts = listOf("M7 10l2 2 4-4.5"),
    )
    val pin = LineIcon(listOf("M10 17s5-4.6 5-8.5a5 5 0 0 0-10 0C5 12.4 10 17 10 17z", circle(10f, 8.5f, 1.6f)))
    val house = LineIcon(listOf("M3 9.5L10 3.5l7 6", "M5 8.5V17h10V8.5", "M8.5 17v-4.5h3V17"))

    /** The Item page's Place section (item.md P9): Move…, Take out (an arrow leaving), Put back (an arrow entering). */
    val moveRight = LineIcon(listOf("M3 10h13M11.5 5.5L16 10l-4.5 4.5"))
    val takeOut = LineIcon(listOf("M8 3.5H4v13h4", "M8 10h9M13.5 6.5L17 10l-3.5 3.5"))
    val putBack = LineIcon(listOf("M12 3.5h4v13h-4", "M3 10h9M8.5 6.5L12 10l-3.5 3.5"))

    /** A photo on its way from another device (P11). */
    val cloud = LineIcon(listOf("M6 15.5h8.5a3.2 3.2 0 0 0 .3-6.4A4.8 4.8 0 0 0 5.6 8 3.8 3.8 0 0 0 6 15.5z"))
    val find = LineIcon(listOf(circle(9f, 9f, 5f), "M13 13l4 4"))
    /** Quick add's failed save (decision 12): a triangle with a mark; the dot is filled and stroked, as drawn. */
    val warning = LineIcon(
        strokes = listOf("M10 3l8 14H2z", "M10 8v4", circle(10f, 14.6f, 0.6f)),
        fills = listOf(circle(10f, 14.6f, 0.6f)),
    )

    /** The Item page's (docs/design/item.md), from its approved pages. */
    val back = LineIcon(listOf("M12 4l-6 6 6 6"))
    val minus = LineIcon(listOf("M4 10h12"))
    val check = LineIcon(listOf("M5 10.5l3.2 3.2L15 7"))
    val clock = LineIcon(listOf(circle(10f, 10f, 7f), "M10 6v4l3 2"))
    val split = LineIcon(listOf(rect(3f, 4f, 5f, 12f, 1f), rect(12f, 4f, 5f, 12f, 1f)))
    val bin = LineIcon(listOf("M4 6h12M8 6V4h4v2M6 6l1 10h6l1-10"))

    /** The Tags screen's (docs/design/tags.md), from its approved pages: rename, move under, kind, the top level. */
    val pencil = LineIcon(listOf("M4 16l1-4 8-8 3 3-8 8z"))
    val toTop = LineIcon(listOf("M10 16V5M5 10l5-5 5 5"))
    val moveUnder = LineIcon(listOf("M10 3v10M6 9l4 4 4-4M4 17h12"))
    val kind = LineIcon(listOf("M4 5h12M4 10h8M4 15h5"))

    /** Settings' (docs/design/settings.md), from its approved pages: a folder, and the recovery note's "i". */
    val folder = LineIcon(listOf("M2.5 5.5h5l1.5 2h8.5v8h-15z"))
    val info = LineIcon(listOf(circle(10f, 10f, 7.5f), "M10 9v5M10 6v.5"))

    /** The camera's and the photo sources' (docs/design/camera.md, item.md P11), from their approved pages. */
    val camera = LineIcon(listOf("M3 6.5h3l1.5-2h5L14 6.5h3v9.5H3z", circle(10f, 11f, 3f)))
    val image = LineIcon(listOf(rect(3f, 4f, 14f, 12f, 1f), circle(7.5f, 8.5f, 1.5f), "M3 14l4-4 3 3 2-2 5 5"))
    val imageAdd = LineIcon(listOf("M11 4H3v12h12V9", "M3 13l3.5-3.5 3 3 1.5-1.5 4 4", "M15.5 2v5M13 4.5h5"))
    val flash = LineIcon(listOf("M11 2.5L5 11h4.5L8.5 17.5 15 9h-4.5z"))
    val flashOff = LineIcon(listOf("M11 2.5L5 11h4.5L8.5 17.5 15 9h-4.5z", "M3 3l14 14"))
    val retake = LineIcon(listOf("M4 10a6 6 0 1 0 2-4.5", "M4 3.5v3h3"))

    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    private fun rect(x: Float, y: Float, w: Float, h: Float, rx: Float) =
        "M${x + rx} ${y}h${w - 2 * rx}a$rx $rx 0 0 1 $rx ${rx}v${h - 2 * rx}a$rx $rx 0 0 1 ${-rx} ${rx}" +
            "h${-(w - 2 * rx)}a$rx $rx 0 0 1 ${-rx} ${-rx}v${-(h - 2 * rx)}a$rx $rx 0 0 1 $rx ${-rx}z"
}

private const val GRID = 20f
private const val LINE = 1.8f

/** [icon] at [size] (`size-icon` unless said otherwise) in [color]; decoration only, so it adds no semantics. */
@Composable
fun Icon(
    icon: LineIcon,
    modifier: Modifier = Modifier,
    size: Dp = sizeToken("icon"),
    color: Color = LocalPalette.current.ink,
) {
    val knockout = LocalPalette.current.bg
    Canvas(modifier.size(size)) {
        val stroke = Stroke(width = LINE, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(this.size.width / GRID, pivot = Offset.Zero) {
            icon.fillPaths.forEach { drawPath(it, color) }
            icon.strokePaths.forEach { drawPath(it, color, style = stroke) }
            icon.knockoutPaths.forEach { drawPath(it, knockout, style = stroke) }
        }
    }
}
