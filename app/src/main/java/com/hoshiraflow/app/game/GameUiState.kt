package com.hoshiraflow.app.game

/**
 * Ruta destino: app/src/main/java/com/zenflow/app/game/GameUiState.kt (REEMPLAZA el archivo anterior)
 * Cambio: se agregó elapsedMs para mostrar el tiempo en la pantalla de celebración, y los
 * campos timed* para los modos cronometrados (Resistencia / Sprint 60).
 */
import androidx.compose.runtime.Immutable
import com.hoshiraflow.domain.model.Board
import com.hoshiraflow.domain.model.PuzzleColor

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
    val isPerfectBoard: Boolean = false
)
