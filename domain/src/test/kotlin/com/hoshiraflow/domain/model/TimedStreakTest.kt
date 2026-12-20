package com.hoshiraflow.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TimedStreakTest {

    @Test
    fun `el multiplicador sube cada 2 niveles limpios y se topa en 3x`() {
        val expected = listOf(1, 1, 2, 2, 3, 3, 3, 3)
        var s = TimedStreak()
        expected.forEach { m ->
            assertEquals(m, s.multiplier)
            s = s.onLevelSolved(clean = true)
        }
    }

    @Test
    fun `los puntos usan el multiplicador vigente`() {
        assertEquals(60, TimedStreak(streak = 4).points(20))
        assertEquals(20, TimedStreak(streak = 0).points(20))
    }

    @Test
    fun `reiniciar o rehacer rompe la racha`() {
        assertEquals(1, TimedStreak(streak = 5).broken().multiplier)
        assertEquals(0, TimedStreak(streak = 5).broken().streak)
    }

    @Test
    fun `un nivel sucio no suma a la nueva racha`() {
        val s = TimedStreak(streak = 3).broken().onLevelSolved(clean = false)
        assertEquals(0, s.streak)
        assertEquals(1, s.onLevelSolved(clean = true).streak)
    }
}
