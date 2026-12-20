package com.hoshiraflow.app.game

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.util.CubeProjection

/** Caras del cubo (1..N bloques) como rombos con degradado por cara. */
internal fun DrawScope.drawCubeFaces(board: Board, cube: CubeGeometry) {
    val originX = cube.originX
    val originY = cube.originY
    val cellSize = cube.cellSize

    val faceGradients = mapOf(
        com.hoshiraflow.domain.model.CubeFace.TOP to Color(0xFF2E3B4E),
        com.hoshiraflow.domain.model.CubeFace.LEFT to Color(0xFF1A222F),
        com.hoshiraflow.domain.model.CubeFace.RIGHT to Color(0xFF232D3D)
    )

    for (block in 0 until board.cubeBlocks) {
        com.hoshiraflow.domain.model.CubeFace.entries.forEach { face ->
            val faceColor = faceGradients[face] ?: Color(0xFF1E293B)

            for (u in 0 until board.rows) {
                for (v in 0 until board.cols) {
                    val cell = Cell(u, v, block * 3 + face.ordinal)
                    val poly = CubeProjection.polygonOf(cell, board.rows, cellSize, originX, originY)
                    val path = Path().apply {
                        poly.forEachIndexed { i, p ->
                            if (i == 0) moveTo(p.first, p.second) else lineTo(p.first, p.second)
                        }
                        close()
                    }

                    drawPath(path, color = faceColor.copy(alpha = 0.9f))
                    drawPath(
                        path,
                        color = Color.White.copy(alpha = 0.2f),
                        style = Stroke(width = 1.8f)
                    )
                }
            }
        }
    }
}
