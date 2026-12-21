package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Cell
import com.hoshiraflow.domain.model.Hint
import com.hoshiraflow.domain.model.HintKind
import com.hoshiraflow.domain.model.HintResult
import com.hoshiraflow.domain.model.PuzzleColor
import com.hoshiraflow.domain.model.SolveResult

class GetHintUseCase(
    private val solveBoardUseCase: SolveBoardUseCase = SolveBoardUseCase(),
    private val nodeBudget: Int = DEFAULT_NODE_BUDGET,
    private val stepCount: Int = 3
) {

    /** Compatibilidad: solo la pista, o null si no hay (sin distinguir el motivo; ver [resolve]). */
    operator fun invoke(board: Board, preferred: PuzzleColor?): Hint? =
        (resolve(board, preferred) as? HintResult.Found)?.hint

    /**
     * Pista con el motivo cuando no la hay.
     *
     * Regla clave: REDO_COLOR solo se sugiere si el tablero actual está PROBADO sin solución
     * ([SolveResult.NoSolution]). Si el solver solo agotó el presupuesto, no se sabe si el trazo
     * bloquea, así que no se le dice al jugador que rehaga nada.
     */
    fun resolve(board: Board, preferred: PuzzleColor?): HintResult {
        val baseFixed = board.paths.filterValues { it.isNotEmpty() }

        when (val direct = solveBoardUseCase(board, baseFixed, nodeBudget)) {
            is SolveResult.Solved -> {
                val targetColor = pickColorForNextSteps(board, direct.paths, preferred)
                    ?: return HintResult.NothingToHint
                val currentPath = board.paths[targetColor].orEmpty()
                val solvedPath = direct.paths[targetColor].orEmpty()
                val nextCells = extractNextSteps(currentPath, solvedPath, stepCount)
                if (nextCells.isEmpty()) return HintResult.NothingToHint
                return HintResult.Found(Hint(targetColor, nextCells, HintKind.NEXT_STEPS))
            }
            SolveResult.BudgetExceeded -> return HintResult.BudgetExceeded
            SolveResult.NoSolution -> {
                var inconclusive = false
                for (color in buildRedoCandidates(board, preferred)) {
                    val relaxed = baseFixed.filterKeys { it != color }
                    when (solveBoardUseCase(board, relaxed, nodeBudget)) {
                        is SolveResult.Solved -> return HintResult.Found(
                            Hint(color, board.paths[color].orEmpty(), HintKind.REDO_COLOR)
                        )
                        SolveResult.BudgetExceeded -> inconclusive = true
                        SolveResult.NoSolution -> Unit
                    }
                }
                // Si algún candidato quedó sin decidir no se puede afirmar "sin solución".
                return if (inconclusive) HintResult.BudgetExceeded else HintResult.NoSolution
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
