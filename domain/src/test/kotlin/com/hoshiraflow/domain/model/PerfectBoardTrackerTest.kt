package com.hoshiraflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfectBoardTrackerTest {

    @Test
    fun sin errores es perfecto() {
        val t = PerfectBoardTracker()
        assertTrue(t.isPerfect)
        assertEquals(0, t.assists)
    }

    @Test
    fun jugada invalida, rehacer, reiniciar o asistencia anulan el perfecto() {
        val actions = listOf<(PerfectBoardTracker) -> Unit>(
            { it.onInvalidMove() },
            { it.onRewrite() },
            { it.onRestart() },
            { it.onAssist() }
        )
        actions.forEach { act ->
            val t = PerfectBoardTracker()
            act(t)
            assertFalse(t.isPerfect)
        }
    }

    @Test
    fun onAssist incrementa contador y reset lo restaura() {
        val t = PerfectBoardTracker()
        t.onAssist()
        assertEquals(1, t.assists)
        assertFalse(t.isPerfect)

        t.reset()
        assertEquals(0, t.assists)
        assertTrue(t.isPerfect)
    }

    @Test
    fun eset limpia los contadores() {
        val t = PerfectBoardTracker()
        t.onInvalidMove(); t.onRestart(); t.onAssist()
        t.reset()
        assertTrue(t.isPerfect)
    }
}