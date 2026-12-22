package com.hoshiraflow.app.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.hoshiraflow.app.ui.theme.HoshiraTokens
import com.hoshiraflow.domain.model.Hint
import com.hoshiraflow.domain.model.HintKind

/**
 * Dibuja la pista sobre el tablero. Se monta DENTRO de la caja del tablero (mismo padding,
 * aspect y tamaño) y usa [BoardGeometry.center], así que coincide con la rejilla, el cubo y las
 * superficies. No tiene gestos: el arrastre llega al tablero; el fijado vive en HintButton.
 */
@Composable
fun HintOverlay(
    hint: Hint?,
    isPinned: Boolean,
    geometry: BoardGeometry?,
    modifier: Modifier = Modifier
) {
    if (hint == null || hint.cells.isEmpty() || geometry == null) return

    val dashColor = when (hint.kind) {
        HintKind.NEXT_STEPS -> HoshiraTokens.hint
        HintKind.REDO_COLOR -> HoshiraTokens.alert
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val cell = geometry.cellSize
        if (cell <= 0f) return@Canvas
        val radius = cell * 0.24f

        if (hint.cells.size >= 2) {
            val path = Path().apply {
                val first = geometry.center(hint.cells.first())
                moveTo(first.x, first.y)
                for (i in 1 until hint.cells.size) {
                    val pt = geometry.center(hint.cells[i])
                    lineTo(pt.x, pt.y)
                }
            }
            drawPath(
                path = path,
                color = dashColor.copy(alpha = if (isPinned) 0.95f else 0.78f),
                style = Stroke(
                    width = cell * 0.11f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                )
            )
        }

        drawCircle(
            color = dashColor.copy(alpha = if (isPinned) 0.95f else 0.85f),
            radius = radius * (if (isPinned) 1.25f else 1.05f),
            center = geometry.center(hint.cells.last()),
            style = Stroke(width = cell * 0.09f)
        )
    }
}
