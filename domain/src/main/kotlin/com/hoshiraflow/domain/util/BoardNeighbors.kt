package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.BoardTopology
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.CellType

/**
 * Vecinos y celdas jugables de un tablero, para solver y pistas.
 *
 * Debe coincidir EXACTAMENTE con lo que acepta [com.hoshiraflow.domain.usecase.ValidateMoveUseCase]:
 *  - CARTESIAN: 4 vecinos ortogonales dentro de rows x cols.
 *  - CUBE: vecinos ortogonales de la misma cara + saltos de arista de
 *    [CubeEdgeMap.neighborsOf] (incluida la esquina triple, que tiene 2, y la unión
 *    en escalera entre bloques).
 *  - SURFACE: el grafo geométrico de [com.hoshiraflow.domain.model.SurfaceModel.neighbors]
 *    (las caras vecinas tienen `z` distinto, así que NO salen de sumar deltas a row/col).
 *
 * Una celda Void o Blocked no es transitable. (ValidateMove solo rechaza Void; Blocked
 * no lo genera ningún generador hoy, y para el solver es lo conservador.)
 */
object BoardNeighbors {

    fun neighborsOf(board: Board, cell: Cell): List<Cell> = when (board.topology) {
        BoardTopology.CARTESIAN -> cartesianNeighbors(board, cell)
        BoardTopology.CUBE -> cubeNeighbors(board, cell)
        BoardTopology.SURFACE -> surfaceNeighbors(board, cell)
    }

    /**
     * Celdas que deben quedar ocupadas para completar el nivel. Misma regla que
     * CheckLevelCompleteUseCase: todo el área menos Void/Blocked.
     */
    fun playableCells(board: Board): List<Cell> {
        val all: List<Cell> = when (board.topology) {
            BoardTopology.CARTESIAN -> buildList {
                for (r in 0 until board.rows) for (c in 0 until board.cols) add(Cell(r, c))
            }
            BoardTopology.CUBE -> buildList {
                for (z in 0 until board.cubeBlocks * 3) {
                    for (u in 0 until board.rows) for (v in 0 until board.cols) add(Cell(u, v, z))
                }
            }
            BoardTopology.SURFACE -> board.surface?.faces?.map { it.toCell() }.orEmpty()
        }
        return all.filter { isPlayable(board, it) }
    }

    fun isPlayable(board: Board, cell: Cell): Boolean {
        val type = board.cellTypes[cell]
        return type != CellType.Void && type != CellType.Blocked
    }

    private val DELTAS = arrayOf(intArrayOf(-1, 0), intArrayOf(1, 0), intArrayOf(0, -1), intArrayOf(0, 1))

    private fun cartesianNeighbors(board: Board, cell: Cell): List<Cell> {
        val result = ArrayList<Cell>(4)
        for (d in DELTAS) {
            val r = cell.row + d[0]
            val c = cell.col + d[1]
            if (r !in 0 until board.rows || c !in 0 until board.cols) continue
            val candidate = Cell(r, c, cell.z)
            if (isPlayable(board, candidate)) result.add(candidate)
        }
        return result
    }

    private fun cubeNeighbors(board: Board, cell: Cell): List<Cell> {
        val result = LinkedHashSet<Cell>(8)
        result.addAll(cartesianNeighbors(board, cell))
        for (edge in CubeEdgeMap.neighborsOf(cell, board.rows, board.cubeBlocks)) {
            if (isPlayable(board, edge)) result.add(edge)
        }
        return result.toList()
    }

    private fun surfaceNeighbors(board: Board, cell: Cell): List<Cell> {
        val surface = board.surface ?: return emptyList()
        return surface.neighbors[cell].orEmpty().filter { isPlayable(board, it) }
    }
}
