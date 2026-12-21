package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.BoardTopology
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.CellType

object BoardNeighbors {

    fun neighborsOf(board: Board, cell: Cell): List<Cell> {
        return when (board.topology) {
            BoardTopology.CARTESIAN -> cartesianNeighbors(board, cell)
            BoardTopology.CUBE -> cartesianNeighbors(board, cell)
            BoardTopology.SURFACE -> surfaceNeighbors(board, cell)
        }
    }

    private fun cartesianNeighbors(board: Board, cell: Cell): List<Cell> {
        val deltas = arrayOf(
            intArrayOf(-1, 0),
            intArrayOf(1, 0),
            intArrayOf(0, -1),
            intArrayOf(0, 1)
        )
        val result = ArrayList<Cell>(4)
        for (d in deltas) {
            val r = cell.row + d[0]
            val c = cell.col + d[1]
            if (r !in 0 until board.rows || c !in 0 until board.cols) continue
            val candidate = Cell(r, c, cell.z)
            val type = board.cellTypes[candidate]
            if (type == CellType.Void || type == CellType.Blocked) continue
            result.add(candidate)
        }
        return result
    }

    private fun surfaceNeighbors(board: Board, cell: Cell): List<Cell> {
        val surface = board.surface ?: return cartesianNeighbors(board, cell)
        return cartesianNeighbors(board, cell).filter { candidate ->
            surface.isAdjacent(cell, candidate) || candidate == cell
        }.filter { it != cell }
    }
}
