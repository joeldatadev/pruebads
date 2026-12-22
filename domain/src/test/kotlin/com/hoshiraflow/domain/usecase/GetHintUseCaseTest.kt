package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.Hint
import com.hoshiraflow.domain.model.HintKind
import com.hoshiraflow.domain.model.HintResult
import com.hoshiraflow.domain.model.Node
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.model.SolveResult
import com.hoshiraflow.domain.usecase.SolveBoardUseCaseTest.Companion.BLUE_A
import com.hoshiraflow.domain.usecase.SolveBoardUseCaseTest.Companion.GREEN_B
import com.hoshiraflow.domain.usecase.SolveBoardUseCaseTest.Companion.level20
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GetHintUseCaseTest {

    private val hint = GetHintUseCase()
    private val solve = SolveBoardUseCase()

    // ---------- NEXT_STEPS ----------

    @Test
    fun `NEXT_STEPS devuelve la ruta completa del color preferido`() {
        // BLUE [(0,0),(1,0)] solo cabe en la solucion A.
        val board = level20(mapOf(PuzzleColor.BLUE to BLUE_A))
        val h = hint(board, preferred = PuzzleColor.BLUE)
        assertEquals(
            Hint(
                PuzzleColor.BLUE,
                listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(0, 1), Cell(0, 2), Cell(1, 2)),
                HintKind.NEXT_STEPS
            ),
            h
        )
    }

    @Test
    fun `NEXT_STEPS aplica una ruta completa que mantiene el nivel resoluble`() {
        val board = level20(mapOf(PuzzleColor.BLUE to BLUE_A))
        val h = hint(board, PuzzleColor.BLUE)!!
        assertEquals(HintKind.NEXT_STEPS, h.kind)
        assertEquals(BLUE_A, h.cells.take(BLUE_A.size))

        val applied = board.withPath(h.color, h.cells)
        val after = solve(applied, applied.paths.filterValues { it.isNotEmpty() }, GetHintUseCase.DEFAULT_NODE_BUDGET)
        assertTrue("tras aplicar la pista ya no hay solucion: $after", after is SolveResult.Solved)
    }

    @Test
    fun `NEXT_STEPS sin preferido elige un color y sin trazos empieza por un nodo`() {
        val h = hint(level20(), preferred = null)
        assertNotNull(h)
        assertEquals(HintKind.NEXT_STEPS, h!!.kind)
        assertTrue(h.cells.size > 3)
        // Sin trazo previo la pista arranca en uno de los nodos de ese color.
        assertTrue(h.cells.first() in level20().nodesOf(h.color).map { it.cell })
    }

    // ---------- REDO_COLOR ----------

    // BLUE_A (solo cabe en la solucion A) y GREEN_B (solo en la B): cada uno por separado es
    // resoluble, juntos no. Quitar cualquiera de los dos desbloquea el tablero.
    private val blockedBoard
        get() = level20(mapOf(PuzzleColor.BLUE to BLUE_A, PuzzleColor.GREEN to GREEN_B))

    @Test
    fun `REDO_COLOR prioriza el color preferido cuando un trazo bloquea (BLUE)`() {
        val h = hint(blockedBoard, preferred = PuzzleColor.BLUE)
        val expected = solve(blockedBoard, mapOf(PuzzleColor.GREEN to GREEN_B), GetHintUseCase.DEFAULT_NODE_BUDGET)
        assertTrue(expected is SolveResult.Solved)
        assertEquals(
            Hint(PuzzleColor.BLUE, (expected as SolveResult.Solved).paths.getValue(PuzzleColor.BLUE), HintKind.REDO_COLOR),
            h
        )
    }

    @Test
    fun `REDO_COLOR prioriza el color preferido cuando un trazo bloquea (GREEN)`() {
        val h = hint(blockedBoard, preferred = PuzzleColor.GREEN)
        val expected = solve(blockedBoard, mapOf(PuzzleColor.BLUE to BLUE_A), GetHintUseCase.DEFAULT_NODE_BUDGET)
        assertTrue(expected is SolveResult.Solved)
        assertEquals(
            Hint(PuzzleColor.GREEN, (expected as SolveResult.Solved).paths.getValue(PuzzleColor.GREEN), HintKind.REDO_COLOR),
            h
        )
    }

    @Test
    fun `REDO_COLOR sin preferido valido propone un color con trazo que desbloquee`() {
        for (preferred in listOf(null, PuzzleColor.RED)) { // RED no tiene trazo
            val h = hint(blockedBoard, preferred)
            assertNotNull(h)
            assertEquals(HintKind.REDO_COLOR, h!!.kind)
            assertTrue(h.color == PuzzleColor.BLUE || h.color == PuzzleColor.GREEN)
            val fixed = blockedBoard.paths.filterKeys { it != h.color }
            val expected = solve(blockedBoard, fixed, GetHintUseCase.DEFAULT_NODE_BUDGET)
            assertTrue(expected is SolveResult.Solved)
            assertEquals((expected as SolveResult.Solved).paths.getValue(h.color), h.cells)
        }
    }

    // ---------- BudgetExceeded / sin pista ----------

    @Test
    fun `un color protegido no se propone para rehacer`() {
        val result = hint.resolve(
            blockedBoard,
            preferred = PuzzleColor.BLUE,
            protectedColors = setOf(PuzzleColor.BLUE)
        )
        assertTrue(result is HintResult.Found)
        val found = (result as HintResult.Found).hint
        assertEquals(PuzzleColor.GREEN, found.color)
        assertEquals(HintKind.REDO_COLOR, found.kind)
        val expected = solve(
            blockedBoard,
            mapOf(PuzzleColor.BLUE to BLUE_A),
            GetHintUseCase.DEFAULT_NODE_BUDGET
        )
        assertTrue(expected is SolveResult.Solved)
        assertEquals((expected as SolveResult.Solved).paths.getValue(PuzzleColor.GREEN), found.cells)
    }

    @Test
    fun `un color protegido no se elige como siguiente pista`() {
        val board = level20(mapOf(PuzzleColor.BLUE to BLUE_A))
        val result = hint.resolve(
            board,
            preferred = PuzzleColor.BLUE,
            protectedColors = setOf(PuzzleColor.BLUE)
        )
        assertTrue(result is HintResult.Found)
        assertTrue((result as HintResult.Found).hint.color != PuzzleColor.BLUE)
    }

    @Test
    fun `sin presupuesto no hay pista (BudgetExceeded) ni con trazos bloqueantes`() {
        val tiny = GetHintUseCase(nodeBudget = 1)
        assertNull(tiny(level20(), PuzzleColor.BLUE))
        assertNull(tiny(blockedBoard, PuzzleColor.BLUE))
        // El motivo es presupuesto agotado, no "sin solucion".
        assertEquals(HintResult.BudgetExceeded, tiny.resolve(level20(), PuzzleColor.BLUE))
    }

    @Test
    fun `presupuesto 0 tampoco produce pista`() {
        assertNull(GetHintUseCase(nodeBudget = 0)(level20(), null))
        assertEquals(HintResult.BudgetExceeded, GetHintUseCase(nodeBudget = 0).resolve(level20(), null))
    }

    // ---------- resolve: distincion BudgetExceeded vs NoSolution ----------

    private val solvedPaths = mapOf(
        PuzzleColor.RED to listOf(Cell(3, 1), Cell(3, 2), Cell(4, 2), Cell(4, 3), Cell(4, 4), Cell(3, 4), Cell(3, 3)),
        PuzzleColor.BLUE to listOf(Cell(0, 0), Cell(1, 0), Cell(1, 1), Cell(0, 1), Cell(0, 2), Cell(1, 2)),
        PuzzleColor.GREEN to listOf(Cell(2, 2), Cell(2, 1), Cell(2, 0), Cell(3, 0), Cell(4, 0), Cell(4, 1)),
        PuzzleColor.YELLOW to listOf(Cell(1, 3), Cell(0, 3), Cell(0, 4), Cell(1, 4), Cell(2, 4), Cell(2, 3))
    )

    @Test
    fun `resolve devuelve Found con NEXT_STEPS y con REDO_COLOR`() {
        val next = hint.resolve(level20(mapOf(PuzzleColor.BLUE to BLUE_A)), PuzzleColor.BLUE)
        assertTrue(next is HintResult.Found && next.hint.kind == HintKind.NEXT_STEPS)

        val redo = hint.resolve(blockedBoard, PuzzleColor.GREEN)
        assertTrue(redo is HintResult.Found && redo.hint.kind == HintKind.REDO_COLOR)
    }

    @Test
    fun `tablero ya resuelto no tiene nada que sugerir`() {
        val board = level20(solvedPaths)
        assertEquals(HintResult.NothingToHint, hint.resolve(board, null))
        assertNull(hint(board, null))
    }

    @Test
    fun `NoSolution probado cuando ni rehaciendo un color se desbloquea`() {
        // 3x3 con un solo color (0,0)-(0,1): por paridad no hay forma de rellenarlo.
        val impossible = Board(
            rows = 3, cols = 3,
            nodes = listOf(Node(Cell(0, 0), PuzzleColor.RED, 1), Node(Cell(0, 1), PuzzleColor.RED, 1))
        )
        assertEquals(HintResult.NoSolution, hint.resolve(impossible, null))
        // Con un trazo en curso se prueba rehacerlo y tampoco ayuda.
        val withPath = impossible.withPath(PuzzleColor.RED, listOf(Cell(0, 0)))
        assertEquals(HintResult.NoSolution, hint.resolve(withPath, PuzzleColor.RED))
    }

    /** Solver de mentira: devuelve resultados en orden y cuenta las llamadas. */
    private class ScriptedSolver(private val script: List<SolveResult>) : SolveBoardUseCase() {
        var calls = 0
            private set

        override fun invoke(board: Board, fixed: Map<PuzzleColor, List<Cell>>, nodeBudget: Int): SolveResult =
            script[calls++]
    }

    private fun solvedResult(): SolveResult = SolveResult.Solved(solvedPaths)

    @Test
    fun `si el solver agota presupuesto NO se sugiere REDO_COLOR aunque quitar un color si resolveria`() {
        // 1.a llamada (tablero tal cual): presupuesto agotado. Las siguientes (que no deberian
        // ocurrir) "resolverian": con la logica anterior habrian producido un REDO_COLOR engañoso.
        val solver = ScriptedSolver(listOf(SolveResult.BudgetExceeded, solvedResult(), solvedResult()))
        val result = GetHintUseCase(solver).resolve(blockedBoard, PuzzleColor.BLUE)
        assertEquals(HintResult.BudgetExceeded, result)
        assertEquals("no debe probar candidatos a REDO", 1, solver.calls)
    }

    @Test
    fun `NoSolution probado y un candidato resuelve da REDO_COLOR aunque otro quedara inconcluso`() {
        // directo: NoSolution; rehacer BLUE (preferido): presupuesto; rehacer GREEN: resuelve.
        val solver = ScriptedSolver(listOf(SolveResult.NoSolution, SolveResult.BudgetExceeded, solvedResult()))
        val result = GetHintUseCase(solver).resolve(blockedBoard, PuzzleColor.BLUE)
        assertEquals(HintResult.Found(Hint(PuzzleColor.GREEN, solvedPaths.getValue(PuzzleColor.GREEN), HintKind.REDO_COLOR)), result)
        assertEquals(3, solver.calls)
    }

    @Test
    fun `NoSolution directo con un candidato inconcluso no se afirma como NoSolution`() {
        val solver = ScriptedSolver(
            listOf(SolveResult.NoSolution, SolveResult.NoSolution, SolveResult.BudgetExceeded)
        )
        assertEquals(HintResult.BudgetExceeded, GetHintUseCase(solver).resolve(blockedBoard, PuzzleColor.BLUE))
    }

    @Test
    fun `NoSolution solo cuando todos los candidatos estan probados sin solucion`() {
        val solver = ScriptedSolver(listOf(SolveResult.NoSolution, SolveResult.NoSolution, SolveResult.NoSolution))
        assertEquals(HintResult.NoSolution, GetHintUseCase(solver).resolve(blockedBoard, PuzzleColor.BLUE))
        assertEquals(3, solver.calls)
    }
}
