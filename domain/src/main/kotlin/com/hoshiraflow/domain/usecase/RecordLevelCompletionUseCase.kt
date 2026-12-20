package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.PlaySource
import com.hoshiraflow.domain.repository.DailyChallengeRepository
import com.hoshiraflow.domain.repository.ProgressRepository

/**
 * Única regla de "qué se guarda al completar un nivel", según su [PlaySource].
 *
 * - Campaign  -> markLevelCompleted(levelId)
 * - Cube      -> markCubeLevelCompleted(levelId)
 * - Daily     -> markCompleted(epochDay)
 * - Surface   -> markSurfaceLevelCompleted("shapeIndex_levelId")
 * - Generated / Timed / null -> nada (Timed guarda su récord al terminar el reloj).
 */
class RecordLevelCompletionUseCase(
    private val progressRepository: ProgressRepository,
    private val dailyChallengeRepository: DailyChallengeRepository
) {
    suspend operator fun invoke(source: PlaySource?) {
        when (source) {
            is PlaySource.Campaign -> progressRepository.markLevelCompleted(source.levelId)
            is PlaySource.Cube -> progressRepository.markCubeLevelCompleted(source.levelId)
            is PlaySource.Daily -> dailyChallengeRepository.markCompleted(source.epochDay)
            is PlaySource.Surface -> progressRepository.markSurfaceLevelCompleted(source.key)
            PlaySource.Generated, PlaySource.Timed, null -> Unit
        }
    }
}
