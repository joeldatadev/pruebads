package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.CellType
import com.hoshiraflow.domain.model.Node
import com.hoshiraflow.domain.model.PuzzleColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato que GameViewModel debe respetar tras pisar un Switch: el camino sigue
 * guardado bajo el color DUEÑO (el de los nodos). El color del interruptor es solo
 * visual (drawPaths lo deriva recorriendo las celdas). Si el ViewModel cambiara la
 * clave activa al color nuevo, validateMove vería un path vacío y rechazaría todo.
 */
class SwitchPathContractTest {

    private val validate = ValidateMoveUseCase()
    private val check = CheckLevelCompleteUseCase()

    private val board = Board(
        rows = 1,
        cols = 4,
        nodes = listOf(
            Node(Cell(0, 0), PuzzleColor.RED, pairId = 1),
            Node(Cell(0, 3), PuzzleColor.RED, pairId = 1)
        ),
        paths = mapOf(PuzzleColor.RED to listOf(Cell(0, 0))),
        cellTypes = mapOf(Cell(0, 1) to CellType.Switch(PuzzleColor.BLUE))
    )

    @Test
    fun `pisar el switch devuelve MutateColor y el path sigue bajo el color dueno`() {
        val r = validate(board, PuzzleColor.RED, Cell(0, 1))
        assertTrue(r is ValidateMoveUseCase.Result.MutateColor)
        val m = r as ValidateMoveUseCase.Result.MutateColor
        assertEquals(PuzzleColor.BLUE, m.newColor)

        val afterSwitch = board.withPath(PuzzleColor.RED, m.newPath)
        assertTrue(validate(afterSwitch, PuzzleColor.RED, Cell(0, 2)) is ValidateMoveUseCase.Result.Extend)
        // Con la clave del color nuevo (el bug anterior) el path "no existe".
        assertEquals(ValidateMoveUseCase.Result.Invalid, validate(afterSwitch, PuzzleColor.BLUE, Cell(0, 2)))
    }

    @Test
    fun `se puede conectar el color dueno atravesando un switch`() {
        var b = board
        for (c in listOf(Cell(0, 1), Cell(0, 2), Cell(0, 3))) {
            val r = validate(b, PuzzleColor.RED, c)
            val path = when (r) {
                is ValidateMoveUseCase.Result.Extend -> r.newPath
                is ValidateMoveUseCase.Result.MutateColor -> r.newPath
                else -> error("movimiento inesperado en $c: $r")
            }
            b = b.withPath(PuzzleColor.RED, path)
        }
        assertTrue(check.isColorConnected(b, PuzzleColor.RED))
        assertTrue(check.isLevelComplete(b))
    }

    @Test
    fun `retroceder por encima del switch recorta el path sin perder la clave`() {
        val b = board.withPath(PuzzleColor.RED, listOf(Cell(0, 0), Cell(0, 1), Cell(0, 2)))
        val r = validate(b, PuzzleColor.RED, Cell(0, 0))
        assertTrue(r is ValidateMoveUseCase.Result.Retreat)
        assertEquals(listOf(Cell(0, 0)), (r as ValidateMoveUseCase.Result.Retreat).newPath)
    }
}
