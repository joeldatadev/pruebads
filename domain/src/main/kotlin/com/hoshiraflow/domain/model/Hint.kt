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
