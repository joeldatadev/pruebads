package com.hoshiraflow.domain.model

import androidx.compose.runtime.Immutable

/**
 * De dónde viene la partida en curso. Reemplaza los tres campos sueltos del ViewModel
 * (currentLevelId / currentDailyEpochDay / currentSurfaceKey), que permitían estados
 * incoherentes (p. ej. un índice de modo generado tomado por id de campaña).
 *
 * Qué se persiste al completar cada fuente lo decide RecordLevelCompletionUseCase.
 */
@Immutable
sealed interface PlaySource {

    /** Nivel fijo de campaña (1..N). Persiste como nivel completado. */
    data class Campaign(val levelId: Int) : PlaySource

    /** Nivel de la campaña del cubo. Persiste como nivel de cubo completado. */
    data class Cube(val levelId: Int) : PlaySource

    /** Reto diario de [epochDay]. Persiste en el reto diario (y su racha). */
    data class Daily(val epochDay: Long) : PlaySource

    /** Nivel de la campaña de superficies. Persiste con la clave "shapeIndex_levelId". */
    data class Surface(val shapeIndex: Int, val levelId: Int) : PlaySource {
        val key: String get() = "${shapeIndex}_$levelId"
    }

    /**
     * Modos infinitos/generados (Infinito, Challenge, Maestro, superficie infinita,
     * cubo de diagnóstico). Su índice NO es un id de campaña: no persiste nada.
     */
    data object Generated : PlaySource

    /** Contrarreloj (Resistencia / Sprint 60). Su récord se guarda aparte al terminar el reloj. */
    data object Timed : PlaySource
}
