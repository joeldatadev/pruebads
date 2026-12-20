package com.hoshiraflow.domain.usecase

import com.hoshiraflow.domain.model.DailyChallengeState
import com.hoshiraflow.domain.model.PlaySource
import com.hoshiraflow.domain.repository.DailyChallengeRepository
import com.hoshiraflow.domain.repository.ProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordLevelCompletionUseCaseTest {

    /** Registra cada escritura como texto para comparar exactamente qué se persistió. */
    private class Recorder : ProgressRepository, DailyChallengeRepository {
        val calls = mutableListOf<String>()

        override fun observeCompletedLevels(): Flow<Set<Int>> = emptyFlow()
        override suspend fun markLevelCompleted(levelId: Int) { calls += "level:$levelId" }
        override fun observeCompletedCubeLevels(): Flow<Set<Int>> = emptyFlow()
        override suspend fun markCubeLevelCompleted(levelId: Int) { calls += "cube:$levelId" }
        override fun observeCompletedSurfaceLevels(): Flow<Set<String>> = emptyFlow()
        override suspend fun markSurfaceLevelCompleted(key: String) { calls += "surface:$key" }
        override fun observeTimedBestScore(key: String): Flow<Int> = emptyFlow()
        override suspend fun saveTimedBestScoreIfHigher(key: String, score: Int) { calls += "timedBest:$key:$score" }

        override fun observeState(): Flow<DailyChallengeState> = emptyFlow()
        override suspend fun markCompleted(epochDay: Long) { calls += "daily:$epochDay" }
        override fun getCurrentChallengeEpochDay(): Long = 0L
        override fun getNextResetTimeMillis(): Long = 0L
    }

    private fun persisted(source: PlaySource?): List<String> {
        val recorder = Recorder()
        runBlocking { RecordLevelCompletionUseCase(recorder, recorder)(source) }
        return recorder.calls
    }

    @Test
    fun `campania marca solo el nivel de campania`() {
        assertEquals(listOf("level:7"), persisted(PlaySource.Campaign(7)))
    }

    @Test
    fun `cubo marca solo el nivel de cubo`() {
        assertEquals(listOf("cube:3"), persisted(PlaySource.Cube(3)))
    }

    @Test
    fun `reto diario marca solo el dia`() {
        assertEquals(listOf("daily:20442"), persisted(PlaySource.Daily(20442L)))
    }

    @Test
    fun `superficie marca la clave shapeIndex_levelId`() {
        assertEquals(listOf("surface:2_7"), persisted(PlaySource.Surface(shapeIndex = 2, levelId = 7)))
        assertEquals("0_1", PlaySource.Surface(0, 1).key)
    }

    @Test
    fun `modos generados no persisten nada (regresion contaminacion de campania)`() {
        assertEquals(emptyList<String>(), persisted(PlaySource.Generated))
    }

    @Test
    fun `contrarreloj no persiste progreso de niveles`() {
        assertEquals(emptyList<String>(), persisted(PlaySource.Timed))
    }

    @Test
    fun `sin fuente cargada no persiste nada`() {
        assertEquals(emptyList<String>(), persisted(null))
    }
}
