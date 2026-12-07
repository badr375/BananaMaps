package app.bananamaps.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Original Banana Maps glyphs, drawn on a 24-unit grid with a 1.9-unit stroke (roughly the
 * "regular" weight of a 17 pt symbol). These are independent drawings — not traced from SF
 * Symbols or any Apple artwork — and their optical boxes are kept separate from touch targets
 * (see docs/VISUAL_FIDELITY.md).
 */
object BmIcons {
    private const val STROKE = 1.9f

    private fun icon(name: String, fillMode: Boolean = false, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            if (fillMode) {
                path(fill = SolidColor(Color.Black), pathBuilder = block)
            } else {
                path(
                    stroke = SolidColor(Color.Black), strokeLineWidth = STROKE,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = block,
                )
            }
        }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx + r, y1 = cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x1 = cx - r, y1 = cy)
        close()
    }

    /** Magnifying glass: 7-unit lens, 45° handle. */
    val Search: ImageVector = icon("search") {
        circle(10.5f, 10.5f, 6.6f)
        moveTo(15.4f, 15.4f); lineTo(20.2f, 20.2f)
    }

    /** Microphone capsule with stand. */
    val Mic: ImageVector = icon("mic") {
        moveTo(12f, 3.2f)
        curveTo(10.3f, 3.2f, 9.2f, 4.4f, 9.2f, 6f); lineTo(9.2f, 11.4f)
        curveTo(9.2f, 13f, 10.3f, 14.2f, 12f, 14.2f)
        curveTo(13.7f, 14.2f, 14.8f, 13f, 14.8f, 11.4f); lineTo(14.8f, 6f)
        curveTo(14.8f, 4.4f, 13.7f, 3.2f, 12f, 3.2f); close()
        moveTo(6.2f, 11f); curveTo(6.2f, 14.6f, 8.8f, 17.2f, 12f, 17.2f); curveTo(15.2f, 17.2f, 17.8f, 14.6f, 17.8f, 11f)
        moveTo(12f, 17.2f); lineTo(12f, 20.6f)
    }

    /** Navigation arrow (filled when tracking). Tilted 45°, tip at the upper right. */
    val LocationFill: ImageVector = icon("location.fill", fillMode = true) {
        moveTo(20.4f, 3.6f); lineTo(3.9f, 10.6f)
        curveTo(3.2f, 10.9f, 3.3f, 11.9f, 4.0f, 12.1f); lineTo(11.0f, 13.0f); lineTo(11.9f, 20.0f)
        curveTo(12.1f, 20.7f, 13.1f, 20.8f, 13.4f, 20.1f); close()
    }
    val Location: ImageVector = icon("location") {
        moveTo(20.0f, 4.0f); lineTo(4.4f, 10.9f); lineTo(11.4f, 12.6f); lineTo(13.1f, 19.6f); close()
    }

    /** Folded map (three panels). */
    val Map: ImageVector = icon("map") {
        moveTo(3.4f, 6.2f); lineTo(8.9f, 4f); lineTo(15.1f, 6.4f); lineTo(20.6f, 4.2f)
        lineTo(20.6f, 17.8f); lineTo(15.1f, 20f); lineTo(8.9f, 17.6f); lineTo(3.4f, 19.8f); close()
        moveTo(8.9f, 4f); lineTo(8.9f, 17.6f)
        moveTo(15.1f, 6.4f); lineTo(15.1f, 20f)
    }

    val Close: ImageVector = icon("xmark") {
        moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
        moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
    }

    val House: ImageVector = icon("house", fillMode = true) {
        moveTo(12f, 3.6f); lineTo(3.2f, 11.2f); lineTo(5.4f, 11.2f); lineTo(5.4f, 20f); lineTo(10f, 20f); lineTo(10f, 14.6f)
        lineTo(14f, 14.6f); lineTo(14f, 20f); lineTo(18.6f, 20f); lineTo(18.6f, 11.2f); lineTo(20.8f, 11.2f); close()
    }

    val Briefcase: ImageVector = icon("briefcase", fillMode = true) {
        moveTo(9f, 5f); curveTo(9f, 4.2f, 9.6f, 3.6f, 10.4f, 3.6f); lineTo(13.6f, 3.6f); curveTo(14.4f, 3.6f, 15f, 4.2f, 15f, 5f)
        lineTo(15f, 6.6f); lineTo(19f, 6.6f); curveTo(20.1f, 6.6f, 21f, 7.5f, 21f, 8.6f); lineTo(21f, 18f)
        curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f); lineTo(5f, 20f); curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f); lineTo(3f, 8.6f)
        curveTo(3f, 7.5f, 3.9f, 6.6f, 5f, 6.6f); lineTo(9f, 6.6f); close()
        moveTo(10.6f, 6.6f); lineTo(13.4f, 6.6f); lineTo(13.4f, 5.2f); lineTo(10.6f, 5.2f); close()
    }

    val Plus: ImageVector = icon("plus") {
        moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f)
    }

    val Clock: ImageVector = icon("clock") {
        circle(12f, 12f, 8.2f)
        moveTo(12f, 7.4f); lineTo(12f, 12.2f); lineTo(15.2f, 14.2f)
    }

    val Pin: ImageVector = icon("mappin", fillMode = true) {
        moveTo(12f, 2.8f); curveTo(8.4f, 2.8f, 5.6f, 5.6f, 5.6f, 9.2f)
        curveTo(5.6f, 13.8f, 12f, 21.2f, 12f, 21.2f); curveTo(12f, 21.2f, 18.4f, 13.8f, 18.4f, 9.2f)
        curveTo(18.4f, 5.6f, 15.6f, 2.8f, 12f, 2.8f); close()
        moveTo(12f, 6.6f); curveTo(10.6f, 6.6f, 9.4f, 7.8f, 9.4f, 9.2f); curveTo(9.4f, 10.6f, 10.6f, 11.8f, 12f, 11.8f)
        curveTo(13.4f, 11.8f, 14.6f, 10.6f, 14.6f, 9.2f); curveTo(14.6f, 7.8f, 13.4f, 6.6f, 12f, 6.6f); close()
    }

    val Chevron: ImageVector = icon("chevron.right") {
        moveTo(9.5f, 5.5f); lineTo(16f, 12f); lineTo(9.5f, 18.5f)
    }

    val Info: ImageVector = icon("info") {
        circle(12f, 12f, 8.4f)
        moveTo(12f, 11f); lineTo(12f, 16.4f)
        moveTo(12f, 7.6f); lineTo(12f, 7.7f)
    }

    val Binoculars: ImageVector = icon("binoculars") {
        circle(7f, 15.5f, 3.6f)
        circle(17f, 15.5f, 3.6f)
        moveTo(3.6f, 14.4f); lineTo(5.6f, 6.4f); curveTo(5.9f, 5.2f, 7.6f, 5.0f, 8.4f, 6f); lineTo(10.2f, 8.6f)
        moveTo(20.4f, 14.4f); lineTo(18.4f, 6.4f); curveTo(18.1f, 5.2f, 16.4f, 5.0f, 15.6f, 6f); lineTo(13.8f, 8.6f)
        moveTo(10.6f, 14.6f); curveTo(11.4f, 13.9f, 12.6f, 13.9f, 13.4f, 14.6f)
    }
}
