package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.Hint
import com.hoshiraflow.domain.model.HintKind
import com.hoshiraflow.domain.model.PuzzleColor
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
    private val validate = ValidateMoveUseCase()
    private val solve = SolveBoardUseCase()

    // ---------- NEXT_STEPS ----------

    @Test
    fun `NEXT_STEPS devuelve las 3 celdas siguientes del color preferido`() {
        // BLUE [(0,0),(1,0)] solo cabe en la solucion A: BLUE = (0,0),(1,0),(1,1),(0,1),(0,2),(1,2).
        val board = level20(mapOf(PuzzleColor.BLUE to BLUE_A))
        val h = hint(board, preferred = PuzzleColor.BLUE)
        assertEquals(
            Hint(PuzzleColor.BLUE, listOf(Cell(1, 1), Cell(0, 1), Cell(0, 2)), HintKind.NEXT_STEPS),
            h
        )
    }

    @Test
    fun `NEXT_STEPS son movimientos legales que mantienen el nivel resoluble`() {
        val board = level20(mapOf(PuzzleColor.BLUE to BLUE_A))
        val h = hint(board, PuzzleColor.BLUE)!!
        assertEquals(HintKind.NEXT_STEPS, h.kind)

        var current = board
        for (cell in h.cells) {
            val result = validate(current, h.color, cell)
            assertTrue("$cell no es Extend: $result", result is ValidateMoveUseCase.Result.Extend)
            current = current.withPath(h.color, (result as ValidateMoveUseCase.Result.Extend).newPath)
        }
        val after = solve(current, current.paths.filterValues { it.isNotEmpty() }, GetHintUseCase.DEFAULT_NODE_BUDGET)
        assertTrue("tras aplicar la pista ya no hay solucion: $after", after is com.hoshiraflow.domain.model.SolveResult.Solved)
    }

    @Test
    fun `NEXT_STEPS sin preferido elige un color y sin trazos empieza por un nodo`() {
        val h = hint(level20(), preferred = null)
        assertNotNull(h)
        assertEquals(HintKind.NEXT_STEPS, h!!.kind)
        assertTrue(h.cells.size in 1..3)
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
        assertEquals(Hint(PuzzleColor.BLUE, BLUE_A, HintKind.REDO_COLOR), h)
    }

    @Test
    fun `REDO_COLOR prioriza el color preferido cuando un trazo bloquea (GREEN)`() {
        val h = hint(blockedBoard, preferred = PuzzleColor.GREEN)
        assertEquals(Hint(PuzzleColor.GREEN, GREEN_B, HintKind.REDO_COLOR), h)
    }

    @Test
    fun `REDO_COLOR sin preferido valido propone un color con trazo que desbloquee`() {
        for (preferred in listOf(null, PuzzleColor.RED)) { // RED no tiene trazo
            val h = hint(blockedBoard, preferred)
            assertNotNull(h)
            assertEquals(HintKind.REDO_COLOR, h!!.kind)
            assertTrue(h.color == PuzzleColor.BLUE || h.color == PuzzleColor.GREEN)
            assertEquals(blockedBoard.paths.getValue(h.color), h.cells)
        }
    }

    // ---------- BudgetExceeded / sin pista ----------

    @Test
    fun `sin presupuesto no hay pista (BudgetExceeded) ni con trazos bloqueantes`() {
        val tiny = GetHintUseCase(nodeBudget = 1)
        assertNull(tiny(level20(), PuzzleColor.BLUE))
        assertNull(tiny(blockedBoard, PuzzleColor.BLUE))
    }

    @Test
    fun `presupuesto 0 tampoco produce pista`() {
        assertNull(GetHintUseCase(nodeBudget = 0)(level20(), null))
    }
}
