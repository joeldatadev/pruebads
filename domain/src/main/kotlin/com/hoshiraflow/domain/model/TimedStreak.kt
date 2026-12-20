package com.hoshiraflow.domain.model

/**
 * Racha del modo cronometrado (Resistencia y Sprint 60). Regla pura, sin Android.
 *
 * - [streak] = niveles resueltos seguidos "limpios" (sin reiniciar, borrar ni rehacer un color).
 * - El multiplicador sube 1x cada [STEP] niveles limpios y se topa en [MAX_MULTIPLIER] (3x).
 * - No hay límite de tiempo extra entre niveles: la racha solo se rompe por errores del jugador,
 *   nunca por tardar. Las jugadas inválidas contra otro color NO la rompen (un dedo torpe en
 *   pantalla táctil no debe costar la racha); reiniciar/borrar/rehacer sí.
 * - Un nivel resuelto con la racha rota NO suma a la nueva racha (empieza a contar el siguiente).
 */
data class TimedStreak(val streak: Int = 0) {

    val multiplier: Int get() = (1 + streak / STEP).coerceAtMost(MAX_MULTIPLIER)

    /** Puntos de un nivel con el multiplicador vigente al resolverlo. */
    fun points(basePoints: Int): Int = basePoints * multiplier

    /** Tras resolver un nivel: [clean] = no hubo ningún reinicio/borrado/rehacer en ese nivel. */
    fun onLevelSolved(clean: Boolean): TimedStreak = if (clean) copy(streak = streak + 1) else TimedStreak(0)

    /** Reinicio / borrar / rehacer un color. */
    fun broken(): TimedStreak = TimedStreak(0)

    companion object {
        const val STEP = 2
        const val MAX_MULTIPLIER = 3
    }
}
