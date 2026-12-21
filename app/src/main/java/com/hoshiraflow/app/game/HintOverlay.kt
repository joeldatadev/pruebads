package com.hoshiraflow.app.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.hoshiraflow.app.ui.theme.HoshiraTokens
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.Hint
import com.hoshiraflow.domain.model.HintKind

@Composable
fun HintOverlay(
    board: Board,
    hint: Hint?,
    isPinned: Boolean,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (hint == null || hint.cells.isEmpty()) return

    val dashColor = when (hint.kind) {
        HintKind.NEXT_STEPS -> HoshiraTokens.hint
        HintKind.REDO_COLOR -> HoshiraTokens.alert
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(hint) {
                detectTapGestures(
                    onDoubleTap = { onTogglePin() }
                )
            }
    ) {
        if (board.cols <= 0 || board.rows <= 0) return@Canvas
        val cellW = size.width / board.cols.toFloat()
        val cellH = size.height / board.rows.toFloat()
        val radius = minOf(cellW, cellH) * 0.24f

        fun centerOf(cell: Cell): Offset = Offset(
            x = (cell.col + 0.5f) * cellW,
            y = (cell.row + 0.5f) * cellH
        )

        if (hint.cells.size >= 2) {
            val path = Path().apply {
                val first = centerOf(hint.cells.first())
                moveTo(first.x, first.y)
                for (i in 1 until hint.cells.size) {
                    val pt = centerOf(hint.cells[i])
                    lineTo(pt.x, pt.y)
                }
            }
            drawPath(
                path = path,
                color = dashColor.copy(alpha = if (isPinned) 0.95f else 0.78f),
                style = Stroke(
                    width = minOf(cellW, cellH) * 0.11f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                )
            )
        }

        val lastCenter = centerOf(hint.cells.last())
        drawCircle(
            color = dashColor.copy(alpha = if (isPinned) 0.95f else 0.85f),
            radius = radius * (if (isPinned) 1.25f else 1.05f),
            center = lastCenter,
            style = Stroke(width = minOf(cellW, cellH) * 0.09f)
        )
    }
}
