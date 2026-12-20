package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.BoardTopology
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.SurfaceShapes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardPathingTest {

    private val grid = Board(rows = 5, cols = 5)
    private val cube = Board(rows = 3, cols = 3, topology = BoardTopology.CUBE)

    @Test
    fun `misma celda no cruza nada`() {
        assertEquals(emptyList<Cell>(), BoardPathing.crossedCells(grid, Cell(1, 1), Cell(1, 1)))
    }

    @Test
    fun `grilla recorre filas y luego columnas`() {
        assertEquals(
            listOf(Cell(1, 0), Cell(2, 0), Cell(2, 1)),
            BoardPathing.crossedCells(grid, Cell(0, 0), Cell(2, 1))
        )
    }

    @Test
    fun `grilla hacia atras tambien recorre celda a celda`() {
        assertEquals(
            listOf(Cell(1, 2), Cell(1, 1)),
            BoardPathing.crossedCells(grid, Cell(1, 3), Cell(1, 1))
        )
    }

    @Test
    fun `cubo en la misma cara conserva la z`() {
        assertEquals(
            listOf(Cell(1, 0, 1), Cell(1, 1, 1), Cell(1, 2, 1)),
            BoardPathing.crossedCells(cube, Cell(0, 0, 1), Cell(1, 2, 1))
        )
    }

    @Test
    fun `cubo cambiando de cara devuelve solo el destino`() {
        assertEquals(
            listOf(Cell(0, 2, 1)),
            BoardPathing.crossedCells(cube, Cell(2, 2, 0), Cell(0, 2, 1))
        )
    }

    @Test
    fun `superficie sin modelo devuelve vacio`() {
        val board = Board(topology = BoardTopology.SURFACE, surface = null)
        assertEquals(emptyList<Cell>(), BoardPathing.crossedCells(board, Cell(0, 0, 0), Cell(0, 1, 0)))
    }

    @Test
    fun `superficie adyacente devuelve solo el destino y no adyacente delega en pathBetween`() {
        val model = SurfaceShapes.STAIRS
        val board = Board(topology = BoardTopology.SURFACE, surface = model)
        val cells = model.faces.map { it.toCell() }
        assertTrue(cells.size > 4)

        for (a in cells) for (b in cells) {
            if (a == b) continue
            val crossed = BoardPathing.crossedCells(board, a, b)
            if (model.isAdjacent(a, b)) {
                assertEquals(listOf(b), crossed)
            } else {
                assertEquals(model.pathBetween(a, b, maxLen = 4), crossed)
                if (crossed.isNotEmpty()) {
                    assertEquals(b, crossed.last())
                    (listOf(a) + crossed).zipWithNext().forEach { (p, q) ->
                        assertTrue("$p -> $q no son adyacentes", model.isAdjacent(p, q))
                    }
                }
            }
        }
    }
}
