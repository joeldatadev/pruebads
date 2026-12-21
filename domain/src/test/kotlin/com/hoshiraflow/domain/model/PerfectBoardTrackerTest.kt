package com.hoshiraflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfectBoardTrackerTest {

    @Test
    fun sinErroresEsPerfecto() {
        val t = PerfectBoardTracker()
        assertTrue(t.isPerfect)
        assertEquals(0, t.assists)
    }

    @Test
    fun jugadaInvalidaRehacerReiniciarOAsistenciaAnulanPerfecto() {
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
    fun onAssistIncrementaContadorYResetLoRestaura() {
        val t = PerfectBoardTracker()
        t.onAssist()
        assertEquals(1, t.assists)
        assertFalse(t.isPerfect)

        t.reset()
        assertEquals(0, t.assists)
        assertTrue(t.isPerfect)
    }

    @Test
    fun resetLimpiaLosContadores() {
        val t = PerfectBoardTracker()
        t.onInvalidMove()
        t.onRestart()
        t.onAssist()
        t.reset()
        assertTrue(t.isPerfect)
    }
}