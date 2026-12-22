package com.hoshiraflow.app.game

import androidx.compose.runtime.Immutable
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.Hint
import com.hoshiraflow.domain.model.PuzzleColor

enum class HintStatus {
    IDLE,
    SOLVING,
    UNAVAILABLE
}

@Immutable
data class GameUiState(
    val isLoading: Boolean = true,
    val board: Board? = null,
    val activeColor: PuzzleColor? = null,
    val connectedColors: Set<PuzzleColor> = emptySet(),
    val isLevelComplete: Boolean = false,
    val elapsedMs: Long? = null,
    val errorMessage: String? = null,
    // null = no estamos en un modo cronometrado (Resistencia / Sprint 60).
    val timedRemainingMs: Long? = null,
    val timedScore: Int = 0,
    val timedLevelsSolved: Int = 0,
    val timedFinished: Boolean = false,
    val timedBestScore: Int = 0,
    val timedGenerating: Boolean = false,
    val isPaused: Boolean = false,
    // Racha del modo cronometrado: niveles limpios seguidos y multiplicador vigente (1x..3x).
    val timedStreak: Int = 0,
    val timedMultiplier: Int = 1,
    // Maestro: el nivel recién resuelto fue un "tablero perfecto".
    val isPerfectBoard: Boolean = false,
    // Pistas por nivel
    val hint: Hint? = null,
    val hintStatus: HintStatus = HintStatus.IDLE,
    val isHintPinned: Boolean = false,
    val showMasterHintWarning: Boolean = false,
    // Colores conectados que el jugador ha decidido proteger de las pistas.
    val hintLockedColors: Set<PuzzleColor> = emptySet()
)
