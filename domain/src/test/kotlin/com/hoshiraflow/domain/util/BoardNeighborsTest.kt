package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.BoardTopology
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.CellType
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.model.SurfaceShapes
import com.hoshiraflow.domain.usecase.ValidateMoveUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BoardNeighbors (solver/pistas) debe coincidir con lo que ValidateMoveUseCase acepta
 * como movimiento: ni vecinos inválidos ni vecinos legales perdidos.
 */
class BoardNeighborsTest {

    private val validate = ValidateMoveUseCase()

    private fun cubeBoard(n: Int, blocks: Int) =
        Board(rows = n, cols = n, topology = BoardTopology.CUBE, cubeBlocks = blocks)

    private fun surfaceBoard(model: com.hoshiraflow.domain.model.SurfaceModel) =
        Board(rows = model.sizeY, cols = model.sizeX, topology = BoardTopology.SURFACE, surface = model)

    /** Para cada celda: vecinos del solver == destinos que ValidateMove aceptaría como Extend. */
    private fun assertMatchesValidateMove(label: String, board: Board) {
        val cells = BoardNeighbors.playableCells(board)
        assertTrue("$label: sin celdas jugables", cells.isNotEmpty())
        for (a in cells) {
            val started = board.withPath(PuzzleColor.RED, listOf(a))
            val legal = cells.filter { b ->
                b != a && validate(started, PuzzleColor.RED, b) is ValidateMoveUseCase.Result.Extend
            }.toSet()
            val neighbors = BoardNeighbors.neighborsOf(board, a)
            assertEquals("$label: vecinos de $a", legal, neighbors.toSet())
            assertEquals("$label: duplicados en vecinos de $a", neighbors.size, neighbors.toSet().size)
        }
    }

    private fun assertSymmetric(label: String, board: Board) {
        for (a in BoardNeighbors.playableCells(board)) {
            for (b in BoardNeighbors.neighborsOf(board, a)) {
                assertTrue("$label: $a -> $b no es simétrico", a in BoardNeighbors.neighborsOf(board, b))
            }
        }
    }

    // ---------- CARTESIAN ----------

    @Test
    fun `cartesiano respeta bordes`() {
        val board = Board(rows = 3, cols = 3)
        assertEquals(setOf(Cell(1, 0), Cell(0, 1)), BoardNeighbors.neighborsOf(board, Cell(0, 0)).toSet())
        assertEquals(4, BoardNeighbors.neighborsOf(board, Cell(1, 1)).size)
        assertEquals(9, BoardNeighbors.playableCells(board).size)
        assertMatchesValidateMove("grid 3x3", board)
    }

    @Test
    fun `cartesiano excluye Void y Blocked`() {
        val board = Board(
            rows = 3, cols = 3,
            cellTypes = mapOf(Cell(0, 1) to CellType.Void, Cell(1, 0) to CellType.Blocked)
        )
        assertEquals(emptyList<Cell>(), BoardNeighbors.neighborsOf(board, Cell(0, 0)))
        assertEquals(setOf(Cell(2, 1), Cell(1, 2)), BoardNeighbors.neighborsOf(board, Cell(1, 1)).toSet())
        assertEquals(7, BoardNeighbors.playableCells(board).size)
    }

    // ---------- CUBE ----------

    @Test
    fun `cubo coincide con ValidateMove en varios tamanos y bloques`() {
        for (blocks in 1..2) for (n in 3..4) {
            assertMatchesValidateMove("cubo n=$n blocks=$blocks", cubeBoard(n, blocks))
        }
    }

    @Test
    fun `cubo es simetrico y cuenta todas las celdas`() {
        for (blocks in 1..3) for (n in 3..5) {
            val board = cubeBoard(n, blocks)
            assertEquals("n=$n blocks=$blocks", 3 * n * n * blocks, BoardNeighbors.playableCells(board).size)
            assertSymmetric("cubo n=$n blocks=$blocks", board)
        }
    }

    @Test
    fun `cubo cruza la arista TOP-LEFT en cualquier fila y no solo en una`() {
        val board = cubeBoard(4, 1)
        // TOP = z 0, LEFT = z 1: TOP(u, 0) <-> LEFT(u, 0) para todo u.
        for (u in 0 until 4) {
            assertTrue("TOP($u,0) -> LEFT($u,0)", Cell(u, 0, 1) in BoardNeighbors.neighborsOf(board, Cell(u, 0, 0)))
            assertTrue("LEFT($u,0) -> TOP($u,0)", Cell(u, 0, 0) in BoardNeighbors.neighborsOf(board, Cell(u, 0, 1)))
        }
    }

    @Test
    fun `la esquina triple del cubo tiene dos vecinos de otras caras`() {
        val board = cubeBoard(4, 1)
        val neighbors = BoardNeighbors.neighborsOf(board, Cell(0, 0, 0)).toSet()
        assertTrue(Cell(0, 0, 1) in neighbors) // LEFT
        assertTrue(Cell(0, 0, 2) in neighbors) // RIGHT
        assertEquals(4, neighbors.size)        // + 2 vecinos de su propia cara
    }

    @Test
    fun `cubo une bloques en escalera solo si hay bloque siguiente`() {
        val two = cubeBoard(3, 2)
        // RIGHT del bloque 0 (z=2), col = n-1  ->  TOP del bloque 1 (z=3) en (n-1, row).
        assertTrue(Cell(2, 1, 3) in BoardNeighbors.neighborsOf(two, Cell(1, 2, 2)))
        assertTrue(Cell(1, 2, 2) in BoardNeighbors.neighborsOf(two, Cell(2, 1, 3)))

        val one = cubeBoard(3, 1)
        assertEquals(3, BoardNeighbors.neighborsOf(one, Cell(1, 2, 2)).size)
    }

    // ---------- SURFACE ----------

    @Test
    fun `superficie coincide con ValidateMove y con SurfaceModel en todas las formas`() {
        SurfaceShapes.all.forEachIndexed { index, model ->
            val board = surfaceBoard(model)
            assertMatchesValidateMove("superficie #$index", board)
            for (face in model.faces) {
                val cell = face.toCell()
                assertEquals(
                    "superficie #$index, vecinos de $cell",
                    model.neighbors[cell].orEmpty().toSet(),
                    BoardNeighbors.neighborsOf(board, cell).toSet()
                )
            }
            assertSymmetric("superficie #$index", board)
            assertEquals(model.faces.size, BoardNeighbors.playableCells(board).size)
        }
    }

    @Test
    fun `superficie tiene vecinos entre caras distintas`() {
        // Regresión: antes se sumaban deltas a row/col con la misma z, así que las
        // caras vecinas (z distinta) nunca aparecían.
        val board = surfaceBoard(SurfaceShapes.STAIRS)
        val crossFace = BoardNeighbors.playableCells(board).count { cell ->
            BoardNeighbors.neighborsOf(board, cell).any { it.z != cell.z }
        }
        assertTrue("ninguna cara de STAIRS tiene vecinas de otra cara", crossFace > 0)
    }

    @Test
    fun `superficie sin modelo no tiene vecinos ni celdas`() {
        val board = Board(topology = BoardTopology.SURFACE, surface = null)
        assertEquals(emptyList<Cell>(), BoardNeighbors.neighborsOf(board, Cell(0, 0)))
        assertEquals(emptyList<Cell>(), BoardNeighbors.playableCells(board))
    }
}
