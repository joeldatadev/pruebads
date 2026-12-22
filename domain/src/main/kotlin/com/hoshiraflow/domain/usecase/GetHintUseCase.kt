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
    private val nodeBudget: Int = DEFAULT_NODE_BUDGET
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
    fun resolve(
        board: Board,
        preferred: PuzzleColor?,
        protectedColors: Set<PuzzleColor> = emptySet()
    ): HintResult {
        // Todos los trazos existentes se fijan en la búsqueda directa. Los colores protegidos
        // tampoco se pueden elegir como candidatos a rehacer si el tablero está bloqueado.
        val baseFixed = board.paths.filterValues { it.isNotEmpty() }

        when (val direct = solveBoardUseCase(board, baseFixed, nodeBudget)) {
            is SolveResult.Solved -> {
                val targetColor = pickColorForNextSteps(
                    board = board,
                    solvedPaths = direct.paths,
                    preferred = preferred,
                    protectedColors = protectedColors
                ) ?: return HintResult.NothingToHint
                val solvedPath = direct.paths[targetColor].orEmpty()
                if (solvedPath.isEmpty()) return HintResult.NothingToHint
                return HintResult.Found(Hint(targetColor, solvedPath, HintKind.NEXT_STEPS))
            }
            SolveResult.BudgetExceeded -> return HintResult.BudgetExceeded
            SolveResult.NoSolution -> {
                var inconclusive = false
                for (color in buildRedoCandidates(board, preferred, protectedColors)) {
                    // Solo se relaja el color elegido; todos los demás, incluidos los protegidos,
                    // permanecen fijos durante la nueva búsqueda.
                    val relaxed = baseFixed.filterKeys { it != color }
                    when (val redo = solveBoardUseCase(board, relaxed, nodeBudget)) {
                        is SolveResult.Solved -> {
                            val solvedPath = redo.paths[color].orEmpty()
                            if (solvedPath.isNotEmpty()) {
                                return HintResult.Found(Hint(color, solvedPath, HintKind.REDO_COLOR))
                            }
                        }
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
        preferred: PuzzleColor?,
        protectedColors: Set<PuzzleColor>
    ): PuzzleColor? {
        fun hasRemainingSteps(color: PuzzleColor): Boolean {
            if (color in protectedColors) return false
            val current = board.paths[color].orEmpty()
            val solved = solvedPaths[color].orEmpty()
            return solved.isNotEmpty() && current != solved
        }

        if (preferred != null && hasRemainingSteps(preferred)) return preferred
        return board.nodes.map { it.color }.distinct().firstOrNull { hasRemainingSteps(it) }
    }

    private fun buildRedoCandidates(
        board: Board,
        preferred: PuzzleColor?,
        protectedColors: Set<PuzzleColor>
    ): List<PuzzleColor> {
        val activeColors = board.paths
            .filterValues { it.isNotEmpty() }
            .keys
            .filterNot { it in protectedColors }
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
