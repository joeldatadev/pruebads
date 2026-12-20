package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.BoardTopology
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.CellType
import com.hoshiraflow.domain.model.CubeFace
import com.hoshiraflow.domain.model.Node
import com.hoshiraflow.domain.model.PuzzleColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairProximityRuleTest {

    private fun row(head: Cell, extra: Map<Cell, CellType> = emptyMap()) = Board(
        rows = 1,
        cols = 6,
        nodes = listOf(
            Node(Cell(0, 0), PuzzleColor.RED, pairId = 1),
            Node(Cell(0, 5), PuzzleColor.RED, pairId = 1)
        ),
        paths = mapOf(PuzzleColor.RED to listOf(Cell(0, 0), head)),
        cellTypes = extra
    )

    @Test
    fun `lejos, cerca y adyacente segun los pasos al nodo pareja`() {
        assertEquals(PairProximity.FAR, PairProximityRule.evaluate(row(Cell(0, 2)), PuzzleColor.RED).level)
        assertEquals(PairProximity.NEAR, PairProximityRule.evaluate(row(Cell(0, 3)), PuzzleColor.RED).level)
        assertEquals(PairProximity.ADJACENT, PairProximityRule.evaluate(row(Cell(0, 4)), PuzzleColor.RED).level)
    }

    @Test
    fun `el destino es el nodo que no es el de inicio`() {
        assertEquals(Cell(0, 5), PairProximityRule.evaluate(row(Cell(0, 4)), PuzzleColor.RED).target)
    }

    @Test
    fun `una celda bloqueada entre medio no acorta la distancia`() {
        // Cabeza en (1,4): en 2D abierto (0,4) estaria a 1 paso del destino (0,5)... aqui no hay (1,*) ni salida.
        val b = Board(
            rows = 2, cols = 6,
            nodes = listOf(
                Node(Cell(1, 0), PuzzleColor.RED, pairId = 1),
                Node(Cell(0, 5), PuzzleColor.RED, pairId = 1)
            ),
            paths = mapOf(PuzzleColor.RED to listOf(Cell(1, 0), Cell(1, 4))),
            cellTypes = mapOf(Cell(0, 4) to CellType.Blocked, Cell(1, 5) to CellType.Blocked)
        )
        assertEquals(PairProximity.FAR, PairProximityRule.evaluate(b, PuzzleColor.RED).level)
    }

    @Test
    fun `ya conectado o sin trazo no da proximidad`() {
        val connected = row(Cell(0, 5))
        assertEquals(PairProximity.FAR, PairProximityRule.evaluate(connected, PuzzleColor.RED).level)
        assertNull(PairProximityRule.evaluate(connected, PuzzleColor.RED).target)
        val empty = connected.copy(paths = emptyMap())
        assertEquals(PairProximity.FAR, PairProximityRule.evaluate(empty, PuzzleColor.RED).level)
    }

    @Test
    fun `en el cubo cruzar una arista cuenta como un paso`() {
        val top = CubeFace.TOP.ordinal
        val left = CubeFace.LEFT.ordinal
        val cells = (0..2).flatMap { f -> (0 until 3).flatMap { u -> (0 until 3).map { v -> Cell(u, v, f) } } }
        val b = Board(
            rows = 3, cols = 3,
            nodes = listOf(
                Node(Cell(2, 2, top), PuzzleColor.BLUE, pairId = 1),
                Node(Cell(1, 0, left), PuzzleColor.BLUE, pairId = 1)
            ),
            paths = mapOf(PuzzleColor.BLUE to listOf(Cell(2, 2, top), Cell(1, 0, top))),
            cellTypes = cells.associateWith { CellType.Empty },
            topology = BoardTopology.CUBE
        )
        assertEquals(PairProximity.ADJACENT, PairProximityRule.evaluate(b, PuzzleColor.BLUE).level)
    }

    @Test
    fun `el tracker solo dispara al subir de nivel y re-dispara tras retroceder`() {
        val t = PairProximityTracker()
        val c = PuzzleColor.RED
        assertNull(t.onLevel(c, PairProximity.FAR))
        assertEquals(PairProximity.NEAR, t.onLevel(c, PairProximity.NEAR))
        assertNull(t.onLevel(c, PairProximity.NEAR))
        assertEquals(PairProximity.ADJACENT, t.onLevel(c, PairProximity.ADJACENT))
        assertNull(t.onLevel(c, PairProximity.NEAR)) // retrocede: sin feedback
        assertEquals(PairProximity.ADJACENT, t.onLevel(c, PairProximity.ADJACENT)) // vuelve a acercarse
    }

    @Test
    fun `sync fija el nivel sin disparar`() {
        val t = PairProximityTracker()
        t.sync(PuzzleColor.RED, PairProximity.NEAR)
        assertNull(t.onLevel(PuzzleColor.RED, PairProximity.NEAR))
    }
}
