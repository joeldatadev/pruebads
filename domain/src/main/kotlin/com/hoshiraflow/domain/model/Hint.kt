package com.hoshiraflow.domain.model

enum class HintKind {
    NEXT_STEPS,
    REDO_COLOR
}

data class Hint(
    val color: PuzzleColor,
    val cells: List<Cell>,
    val kind: HintKind
)

sealed interface SolveResult {
    data class Solved(val paths: Map<PuzzleColor, List<Cell>>) : SolveResult
    data object NoSolution : SolveResult
    data object BudgetExceeded : SolveResult
}

/**
 * Resultado de pedir una pista. Distingue "no hay pista porque se PROBÓ que no hace falta o no
 * existe" de "no sé: se agotó el presupuesto de búsqueda".
 */
sealed interface HintResult {
    data class Found(val hint: Hint) : HintResult

    /** Tablero ya resuelto o sin pasos pendientes que sugerir. */
    data object NothingToHint : HintResult

    /** Probado: sin solución, ni siquiera rehaciendo cualquier color con trazo. */
    data object NoSolution : HintResult

    /** Inconcluso: se agotó el presupuesto. NO implica que no haya solución ni que haya un bloqueo. */
    data object BudgetExceeded : HintResult
}
