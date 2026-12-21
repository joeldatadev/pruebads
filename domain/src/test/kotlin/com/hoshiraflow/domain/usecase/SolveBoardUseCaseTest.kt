package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.Node
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.model.SolveResult
import com.hoshiraflow.domain.model.SurfaceShapes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SolveBoardUseCaseTest {

    private val solve = SolveBoardUseCase()
    private val checkComplete = CheckLevelCompleteUseCase()

    companion object {
        /** Nivel 20 de campaña (5x5, 4 colores, exactamente 2 soluciones: difieren en BLUE y GREEN). */
        fun level20(paths: Map<PuzzleColor, List<Cell>> = emptyMap()): Board {
            fun n(r: Int, c: Int, color: PuzzleColor, pair: Int) = Node(Cell(r, c), color, pair)
            return Board(
                rows = 5, cols = 5,
                nodes = listOf(
                    n(3, 3, PuzzleColor.RED, 1), n(3, 1, PuzzleColor.RED, 1),
                    n(1, 2, PuzzleColor.BLUE, 2), n(0, 0, PuzzleColor.BLUE, 2),
                    n(4, 1, PuzzleColor.GREEN, 3), n(2, 2, PuzzleColor.GREEN, 3),
                    n(2, 3, PuzzleColor.YELLOW, 4), n(1, 3, PuzzleColor.YELLOW, 4)
                ),
                paths = paths
            )
        }

        /** BLUE de la solución A (sale por (1,0)) y GREEN de la solución B (sale por (2,1)->(1,1)). */
        val BLUE_A = listOf(Cell(0, 0), Cell(1, 0))
        val GREEN_B = listOf(Cell(2, 2), Cell(2, 1), Cell(1, 1))
    }

    private fun solved(result: SolveResult): Map<PuzzleColor, List<Cell>> =
        (result as? SolveResult.Solved)?.paths ?: run { fail("esperaba Solved y fue $result"); emptyMap() }

    @Test
    fun `resuelve un nivel y la solucion completa el tablero al 100 por ciento`() {
        val board = level20()
        val paths = solved(solve(board, emptyMap(), nodeBudget = 25_000))
        assertTrue(checkComplete.isLevelComplete(board.copy(paths = paths)))
    }

    @Test
    fun `respeta el trazo fijo y lo continua`() {
        val result = solve(level20(), mapOf(PuzzleColor.BLUE to BLUE_A), nodeBudget = 25_000)
        val paths = solved(result)
        assertEquals(
            listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(0, 1), Cell(0, 2), Cell(1, 2)),
            paths.getValue(PuzzleColor.BLUE)
        )
    }

    @Test
    fun `exige relleno total, no basta con conectar`() {
        // 3x3 con un solo color (0,0)-(0,1): se pueden conectar, pero por paridad
        // ningun camino cubre las 9 celdas.
        val board = Board(
            rows = 3, cols = 3,
            nodes = listOf(Node(Cell(0, 0), PuzzleColor.RED, 1), Node(Cell(0, 1), PuzzleColor.RED, 1))
        )
        assertEquals(SolveResult.NoSolution, solve(board, emptyMap(), nodeBudget = 25_000))

        val small = Board(
            rows = 2, cols = 2,
            nodes = listOf(Node(Cell(0, 0), PuzzleColor.RED, 1), Node(Cell(0, 1), PuzzleColor.RED, 1))
        )
        val paths = solved(solve(small, emptyMap(), nodeBudget = 25_000))
        assertEquals(listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(0, 1)), paths.getValue(PuzzleColor.RED))
    }

    @Test
    fun `NoSolution cuando dos trazos fijos son incompatibles entre si`() {
        val fixed = mapOf(PuzzleColor.BLUE to BLUE_A, PuzzleColor.GREEN to GREEN_B)
        assertEquals(SolveResult.NoSolution, solve(level20(), fixed, nodeBudget = 25_000))
    }

    @Test
    fun `NoSolution si el trazo fijo no sale de un nodo, se solapa o pisa un nodo ajeno`() {
        // No arranca en un nodo de su color.
        assertEquals(
            SolveResult.NoSolution,
            solve(level20(), mapOf(PuzzleColor.BLUE to listOf(Cell(1, 0), Cell(1, 1))), 25_000)
        )
        // Dos colores sobre la misma celda (0,1).
        assertEquals(
            SolveResult.NoSolution,
            solve(
                level20(),
                mapOf(
                    PuzzleColor.BLUE to listOf(Cell(0, 0), Cell(0, 1)),
                    PuzzleColor.GREEN to listOf(Cell(2, 2), Cell(2, 1), Cell(1, 1), Cell(0, 1))
                ),
                25_000
            )
        )
        // El trazo de GREEN pisa el nodo (2,3), que es de YELLOW.
        assertEquals(
            SolveResult.NoSolution,
            solve(level20(), mapOf(PuzzleColor.GREEN to listOf(Cell(2, 2), Cell(2, 3))), 25_000)
        )
    }

    @Test
    fun `BudgetExceeded con presupuesto agotado`() {
        assertEquals(SolveResult.BudgetExceeded, solve(level20(), emptyMap(), nodeBudget = 0))
        assertEquals(SolveResult.BudgetExceeded, solve(level20(), emptyMap(), nodeBudget = 1))
        assertEquals(SolveResult.BudgetExceeded, solve(level20(), emptyMap(), nodeBudget = 5))
    }

    @Test
    fun `BudgetExceeded no se confunde con NoSolution`() {
        val fixed = mapOf(PuzzleColor.BLUE to BLUE_A, PuzzleColor.GREEN to GREEN_B)
        // Con presupuesto de sobra es NoSolution...
        assertEquals(SolveResult.NoSolution, solve(level20(), fixed, nodeBudget = 25_000))
        // ...y con presupuesto 1 el solver aun no puede afirmarlo.
        assertEquals(SolveResult.BudgetExceeded, solve(level20(), fixed, nodeBudget = 1))
    }

    @Test
    fun `resuelve un cubo generado usando los saltos de arista`() {
        val board = GenerateCubeLevelUseCase().invoke(seed = 777L, index = 1, n = 3, blocks = 1)
        val paths = solved(solve(board, emptyMap(), nodeBudget = 25_000))
        assertTrue(checkComplete.isLevelComplete(board.copy(paths = paths)))
    }

    @Test
    fun `resuelve una superficie generada usando sus adyacencias`() {
        val model = SurfaceShapes.STAIRS
        val board = (1L..20L).firstNotNullOfOrNull { seed ->
            GenerateSurfaceLevelUseCase().invoke(model, seed, numColors = 5)
        } ?: run { fail("el generador no produjo ninguna superficie STAIRS"); return }
        val paths = solved(solve(board, emptyMap(), nodeBudget = 25_000))
        assertTrue(checkComplete.isLevelComplete(board.copy(paths = paths)))
    }
}
