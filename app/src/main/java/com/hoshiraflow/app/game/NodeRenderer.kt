package com.hoshiraflow.app.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.PuzzleColor

internal fun DrawScope.drawNodes(
    board: Board,
    geometry: BoardGeometry,
    connectedColors: Set<PuzzleColor>,
    nodeScales: Map<Cell, Animatable<Float, AnimationVector1D>>,
    colorClearAlpha: Map<PuzzleColor, Animatable<Float, AnimationVector1D>> = emptyMap()
) {
    val cellSize = geometry.cellSize
    board.nodes.forEach { node ->
        val clear = colorClearAlpha[node.color]?.value ?: 1f
        if (clear <= 0.001f) return@forEach
        val center = geometry.center(node.cell)
        val baseRadius = if (node.color in connectedColors) cellSize * 0.38f else cellSize * 0.32f
        val scale = nodeScales[node.cell]?.value ?: 1f
        drawCircle(
            color = node.color.toComposeColor().copy(alpha = clear),
            radius = baseRadius * scale * (0.4f + 0.6f * clear),
            center = center
        )
    }
}
