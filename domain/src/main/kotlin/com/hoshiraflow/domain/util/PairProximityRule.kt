package com.hoshiraflow.domain.util

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.BoardTopology
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.CellType
import com.hoshiraflow.domain.model.PuzzleColor

/** Qué tan cerca está la punta del trazo de su nodo pareja. */
enum class PairProximity { FAR, NEAR, ADJACENT }

/**
 * Regla pura de "proximidad a la pareja": distancia por celdas (según la topología) entre la punta
 * del trazo de un color y su nodo destino. 1 paso = ADJACENT, 2 pasos = NEAR, más = FAR.
 * Ignora ocupación por otros colores (es geometría, no jugabilidad); respeta Void/Blocked.
 */
object PairProximityRule {

    const val NEAR_DISTANCE = 2

    data class Evaluation(val level: PairProximity, val target: Cell?)

    private val NONE = Evaluation(PairProximity.FAR, null)

    fun evaluate(board: Board, color: PuzzleColor): Evaluation {
        val path = board.paths[color].orEmpty()
        val nodes = board.nodesOf(color)
        if (path.isEmpty() || nodes.size != 2) return NONE
        val head = path.last()
        val target = nodes.firstOrNull { it.cell != path.first() }?.cell ?: return NONE
        if (head == target) return NONE // ya conectado: lo celebra el Snap, no la proximidad

        val distance = distanceUpTo(board, head, target, NEAR_DISTANCE) ?: return Evaluation(PairProximity.FAR, target)
        val level = if (distance <= 1) PairProximity.ADJACENT else PairProximity.NEAR
        return Evaluation(level, target)
    }

    /** BFS acotado; null si [to] está a más de [limit] pasos. */
    internal fun distanceUpTo(board: Board, from: Cell, to: Cell, limit: Int): Int? {
        var frontier = listOf(from)
        val seen = hashSetOf(from)
        for (step in 1..limit) {
            val next = mutableListOf<Cell>()
            for (c in frontier) for (n in neighbors(board, c)) {
                if (!seen.add(n)) continue
                if (n == to) return step
                next.add(n)
            }
            frontier = next
        }
        return null
    }

    private fun playable(board: Board, c: Cell): Boolean {
        val t = board.cellTypes[c]
        return t != CellType.Void && t != CellType.Blocked
    }

    private fun neighbors(board: Board, c: Cell): List<Cell> = when (board.topology) {
        BoardTopology.SURFACE -> board.surface?.neighbors?.get(c).orEmpty().filter { playable(board, it) }
        BoardTopology.CUBE -> {
            val flat = flatNeighbors(c, board.rows, board.cols)
            val edges = CubeEdgeMap.neighborsOf(c, board.rows, board.cubeBlocks)
            (flat + edges).distinct().filter { playable(board, it) }
        }
        else -> flatNeighbors(c, board.rows, board.cols).filter { playable(board, it) }
    }

    private fun flatNeighbors(c: Cell, rows: Int, cols: Int): List<Cell> =
        listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).mapNotNull { (dr, dc) ->
            val r = c.row + dr
            val col = c.col + dc
            if (r in 0 until rows && col in 0 until cols) Cell(r, col, c.z) else null
        }
}

/**
 * Evita el spam de feedback: solo dispara al SUBIR de nivel (FAR→NEAR, NEAR→ADJACENT).
 * Si el jugador retrocede y vuelve a acercarse, vuelve a disparar.
 */
class PairProximityTracker {
    private val last = mutableMapOf<PuzzleColor, PairProximity>()

    /** @return el nuevo nivel si hay que dar feedback, o null. */
    fun onLevel(color: PuzzleColor, level: PairProximity): PairProximity? {
        val previous = last[color] ?: PairProximity.FAR
        last[color] = level
        return if (level != PairProximity.FAR && level.ordinal > previous.ordinal) level else null
    }

    /** Fija el nivel sin disparar nada (p. ej. al volver a tocar un nodo). */
    fun sync(color: PuzzleColor, level: PairProximity) { last[color] = level }

    fun reset(color: PuzzleColor) { last.remove(color) }
    fun resetAll() { last.clear() }
}
