package com.hoshiraflow.domain.model

/**
 * Reloj puro (sin Android) de los modos cronometrados.
 *
 * Fuente única de verdad del tiempo restante y del tiempo realmente jugado:
 *  - [tick] descuenta tiempo real (delta), no "100 ms por vuelta de bucle", así que
 *    no se atrasa si el hilo principal va lento.
 *  - [addBonus] suma sin que el siguiente tick lo pise (antes el bucle sobrescribía
 *    el estado con su copia local y el bonus de Sprint 60 se perdía).
 *  - [pause]/[resume] congelan el reloj (menú de pausa, app en segundo plano,
 *    generación del siguiente tablero).
 *  - [elapsedMs] cuenta solo tiempo jugado, para escalar la dificultad de Sprint.
 */
class TimedCountdown(initialMs: Long, private val capMs: Long = initialMs) {

    var remainingMs: Long = initialMs.coerceAtLeast(0L)
        private set
    var elapsedMs: Long = 0L
        private set
    var isPaused: Boolean = false
        private set

    val elapsedSeconds: Int get() = (elapsedMs / 1000L).toInt()
    val isExpired: Boolean get() = remainingMs <= 0L

    /** @return true si el tiempo se agotó con este tick. */
    fun tick(deltaMs: Long): Boolean {
        if (isPaused || deltaMs <= 0L || isExpired) return isExpired
        val consumed = minOf(deltaMs, remainingMs)
        remainingMs -= consumed
        elapsedMs += consumed
        return isExpired
    }

    fun addBonus(bonusMs: Long) {
        if (isExpired || bonusMs <= 0L) return
        remainingMs = (remainingMs + bonusMs).coerceAtMost(capMs)
    }

    fun pause() { isPaused = true }
    fun resume() { isPaused = false }
}
