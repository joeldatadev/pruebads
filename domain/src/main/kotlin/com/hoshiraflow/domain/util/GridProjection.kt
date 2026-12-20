package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Cell

/**
 * Geometría pura de la grilla cartesiana: del tamaño disponible a celdas y viceversa.
 * [width]/[height] son el área dibujable en px; [rows]/[cols] el tamaño del tablero.
 */
object GridProjection {

    fun cellSize(width: Float, height: Float, rows: Int, cols: Int): Float =
        if (rows <= 0 || cols <= 0) 0f else kotlin.math.min(width / cols, height / rows)

    /** Celda bajo (x, y); null si el área es inválida o el punto cae fuera del tablero. */
    fun cellAt(x: Float, y: Float, width: Float, height: Float, rows: Int, cols: Int): Cell? {
        if (width <= 0f || height <= 0f || rows <= 0 || cols <= 0) return null
        val col = (x / (width / cols)).toInt()
        val row = (y / (height / rows)).toInt()
        if (row !in 0 until rows || col !in 0 until cols) return null
        return Cell(row, col)
    }

    /** Como [cellAt] pero satura a los bordes (para arrastres que salen del tablero). */
    fun cellAtClamped(x: Float, y: Float, width: Float, height: Float, rows: Int, cols: Int): Cell? {
        if (width <= 0f || height <= 0f || rows <= 0 || cols <= 0) return null
        val col = (x / (width / cols)).toInt().coerceIn(0, cols - 1)
        val row = (y / (height / rows)).toInt().coerceIn(0, rows - 1)
        return Cell(row, col)
    }

    fun centerOf(cell: Cell, width: Float, height: Float, rows: Int, cols: Int): Pair<Float, Float> {
        val cw = width / cols
        val ch = height / rows
        return (cell.col * cw + cw / 2f) to (cell.row * ch + ch / 2f)
    }
}
