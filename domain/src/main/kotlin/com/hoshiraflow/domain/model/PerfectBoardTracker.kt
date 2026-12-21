package com.hoshiraflow.domain.model

/**
 * "Tablero perfecto" (cierre del modo Maestro): nivel resuelto sin errores.
 * Cuenta como error: una jugada inválida, borrar/rehacer un color con trazo en curso,
 * reiniciar o solicitar una pista.
 * Retroceder sobre el propio trazo NO cuenta (es el gesto natural de corregir).
 * No conoce tipos de celda: sirve igual sin Portales/Interruptores.
 */
class PerfectBoardTracker {
    var invalidMoves: Int = 0
        private set
    var rewrites: Int = 0
        private set
    var restarts: Int = 0
        private set
    var hintsUsed: Int = 0
        private set

    val isPerfect: Boolean
        get() = invalidMoves == 0 && rewrites == 0 && restarts == 0 && hintsUsed == 0

    fun onInvalidMove() { invalidMoves++ }
    fun onRewrite() { rewrites++ }
    fun onRestart() { restarts++ }
    fun onHint() { hintsUsed++ }

    fun reset() {
        invalidMoves = 0
        rewrites = 0
        restarts = 0
        hintsUsed = 0
    }
}
