package com.hoshiraflow.domain.model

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
}
