package com.hoshiraflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfectBoardTrackerTest {

    @Test
    fun `sin errores es perfecto`() {
        assertTrue(PerfectBoardTracker().isPerfect)
    }

    @Test
    fun `jugada invalida, rehacer o reiniciar anulan el perfecto`() {
        listOf<(PerfectBoardTracker) -> Unit>({ it.onInvalidMove() }, { it.onRewrite() }, { it.onRestart() }).forEach { act ->
            val t = PerfectBoardTracker()
            act(t)
            assertFalse(t.isPerfect)
        }
    }

    @Test
    fun `reset limpia los contadores`() {
        val t = PerfectBoardTracker()
        t.onInvalidMove(); t.onRestart()
        t.reset()
        assertTrue(t.isPerfect)
    }

    @Test
    fun `una pista invalida el perfecto`() {
        val t = PerfectBoardTracker()
        t.onHint()
        assertFalse(t.isPerfect)
        assertEquals(1, t.hintsUsed)
    }

    @Test
    fun `una pista sigue invalidando el perfecto incluso tras reiniciar`() {
        val t = PerfectBoardTracker()
        t.onHint()
        t.onRestart()
        assertFalse(t.isPerfect)
        assertEquals(1, t.hintsUsed)
        assertEquals(1, t.restarts)
        t.onRestart()
        assertFalse(t.isPerfect)
        assertEquals(1, t.hintsUsed)
    }

    @Test
    fun `solo reset limpia la pista`() {
        val t = PerfectBoardTracker()
        t.onHint()
        t.onHint()
        t.onRestart()
        assertEquals(2, t.hintsUsed)
        // Ninguna otra señal del tracker borra hintsUsed.
        t.onInvalidMove()
        t.onRewrite()
        assertEquals(2, t.hintsUsed)

        t.reset()
        assertEquals(0, t.hintsUsed)
        assertEquals(0, t.restarts)
        assertTrue(t.isPerfect)
    }
}
