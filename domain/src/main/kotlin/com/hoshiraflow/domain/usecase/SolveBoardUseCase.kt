package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.model.SolveResult
import com.hoshiraflow.domain.util.BoardNeighbors
import kotlin.math.abs

/**
 * Solver por búsqueda (DFS) con presupuesto de nodos. Respeta las reglas del juego:
 * cada color conecta sus dos nodos, las líneas no se cruzan, ningún trazo pasa por el
 * nodo de otro color y el tablero queda 100% relleno (misma regla que
 * CheckLevelCompleteUseCase).
 *
 * [fixed] son trazos ya dibujados que se respetan tal cual (se continúan desde su punta).
 *
 * Poda:
 *  - Se extiende primero el color con menos movimientos legales (falla rápido).
 *  - Una celda libre (no nodo) necesita >= 2 salidas: si tiene menos, no puede ser
 *    parte de ningún trazo, y como el relleno es obligatorio, esa rama no tiene solución.
 *
 * [nodeBudget] cuenta celdas colocadas; al agotarse devuelve [SolveResult.BudgetExceeded]
 * (que NO significa "sin solución").
 */
open class SolveBoardUseCase {

    open operator fun invoke(
        board: Board,
        fixed: Map<PuzzleColor, List<Cell>>,
        nodeBudget: Int
    ): SolveResult {
        if (nodeBudget <= 0) return SolveResult.BudgetExceeded

        val colors = board.nodes.map { it.color }.distinct()
        if (colors.isEmpty()) return SolveResult.Solved(emptyMap())

        // Cada color necesita exactamente dos extremos.
        val endpoints = HashMap<PuzzleColor, List<Cell>>()
        for (color in colors) {
            val cells = board.nodesOf(color).map { it.cell }.distinct()
            if (cells.size != 2) return SolveResult.NoSolution
            endpoints[color] = cells.sortedWith(compareBy<Cell>({ it.row }, { it.col }, { it.z }))
        }
        val endpointCells = HashSet<Cell>()
        endpoints.values.forEach { endpointCells.addAll(it) }

        val playable = BoardNeighbors.playableCells(board)
        val playableSet = playable.toHashSet()
        if (!endpointCells.all { it in playableSet }) return SolveResult.NoSolution

        val adjacency = HashMap<Cell, List<Cell>>(playable.size * 2)
        for (cell in playable) adjacency[cell] = BoardNeighbors.neighborsOf(board, cell)

        val paths = LinkedHashMap<PuzzleColor, ArrayList<Cell>>()
        val owner = HashMap<Cell, PuzzleColor>()

        // 1) Trazos fijos: deben ser consistentes con el tablero.
        for (color in colors) {
            val given = fixed[color].orEmpty()
            val path = ArrayList<Cell>(given.size)
            paths[color] = path
            if (given.isEmpty()) continue

            val ends = endpoints.getValue(color)
            if (given.first() !in ends) return SolveResult.NoSolution
            val partner = ends.first { it != given.first() }

            for ((index, cell) in given.withIndex()) {
                if (cell !in playableSet) return SolveResult.NoSolution
                if (cell in endpointCells && cell !in ends) return SolveResult.NoSolution
                if (cell == partner && index != given.lastIndex) return SolveResult.NoSolution
                if (index > 0 && cell !in adjacency.getValue(given[index - 1])) return SolveResult.NoSolution
                if (owner.put(cell, color) != null) return SolveResult.NoSolution
                path.add(cell)
            }
        }

        // 2) Colores sin trazo: arrancan en su primer extremo (el camino es no dirigido).
        for (color in colors) {
            val path = paths.getValue(color)
            if (path.isEmpty()) {
                val start = endpoints.getValue(color)[0]
                if (owner.put(start, color) != null) return SolveResult.NoSolution
                path.add(start)
            }
        }

        var expanded = 0
        var hitBudget = false

        fun partnerOf(color: PuzzleColor): Cell {
            val first = paths.getValue(color).first()
            return endpoints.getValue(color).first { it != first }
        }

        fun isComplete(color: PuzzleColor): Boolean {
            val path = paths.getValue(color)
            return path.size >= 2 && path.last() == partnerOf(color)
        }

        fun movesFor(color: PuzzleColor): ArrayList<Cell> {
            val partner = partnerOf(color)
            val moves = ArrayList<Cell>(4)
            for (next in adjacency.getValue(paths.getValue(color).last())) {
                if (next == partner || (next !in owner && next !in endpointCells)) moves.add(next)
            }
            return moves
        }

        fun hasDeadCell(): Boolean {
            for (cell in playable) {
                if (cell in owner || cell in endpointCells) continue
                var exits = 0
                for (n in adjacency.getValue(cell)) {
                    val c = owner[n]
                    if (c == null) {
                        exits++
                    } else if (!isComplete(c) && paths.getValue(c).last() == n) {
                        exits++ // la punta activa de un trazo puede entrar aquí
                    }
                    if (exits >= 2) break
                }
                if (exits < 2) return true
            }
            return false
        }

        fun dfs(): Boolean {
            if (expanded >= nodeBudget) {
                hitBudget = true
                return false
            }

            var bestColor: PuzzleColor? = null
            var bestMoves: ArrayList<Cell>? = null
            for (color in colors) {
                if (isComplete(color)) continue
                val moves = movesFor(color)
                if (moves.isEmpty()) return false
                if (bestMoves == null || moves.size < bestMoves.size) {
                    bestColor = color
                    bestMoves = moves
                }
            }
            // Todos conectados: solo vale si además quedó 100% relleno.
            if (bestColor == null || bestMoves == null) return owner.size == playable.size

            val path = paths.getValue(bestColor)
            val partner = partnerOf(bestColor)
            bestMoves.sortBy { abs(it.row - partner.row) + abs(it.col - partner.col) }

            for (next in bestMoves) {
                if (expanded >= nodeBudget) {
                    hitBudget = true
                    return false
                }
                expanded++
                path.add(next)
                owner[next] = bestColor
                if (!hasDeadCell() && dfs()) return true
                path.removeAt(path.lastIndex)
                owner.remove(next)
                if (hitBudget) return false
            }
            return false
        }

        return if (dfs()) {
            SolveResult.Solved(paths.mapValues { it.value.toList() })
        } else if (hitBudget) {
            SolveResult.BudgetExceeded
        } else {
            SolveResult.NoSolution
        }
    }
}
