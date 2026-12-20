package com.hoshiraflow.app.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.CellType

/** Fondo de la grilla cartesiana: celdas Void/Blocked y líneas entre celdas jugables. */
internal fun DrawScope.drawGridCells(board: Board, grid: GridGeometry) {
    val gridColor = Color(0xFF2A2A2A)
    val blockedBgColor = Color(0xFF1E293B)
    val voidBgColor = Color(0xFF0F172A)
    val cellWidth = grid.cellWidth
    val cellHeight = grid.cellHeight

    for (row in 0 until board.height) {
        for (col in 0 until board.width) {
            val cell = Cell(row, col)
            val type = board.cellTypes[cell] ?: CellType.Empty
            val left = col * cellWidth
            val top = row * cellHeight

            when (type) {
                CellType.Void -> {
                    drawRect(
                        color = voidBgColor,
                        topLeft = Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(cellWidth, cellHeight)
                    )
                }
                CellType.Blocked -> {
                    drawRect(
                        color = blockedBgColor,
                        topLeft = Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(cellWidth, cellHeight)
                    )

                    val paddingX = cellWidth * 0.35f
                    val paddingY = cellHeight * 0.35f
                    drawLine(
                        color = gridColor,
                        start = Offset(left + paddingX, top + paddingY),
                        end = Offset(left + cellWidth - paddingX, top + cellHeight - paddingY),
                        strokeWidth = 3f
                    )
                    drawLine(
                        color = gridColor,
                        start = Offset(left + cellWidth - paddingX, top + paddingY),
                        end = Offset(left + paddingX, top + cellHeight - paddingY),
                        strokeWidth = 3f
                    )
                }
                CellType.Empty -> { }
            }
        }
    }

    for (row in 0..board.height) {
        val y = row * cellHeight
        for (col in 0 until board.width) {
            val cellAbove = Cell(row - 1, col)
            val cellBelow = Cell(row, col)
            val aboveIsPlayable = row > 0 && board.cellTypes[cellAbove] != CellType.Void
            val belowIsPlayable = row < board.height && board.cellTypes[cellBelow] != CellType.Void
            if (aboveIsPlayable || belowIsPlayable) {
                drawLine(gridColor, Offset(col * cellWidth, y), Offset((col + 1) * cellWidth, y), 2f)
            }
        }
    }

    for (col in 0..board.width) {
        val x = col * cellWidth
        for (row in 0 until board.height) {
            val cellLeft = Cell(row, col - 1)
            val cellRight = Cell(row, col)
            val leftIsPlayable = col > 0 && board.cellTypes[cellLeft] != CellType.Void
            val rightIsPlayable = col < board.width && board.cellTypes[cellRight] != CellType.Void
            if (leftIsPlayable || rightIsPlayable) {
                drawLine(gridColor, Offset(x, row * cellHeight), Offset(x, (row + 1) * cellHeight), 2f)
            }
        }
    }}
