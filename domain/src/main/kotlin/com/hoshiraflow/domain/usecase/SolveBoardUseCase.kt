package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.model.SolveResult
import com.hoshiraflow.domain.util.BoardNeighbors

class SolveBoardUseCase {

    operator fun invoke(
        board: Board,
        fixed: Map<PuzzleColor, List<Cell>>,
        nodeBudget: Int
    ): SolveResult {
        if (nodeBudget <= 0) return SolveResult.BudgetExceeded

        val colors = board.nodes.map { it.color }.distinct()
        if (colors.isEmpty()) return SolveResult.Solved(emptyMap())

        val endpoints = colors.associateWith { color -> board.nodesOf(color).map { it.cell }.toSet() }

        // Validar que los trazos fijos no choquen entre sí.
        val occupiedByFixed = HashMap<Cell, PuzzleColor>()
        for ((color, path) in fixed) {
            if (path.isEmpty()) continue
            val expectedNodes = endpoints[color].orEmpty()
            if (expectedNodes.isNotEmpty() && path.first() !in expectedNodes) {
                return SolveResult.NoSolution
            }
            for (cell in path) {
                val prev = occupiedByFixed.putIfAbsent(cell, color)
                if (prev != null && prev != color) return SolveResult.NoSolution
            }
        }

        val currentPaths = LinkedHashMap<PuzzleColor, MutableList<Cell>>()
        for (color in colors) {
            currentPaths[color] = fixed[color]?.toMutableList() ?: mutableListOf()
        }

        var nodesExpanded = 0
        var hitBudget = false

        fun isColorComplete(color: PuzzleColor): Boolean {
            val path = currentPaths[color] ?: return false
            val colorNodes = endpoints[color].orEmpty()
            return colorNodes.size >= 2 && path.size >= 2 &&
                path.first() in colorNodes && path.last() in colorNodes &&
                path.first() != path.last()
        }

        fun dfs(): Boolean {
            if (nodesExpanded >= nodeBudget) {
                hitBudget = true
                return false
            }

            val nextColor = colors.firstOrNull { !isColorComplete(it) } ?: return true
            val colorNodes = endpoints[nextColor].orEmpty()
            if (colorNodes.size < 2) return false

            val path = currentPaths[nextColor]!!
            if (path.isEmpty()) {
                val startCandidates = colorNodes.sortedBy { it.row * 1000 + it.col }
                for (start in startCandidates) {
                    if (occupiedByFixed[start] != null && occupiedByFixed[start] != nextColor) continue
                    path.add(start)
                    nodesExpanded++
                    if (dfs()) return true
                    path.removeAt(path.lastIndex)
                    if (hitBudget) return false
                }
                return false
            }

            val head = path.last()
            val visitedInColor = path.toHashSet()
            val usedElsewhere = HashSet<Cell>()
            for ((otherColor, otherPath) in currentPaths) {
                if (otherColor != nextColor) usedElsewhere.addAll(otherPath)
            }

            val candidates = BoardNeighbors.neighborsOf(board, head)
                .filter { next ->
                    next !in visitedInColor &&
                        next !in usedElsewhere &&
                        (next !in colorNodes || next == path.first())
                }
                .sortedBy { target ->
                    val otherEndpoint = colorNodes.firstOrNull { it != path.first() } ?: head
                    kotlin.math.abs(target.row - otherEndpoint.row) +
                        kotlin.math.abs(target.col - otherEndpoint.col)
                }

            for (next in candidates) {
                path.add(next)
                nodesExpanded++
                if (dfs()) return true
                path.removeAt(path.lastIndex)
                if (hitBudget) return false
            }
            return false
        }

        val solved = dfs()
        if (solved) {
            return SolveResult.Solved(currentPaths.mapValues { it.value.toList() })
        }
        return if (hitBudget) SolveResult.BudgetExceeded else SolveResult.NoSolution
    }
}
