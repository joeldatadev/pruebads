package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.Hint
import com.hoshiraflow.domain.model.HintKind
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.model.SolveResult

class GetHintUseCase(
    private val solveBoardUseCase: SolveBoardUseCase = SolveBoardUseCase(),
    private val nodeBudget: Int = DEFAULT_NODE_BUDGET,
    private val stepCount: Int = 3
) {

    operator fun invoke(board: Board, preferred: PuzzleColor?): Hint? {
        val baseFixed = board.paths.filterValues { it.isNotEmpty() }

        when (val direct = solveBoardUseCase(board, baseFixed, nodeBudget)) {
            is SolveResult.Solved -> {
                val targetColor = pickColorForNextSteps(board, direct.paths, preferred) ?: return null
                val currentPath = board.paths[targetColor].orEmpty()
                val solvedPath = direct.paths[targetColor].orEmpty()
                val nextCells = extractNextSteps(currentPath, solvedPath, stepCount)
                if (nextCells.isEmpty()) return null
                return Hint(
                    color = targetColor,
                    cells = nextCells,
                    kind = HintKind.NEXT_STEPS
                )
            }
            SolveResult.BudgetExceeded,
            SolveResult.NoSolution -> {
                val candidates = buildRedoCandidates(board, preferred)
                for (color in candidates) {
                    val relaxed = baseFixed.filterKeys { it != color }
                    if (solveBoardUseCase(board, relaxed, nodeBudget) is SolveResult.Solved) {
                        return Hint(
                            color = color,
                            cells = board.paths[color].orEmpty(),
                            kind = HintKind.REDO_COLOR
                        )
                    }
                }
                return null
            }
        }
    }

    private fun pickColorForNextSteps(
        board: Board,
        solvedPaths: Map<PuzzleColor, List<Cell>>,
        preferred: PuzzleColor?
    ): PuzzleColor? {
        fun hasRemainingSteps(color: PuzzleColor): Boolean {
            val current = board.paths[color].orEmpty()
            val solved = solvedPaths[color].orEmpty()
            return extractNextSteps(current, solved, stepCount).isNotEmpty()
        }

        if (preferred != null && hasRemainingSteps(preferred)) return preferred
        return board.nodes.map { it.color }.distinct().firstOrNull { hasRemainingSteps(it) }
    }

    private fun extractNextSteps(
        current: List<Cell>,
        solved: List<Cell>,
        limit: Int
    ): List<Cell> {
        if (solved.isEmpty()) return emptyList()
        if (current.isEmpty()) return solved.take(limit)

        val lastIndex = solved.indexOf(current.last())
        if (lastIndex >= 0 && lastIndex + 1 < solved.size) {
            return solved.subList(lastIndex + 1, minOf(solved.size, lastIndex + 1 + limit))
        }

        val currentSet = current.toHashSet()
        return solved.filterNot { it in currentSet }.take(limit)
    }

    private fun buildRedoCandidates(board: Board, preferred: PuzzleColor?): List<PuzzleColor> {
        val activeColors = board.paths
            .filterValues { it.isNotEmpty() }
            .keys
            .toList()
        if (activeColors.isEmpty()) return emptyList()

        return buildList {
            if (preferred != null && preferred in activeColors) add(preferred)
            for (color in activeColors) {
                if (color !in this) add(color)
            }
        }
    }

    companion object {
        /** Presupuesto de nodos por defecto del solver (lo usa también el gate de rendimiento). */
        const val DEFAULT_NODE_BUDGET = 25_000
    }
}
