package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Cell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GridProjectionTest {

    @Test
    fun `cellAt encuentra la celda en una grilla cuadrada`() {
        assertEquals(Cell(0, 0), GridProjection.cellAt(0f, 0f, 500f, 500f, 5, 5))
        assertEquals(Cell(4, 4), GridProjection.cellAt(499f, 499f, 500f, 500f, 5, 5))
        assertEquals(Cell(1, 2), GridProjection.cellAt(250f, 120f, 500f, 500f, 5, 5))
    }

    @Test
    fun `cellAt usa filas para el alto y columnas para el ancho`() {
        // 4 filas x 6 columnas en 600x400 -> celdas de 100x100.
        assertEquals(Cell(2, 3), GridProjection.cellAt(350f, 250f, 600f, 400f, 4, 6))
    }

    @Test
    fun `cellAt devuelve null fuera del tablero o con area invalida`() {
        assertNull(GridProjection.cellAt(500f, 10f, 500f, 500f, 5, 5))
        assertNull(GridProjection.cellAt(10f, 500f, 500f, 500f, 5, 5))
        assertNull(GridProjection.cellAt(10f, 10f, 0f, 500f, 5, 5))
    }

    @Test
    fun `cellAtClamped satura a los bordes`() {
        assertEquals(Cell(4, 4), GridProjection.cellAtClamped(900f, 900f, 500f, 500f, 5, 5))
        assertEquals(Cell(0, 4), GridProjection.cellAtClamped(900f, -50f, 500f, 500f, 5, 5))
        assertNull(GridProjection.cellAtClamped(10f, 10f, 0f, 0f, 5, 5))
    }

    @Test
    fun `centerOf y cellAt son inversos`() {
        for (row in 0 until 4) for (col in 0 until 6) {
            val cell = Cell(row, col)
            val (x, y) = GridProjection.centerOf(cell, 600f, 400f, 4, 6)
            assertEquals(cell, GridProjection.cellAt(x, y, 600f, 400f, 4, 6))
        }
        assertEquals(350f to 250f, GridProjection.centerOf(Cell(2, 3), 600f, 400f, 4, 6))
    }

    @Test
    fun `cellSize es el menor lado de celda`() {
        assertEquals(100f, GridProjection.cellSize(600f, 400f, 4, 6), 0.001f)
        assertEquals(50f, GridProjection.cellSize(600f, 200f, 4, 6), 0.001f)
    }
}
