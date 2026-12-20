package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.BoardTopology
import com.hoshiraflow.domain.model.Cell

/**
 * Lógica pura (sin Compose) de "qué celdas cruzó el dedo entre dos celdas".
 *
 * Vive en :domain para poder probarse en JVM y para que añadir una topología nueva
 * (otra estructura 3D) sea un caso más aquí y no un cambio dentro de GameScreen.
 */
object BoardPathing {

    /**
     * Celdas a recorrer para ir de [from] a [to] (sin incluir [from], incluyendo [to]).
     * Vacío si son la misma celda.
     *
     * - SURFACE: [to] si es adyacente; si no, el camino corto entre caras (máx. 4).
     * - CUBE: si cambia de cara (z) devuelve solo [to] (el salto de arista lo valida
     *   ValidateMoveUseCase); en la misma cara recorre filas y luego columnas.
     * - CARTESIAN: recorre filas y luego columnas.
     */
    fun crossedCells(board: Board, from: Cell, to: Cell): List<Cell> {
        if (from == to) return emptyList()

        return when (board.topology) {
            BoardTopology.SURFACE -> {
                val surface = board.surface ?: return emptyList()
                if (surface.isAdjacent(from, to)) listOf(to)
                else surface.pathBetween(from, to, maxLen = 4)
            }
            BoardTopology.CUBE ->
                if (from.z != to.z) listOf(to) else stepsOnPlane(from, to, to.z)
            else -> stepsOnPlane(from, to, 0)
        }
    }

    private fun stepsOnPlane(from: Cell, to: Cell, z: Int): List<Cell> {
        val steps = mutableListOf<Cell>()
        var row = from.row
        var col = from.col
        while (row != to.row || col != to.col) {
            when {
                row != to.row -> row += if (to.row > row) 1 else -1
                else -> col += if (to.col > col) 1 else -1
            }
            steps.add(Cell(row, col, z))
        }
        return steps
    }
}
